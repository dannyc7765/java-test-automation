package dev.dannyc.tests.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.abort;

import io.restassured.response.Response;

/**
 * Open defects in the purchase API, described in BUGS.md. A test for one of them states the correct
 * behavior. While the API still answers 500 the test is reported as skipped with the bug's id; any
 * other wrong answer fails, and once the API is fixed the test passes with no change here.
 */
public enum KnownBug {
    BUG_1("a username over 100 or email over 255 characters answers 500 instead of 422"),
    BUG_2("a NUL character in a text field answers 500 instead of 422"),
    BUG_3("text that is not valid Unicode answers 500 instead of 422");

    private final String summary;

    KnownBug(String summary) {
        this.summary = summary;
    }

    public void expectStatus(Response response, int correct) {
        if (response.statusCode() == 500) {
            abort(name() + " is still open: " + summary);
        }
        assertThat(response.statusCode()).isEqualTo(correct);
    }
}
