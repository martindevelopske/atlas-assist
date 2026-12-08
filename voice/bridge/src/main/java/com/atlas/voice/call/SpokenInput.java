package com.atlas.voice.call;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Cleans up identifiers heard over the phone ("acc dash ke dash one zero zero one" becomes "ACC-KE-1001")
 * and checks them against the same patterns the Atlas API validates with.
 */
public final class SpokenInput {

    static final Pattern ACCOUNT_NUMBER = Pattern.compile("[A-Z0-9-]{3,30}");
    static final Pattern PAYMENT_REFERENCE = Pattern.compile("[A-Z0-9-]{3,50}");

    private static final Map<String, String> WORDS = Map.ofEntries(
            Map.entry("ZERO", "0"), Map.entry("OH", "0"), Map.entry("ONE", "1"), Map.entry("TWO", "2"),
            Map.entry("THREE", "3"), Map.entry("FOUR", "4"), Map.entry("FIVE", "5"), Map.entry("SIX", "6"),
            Map.entry("SEVEN", "7"), Map.entry("EIGHT", "8"), Map.entry("NINE", "9"),
            Map.entry("DASH", "-"), Map.entry("HYPHEN", "-"), Map.entry("MINUS", "-"));

    private SpokenInput() {
    }

    public static String normalize(String heard) {
        if (heard == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String token : heard.toUpperCase(Locale.ROOT).split("[\\s,.]+")) {
            out.append(WORDS.getOrDefault(token, token));
        }
        return out.toString()
                .replace('_', '-')
                .replaceAll("-{2,}", "-")
                .replaceAll("^-|-$", "");
    }

    public static boolean isAccountNumber(String value) {
        return ACCOUNT_NUMBER.matcher(value).matches();
    }

    public static boolean isPaymentReference(String value) {
        return PAYMENT_REFERENCE.matcher(value).matches();
    }

    /** For logs: keeps at most the last 4 characters, never more than half the value. */
    public static String mask(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        int visible = Math.min(4, value.length() / 2);
        return "*".repeat(value.length() - visible) + value.substring(value.length() - visible);
    }
}
