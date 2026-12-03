package com.cooktoolong.config;

import java.nio.file.Path;

import com.cooktoolong.platform.Services;

public final class ServerConfig {
    static final Settings DEFAULTS = new Settings(false, 8, 36, true);

    private static volatile Settings settings = DEFAULTS;

    private ServerConfig() {
    }

    public static void load() {
        Path file = Services.PLATFORM.getConfigDirectory().resolve(ServerConfigFile.FILE_NAME);
        settings = new ServerConfigReader(file).read(ServerConfigFile.load(file));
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
     */
    public record Settings(boolean cookInStages, int maxStages, int charcoalRampSeconds, boolean charcoalRandom) {
    }
}
