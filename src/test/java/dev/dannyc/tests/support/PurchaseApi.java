package dev.dannyc.tests.support;

import static io.restassured.RestAssured.given;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.util.LinkedHashMap;
import java.util.Map;

/** The three endpoints of the purchase API. Methods return the raw response so tests can assert on it. */
public final class PurchaseApi {
    private static final HttpLog LOG = new HttpLog();

    private PurchaseApi() {
    }

    private static RequestSpecification request() {
        return given().baseUri(Settings.API_URL).contentType(ContentType.JSON).filter(LOG);
    }

    public static Response register(Object body) {
        return request().body(body).post("/users");
    }

    public static Response login(String username, String password) {
        return login(Map.of("username", username, "password", password));
    }

    public static Response login(Object body) {
        return request().body(body).post("/auth/token");
    }

    public static Response buy(User user, String productId, int quantity) {
        return buy(user, productId, quantity, null);
    }

    public static Response buy(User user, String productId, int quantity, String idempotencyKey) {
        return purchase("Bearer " + user.token(), order(productId, quantity), idempotencyKey);
    }

    /** Full control over the header and the body, for requests that should be refused. */
    public static Response purchase(String authorization, Object body, String idempotencyKey) {
        RequestSpecification request = request();
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return request.body(body).post("/api/v1/orders/purchase");
    }

    public static Map<String, Object> order(String productId, Object quantity) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("product_id", productId);
        body.put("quantity", quantity);
        return body;
    }
}
