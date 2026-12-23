package dev.dannyc.tests.api;

import static org.assertj.core.api.Assertions.assertThat;

import dev.dannyc.tests.support.KnownBug;
import dev.dannyc.tests.support.PurchaseApi;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.Tokens;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("api")
@DisplayName("API: login")
class LoginTest {

    @Test
    @DisplayName("issues a 15-minute bearer token that names the user")
    void issuesToken() {
        User user = TestData.userWithBalance("0.00");

        Response response = PurchaseApi.login(user.username(), TestData.PASSWORD);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.<String>path("token_type")).isEqualTo("bearer");
        assertThat(response.<Integer>path("expires_in")).isEqualTo(900);
        Map<String, Object> claims = Tokens.read(response.path("access_token"));
        assertThat(claims.get("sub")).isEqualTo(user.id().toString());
        assertThat((Integer) claims.get("exp") - (Integer) claims.get("iat")).isEqualTo(900);
    }

    @Test
    @DisplayName("answers a wrong password and an unknown user identically")
    void doesNotRevealWhichUsersExist() {
        User user = TestData.userWithBalance("0.00");

        Response wrongPassword = PurchaseApi.login(user.username(), "not-the-password");
        Response unknownUser = PurchaseApi.login(TestData.unique("nobody"), TestData.PASSWORD);

        assertThat(wrongPassword.statusCode()).isEqualTo(401);
        assertThat(unknownUser.statusCode()).isEqualTo(401);
        assertThat(wrongPassword.asString()).isEqualTo(unknownUser.asString()).doesNotContain("access_token");
    }

    @Test
    @DisplayName("refuses a NUL character in the username")
    void refusesNul() {
        // 401 (no such user) and 422 (invalid text) would both be sensible; 422 matches registration.
        KnownBug.BUG_2.expectStatus(PurchaseApi.login("nul\u0000name", TestData.PASSWORD), 422);
    }
}
