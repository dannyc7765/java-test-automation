package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.PurchaseApi.buy;
import static dev.dannyc.tests.support.PurchaseApi.purchase;
import static dev.dannyc.tests.support.Settings.RATE_LIMIT;
import static dev.dannyc.tests.support.Settings.RATE_WINDOW_SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.dannyc.tests.support.Database;
import dev.dannyc.tests.support.Simultaneously;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("api")
@DisplayName("API: purchase rate limit")
class RateLimitTest {

    @Test
    @DisplayName("admits the limit, refuses the rest without charging, and admits again after Retry-After")
    void limitsThenRecovers() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("1.00", 100);

        var responses = Simultaneously.send(RATE_LIMIT + 5, i -> buy(user, product, 1));

        assertThat(Simultaneously.statusCounts(responses)).isEqualTo(Map.of(201, (long) RATE_LIMIT, 429, 5L));
        assertThat(Database.ordersOf(user)).hasSize(RATE_LIMIT);
        assertThat(Database.balance(user)).isEqualByComparingTo(String.valueOf(100 - RATE_LIMIT));

        Response refused = responses.stream().filter(r -> r.statusCode() == 429).findFirst().orElseThrow();
        int retryAfter = Integer.parseInt(refused.header("Retry-After"));
        assertThat(retryAfter).isBetween(1, RATE_WINDOW_SECONDS + 1);

        // The promise under test: a client that waits Retry-After seconds is admitted on its first try.
        await().pollDelay(Duration.ofSeconds(retryAfter)).atMost(Duration.ofSeconds(retryAfter + 10))
                .until(() -> true);
        assertThat(buy(user, product, 1).statusCode()).isEqualTo(201);
    }

    @Test
    @DisplayName("counts each user separately")
    void limitIsPerUser() {
        User busy = TestData.userWithBalance("100.00");
        User other = TestData.userWithBalance("100.00");
        String product = TestData.product("1.00", 100);

        var responses = Simultaneously.send(RATE_LIMIT + 1, i -> buy(busy, product, 1));

        assertThat(Simultaneously.statusCounts(responses)).containsEntry(429, 1L);
        assertThat(buy(other, product, 1).statusCode()).isEqualTo(201);
    }

    @Test
    @DisplayName("counts invalid requests too, and checks the limit before the body")
    void invalidRequestsCount() {
        User user = TestData.userWithBalance("100.00");

        var responses = Simultaneously.send(RATE_LIMIT + 3, i -> purchase(user.bearer(), Map.of("bad", i), null));

        assertThat(Simultaneously.statusCounts(responses)).isEqualTo(Map.of(422, (long) RATE_LIMIT, 429, 3L));
    }
}
