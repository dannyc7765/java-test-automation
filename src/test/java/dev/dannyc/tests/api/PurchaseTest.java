package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.PurchaseApi.buy;
import static dev.dannyc.tests.support.PurchaseApi.order;
import static dev.dannyc.tests.support.PurchaseApi.purchase;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.dannyc.tests.support.Database;
import dev.dannyc.tests.support.KnownBug;
import dev.dannyc.tests.support.Ledger;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Tag("api")
@DisplayName("API: purchases")
class PurchaseTest {

    @Test
    @DisplayName("charges price x quantity, reduces stock and records the order")
    void purchases() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("19.99", 10);

        Response response = buy(user, product, 3);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.<String>path("product_id")).isEqualTo(product);
        assertThat(response.<Integer>path("quantity")).isEqualTo(3);
        assertThat(response.<String>path("total_amount")).isEqualTo("59.97");
        assertThat(response.<String>path("status")).isEqualTo("CONFIRMED");
        assertThat(Database.balance(user)).isEqualByComparingTo("40.03");
        assertThat(Database.stock(product)).isEqualTo(7);
        assertThat(Database.ordersOf(user)).singleElement().satisfies(order -> {
            assertThat(order.id()).isEqualTo(UUID.fromString(response.path("order_id")));
            assertThat(order.productId()).isEqualTo(product);
            assertThat(order.quantity()).isEqualTo(3);
            assertThat(order.total()).isEqualByComparingTo("59.97");
            assertThat(order.status()).isEqualTo("CONFIRMED");
        });
    }

    @Test
    @DisplayName("buys one unit when no quantity is given")
    void quantityDefaultsToOne() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 5);

        assertThat(purchase(user.bearer(), Map.of("product_id", product), null).statusCode()).isEqualTo(201);

        assertThat(Database.balance(user)).isEqualByComparingTo("90.00");
        assertThat(Database.stock(product)).isEqualTo(4);
    }

    @Test
    @DisplayName("allows the largest quantity, spending the last cent and the last unit")
    void spendsEverything() {
        User user = TestData.userWithBalance("250.00");
        String product = TestData.product("0.25", 1000);

        assertThat(buy(user, product, 1000).statusCode()).isEqualTo(201);

        assertThat(Database.balance(user)).isEqualByComparingTo("0.00");
        assertThat(Database.stock(product)).isZero();
    }

    @Test
    @DisplayName("refuses a purchase one cent over the balance")
    void insufficientFunds() {
        User user = TestData.userWithBalance("29.99");
        String product = TestData.product("10.00", 5);
        Ledger before = Ledger.of(user, product);

        assertThat(buy(user, product, 3).statusCode()).isEqualTo(402);
        before.assertUnchanged(user, product);
    }

    @Test
    @DisplayName("refuses a purchase one unit over the stock")
    void insufficientStock() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 2);
        Ledger before = Ledger.of(user, product);

        assertThat(buy(user, product, 3).statusCode()).isEqualTo(409);
        before.assertUnchanged(user, product);
    }

    @Test
    @DisplayName("reports missing stock before missing money")
    void stockIsCheckedBeforeFunds() {
        User user = TestData.userWithBalance("0.00");
        String product = TestData.product("10.00", 0);

        assertThat(buy(user, product, 1).statusCode()).isEqualTo(409);
    }

    @Test
    @DisplayName("answers 404 for a product that does not exist")
    void unknownProduct() {
        User user = TestData.userWithBalance("100.00");

        Response response = buy(user, TestData.unique("missing"), 1);

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.<String>path("detail")).isEqualTo("Product not found");
        assertThat(Database.balance(user)).isEqualByComparingTo("100.00");
        assertThat(Database.ordersOf(user)).isEmpty();
    }

    static Stream<Arguments> invalidChanges() {
        Map<String, Object> noProduct = new HashMap<>();
        noProduct.put("product_id", null);
        return Stream.of(
                arguments("quantity 0", Map.of("quantity", 0)),
                arguments("quantity -1", Map.of("quantity", -1)),
                arguments("quantity 1001", Map.of("quantity", 1001)),
                arguments("quantity 1.5", Map.of("quantity", 1.5)),
                arguments("quantity in words", Map.of("quantity", "two")),
                arguments("no product", noProduct),
                arguments("price chosen by the client", Map.of("price", "0.01")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidChanges")
    @DisplayName("refuses an invalid body and changes nothing")
    void refusesInvalidBody(String description, Map<String, Object> change) {
        User user = TestData.userWithBalance("100000.00");
        String product = TestData.product("10.00", 5000);
        Ledger before = Ledger.of(user, product);
        Map<String, Object> body = order(product, 1);
        body.putAll(change);

        assertThat(purchase(user.bearer(), body, null).statusCode()).isEqualTo(422);
        before.assertUnchanged(user, product);
    }

    @Test
    @DisplayName("refuses malformed JSON")
    void refusesMalformedJson() {
        User user = TestData.userWithBalance("100.00");

        assertThat(purchase(user.bearer(), "{\"product_id\": ", null).statusCode()).isEqualTo(422);
    }

    @Test
    @DisplayName("refuses a NUL character in the product id")
    void refusesNul() {
        User user = TestData.userWithBalance("100.00");

        KnownBug.BUG_2.expectStatus(buy(user, "nul\u0000sku", 1), 422);
    }
}
