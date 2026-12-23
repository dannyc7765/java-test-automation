package dev.dannyc.tests.ui;

import static org.assertj.core.api.Assertions.assertThat;

import dev.dannyc.tests.support.Browser;
import dev.dannyc.tests.support.ShopApi;
import dev.dannyc.tests.support.ShopApi.Customer;
import dev.dannyc.tests.support.TestData;
import dev.dannyc.tests.ui.pages.CatalogPage;
import dev.dannyc.tests.ui.pages.LoginPage;
import dev.dannyc.tests.ui.pages.RegistrationPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

@Tag("ui")
@DisplayName("Shop: accounts")
class AccountTest {
    @RegisterExtension
    final Browser browser = new Browser();

    @Test
    @DisplayName("a visitor registers and logs in with the new account")
    void registersAndLogsIn() {
        Customer customer = new Customer(TestData.unique("new") + "@example.test", "N3w-password");

        LoginPage login = new RegistrationPage(browser.driver()).open().fill(customer, customer.password()).submit();

        assertThat(login.logIn(customer).loggedInAs()).isEqualTo(customer.email());
    }

    @Test
    @DisplayName("registration stays blocked while the two passwords differ")
    void refusesMismatchedPasswords() {
        Customer customer = new Customer(TestData.unique("typo") + "@example.test", "N3w-password");

        RegistrationPage page = new RegistrationPage(browser.driver()).open().fill(customer, "N3w-passwrod");

        assertThat(page.passwordMismatchMessage()).isEqualTo("Passwords do not match");
        assertThat(page.canSubmit()).isFalse();
    }

    @Test
    @DisplayName("registration refuses an email that already has an account")
    void refusesTakenEmail() {
        Customer existing = ShopApi.newCustomer();
        Customer copycat = new Customer(existing.email(), "An0ther-password");

        String error = new RegistrationPage(browser.driver()).open().fill(copycat, copycat.password())
                .submitExpectingError();

        assertThat(error).isEqualTo("Email must be unique");
        assertThat(ShopApi.login(copycat).statusCode()).as("log in with the refused password").isEqualTo(401);
    }

    @Test
    @DisplayName("a wrong password shows an error and leaves the visitor logged out")
    void refusesWrongPassword() {
        Customer customer = ShopApi.newCustomer();

        String error = new LoginPage(browser.driver()).open().logInExpectingError(customer.email(), "wrong-password");

        assertThat(error).isEqualTo("Invalid email or password.");
        assertThat(new CatalogPage(browser.driver()).offersLogin()).isTrue();
    }
}
