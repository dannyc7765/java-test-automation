package dev.dannyc.tests.ui.pages;

import dev.dannyc.tests.support.Settings;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Shared waiting and typing. Every wait is for a condition; nothing sleeps for a fixed time. */
abstract class Page {
    protected final WebDriver driver;

    protected Page(WebDriver driver) {
        this.driver = driver;
    }

    protected WebDriverWait waiting() {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15), Duration.ofMillis(100));
        wait.ignoring(StaleElementReferenceException.class);
        return wait;
    }

    protected void open(String route) {
        driver.get(Settings.SHOP_BROWSER_URL + "/#" + route);
    }

    protected WebElement visible(By locator) {
        return waiting().until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    protected void click(By locator) {
        // A closing menu or dialog can cover the target for a moment, so wait until the click lands.
        waiting().ignoring(ElementClickInterceptedException.class).until(browser -> {
            WebElement element = ExpectedConditions.elementToBeClickable(locator).apply(browser);
            if (element == null) {
                return false;
            }
            element.click();
            return true;
        });
    }

    protected void type(By locator, String text) {
        WebElement field = visible(locator);
        field.clear();
        field.sendKeys(text);
    }

    protected void waitForRoute(String route) {
        waiting().until(ExpectedConditions.urlContains("#" + route));
    }

    protected boolean isEnabled(By locator) {
        return visible(locator).isEnabled();
    }

    protected List<String> texts(By locator) {
        return driver.findElements(locator).stream().map(WebElement::getText).map(String::strip).toList();
    }

    /** Reads until the value satisfies the caller's expectation or the wait runs out, then returns it. */
    protected <T> T settled(Supplier<T> read, T expected) {
        try {
            waiting().until(browser -> expected.equals(read.get()));
        } catch (org.openqa.selenium.TimeoutException e) {
            // Fall through: the caller's assertion reports the actual value.
        }
        return read.get();
    }
}
