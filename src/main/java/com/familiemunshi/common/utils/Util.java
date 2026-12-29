package com.familiemunshi.common.utils;

import org.springframework.security.crypto.bcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

public class Util {
    private Util() {
        throw new IllegalStateException("Utility class should not be instantiated");
    }

    public static String generateSalt() {
        return BCrypt.gensalt(12);
    }

    public static String hashPassword(String password, String salt) {
        return BCrypt.hashpw(password, salt);
    }

    public static String sha256Hex(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm not available", exception);
        }
    }

    public static boolean verifyPassword(
            String rawPassword,
            String storedHash
    ) {
        return BCrypt.checkpw(rawPassword, storedHash);
    }

    private static final org.owasp.html.PolicyFactory RICH_TEXT = org.owasp.html.Sanitizers.FORMATTING
            .and(org.owasp.html.Sanitizers.BLOCKS)
            .and(org.owasp.html.Sanitizers.STYLES)
            .and(org.owasp.html.Sanitizers.LINKS)
            .and(org.owasp.html.Sanitizers.TABLES)
            .and(new org.owasp.html.HtmlPolicyBuilder().allowElements("span", "mark", "s", "hr").toFactory());

    /** Rich text from an editor, with scripts, handlers and unknown tags removed. */
    public static String sanitizeHtml(String html) {
        return html == null || html.isBlank() ? "" : RICH_TEXT.sanitize(html);
    }

    public static String toSearchPattern(String search) {

        if (search == null || search.isBlank()) {
            return "%%";
        }

        String normalized = search.trim()
                .toLowerCase(Locale.ROOT);

        String escaped = normalized
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");

        return "%" + escaped + "%";
    }
}
