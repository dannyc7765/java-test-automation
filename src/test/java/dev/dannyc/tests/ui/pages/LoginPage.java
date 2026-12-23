package dev.dannyc.tests.ui.pages;

import dev.dannyc.tests.support.ShopApi.Customer;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public final class LoginPage extends Page {
    public LoginPage(WebDriver driver) {
        super(driver);
    }

    public LoginPage open() {
        open("/login");
        return this;
    }

    public CatalogPage logIn(Customer customer) {
        submit(customer.email(), customer.password());
        waitForRoute("/search");
        return new CatalogPage(driver);
    }

    public String logInExpectingError(String email, String password) {
        submit(email, password);
        By error = By.cssSelector("app-login .error");
        return visible(error).getText();
    }

    private void submit(String email, String password) {
        type(By.id("email"), email);
        type(By.id("password"), password);
        click(By.id("loginButton"));
    }
}
