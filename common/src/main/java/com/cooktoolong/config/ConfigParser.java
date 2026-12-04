package com.cooktoolong.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses the small TOML subset this mod uses: top-level {@code key = value} pairs, {@code #} comments, and
 * {@code key = ["a", "b"]} string arrays (single or multi line). No TOML library is bundled.
 */
public final class ConfigParser {
    public record Result(Map<String, Object> values, List<String> warnings) {
    }

    private ConfigParser() {
    }

    public static Result parse(String text) {
        Map<String, Object> values = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        String[] lines = text.split("\\R", -1);

        for (int i = 0; i < lines.length; i++) {
            String line = stripComment(lines[i]).trim();
            if (line.isEmpty()) {
                continue;
            }
            int equals = line.indexOf('=');
            if (equals <= 0) {
                warnings.add("line " + (i + 1) + ": ignored, no '=' in: " + line);
                continue;
            }
            String key = line.substring(0, equals).trim();
            String value = line.substring(equals + 1).trim();

            if (value.startsWith("[")) {
                StringBuilder array = new StringBuilder(value);
                while (!closesArray(array.toString()) && i + 1 < lines.length) {
                    i++;
                    String next = stripComment(lines[i]).trim();
                    if (!next.isEmpty()) {
                        array.append(next);
                    }
                }
                String raw = array.toString();
                if (!closesArray(raw)) {
                    warnings.add("line " + (i + 1) + ": unterminated array for '" + key + "', ignored");
                    continue;
                }
                values.put(key, parseArray(raw, key, warnings));
            } else {
                values.put(key, unquote(value));
            }
        }
        return new Result(values, warnings);
    }

    private static boolean closesArray(String text) {
        return text.lastIndexOf(']') > text.indexOf('[');
    }

    private static List<String> parseArray(String raw, String key, List<String> warnings) {
        String inner = raw.substring(raw.indexOf('[') + 1, raw.lastIndexOf(']'));
        List<String> items = new ArrayList<>();
        for (String part : inner.split(",")) {
            String item = part.trim();
            if (item.isEmpty()) {
                continue;
            }
            if (!item.startsWith("\"") || !item.endsWith("\"") || item.length() < 2) {
                warnings.add("array '" + key + "': item " + item + " is not quoted, ignored");
                continue;
            }
            String value = item.substring(1, item.length() - 1).trim();
            if (!value.isEmpty()) {
                items.add(value);
            }
        }
        return items;
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static String stripComment(String line) {
        int comment = line.indexOf('#');
        return comment >= 0 ? line.substring(0, comment) : line;
    }
}
