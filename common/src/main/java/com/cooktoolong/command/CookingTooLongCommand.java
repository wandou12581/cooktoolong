package com.cooktoolong.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;

import com.cooktoolong.CookingTooLong;
import com.cooktoolong.config.ServerConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /cooktoolong reload} (alias {@code /ctl reload}): re-reads the server TOML without restarting. */
public final class CookingTooLongCommand {
    private static final String[] ROOTS = { "cooktoolong", "ctl" };

    private CookingTooLongCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String root : ROOTS) {
            dispatcher.register(Commands.literal(root)
                    .requires(source -> source.hasPermission(2))
                    .then(Commands.literal("reload").executes(CookingTooLongCommand::reload)));
        }
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        ServerConfig.load();
        ServerConfig.Settings settings = ServerConfig.settings();
        String summary = String.format(
                "charcoalRandom=%s, charcoalRampSeconds=%d, cookInStages=%s, maxStages=%d, takeBlacklist=%d 条",
                settings.charcoalRandom(), settings.charcoalRampSeconds(), settings.cookInStages(), settings.maxStages(),
                settings.takeBlacklist().size());

        context.getSource().sendSuccess(() -> Component.literal("[Cooking Too Long] 配置已重载: " + summary), false);
        CookingTooLong.LOGGER.info("Config reloaded: {}", summary);
        return 1;
    }
}
