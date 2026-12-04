package com.cooktoolong.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;

import com.cooktoolong.CookingTooLong;

/** Loads {@code config/cooktoolong/config.toml}, creating it (or migrating the 2.2.0 flat file) when needed. */
final class ServerConfigFile {
    static final String DIR_NAME = CookingTooLong.MODID;
    static final String FILE_NAME = "config.toml";
    static final String LEGACY_FILE_NAME = CookingTooLong.MODID + "-server.toml";

    private static final String DEFAULT_TEXT = """
            # 烤太久（Cooking Too Long）服务端配置
            # 位置：config/cooktoolong/config.toml
            # 首次启动服务端 / 首次打开世界时生成；改完执行 /cooktoolong reload（或 /ctl reload）即可生效，不用重启。

            # 结果仍有营火配方时，是否在同一个营火上继续烤下一阶段
            # 默认：false
            cookInStages = false

            # 每个物品最多烤几段（只在 cookInStages = true 时有用），整数 1–64
            # 默认：8
            maxStages = 8

            # 变炭危险率的爬坡秒数 R：第 k 秒变炭的概率 = k / R，第 R 秒必定变炭。
            # 整数 0–3600；0 = 关闭（食物一直留着，直到被取走）
            # 默认：36
            charcoalRampSeconds = 36

            # 变炭时间是否随机：true = 按上面的爬坡随机；false = 不随机，固定等 charcoalRampSeconds 秒
            # 默认：true
            charcoalRandom = true

            # 黑名单：手持这些物品时不能拿取熟食，且该物品在营火上的交互走原版。
            # 数组格式，每个物品用双引号括起来、逗号分隔（可跨行，末尾允许逗号）。
            # 支持通配符 *（任意长度）和 ?（单个字符）。
            # 以 ! 开头的规则是例外：命中即允许拿取，优先级最高、与顺序无关。
            # 例：
            #   takeBlacklist = [
            #     "minecraft:flint_and_steel",
            #     "minecraft:*_bucket",
            #   ]
            # 留空（[]）= 所有物品都能拿取
            # 默认：[]
            takeBlacklist = []
            """;

    record Loaded(Path file, Map<String, Object> values) {
    }

    private ServerConfigFile() {
    }

    static Loaded load(Path configDirectory) {
        Path directory = configDirectory.resolve(DIR_NAME);
        Path file = directory.resolve(FILE_NAME);
        Path legacy = configDirectory.resolve(LEGACY_FILE_NAME);

        try {
            if (!Files.exists(file) && Files.exists(legacy)) {
                Files.createDirectories(directory);
                Files.copy(legacy, file);
                CookingTooLong.LOGGER.info("Migrated config {} -> {} (the old file is left untouched)", legacy, file);
            }
            if (!Files.exists(file)) {
                Files.createDirectories(directory);
                Files.writeString(file, DEFAULT_TEXT, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                CookingTooLong.LOGGER.info("Created {}", file);
            }

            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
                text = text.substring(1);
            }
            ConfigParser.Result result = ConfigParser.parse(text);
            for (String warning : result.warnings()) {
                CookingTooLong.LOGGER.warn("{}: {}", file, warning);
            }
            return new Loaded(file, result.values());
        } catch (IOException e) {
            CookingTooLong.LOGGER.warn("Could not read {}, using the default settings: {}", file, e.getMessage());
            return new Loaded(file, java.util.Map.of());
        }
    }
}
