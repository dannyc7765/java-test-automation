package dev.dannyc.tests.support;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Reads the purchase API's PostgreSQL tables directly, to check what a request really did. */
public final class Database {
    public record Order(UUID id, UUID userId, String productId, int quantity, BigDecimal total, String status,
                        String idempotencyKey) {
    }

    public record StoredUser(UUID id, String email, String passwordHash, BigDecimal balance) {
    }

    @FunctionalInterface
    private interface RowReader<T> {
        T read(ResultSet row) throws SQLException;
    }

    private Database() {
    }

    public static Connection connect() throws SQLException {
        return DriverManager.getConnection(Settings.DB_URL, Settings.DB_USER, Settings.DB_PASSWORD);
    }

    public static void insertProduct(String id, String price, int stock) {
        update("INSERT INTO products (product_id, name, price, stock) VALUES (?, ?, ?, ?)",
                id, "Test product", new BigDecimal(price), stock);
    }

    public static void setBalance(User user, String balance) {
        update("UPDATE users SET wallet_balance = ? WHERE user_id = ?", new BigDecimal(balance), user.id());
    }

    public static BigDecimal balance(User user) {
        return one("SELECT wallet_balance FROM users WHERE user_id = ?", row -> row.getBigDecimal(1), user.id());
    }

    public static int stock(String productId) {
        return one("SELECT stock FROM products WHERE product_id = ?", row -> row.getInt(1), productId);
    }

    public static List<Order> ordersOf(User user) {
        return orders("user_id", user.id());
    }

    public static List<Order> ordersFor(String productId) {
        return orders("item_id", productId);
    }

    private static List<Order> orders(String column, Object value) {
        return list("SELECT * FROM orders WHERE " + column + " = ?", row -> new Order(
                row.getObject("order_id", UUID.class), row.getObject("user_id", UUID.class), row.getString("item_id"),
                row.getInt("quantity"), row.getBigDecimal("total_amount"), row.getString("status"),
                row.getString("idempotency_key")), value);
    }

    public static List<StoredUser> usersNamed(String username) {
        return users("username", username);
    }

    public static List<StoredUser> usersWithEmail(String email) {
        return users("email", email);
    }

    private static List<StoredUser> users(String column, String value) {
        return list("SELECT * FROM users WHERE " + column + " = ?", row -> new StoredUser(
                row.getObject("user_id", UUID.class), row.getString("email"), row.getString("password_hash"),
                row.getBigDecimal("wallet_balance")), value);
    }

    /** How many sessions wait for a lock held by this connection, directly or queued behind each other. */
    public static int sessionsWaitingOn(Connection holder) throws SQLException {
        int holderId = holder.unwrap(org.postgresql.PGConnection.class).getBackendPID();
        return one("""
                WITH RECURSIVE blocked AS (
                    SELECT pid, pg_blocking_pids(pid) AS blockers FROM pg_stat_activity WHERE wait_event_type = 'Lock'
                ), waiting(pid) AS (
                    SELECT pid FROM blocked WHERE ? = ANY(blockers)
                    UNION
                    SELECT blocked.pid FROM blocked JOIN waiting ON waiting.pid = ANY(blocked.blockers)
                )
                SELECT count(*) FROM waiting""", row -> row.getInt(1), holderId);
    }

    private static <T> T one(String sql, RowReader<T> reader, Object... values) {
        List<T> rows = list(sql, reader, values);
        if (rows.size() != 1) {
            throw new AssertionError("Expected one row but found " + rows.size() + ": " + sql);
        }
        return rows.getFirst();
    }

    private static <T> List<T> list(String sql, RowReader<T> reader, Object... values) {
        try (Connection connection = connect(); PreparedStatement statement = prepare(connection, sql, values);
             ResultSet rows = statement.executeQuery()) {
            List<T> result = new ArrayList<>();
            while (rows.next()) {
                result.add(reader.read(rows));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException(sql, e);
        }
    }

    private static void update(String sql, Object... values) {
        try (Connection connection = connect(); PreparedStatement statement = prepare(connection, sql, values)) {
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(sql, e);
        }
    }

    private static PreparedStatement prepare(Connection connection, String sql, Object... values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
        return statement;
    }
}
