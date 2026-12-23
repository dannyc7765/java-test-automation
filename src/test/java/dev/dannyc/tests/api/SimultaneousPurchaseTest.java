package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.PurchaseApi.buy;
import static org.assertj.core.api.Assertions.assertThat;

import dev.dannyc.tests.support.Database;
import dev.dannyc.tests.support.Simultaneously;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("api")
@DisplayName("API: simultaneous purchases")
class SimultaneousPurchaseTest {
    private static final String LOCK_USER = "SELECT 1 FROM users WHERE user_id = ? FOR UPDATE";
    private static final String LOCK_PRODUCT = "SELECT 1 FROM products WHERE product_id = ? FOR UPDATE";

    @Test
    @DisplayName("15 purchases of $30 from one $100 wallet: 3 succeed and $10 is left")
    void oneWalletIsNotOverspent() {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("30.00", 50);

        var responses = Simultaneously.collide(LOCK_USER, user.id(), 15,
                i -> buy(user, product, 1));

        assertThat(Simultaneously.statusCounts(responses)).isEqualTo(Map.of(201, 3L, 402, 12L));
        assertThat(Database.balance(user)).isEqualByComparingTo("10.00");
        assertThat(Database.ordersOf(user)).hasSize(3);
        assertThat(Database.stock(product)).isEqualTo(47);
    }

    @Test
    @DisplayName("10 buyers of 3 units with 10 in stock: 3 succeed, 1 unit is left, losers keep their money")
    void stockIsNotOversold() {
        List<User> buyers = Stream.generate(() -> TestData.userWithBalance("30.00")).limit(10).toList();
        String product = TestData.product("10.00", 10);

        var responses = Simultaneously.collide(LOCK_PRODUCT, product, 10,
                i -> buy(buyers.get(i), product, 3));

        assertThat(Simultaneously.statusCounts(responses)).isEqualTo(Map.of(201, 3L, 409, 7L));
        assertThat(Database.stock(product)).isEqualTo(1);
        assertThat(Database.ordersFor(product)).hasSize(3);
        for (int i = 0; i < buyers.size(); i++) {
            BigDecimal expected = new BigDecimal(responses.get(i).statusCode() == 201 ? "0.00" : "30.00");
            assertThat(Database.balance(buyers.get(i))).as("balance of buyer %d", i).isEqualByComparingTo(expected);
        }
    }

    @Test
    @DisplayName("two users buying the same two products in opposite order do not block each other")
    void crossedPurchasesDoNotDeadlock() {
        User first = TestData.userWithBalance("100.00");
        User second = TestData.userWithBalance("100.00");
        String productA = TestData.product("5.00", 50);
        String productB = TestData.product("5.00", 50);
        List<Callable<Response>> requests = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            requests.add(() -> buy(first, productA, 1));
            requests.add(() -> buy(second, productB, 1));
            requests.add(() -> buy(first, productB, 1));
            requests.add(() -> buy(second, productA, 1));
        }

        var responses = Simultaneously.send(requests);

        assertThat(Simultaneously.statusCounts(responses)).isEqualTo(Map.of(201, 20L));
        assertThat(Database.balance(first)).isEqualByComparingTo("50.00");
        assertThat(Database.balance(second)).isEqualByComparingTo("50.00");
        assertThat(Database.stock(productA)).isEqualTo(40);
        assertThat(Database.stock(productB)).isEqualTo(40);
    }
}
