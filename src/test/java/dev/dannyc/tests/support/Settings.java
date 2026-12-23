package dev.dannyc.tests.support;

/** Where the systems under test live. Defaults suit a run from the host; compose.yaml overrides them. */
public final class Settings {
    public static final String API_URL = env("API_URL", "http://localhost:8000");
    public static final String DB_URL = env("DB_URL", "jdbc:postgresql://localhost:5439/engine_db");
    public static final String DB_USER = env("DB_USER", "test_user");
    public static final String DB_PASSWORD = env("DB_PASSWORD", "test_password");
    /** Signing key of the local test API, needed to build expired and otherwise broken tokens. */
    public static final String JWT_SECRET = env("JWT_SECRET", "test-only-jwt-secret-key-minimum-32-bytes-long");
    public static final int RATE_LIMIT = Integer.parseInt(env("RATE_LIMIT_PURCHASES", "20"));
    public static final int RATE_WINDOW_SECONDS = Integer.parseInt(env("RATE_LIMIT_WINDOW_SECONDS", "3"));

    /** Juice Shop as this JVM reaches it. */
    public static final String SHOP_URL = env("JUICE_SHOP_URL", "http://localhost:3000");
    /** Juice Shop as the browser container reaches it. */
    public static final String SHOP_BROWSER_URL = env("JUICE_SHOP_BROWSER_URL", "http://juice-shop:3000");
    public static final String SELENIUM_URL = env("SELENIUM_URL", "http://localhost:4444");

    private Settings() {
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
