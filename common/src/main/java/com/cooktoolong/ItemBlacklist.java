package com.cooktoolong;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Wraps {@link Blacklist} for an item stack held by a player. */
public final class ItemBlacklist {
    private ItemBlacklist() {
    }

    public static boolean matches(List<String> patterns, ItemStack stack) {
        if (patterns.isEmpty() || stack.isEmpty()) {
            return false;
        }
        return Blacklist.blocked(patterns, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
