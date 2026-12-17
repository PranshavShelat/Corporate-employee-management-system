package cems.services;

import java.util.regex.Pattern;

public final class Usernames {
    public static final String RULE = "3 to 40 letters, digits, dots, hyphens or underscores";
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{3,40}");

    private Usernames() {
    }

    public static boolean isValid(String username) {
        return username != null && VALID.matcher(username).matches();
    }
}
