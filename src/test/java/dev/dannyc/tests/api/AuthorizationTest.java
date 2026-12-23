package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.PurchaseApi.order;
import static dev.dannyc.tests.support.PurchaseApi.purchase;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.dannyc.tests.support.Ledger;
import dev.dannyc.tests.support.Settings;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.Tokens;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Tag("api")
@DisplayName("API: who may purchase")
class AuthorizationTest {

    static Stream<Arguments> badHeaders() {
        return Stream.of(
                header("no Authorization header", user -> null),
                header("wrong scheme", user -> "Basic " + user.token()),
                header("not a token", user -> "Bearer not-a-token"),
                header("expired a minute ago", user -> "Bearer " + Tokens.signed(Tokens.claims(user.id(), -60))),
                header("signed with another secret", user -> "Bearer " + Tokens.sign(
                        Tokens.claims(user.id(), 600), "HS256", "HmacSHA256", "x".repeat(48))),
                header("unsigned, alg=none", user -> "Bearer " + Tokens.unsigned(Tokens.claims(user.id(), 600))),
                header("right secret, unexpected algorithm", user -> "Bearer " + Tokens.sign(
                        Tokens.claims(user.id(), 600), "HS512", "HmacSHA512", Settings.JWT_SECRET)),
                header("no expiry", user -> "Bearer " + Tokens.signed(without("exp", user))),
                header("no subject", user -> "Bearer " + Tokens.signed(without("sub", user))),
                header("subject is not a user id", user -> "Bearer " + Tokens.signed(Tokens.claims("admin", 600))));
    }

    private static Arguments header(String description, Function<User, String> header) {
        return arguments(description, header);
    }

    private static Map<String, Object> without(String claim, User user) {
        Map<String, Object> claims = Tokens.claims(user.id(), 600);
        claims.remove(claim);
        return claims;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("badHeaders")
    @DisplayName("refuses a missing, expired or forged token and charges nothing")
    void refusesBadTokens(String description, Function<User, String> header) {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 5);
        Ledger before = Ledger.of(user, product);

        Response response = purchase(header.apply(user), order(product, 1), null);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.header("WWW-Authenticate")).isEqualTo("Bearer");
        before.assertUnchanged(user, product);
    }

    @Test
    @DisplayName("accepts a hand-built token when every part is right, so the refusals above are meaningful")
    void acceptsCorrectHandBuiltToken() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 5);

        String token = Tokens.signed(Tokens.claims(user.id(), 600));

        assertThat(purchase("Bearer " + token, order(product, 1), null).statusCode()).isEqualTo(201);
    }

    @Test
    @DisplayName("refuses a real token edited to name another user, and charges neither")
    void refusesTokenEditedToNameAnotherUser() {
        User attacker = TestData.userWithBalance("100.00");
        User victim = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 5);
        Ledger attackerBefore = Ledger.of(attacker, product);
        Ledger victimBefore = Ledger.of(victim, product);

        String edited = Tokens.withClaims(attacker.token(), Tokens.claims(victim.id(), 600));

        assertThat(purchase("Bearer " + edited, order(product, 1), null).statusCode()).isEqualTo(401);
        attackerBefore.assertUnchanged(attacker, product);
        victimBefore.assertUnchanged(victim, product);
    }

    @Test
    @DisplayName("refuses a user_id in the body, and charges neither user")
    void refusesUserIdInBody() {
        User attacker = TestData.userWithBalance("100.00");
        User victim = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 5);
        Ledger attackerBefore = Ledger.of(attacker, product);
        Ledger victimBefore = Ledger.of(victim, product);
        Map<String, Object> body = order(product, 1);
        body.put("user_id", victim.id().toString());

        assertThat(purchase(attacker.bearer(), body, null).statusCode()).isEqualTo(422);
        attackerBefore.assertUnchanged(attacker, product);
        victimBefore.assertUnchanged(victim, product);
    }

    @Test
    @DisplayName("answers 404 when a valid token names a user who does not exist")
    void unknownUser() {
        String product = TestData.product("10.00", 5);
        String token = Tokens.signed(Tokens.claims(UUID.randomUUID(), 600));

        Response response = purchase("Bearer " + token, order(product, 1), null);

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.<String>path("detail")).isEqualTo("User not found");
    }

    @Test
    @DisplayName("checks the token before the body")
    void tokenIsCheckedFirst() {
        assertThat(purchase(null, Map.of("nonsense", true), null).statusCode()).isEqualTo(401);
    }
}
