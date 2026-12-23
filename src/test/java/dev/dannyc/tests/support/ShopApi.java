package dev.dannyc.tests.support;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.http.ContentType;
import io.restassured.path.json.config.JsonPathConfig;
import io.restassured.path.json.config.JsonPathConfig.NumberReturnType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.util.List;
import java.util.Map;

/** Juice Shop's own REST API: creates accounts quickly and checks what the pages really saved. */
public final class ShopApi {
    public record Customer(String email, String password) {
    }

    private ShopApi() {
    }

    private static RequestSpecification request() {
        return given().baseUri(Settings.SHOP_URL).contentType(ContentType.JSON).filter(new HttpLog());
    }

    public static Customer newCustomer() {
        Customer customer = new Customer(TestData.unique("shopper") + "@example.test", "Sh0pper-password");
        Response response = request().body(Map.of("email", customer.email(), "password", customer.password(),
                "passwordRepeat", customer.password(), "securityAnswer", "none")).post("/api/Users");
        assertThat(response.statusCode()).as("test setup: create shop account").isEqualTo(201);
        return customer;
    }

    public static Response login(Customer customer) {
        return request().body(Map.of("email", customer.email(), "password", customer.password()))
                .post("/rest/user/login");
    }

    /** Product name to quantity, as saved on the server. */
    public static Map<String, Integer> basket(Customer customer) {
        Response login = login(customer);
        Response basket = request().header("Authorization", "Bearer " + login.path("authentication.token"))
                .get("/rest/basket/" + login.path("authentication.bid"));
        List<Map<String, Object>> products = basket.path("data.Products");
        return products.stream().collect(java.util.stream.Collectors.toMap(product -> (String) product.get("name"),
                product -> (Integer) ((Map<?, ?>) product.get("BasketItem")).get("quantity")));
    }

    public static List<Map<String, Object>> orders(Customer customer) {
        return request().header("Authorization", "Bearer " + login(customer).path("authentication.token"))
                .get("/rest/order-history")
                .jsonPath(new JsonPathConfig(NumberReturnType.BIG_DECIMAL)).getList("data");
    }
}
