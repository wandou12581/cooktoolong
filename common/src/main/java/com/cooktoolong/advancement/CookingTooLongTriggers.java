package com.cooktoolong.advancement;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import com.cooktoolong.CookingTooLong;

/** The four custom criteria used by this mod's advancements. */
public final class CookingTooLongTriggers {
    public static final ModTrigger BURNED = create("burned");
    public static final ModTrigger SOUL_BONE_MEAL = create("soul_bone_meal");
    public static final ModTrigger HASTE_BURN = create("haste_burn");
    public static final ModTrigger BARE_HAND_TAKE = create("bare_hand_take");

    private CookingTooLongTriggers() {
    }

    private static ModTrigger create(String path) {
        return Registry.register(BuiltInRegistries.TRIGGER_TYPES,
                ResourceLocation.fromNamespaceAndPath(CookingTooLong.MODID, path), new ModTrigger());
    }

    /** Class-loading this type registers the criteria; called from the Fabric entrypoint. */
    public static void init() {
    }
}
