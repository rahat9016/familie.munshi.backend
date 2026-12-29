package com.familiemunshi.common.utils;

import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Display file names for uploads. */
public final class FileNames {

    private FileNames() {
    }

    /** Last path segment, control characters removed, at most 255 chars; "document" when empty. */
    public static String clean(String original) {
        String name = original == null ? "" : original;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        name = name.substring(slash + 1).replaceAll("[\\u0000-\\u001F]", "").trim();
        if (name.isEmpty()) name = "document";
        if (name.length() > 255) {
            int dot = name.lastIndexOf('.');
            String ext = dot > 0 && name.length() - dot <= 16 ? name.substring(dot) : "";
            name = name.substring(0, 255 - ext.length()) + ext;
        }
        return name;
    }

    /** "audit.pdf" → "audit (2).pdf" … until `taken` says no. */
    public static String unique(String name, Predicate<String> taken) {
        if (!taken.test(name)) return name;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int n = 2; ; n++) {
            String candidate = base + " (" + n + ")" + ext;
            if (!taken.test(candidate)) return candidate;
        }
    }

    public static Predicate<String> takenIn(Set<String> lowerCaseNames) {
        return n -> lowerCaseNames.contains(n.toLowerCase(Locale.ROOT));
    }
}
