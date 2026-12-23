package dev.dannyc.tests.support;

import java.util.UUID;

/** A registered, logged-in user of the purchase API. */
public record User(UUID id, String username, String token) {
    public String bearer() {
        return "Bearer " + token;
    }
}
