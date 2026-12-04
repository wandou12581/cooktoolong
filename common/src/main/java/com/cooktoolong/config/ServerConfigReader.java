package com.cooktoolong.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.helpers.MessageFormatter;

import com.cooktoolong.CookingTooLong;

final class ServerConfigReader {
    private static final Set<String> KEYS = Set.of("cookInStages", "maxStages", "charcoalRampSeconds", "charcoalRandom",
            "takeBlacklist");

    private final Path file;

    ServerConfigReader(Path file) {
        this.file = file;
    }

    ServerConfig.Settings read(Map<String, Object> values) {
        ServerConfig.Settings defaults = ServerConfig.DEFAULTS;
        for (String key : values.keySet()) {
            if (!KEYS.contains(key)) {
                warn("unknown option '{}', ignored", key);
            }
        }
        return new ServerConfig.Settings(bool(values, "cookInStages", defaults.cookInStages()),
                intInRange(values, "maxStages", 1, 64, defaults.maxStages()),
                intInRange(values, "charcoalRampSeconds", 0, 3600, defaults.charcoalRampSeconds()),
                bool(values, "charcoalRandom", defaults.charcoalRandom()),
                blacklist(values.get("takeBlacklist")));
    }

    private boolean bool(Map<String, Object> values, String key, boolean fallback) {
        Object value = values.get(key);
        if (value == null) {
            return fallback;
        }
        String text = String.valueOf(value);
        if (text.equalsIgnoreCase("true")) {
            return true;
        }
        if (text.equalsIgnoreCase("false")) {
            return false;
        }
        warn("{} must be true or false, got '{}'; using {}", key, text, fallback);
        return fallback;
    }

    private int intInRange(Map<String, Object> values, String key, int min, int max, int fallback) {
        Object value = values.get(key);
        if (value == null) {
            return fallback;
        }
        String text = String.valueOf(value);
        try {
            long parsed = Long.parseLong(text);
            if (parsed >= min && parsed <= max) {
                return (int) parsed;
            }
        } catch (NumberFormatException ignored) {
            // falls through to the warning below
        }
        warn("{} must be a whole number from {} to {}, got '{}'; using {}", key, min, max, text, fallback);
        return fallback;
    }

    private List<String> blacklist(Object value) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> raw)) {
            warn("takeBlacklist must be an array like [\"minecraft:stick\"], got '{}'; using empty", value);
            return List.of();
        }
        List<String> patterns = new ArrayList<>();
        for (Object item : raw) {
            String pattern = String.valueOf(item).trim().toLowerCase(Locale.ROOT);
            String id = pattern.startsWith("!") ? pattern.substring(1) : pattern;
            if (id.isEmpty()) {
                warn("takeBlacklist: ignoring pattern '{}' without an item id", pattern);
                continue;
            }
            patterns.add(pattern);
        }
        return patterns;
    }

    private void warn(String message, Object... args) {
        CookingTooLong.LOGGER.warn("{}: {}", file, MessageFormatter.arrayFormat(message, args).getMessage());
    }
}
