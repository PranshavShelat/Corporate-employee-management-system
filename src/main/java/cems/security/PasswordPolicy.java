package cems.security;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {
    public static final int MIN_LENGTH = 8;
    public static final int ADMIN_MIN_LENGTH = 12;
    /** BCrypt ignores everything after 72 bytes, so longer passwords are refused instead of cut. */
    private static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    /** What is wrong with the password, or null if it is acceptable. */
    public static String problem(String password, int minLength) {
        if (password == null || password.isBlank()) return "Enter a password.";
        if (password.length() < minLength) return "Use at least " + minLength + " characters.";
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) return "That is too long. Use at most " + MAX_BYTES + " bytes: most characters are one byte, but accented letters and emoji count as two to four.";
        return null;
    }
}
