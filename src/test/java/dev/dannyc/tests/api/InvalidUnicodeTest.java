package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.KnownBug.BUG_3;
import static org.assertj.core.api.Assertions.assertThat;

import dev.dannyc.tests.support.Database;
import dev.dannyc.tests.support.Ledger;
import dev.dannyc.tests.support.PurchaseApi;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * JSON can carry half of a surrogate pair, which cannot be encoded as UTF-8. The bodies are written as
 * JSON text with the escape in place, because a Java string holding it would be sent as a question mark.
 */
@Tag("api")
@DisplayName("API: text that is not valid Unicode")
class InvalidUnicodeTest {
    private static final String BAD = "bad\\ud800text";

    @ParameterizedTest(name = "in the {0}")
    @ValueSource(strings = {"username", "email", "password"})
    @DisplayName("is refused at registration and creates no account")
    void registration(String field) {
        String username = TestData.unique("user");
        String email = username + "@example.test";

        Response response = PurchaseApi.register("""
                {"username": "%s", "email": "%s", "password": "%s"}""".formatted(
                field.equals("username") ? BAD : username,
                field.equals("email") ? BAD : email,
                field.equals("password") ? BAD : TestData.PASSWORD));

        assertThat(Database.usersNamed(username)).isEmpty();
        assertThat(Database.usersWithEmail(email)).isEmpty();
        BUG_3.expectStatus(response, 422);
    }

    @ParameterizedTest(name = "in the {0}")
    @ValueSource(strings = {"username", "password"})
    @DisplayName("is refused at login")
    void login(String field) {
        Response response = PurchaseApi.login("""
                {"username": "%s", "password": "%s"}""".formatted(
                field.equals("username") ? BAD : TestData.unique("nobody"),
                field.equals("password") ? BAD : TestData.PASSWORD));

        BUG_3.expectStatus(response, 422);
    }

    @ParameterizedTest(name = "in {0}")
    @ValueSource(strings = {"the product id", "an unknown field's value", "an unknown field's name"})
    @DisplayName("is refused on a purchase and charges nothing")
    void purchase(String where) {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 5);
        Ledger before = Ledger.of(user, product);
        String body = switch (where) {
            case "the product id" -> "{\"product_id\": \"" + BAD + "\"}";
            case "an unknown field's value" -> "{\"product_id\": \"" + product + "\", \"note\": \"" + BAD + "\"}";
            default -> "{\"product_id\": \"" + product + "\", \"" + BAD + "\": 1}";
        };

        Response response = PurchaseApi.purchase(user.bearer(), body, null);

        before.assertUnchanged(user, product);
        BUG_3.expectStatus(response, 422);
    }

    @Test
    @DisplayName("does not stop emoji and accented letters from working")
    void ordinaryUnicodeWorks() {
        var body = TestData.registration();
        body.put("username", TestData.unique("Zoë 😀"));
        body.put("password", "pässwörd 🔑");

        assertThat(PurchaseApi.register(body).statusCode()).isEqualTo(201);

        assertThat(Database.usersNamed((String) body.get("username"))).hasSize(1);
        assertThat(PurchaseApi.login((String) body.get("username"), "pässwörd 🔑").statusCode()).isEqualTo(200);
        assertThat(PurchaseApi.login((String) body.get("username"), "passwörd 🔑").statusCode()).isEqualTo(401);
    }
}
