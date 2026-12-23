package dev.dannyc.tests.support;

import io.qameta.allure.Allure;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.openqa.selenium.Cookie;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;

/** Gives each test its own Chrome session and saves a screenshot if the test fails. */
public final class Browser implements BeforeEachCallback, AfterTestExecutionCallback, AfterEachCallback {
    private WebDriver driver;

    public WebDriver driver() {
        return driver;
    }

    @Override
    public void beforeEach(ExtensionContext context) throws Exception {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new", "--window-size=1400,1200",
                "--force-prefers-reduced-motion");
        driver = new RemoteWebDriver(URI.create(Settings.SELENIUM_URL).toURL(), options);
        // Cookies need a page on the shop's site. A static file avoids loading the app before they are set.
        driver.get(Settings.SHOP_BROWSER_URL + "/robots.txt");
        driver.manage().addCookie(new Cookie("cookieconsent_status", "dismiss"));
        driver.manage().addCookie(new Cookie("language", "en"));
    }

    @Override
    public void afterTestExecution(ExtensionContext context) throws Exception {
        if (context.getExecutionException().isEmpty()) {
            return;
        }
        byte[] image = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        Allure.addAttachment("Screenshot at failure", "image/png", new ByteArrayInputStream(image), "png");
        Path folder = Files.createDirectories(Path.of(System.getProperty("screenshots.directory", "target/screenshots")));
        Files.write(folder.resolve(context.getRequiredTestClass().getSimpleName() + "."
                + context.getRequiredTestMethod().getName() + ".png"), image);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        if (driver != null) {
            driver.quit();
        }
    }
}
