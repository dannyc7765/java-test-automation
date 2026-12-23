package dev.dannyc.tests.ui.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.Select;

/** The checkout steps after the basket: address, delivery speed, payment card, review and confirmation. */
public final class CheckoutPages extends Page {
    private static final By SUBMIT = By.id("submitButton");

    CheckoutPages(WebDriver driver) {
        super(driver);
    }

    public CheckoutPages addAndChooseAddress(String name, String street) {
        click(By.cssSelector("button[aria-label='Add a new address']"));
        waitForRoute("/address/create");
        type(field("Please provide a country."), "Testland");
        type(field("Please provide a name."), name);
        type(field("Please provide a mobile number."), "5550100123");
        type(field("Please provide a ZIP code."), "30322");
        type(By.id("address"), street);
        type(field("Please provide a city."), "Atlanta");
        click(SUBMIT);
        waitForRoute("/address/select");
        click(By.xpath("//mat-row[contains(., '" + street + "')]//mat-radio-button"));
        click(By.cssSelector("button[aria-label='Proceed to payment selection']"));
        waitForRoute("/delivery-method");
        return this;
    }

    public CheckoutPages chooseDelivery(String speed) {
        click(By.xpath("//mat-row[contains(., '" + speed + "')]//mat-radio-button"));
        click(By.cssSelector("button[aria-label='Proceed to delivery method selection']"));
        waitForRoute("/payment/");
        return this;
    }

    public CheckoutPages addAndChooseCard(String holder, String number) {
        click(By.cssSelector("app-payment-method mat-expansion-panel-header"));
        type(By.cssSelector("app-payment-method input[type='text']"), holder);
        type(By.cssSelector("app-payment-method input[type='number']"), number);
        new Select(visible(By.cssSelector("app-payment-method mat-form-field:nth-of-type(3) select")))
                .selectByValue("12");
        new Select(visible(By.cssSelector("app-payment-method mat-form-field:nth-of-type(4) select")))
                .selectByIndex(1);
        click(SUBMIT);
        click(By.cssSelector("app-payment-method mat-row mat-radio-button"));
        click(By.cssSelector("button[aria-label='Proceed to review']"));
        waitForRoute("/order-summary");
        return this;
    }

    public String reviewText() {
        // The page first shows zero totals, then fills in the basket and the address.
        By rows = By.cssSelector("app-order-summary app-purchase-basket mat-row");
        By address = By.xpath("//app-order-summary//div[contains(text(), 'Testland')]");
        waiting().until(browser -> !browser.findElements(rows).isEmpty() && !browser.findElements(address).isEmpty());
        return visible(By.cssSelector("app-order-summary")).getText();
    }

    public CheckoutPages placeOrder() {
        click(By.cssSelector("button[aria-label='Complete your purchase']"));
        waitForRoute("/order-completion/");
        return this;
    }

    public String confirmation() {
        return visible(By.cssSelector("app-order-completion h1.confirmation")).getText();
    }

    public String orderId() {
        String url = driver.getCurrentUrl();
        return url.substring(url.lastIndexOf('/') + 1);
    }

    private static By field(String placeholder) {
        return By.cssSelector("app-address-create input[placeholder='" + placeholder + "']");
    }
}
