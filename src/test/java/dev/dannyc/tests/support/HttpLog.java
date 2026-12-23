package dev.dannyc.tests.support;

import io.qameta.allure.Allure;
import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;

/**
 * Attaches each request and response to the Allure report. The report is public, so passwords and
 * tokens are removed and the Authorization header is never written.
 */
public final class HttpLog implements Filter {
    @Override
    public Response filter(FilterableRequestSpecification request, FilterableResponseSpecification spec,
                           FilterContext context) {
        Response response = context.next(request, spec);
        // Worker threads of a simultaneous-request test have no current test to attach to.
        if (Allure.getLifecycle().getCurrentTestCaseOrStep().isPresent()) {
            String path = request.getMethod() + " " + request.getURI();
            Object body = request.getBody();
            Allure.addAttachment(path + " -> " + response.statusCode(), "text/plain", redact(path
                    + "\n\n" + (body == null ? "" : body)
                    + "\n\nHTTP " + response.statusCode() + "\n" + response.asString()));
        }
        return response;
    }

    static String redact(String text) {
        return text
                .replaceAll("(\"(?:password|passwordRepeat|access_token|token)\"\\s*:\\s*\")[^\"]*", "$1[redacted]")
                .replaceAll("eyJ[\\w-]+\\.[\\w-]*\\.?[\\w-]*", "[redacted token]");
    }
}
