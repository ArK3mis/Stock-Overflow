package src.util;

import java.util.regex.Pattern;

/** Shared input checks. Each method returns an error message, or null when the value is fine. */
public final class Validation {

    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\\t]]");
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");

    private Validation() {
    }

    public static boolean hasControlChars(String text) {
        return text != null && CONTROL_CHARS.matcher(text).find();
    }

    /** Required text field with a maximum length and no control characters. */
    public static String text(String value, String label, int maxLength, boolean required) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            return required ? label + " is required." : null;
        }
        if (v.length() > maxLength) {
            return label + " must be " + maxLength + " characters or fewer.";
        }
        if (hasControlChars(v)) {
            return label + " contains invalid characters.";
        }
        return null;
    }

    public static String username(String value) {
        if (value == null || !USERNAME.matcher(value.trim()).matches()) {
            return "Username must be 3-50 characters: letters, numbers, dot, dash or underscore.";
        }
        return null;
    }

    public static String password(char[] value) {
        if (value == null || value.length < 8) {
            return "Password must be at least 8 characters.";
        }
        if (value.length > 128) {
            return "Password must be 128 characters or fewer.";
        }
        boolean letter = false;
        boolean digit = false;
        for (char c : value) {
            if (Character.isLetter(c)) {
                letter = true;
            }
            if (Character.isDigit(c)) {
                digit = true;
            }
        }
        if (!letter || !digit) {
            return "Password must contain at least one letter and one number.";
        }
        return null;
    }

    /** Whole number between min and max, or null when invalid. */
    public static Integer parseInt(String text, int min, int max) {
        if (text == null) {
            return null;
        }
        try {
            int v = Integer.parseInt(text.trim());
            return v < min || v > max ? null : v;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
