package dev.dannyc.tests.ui;

import static org.assertj.core.api.Assertions.assertThat;

import dev.dannyc.tests.support.Browser;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.ui.pages.CatalogPage;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Tag("ui")
@DisplayName("Shop: search")
class SearchTest {
    @RegisterExtension
    final Browser browser = new Browser();

    @Test
    @DisplayName("shows only the matching product, whatever the letter case, with its price")
    void findsProduct() {
        CatalogPage results = new CatalogPage(browser.driver()).open().search("banana JUICE");

        List<String> expected = List.of("Banana Juice (1000ml)");
        assertThat(results.productNames(expected)).isEqualTo(expected);
        assertThat(results.priceOf("Banana Juice (1000ml)")).isEqualTo("1.99¤");
    }

    @Test
    @DisplayName("says so when nothing matches")
    void findsNothing() {
        CatalogPage results = new CatalogPage(browser.driver()).open().search(TestData.unique("nothing"));

        assertThat(results.noResultsMessage()).isEqualTo("No results found");
        assertThat(results.productNames(List.of())).isEmpty();
    }
}
