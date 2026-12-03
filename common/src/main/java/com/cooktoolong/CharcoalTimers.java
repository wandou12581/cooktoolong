package com.cooktoolong;

/**
 * Implemented by {@code CampfireBlockEntity}: per slot, the ticks a finished result has been left on the
 * campfire and how many ticks it may stay there before it turns into its drop.
 */
public interface CharcoalTimers {
    int[] cooktoolong$getCharcoalTimers();

    int[] cooktoolong$getCharcoalDurations();
}
