package com.cooktoolong;

import java.util.List;

/** Blacklist decision for a single item id; pure so it can be unit tested without Minecraft. */
public final class Blacklist {
    private Blacklist() {
    }

    /**
     * A pattern starting with {@code !} is an exception: any matching exception allows the item immediately,
     * regardless of the other patterns and of their order. Otherwise any matching plain pattern blocks it.
     */
    public static boolean blocked(List<String> patterns, String itemId) {
        boolean blocked = false;
        for (String raw : patterns) {
            boolean negated = raw.startsWith("!");
            String pattern = negated ? raw.substring(1) : raw;
            if (pattern.isEmpty()) {
                continue;
            }
            if (Glob.matches(pattern, itemId)) {
                if (negated) {
                    return false;
                }
                blocked = true;
            }
        }
        return blocked;
    }
}
