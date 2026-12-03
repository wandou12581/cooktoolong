package com.cooktoolong.config;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import org.slf4j.helpers.MessageFormatter;

import com.cooktoolong.CookingTooLong;

final class ServerConfigReader {
    private static final Set<String> KEYS = Set.of("cookInStages", "maxStages", "charcoalRampSeconds", "charcoalRandom");

    private final Path file;

    ServerConfigReader(Path file) {
        this.file = file;
    }

    ServerConfig.Settings read(Map<String, String> values) {
        ServerConfig.Settings defaults = ServerConfig.DEFAULTS;
        for (String key : values.keySet()) {
            if (!KEYS.contains(key)) {
                warn("unknown option '{}', ignored (use charcoalRampSeconds / charcoalRandom; charcoalAfterSeconds and"
                        + " charcoalMultiplier are gone)", key);
            }
        }
        return new ServerConfig.Settings(cookInStages(values, defaults.cookInStages()),
                intInRange(values, "maxStages", 1, 64, defaults.maxStages()),
                intInRange(values, "charcoalRampSeconds", 0, 3600, defaults.charcoalRampSeconds()),
                bool(values, "charcoalRandom", defaults.charcoalRandom()));
    }

    private boolean cookInStages(Map<String, String> values, boolean fallback) {
        return bool(values, "cookInStages", fallback);
    }

    private boolean bool(Map<String, String> values, String key, boolean fallback) {
        String value = values.get(key);
        if (value == null) {
            return fallback;
        }
        if (value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("false")) {
            return false;
        }
        warn("{} must be true or false, got '{}'; using {}", key, value, fallback);
        return fallback;
    }

    private int intInRange(Map<String, String> values, String key, int min, int max, int fallback) {
        String raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        try {
            long value = Long.parseLong(raw);
            if (value >= min && value <= max) {
                return (int) value;
            }
        } catch (NumberFormatException ignored) {
            // falls through to the warning below
        }
        warn("{} must be a whole number from {} to {}, got '{}'; using {}", key, min, max, raw, fallback);
        return fallback;
    }

    private void warn(String message, Object... args) {
        CookingTooLong.LOGGER.warn("{}: {}", file, MessageFormatter.arrayFormat(message, args).getMessage());
    }
}
