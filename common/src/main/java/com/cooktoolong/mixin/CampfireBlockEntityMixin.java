package com.cooktoolong.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.UUID;

import com.cooktoolong.CampfireState;
import com.cooktoolong.CharcoalTimers;
import com.cooktoolong.CookedFood;
import com.cooktoolong.CookingStages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(CampfireBlockEntity.class)
abstract class CampfireBlockEntityMixin implements CookingStages, CharcoalTimers, CampfireState {
    @Unique
    private final int[] cooktoolong$cookingStages = new int[4];

    @Unique
    private final int[] cooktoolong$charcoalTimers = new int[4];

    @Unique
    private final int[] cooktoolong$charcoalDurations = new int[4];

    @Override
    public int[] cooktoolong$getCookingStages() {
        return cooktoolong$cookingStages;
    }

    @Override
    public int[] cooktoolong$getCharcoalTimers() {
        return cooktoolong$charcoalTimers;
    }

    @Override
    public int[] cooktoolong$getCharcoalDurations() {
        return cooktoolong$charcoalDurations;
    }

    @Unique
    private UUID cooktoolong$lastInteractor;

    @Unique
    private final boolean[] cooktoolong$boostedSlots = new boolean[4];

    @Override
    public UUID cooktoolong$getLastInteractor() {
        return cooktoolong$lastInteractor;
    }

    @Override
    public void cooktoolong$setLastInteractor(UUID player) {
        cooktoolong$lastInteractor = player;
    }

    @Override
    public boolean[] cooktoolong$getBoostedSlots() {
        return cooktoolong$boostedSlots;
    }

    @ModifyArg(method = "cookTick", index = 4, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"))
    private static ItemStack cooktoolong$dropNothingWhenKept(Level level, double x, double y, double z, ItemStack result) {
        return CookedFood.staysOnCampfire(level, result) ? ItemStack.EMPTY : result;
    }

    @Inject(method = "cookTick", locals = LocalCapture.CAPTURE_FAILHARD, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;sendBlockUpdated(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;I)V"))
    private static void cooktoolong$keepResult(Level level, BlockPos pos, BlockState state, CampfireBlockEntity blockEntity,
            CallbackInfo ci, boolean changed, int slot, ItemStack ingredient, SingleRecipeInput input, ItemStack result) {
        if (result.isEmpty()) {
            CookedFood.thrownOff(blockEntity, slot);
        } else {
            CookedFood.keep(level, blockEntity, slot, result);
        }
    }

    @Inject(method = "cookTick", at = @At("TAIL"))
    private static void cooktoolong$charcoalTick(Level level, BlockPos pos, BlockState state, CampfireBlockEntity blockEntity,
            CallbackInfo ci) {
        CookedFood.tickCharcoal(level, pos, state, blockEntity);
    }

    @Inject(method = "placeFood", at = @At("HEAD"))
    private void cooktoolong$resetEmptySlots(LivingEntity entity, ItemStack food, int cookTime, CallbackInfoReturnable<Boolean> cir) {
        CookedFood.resetEmptySlots(cooktoolong$cookingStages, cooktoolong$charcoalTimers, cooktoolong$charcoalDurations,
                ((CampfireBlockEntity) (Object) this).getItems());
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void cooktoolong$loadCookingStages(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        CookedFood.loadStages(cooktoolong$cookingStages, tag);
        CookedFood.loadCharcoalTimers(cooktoolong$charcoalTimers, tag);
        CookedFood.loadCharcoalDurations(cooktoolong$charcoalDurations, tag);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void cooktoolong$saveCookingStages(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        CookedFood.saveStages(cooktoolong$cookingStages, tag);
        CookedFood.saveCharcoalTimers(cooktoolong$charcoalTimers, tag);
        CookedFood.saveCharcoalDurations(cooktoolong$charcoalDurations, tag);
    }
}
