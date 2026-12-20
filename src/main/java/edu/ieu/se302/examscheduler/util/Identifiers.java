package edu.ieu.se302.examscheduler.util;

/** Keep identifiers case-sensitive, including meaningful internal spaces and leading zeros. */
public final class Identifiers {
    private Identifiers() {}

    private static boolean space(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    public static String strip(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && space(value.charAt(start))) start++;
        while (end > start && space(value.charAt(end - 1))) end--;
        return value.substring(start, end);
    }

    /** Model and saved identifiers must already be in the form produced by import. */
    public static boolean valid(String value) {
        if (value == null || value.isEmpty() || space(value.charAt(0)) || space(value.charAt(value.length() - 1))) {
            return false;
        }
        for (int i = 0; i < value.length();) {
            int c = value.codePointAt(i);
            if (Character.isISOControl(c) || Character.getType(c) == Character.FORMAT
                    || Character.getType(c) == Character.SURROGATE
                    || (c != ' ' && (Character.isSpaceChar(c) || Character.isWhitespace(c)))) return false;
            i += Character.charCount(c);
        }
        return true;
    }
}
