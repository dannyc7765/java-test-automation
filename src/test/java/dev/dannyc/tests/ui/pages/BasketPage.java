package dev.dannyc.tests.ui.pages;

import java.math.BigDecimal;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

public final class BasketPage extends Page {
    /** One basket line as displayed. */
    public record Line(String product, int quantity, String price) {
    }

    private static final By ROWS = By.cssSelector("app-purchase-basket mat-row");
    private static final By CHECKOUT = By.id("checkoutButton");

    public BasketPage(WebDriver driver) {
        super(driver);
    }

    public List<Line> lines(List<Line> expected) {
        return settled(() -> driver.findElements(ROWS).stream().map(row -> {
            List<String> cells = row.findElements(By.cssSelector("mat-cell")).stream()
                    .map(cell -> cell.getText().strip()).toList();
            return new Line(cells.get(1), Integer.parseInt(cells.get(2)), cells.get(3));
        }).toList(), expected);
    }

    public BigDecimal total(String expected) {
        return settled(() -> new BigDecimal(visible(By.id("price")).getText().replaceAll("[^0-9.]", "")),
                new BigDecimal(expected));
    }

    public BasketPage increase(String product) {
        click(button(product, "fa-plus-square"));
        return this;
    }

    public BasketPage remove(String product) {
        click(button(product, "fa-trash-alt"));
        return this;
    }

    public boolean canCheckOut(boolean expected) {
        return settled(() -> isEnabled(CHECKOUT), expected);
    }

    public CheckoutPages checkOut() {
        click(CHECKOUT);
        waitForRoute("/address/select");
        return new CheckoutPages(driver);
    }

    private static By button(String product, String icon) {
        return By.xpath("//mat-row[.//mat-cell[normalize-space()='" + product + "']]//button[.//*[contains(@class, '"
                + icon + "')]]");
    }
}
