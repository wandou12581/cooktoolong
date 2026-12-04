package com.cooktoolong;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import com.cooktoolong.advancement.CookingTooLongTriggers;

/** Fabric entrypoint: registers the campfire interaction handler and the custom advancement triggers. */
public final class CookingTooLongFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        CookingTooLongTriggers.init();
        UseBlockCallback.EVENT.register(CampfireInteractions::onUse);
        CookingTooLong.LOGGER.info("Cooking Too Long: campfire interaction handler registered");
    }
}
