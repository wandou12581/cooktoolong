package com.cooktoolong.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.cooktoolong.CookingTooLong;

/**
 * Reads and writes the flat {@code key = value} TOML subset this mod needs (a handful of scalar keys plus
 * {@code #} comments). No TOML library is bundled: the parser is ~30 lines and the jar stays small.
 */
final class ServerConfigFile {
    static final String FILE_NAME = CookingTooLong.MODID + "-server.toml";

    private static final String DEFAULT_TEXT = """
            # Cooking Too Long server config.
            # Created on the first server or world start.
            # Applied right away by /cooktoolong reload (or /ctl reload); no restart needed.

            # Cook results that still have a campfire recipe again on the same campfire, stage after stage,
            # until a result has no campfire recipe left. False throws such results off, as in vanilla.
            # default: false
            cookInStages = false

            # Most cooking stages per item placed on the campfire, counting the first one. Whole number from 1 to 64.
            # The result of the last stage stays on the campfire as cooked food. Only used when cookInStages is true.
            # default: 8
            maxStages = 8

            # Hazard ramp for "food left on a lit campfire turns into its drop". If the food is still there at
            # second k, the chance it turns that second is k / R; at second R the chance is 100%, so it always
            # turns by then. R = 36 gives: 2.78% at 1s, peak ~10.7% at 6s, mean ~7.2s, always by 36s.
            # Whole number of seconds from 0 to 3600. 0 disables the conversion (food stays until taken).
            # default: 36
            charcoalRampSeconds = 36

            # Whether the burn time is random. true = the ramp above; false = no randomness, the food always
            # turns exactly at charcoalRampSeconds (default 36) seconds after it finished cooking.
            # default: true
            charcoalRandom = true
            """;

    private ServerConfigFile() {
    }

    /** Returns the key/value pairs of the file, creating it from {@link #DEFAULT_TEXT} when missing. */
    static Map<String, String> load(Path file) {
        if (!Files.exists(file)) {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, DEFAULT_TEXT, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                CookingTooLong.LOGGER.info("Created {}", file);
            } catch (IOException e) {
                CookingTooLong.LOGGER.warn("Could not create {}, using the default settings: {}", file, e.getMessage());
            }
            return parse(DEFAULT_TEXT);
        }

        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
                text = text.substring(1);
            }
            return parse(text);
        } catch (IOException e) {
            CookingTooLong.LOGGER.warn("Could not read {}, using the default settings; file left unchanged: {}", file, e.getMessage());
            return Collections.emptyMap();
        }
    }

    private static Map<String, String> parse(String text) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String raw : text.split("\\R", -1)) {
            String line = raw.trim();
            if (line.isEmpty() || line.charAt(0) == '#') {
                continue;
            }
            int comment = line.indexOf('#');
            if (comment >= 0) {
                line = line.substring(0, comment).trim();
            }
            if (line.isEmpty()) {
                continue;
            }
            int equals = line.indexOf('=');
            if (equals <= 0) {
                CookingTooLong.LOGGER.warn("Ignoring config line without '=': {}", raw.trim());
                continue;
            }
            values.put(line.substring(0, equals).trim(), line.substring(equals + 1).trim());
        }
        return values;
    }
}
