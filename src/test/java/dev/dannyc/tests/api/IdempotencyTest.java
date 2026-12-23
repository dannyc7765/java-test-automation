package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.PurchaseApi.buy;
import static org.assertj.core.api.Assertions.assertThat;

import dev.dannyc.tests.support.Database;
import dev.dannyc.tests.support.Ledger;
import dev.dannyc.tests.support.Simultaneously;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("api")
@DisplayName("API: idempotency keys")
class IdempotencyTest {

    @Test
    @DisplayName("a retry returns the original order and charges once, even after stock and money run out")
    void retryReturnsOriginalOrder() {
        User user = TestData.userWithBalance("20.00");
        String product = TestData.product("10.00", 2);
        String key = TestData.unique("key");

        Response first = buy(user, product, 2, key);
        Ledger afterFirst = Ledger.of(user, product);
        Response retry = buy(user, product, 2, key);

        assertThat(first.statusCode()).isEqualTo(201);
        assertThat(retry.statusCode()).isEqualTo(201);
        assertThat(retry.asString()).isEqualTo(first.asString());
        assertThat(afterFirst.balance()).isEqualByComparingTo("0.00");
        afterFirst.assertUnchanged(user, product);
    }

    @Test
    @DisplayName("10 simultaneous retries create one order and one charge")
    void simultaneousRetries() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 10);
        String key = TestData.unique("key");

        var responses = Simultaneously.send(10, i -> buy(user, product, 1, key));

        assertThat(Simultaneously.statusCounts(responses)).isEqualTo(Map.of(201, 10L));
        assertThat(responses).extracting(response -> response.<String>path("order_id")).containsOnly(
                responses.getFirst().<String>path("order_id"));
        assertThat(Database.ordersOf(user)).hasSize(1);
        assertThat(Database.balance(user)).isEqualByComparingTo("90.00");
        assertThat(Database.stock(product)).isEqualTo(9);
    }

    @Test
    @DisplayName("refuses a used key with a different quantity or product")
    void refusesKeyReusedForAnotherRequest() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 10);
        String otherProduct = TestData.product("10.00", 10);
        String key = TestData.unique("key");
        buy(user, product, 1, key).then().statusCode(201);
        Ledger before = Ledger.of(user, product);
        Ledger otherBefore = Ledger.of(user, otherProduct);

        assertThat(buy(user, product, 2, key).statusCode()).as("different quantity").isEqualTo(422);
        assertThat(buy(user, otherProduct, 1, key).statusCode()).as("different product").isEqualTo(422);

        before.assertUnchanged(user, product);
        otherBefore.assertUnchanged(user, otherProduct);
    }

    @Test
    @DisplayName("keeps keys separate between users")
    void keysBelongToOneUser() {
        User first = TestData.userWithBalance("100.00");
        User second = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 10);
        String key = TestData.unique("key");

        assertThat(buy(first, product, 1, key).statusCode()).isEqualTo(201);
        assertThat(buy(second, product, 1, key).statusCode()).isEqualTo(201);

        assertThat(Database.ordersOf(first)).hasSize(1);
        assertThat(Database.ordersOf(second)).hasSize(1);
        assertThat(Database.balance(second)).isEqualByComparingTo("90.00");
    }

    @Test
    @DisplayName("a refused purchase does not use up its key")
    void refusedPurchaseKeepsKeyUsable() {
        User user = TestData.userWithBalance("5.00");
        String product = TestData.product("10.00", 10);
        String key = TestData.unique("key");
        buy(user, product, 1, key).then().statusCode(402);

        Database.setBalance(user, "10.00");

        assertThat(buy(user, product, 1, key).statusCode()).isEqualTo(201);
        assertThat(Database.ordersOf(user)).singleElement()
                .satisfies(order -> assertThat(order.idempotencyKey()).isEqualTo(key));
    }

    @Test
    @DisplayName("without a key, the same request twice is two orders")
    void noKeyMeansTwoOrders() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 10);

        buy(user, product, 1).then().statusCode(201);
        buy(user, product, 1).then().statusCode(201);

        assertThat(Database.ordersOf(user)).hasSize(2);
        assertThat(Database.balance(user)).isEqualByComparingTo("80.00");
    }

    @ParameterizedTest(name = "{0} characters")
    @ValueSource(ints = {0, 256})
    @DisplayName("refuses an empty or over-long key")
    void refusesBadKeyLength(int length) {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 10);
        Ledger before = Ledger.of(user, product);

        assertThat(buy(user, product, 1, "k".repeat(length)).statusCode()).isEqualTo(422);
        before.assertUnchanged(user, product);
    }

    @Test
    @DisplayName("accepts the longest allowed key, 255 characters")
    void acceptsLongestKey() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 10);

        assertThat(buy(user, product, 1, "k".repeat(255)).statusCode()).isEqualTo(201);
    }
}
