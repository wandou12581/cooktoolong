package com.cooktoolong.config;

import java.nio.file.Path;
import java.util.List;

import com.cooktoolong.platform.Services;

public final class ServerConfig {
    static final Settings DEFAULTS = new Settings(false, 8, 36, true, List.of());

    private static volatile Settings settings = DEFAULTS;

    private ServerConfig() {
    }

    public static void load() {
        ServerConfigFile.Loaded loaded = ServerConfigFile.load(Services.PLATFORM.getConfigDirectory());
        settings = new ServerConfigReader(loaded.file()).read(loaded.values());
    }

    public static Settings settings() {
        return settings;
    }

    /**
     * @param charcoalRampSeconds hazard ramp length in seconds: at second {@code k} a waiting food turns
     *                            with chance {@code k / ramp}, and it always turns by second {@code ramp}.
     *                            0 disables the conversion.
     * @param charcoalRandom      true rolls the ramp hazard; false always waits exactly
     *                            {@code charcoalRampSeconds} seconds.
     * @param takeBlacklist       item id patterns (glob, {@code *} / {@code ?}, {@code !} for exceptions) that may
     *                            never take food.
     */
    public record Settings(boolean cookInStages, int maxStages, int charcoalRampSeconds, boolean charcoalRandom,
            List<String> takeBlacklist) {
        public Settings {
            takeBlacklist = List.copyOf(takeBlacklist);
        }
    }
}
