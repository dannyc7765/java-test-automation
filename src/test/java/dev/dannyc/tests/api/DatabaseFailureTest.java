package dev.dannyc.tests.api;

import static dev.dannyc.tests.support.PurchaseApi.buy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.dannyc.tests.support.Database;
import dev.dannyc.tests.support.Ledger;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.support.User;
import io.restassured.response.Response;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("api")
@DisplayName("API: lost database connection")
class DatabaseFailureTest {

    /**
     * An uncommitted order with the same user and key makes the API's own INSERT wait, which stops the
     * purchase after the wallet and stock updates but before the commit. Only the one database session
     * that is waiting on this test is then closed, so parallel tests are not affected.
     */
    @Test
    @DisplayName("rolls the charge back, answers 503, and lets the same key be retried")
    void rollsBackWhenConnectionDropsAfterDebit() throws Exception {
        User user = TestData.userWithBalance("100.00");
        String product = TestData.product("10.00", 5);
        String key = TestData.unique("key");
        Ledger before = Ledger.of(user, product);

        Response interrupted;
        try (Connection blocker = Database.connect()) {
            blocker.setAutoCommit(false);
            insertOrder(blocker, user, product, key);

            CompletableFuture<Response> purchase = CompletableFuture.supplyAsync(() -> buy(user, product, 1, key));
            AtomicInteger waiting = new AtomicInteger();
            await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(50)).until(() -> {
                waiting.set(sessionBlockedBy(blocker));
                return waiting.get() != 0;
            });
            closeSession(waiting.get());
            interrupted = purchase.get(15, TimeUnit.SECONDS);
            blocker.rollback();
        }

        assertThat(interrupted.statusCode()).isEqualTo(503);
        assertThat(interrupted.header("Retry-After")).isEqualTo("1");
        before.assertUnchanged(user, product);

        assertThat(buy(user, product, 1, key).statusCode()).as("retry with the same key").isEqualTo(201);
        assertThat(Database.balance(user)).isEqualByComparingTo("90.00");
        assertThat(Database.ordersOf(user)).hasSize(1);
    }

    private static void insertOrder(Connection connection, User user, String product, String key)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO orders VALUES (?, ?, ?, 1, 10.00, 'CONFIRMED', ?)")) {
            insert.setObject(1, UUID.randomUUID());
            insert.setObject(2, user.id());
            insert.setString(3, product);
            insert.setString(4, key);
            insert.executeUpdate();
        }
    }

    /** The id of the database session waiting on this connection, or 0. */
    private static int sessionBlockedBy(Connection blocker) throws SQLException {
        int blockerId = blocker.unwrap(org.postgresql.PGConnection.class).getBackendPID();
        try (Connection monitor = Database.connect(); PreparedStatement query = monitor.prepareStatement(
                "SELECT pid FROM pg_stat_activity WHERE ? = ANY(pg_blocking_pids(pid))")) {
            query.setInt(1, blockerId);
            try (ResultSet row = query.executeQuery()) {
                return row.next() ? row.getInt(1) : 0;
            }
        }
    }

    private static void closeSession(int sessionId) throws SQLException {
        try (Connection admin = Database.connect(); PreparedStatement close = admin.prepareStatement(
                "SELECT pg_terminate_backend(?)")) {
            close.setInt(1, sessionId);
            close.execute();
        }
    }
}
