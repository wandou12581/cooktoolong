package com.cooktoolong;

import java.util.UUID;

/** Transient campfire state used by the advancements: who touched it last, and which slots were rushed. */
public interface CampfireState {
    UUID cooktoolong$getLastInteractor();

    void cooktoolong$setLastInteractor(UUID player);

    boolean[] cooktoolong$getBoostedSlots();
}
