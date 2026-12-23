package dev.dannyc.tests.support;

import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.response.Response;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Creates fresh, uniquely named data so that no two tests share a user or a product. */
public final class TestData {
    public static final String PASSWORD = "correct-horse-battery";

    private TestData() {
    }

    public static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    /** A valid registration body. Tests change one field at a time. */
    public static Map<String, Object> registration() {
        String name = unique("user");
        Map<String, Object> body = new HashMap<>();
        body.put("username", name);
        body.put("email", name + "@example.test");
        body.put("password", PASSWORD);
        body.put("initial_deposit", "0.00");
        return body;
    }

    public static User userWithBalance(String balance) {
        Map<String, Object> body = registration();
        body.put("initial_deposit", balance);
        Response registered = PurchaseApi.register(body);
        assertThat(registered.statusCode()).as("test setup: register").isEqualTo(201);
        String username = (String) body.get("username");
        Response login = PurchaseApi.login(username, PASSWORD);
        assertThat(login.statusCode()).as("test setup: log in").isEqualTo(200);
        return new User(UUID.fromString(registered.path("user_id")), username, login.path("access_token"));
    }

    /** The API has no product endpoint, so products go straight into the database. */
    public static String product(String price, int stock) {
        String id = unique("sku");
        Database.insertProduct(id, price, stock);
        return id;
    }
}
