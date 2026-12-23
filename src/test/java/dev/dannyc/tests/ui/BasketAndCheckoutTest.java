package dev.dannyc.tests.ui;

import static org.assertj.core.api.Assertions.assertThat;

import dev.dannyc.tests.support.Browser;
import dev.dannyc.tests.support.ShopApi;
import dev.dannyc.tests.support.ShopApi.Customer;
import dev.dannyc.tests.ui.pages.BasketPage;
import dev.dannyc.tests.ui.pages.BasketPage.Line;
import dev.dannyc.tests.ui.pages.CatalogPage;
import dev.dannyc.tests.ui.pages.CheckoutPages;
import dev.dannyc.tests.ui.pages.LoginPage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Tag("ui")
@DisplayName("Shop: basket and checkout")
class BasketAndCheckoutTest {
    private static final String BANANA = "Banana Juice (1000ml)";
    private static final String BASIL = "Basil Smoothie";

    @RegisterExtension
    final Browser browser = new Browser();

    private CatalogPage logIn(Customer customer) {
        return new LoginPage(browser.driver()).open().logIn(customer);
    }

    @Test
    @DisplayName("two products are listed with their prices and the right total")
    void addsProducts() {
        Customer customer = ShopApi.newCustomer();

        BasketPage basket = logIn(customer).addToBasket(BANANA).addToBasket(BASIL).openBasket();

        List<Line> expected = List.of(new Line(BANANA, 1, "1.99¤"), new Line(BASIL, 1, "2.99¤"));
        assertThat(basket.lines(expected)).isEqualTo(expected);
        assertThat(basket.total("4.98")).isEqualByComparingTo("4.98");
        assertThat(ShopApi.basket(customer)).isEqualTo(Map.of(BANANA, 1, BASIL, 1));
    }

    @Test
    @DisplayName("raising the quantity updates the total and is saved")
    void changesQuantity() {
        Customer customer = ShopApi.newCustomer();

        BasketPage basket = logIn(customer).addToBasket(BASIL).openBasket().increase(BASIL);

        List<Line> expected = List.of(new Line(BASIL, 2, "2.99¤"));
        assertThat(basket.lines(expected)).isEqualTo(expected);
        assertThat(basket.total("5.98")).isEqualByComparingTo("5.98");
        assertThat(ShopApi.basket(customer)).isEqualTo(Map.of(BASIL, 2));
    }

    @Test
    @DisplayName("removing the last product empties the basket and blocks checkout")
    void removesProduct() {
        Customer customer = ShopApi.newCustomer();
        BasketPage basket = logIn(customer).addToBasket(BANANA).openBasket();
        assertThat(basket.canCheckOut(true)).as("checkout with one product").isTrue();

        basket.remove(BANANA);

        assertThat(basket.lines(List.of())).isEmpty();
        assertThat(basket.canCheckOut(false)).as("checkout with an empty basket").isFalse();
        assertThat(ShopApi.basket(customer)).isEmpty();
    }

    @Test
    @DisplayName("checkout with a new address and card places the order for products plus delivery")
    void checksOut() {
        Customer customer = ShopApi.newCustomer();

        CheckoutPages checkout = logIn(customer).addToBasket(BANANA).addToBasket(BASIL).openBasket().checkOut()
                .addAndChooseAddress("Test Shopper", "1 Example Street")
                .chooseDelivery("One Day Delivery")
                .addAndChooseCard("Test Shopper", "4111111111111111");
        // 1.99 + 2.99 for the products, 0.99 for one-day delivery.
        assertThat(checkout.reviewText()).contains("1 Example Street", "4.98¤", "0.99¤", "5.97¤");

        checkout.placeOrder();

        assertThat(checkout.confirmation()).isEqualTo("Thank you for your purchase!");
        assertThat(ShopApi.orders(customer)).singleElement().satisfies(order -> {
            assertThat(order.get("orderId")).isEqualTo(checkout.orderId());
            // The shop adds prices as floating-point numbers, so compare what a customer is shown: cents.
            assertThat(((BigDecimal) order.get("totalPrice")).setScale(2, RoundingMode.HALF_UP)).isEqualTo("5.97");
        });
        assertThat(ShopApi.basket(customer)).isEmpty();
    }
}
