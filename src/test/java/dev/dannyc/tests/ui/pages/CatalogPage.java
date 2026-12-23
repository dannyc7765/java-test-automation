package dev.dannyc.tests.ui.pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** The product list with the top bar: search, account menu and basket counter. */
public final class CatalogPage extends Page {
    private static final By ACCOUNT = By.id("navbarAccount");
    private static final By SEARCH_FIELD = By.cssSelector("#searchQuery input");
    private static final By NAMES = By.cssSelector("app-product .name");
    private static final By BASKET_COUNT = By.cssSelector("button[aria-label='Show the shopping cart'] .warn-notification");

    public CatalogPage(WebDriver driver) {
        super(driver);
    }

    public CatalogPage open() {
        open("/search");
        visible(NAMES);
        return this;
    }

    public CatalogPage search(String term) {
        click(By.cssSelector("#searchQuery button[aria-label='Open search']"));
        waiting().until(browser -> browser.findElement(SEARCH_FIELD).isDisplayed());
        WebElement field = driver.findElement(SEARCH_FIELD);
        field.sendKeys(term, Keys.ENTER);
        waiting().until(browser -> browser.findElement(By.id("searchValue")).getText().equals(term));
        return this;
    }

    public List<String> productNames(List<String> expected) {
        return settled(() -> texts(NAMES), expected);
    }

    public String priceOf(String product) {
        return visible(card(product, "//div[@class='price']")).getText();
    }

    public String noResultsMessage() {
        return visible(By.cssSelector(".emptyState mat-card-title")).getText();
    }

    public CatalogPage addToBasket(String product) {
        int before = Integer.parseInt(visible(BASKET_COUNT).getText());
        click(card(product, "//button[contains(@class, 'btn-basket')]"));
        waiting().until(browser -> Integer.parseInt(browser.findElement(BASKET_COUNT).getText()) == before + 1);
        return this;
    }

    public BasketPage openBasket() {
        click(By.cssSelector("button[aria-label='Show the shopping cart']"));
        waitForRoute("/basket");
        return new BasketPage(driver);
    }

    /** The email shown in the account menu of a logged-in visitor. */
    public String loggedInAs() {
        click(ACCOUNT);
        return visible(By.cssSelector("button[aria-label='Go to user profile'] span span, "
                + "button[aria-label='Go to user profile'] span")).getText().strip();
    }

    /** True when the account menu offers to log in, which it does only for a visitor without a session. */
    public boolean offersLogin() {
        click(ACCOUNT);
        return visible(By.id("navbarLoginButton")).isDisplayed();
    }

    private static By card(String product, String inside) {
        return By.xpath("//app-product[.//div[@class='name' and normalize-space()='" + product + "']]" + inside);
    }
}
