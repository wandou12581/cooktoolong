package com.cooktoolong.advancement;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

/** Condition-less custom criterion: fired by the mod, matched by any advancement using its id. */
public class ModTrigger extends SimpleCriterionTrigger<ModTrigger.Instance> {
    public record Instance(Optional<ContextAwarePredicate> player) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                ContextAwarePredicate.CODEC.optionalFieldOf("player").forGetter(Instance::player))
                .apply(builder, Instance::new));
    }

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void fire(ServerPlayer player) {
        this.trigger(player, instance -> true);
    }
}
