package com.cooktoolong.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.cooktoolong.CookedFood;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

@Mixin(CampfireBlock.class)
abstract class CampfireBlockMixin {
    /** Empty-hand click on a campfire takes exactly one finished result and drops it as an item. */
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void cooktoolong$takeOneCookedFood(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (!level.isClientSide && hand == InteractionHand.MAIN_HAND && stack.isEmpty()
                && level.getBlockEntity(pos) instanceof CampfireBlockEntity blockEntity
                && CookedFood.takeOne(level, pos, state, blockEntity, player)) {
            cir.setReturnValue(ItemInteractionResult.SUCCESS);
        }
    }
}
