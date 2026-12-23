package dev.dannyc.tests.ui.pages;

import dev.dannyc.tests.support.ShopApi.Customer;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public final class RegistrationPage extends Page {
    private static final By EMAIL = By.id("emailControl");
    private static final By PASSWORD = By.id("passwordControl");
    private static final By REPEAT = By.id("repeatPasswordControl");
    private static final By QUESTION = By.cssSelector("mat-select[aria-label='Selection list for the security question']");
    private static final By FIRST_QUESTION = By.cssSelector("mat-option");
    private static final By ANSWER = By.id("securityAnswerControl");
    private static final By REGISTER = By.id("registerButton");

    public RegistrationPage(WebDriver driver) {
        super(driver);
    }

    public RegistrationPage open() {
        open("/register");
        return this;
    }

    public RegistrationPage fill(Customer customer, String repeatedPassword) {
        type(EMAIL, customer.email());
        type(PASSWORD, customer.password());
        type(REPEAT, repeatedPassword);
        chooseFirstSecurityQuestion();
        type(ANSWER, "a test answer");
        return this;
    }

    private void chooseFirstSecurityQuestion() {
        // The list does not open until its questions have arrived from the server, so click until it does.
        waiting().until(browser -> {
            if (browser.findElements(FIRST_QUESTION).isEmpty()) {
                browser.findElement(QUESTION).click();
            }
            return !browser.findElements(FIRST_QUESTION).isEmpty();
        });
        click(FIRST_QUESTION);
    }

    public LoginPage submit() {
        click(REGISTER);
        waitForRoute("/login");
        return new LoginPage(driver);
    }

    public String submitExpectingError() {
        click(REGISTER);
        By error = By.cssSelector("app-register .error");
        waiting().until(browser -> !browser.findElement(error).getText().isBlank());
        return driver.findElement(error).getText();
    }

    public boolean canSubmit() {
        return isEnabled(REGISTER);
    }

    public String passwordMismatchMessage() {
        return visible(By.xpath("//mat-form-field[.//input[@id='repeatPasswordControl']]//mat-error")).getText();
    }
}
