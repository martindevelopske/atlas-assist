package com.atlas.assist.util;

/** Masks identifiers before they reach logs or responses that don't need the full value. */
public final class Masking {

    private Masking() {
    }

    /** Keeps the last four characters: "ACC-KE-1001" becomes "*******1001". */
    public static String maskTail(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        int visible = Math.min(4, value.length() / 2);
        return "*".repeat(value.length() - visible) + value.substring(value.length() - visible);
    }
}
