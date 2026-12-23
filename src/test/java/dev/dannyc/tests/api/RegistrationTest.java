package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.TestData.PASSWORD;
import static dev.dannyc.tests.support.TestData.registration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.dannyc.tests.support.Database;
import dev.dannyc.tests.support.KnownBug;
import dev.dannyc.tests.support.PurchaseApi;
import dev.dannyc.tests.support.Simultaneously;
import dev.dannyc.tests.support.TestData;
import io.restassured.response.Response;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("api")
@DisplayName("API: registration")
class RegistrationTest {

    @Test
    @DisplayName("stores the account with its opening balance and only a hash of the password")
    void registers() {
        Map<String, Object> body = registration();
        body.put("initial_deposit", "125.50");

        Response response = PurchaseApi.register(body);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.asString()).doesNotContain(PASSWORD).doesNotContain("scrypt");
        assertThat(response.<String>path("wallet_balance")).isEqualTo("125.50");
        assertThat(Database.usersNamed((String) body.get("username"))).singleElement().satisfies(user -> {
            assertThat(user.id()).hasToString(response.path("user_id"));
            assertThat(user.email()).isEqualTo(body.get("email"));
            assertThat(user.balance()).isEqualByComparingTo("125.50");
            assertThat(user.passwordHash()).startsWith("scrypt$").doesNotContain(PASSWORD);
        });
    }

    @Test
    @DisplayName("opens an empty wallet when no deposit is given")
    void depositDefaultsToZero() {
        Map<String, Object> body = registration();
        body.remove("initial_deposit");

        assertThat(PurchaseApi.register(body).statusCode()).isEqualTo(201);
        assertThat(Database.usersNamed((String) body.get("username"))).singleElement()
                .satisfies(user -> assertThat(user.balance()).isEqualByComparingTo("0"));
    }

    @Test
    @DisplayName("gives two users with the same password different stored hashes")
    void saltsPasswords() {
        Map<String, Object> first = registration();
        Map<String, Object> second = registration();
        PurchaseApi.register(first).then().statusCode(201);
        PurchaseApi.register(second).then().statusCode(201);

        assertThat(Database.usersNamed((String) first.get("username")).getFirst().passwordHash())
                .isNotEqualTo(Database.usersNamed((String) second.get("username")).getFirst().passwordHash());
    }

    @ParameterizedTest(name = "taken {0}")
    @ValueSource(strings = {"username", "email"})
    @DisplayName("refuses a taken username or email and leaves the first account alone")
    void refusesDuplicates(String field) {
        Map<String, Object> original = registration();
        original.put("initial_deposit", "40.00");
        PurchaseApi.register(original).then().statusCode(201);
        var before = Database.usersNamed((String) original.get("username"));
        Map<String, Object> copycat = registration();
        copycat.put(field, original.get(field));

        assertThat(PurchaseApi.register(copycat).statusCode()).isEqualTo(409);

        assertThat(Database.usersNamed((String) original.get("username"))).isEqualTo(before);
        assertThat(Database.usersWithEmail((String) original.get("email"))).isEqualTo(before);
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                arguments("password of 7 characters", "password", "a".repeat(7)),
                arguments("password of 129 characters", "password", "a".repeat(129)),
                arguments("negative deposit", "initial_deposit", "-0.01"),
                arguments("deposit with 3 decimals", "initial_deposit", "1.001"),
                arguments("deposit over 12 digits", "initial_deposit", "10000000000.00"),
                arguments("missing email", "email", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidFields")
    @DisplayName("refuses invalid input and creates no account")
    void refusesInvalidInput(String description, String field, String value) {
        Map<String, Object> body = registration();
        body.put(field, value);

        assertThat(PurchaseApi.register(body).statusCode()).isEqualTo(422);
        assertThat(Database.usersNamed((String) body.get("username"))).isEmpty();
    }

    @ParameterizedTest(name = "{0} characters")
    @ValueSource(ints = {8, 128})
    @DisplayName("accepts the shortest and longest allowed password, and both can log in")
    void acceptsPasswordLimits(int length) {
        Map<String, Object> body = registration();
        body.put("password", "p".repeat(length));

        assertThat(PurchaseApi.register(body).statusCode()).isEqualTo(201);
        assertThat(PurchaseApi.login((String) body.get("username"), "p".repeat(length)).statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("lets exactly one of 8 simultaneous sign-ups take a username")
    void simultaneousSignUps() {
        String username = TestData.unique("wanted");

        var responses = Simultaneously.send(8, i -> {
            Map<String, Object> body = registration();
            body.put("username", username);
            return PurchaseApi.register(body);
        });

        assertThat(Simultaneously.statusCounts(responses)).isEqualTo(Map.of(201, 1L, 409, 7L));
        assertThat(Database.usersNamed(username)).hasSize(1);
    }

    static Stream<Arguments> knownBugs() {
        return Stream.of(
                arguments("username of 101 characters", KnownBug.BUG_1, "username", "u".repeat(101)),
                arguments("email of 256 characters", KnownBug.BUG_1, "email", "e".repeat(256)),
                arguments("NUL in username", KnownBug.BUG_2, "username", "nul\u0000name"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("knownBugs")
    @DisplayName("refuses text the database cannot store with 422")
    void refusesUnstorableText(String description, KnownBug bug, String field, String value) {
        Map<String, Object> body = registration();
        body.put(field, value);

        bug.expectStatus(PurchaseApi.register(body), 422);
    }
}
