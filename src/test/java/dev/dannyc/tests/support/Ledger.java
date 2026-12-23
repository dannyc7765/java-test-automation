package dev.dannyc.tests.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

/** Everything a purchase can change for one user and one product, as stored in the database. */
public record Ledger(BigDecimal balance, int stock, List<Database.Order> userOrders,
                     List<Database.Order> productOrders) {
    public static Ledger of(User user, String productId) {
        return new Ledger(Database.balance(user), Database.stock(productId), Database.ordersOf(user),
                Database.ordersFor(productId));
    }

    public void assertUnchanged(User user, String productId) {
        assertThat(of(user, productId)).as("database after a refused request").isEqualTo(this);
    }
}
