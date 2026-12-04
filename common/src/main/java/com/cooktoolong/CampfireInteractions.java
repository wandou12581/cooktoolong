package com.cooktoolong;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import com.cooktoolong.advancement.CookingTooLongTriggers;
import com.cooktoolong.config.ServerConfig;
import com.cooktoolong.mixin.CampfireBlockEntityAccessor;

/**
 * Right-click behaviour on campfires, registered through Fabric API's {@code UseBlockCallback}.
 *
 * <p>Block items are left entirely to vanilla: taking food with a block in hand made the vanilla client
 * predict a placement (ghost block, count desync), so blocks simply do not take part in the interaction.
 */
public final class CampfireInteractions {
    private static final int BOOST_COOK_TICKS = 200;
    private static final int BOOST_CHARCOAL_TICKS = 40;
    /** First hotbar slot index inside the player's inventory menu. */
    private static final int HOTBAR_MENU_OFFSET = 36;

    private CampfireInteractions() {
    }

    public static InteractionResult onUse(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || level.isClientSide) {
            return InteractionResult.PASS;
        }

        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.CAMPFIRE) && !state.is(Blocks.SOUL_CAMPFIRE)) {
            return InteractionResult.PASS;
        }
        if (!(level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire)) {
            return InteractionResult.PASS;
        }

        // Any click marks the player as the last interactor; advancements credit them when the food burns.
        ((CampfireState) campfire).cooktoolong$setLastInteractor(player.getUUID());

        ServerConfig.Settings settings = ServerConfig.settings();
        ItemStack held = player.getItemInHand(hand);
        if (ItemBlacklist.matches(settings.takeBlacklist(), held)) {
            return InteractionResult.PASS;
        }

        boolean lit = state.getValue(CampfireBlock.LIT);
        boolean waterlogged = state.getValue(CampfireBlock.WATERLOGGED);
        boolean emptyHand = held.isEmpty();

        // Blocks always stay vanilla (placement), so the client never predicts a ghost block.
        if (held.getItem() instanceof BlockItem) {
            return InteractionResult.PASS;
        }

        if (player.isShiftKeyDown()) {
            return take(level, pos, state, campfire, player, emptyHand) ? handled(player, held) : InteractionResult.PASS;
        }

        if (emptyHand) {
            return take(level, pos, state, campfire, player, true) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }

        if (isCampfireFood(level, held)) {
            if (hasEmptySlot(campfire)) {
                return InteractionResult.PASS;
            }
            if (hasFinished(campfire)) {
                take(level, pos, state, campfire, player, false);
                return handled(player, held);
            }
            return InteractionResult.SUCCESS;
        }

        if (held.is(Items.FLINT_AND_STEEL) || held.is(Items.FIRE_CHARGE)) {
            if (!lit || waterlogged) {
                return InteractionResult.PASS;
            }
            if (!boost(level, pos, state, campfire)) {
                return InteractionResult.PASS;
            }
            consumeIgnition(player, held, hand);
            return handled(player, held);
        }

        if (held.is(ItemTags.SHOVELS)) {
            if (lit) {
                return InteractionResult.PASS;
            }
            take(level, pos, state, campfire, player, false);
            return handled(player, held);
        }

        if (held.is(Items.WATER_BUCKET)) {
            return InteractionResult.PASS;
        }

        // Any other item: take when there is something to take, otherwise stay out of the way.
        if (hasFinished(campfire)) {
            take(level, pos, state, campfire, player, false);
            return handled(player, held);
        }
        return InteractionResult.PASS;
    }

    /** A handled click; syncs the held slot so client-side prediction of item use is undone. */
    private static InteractionResult handled(Player player, ItemStack held) {
        if (player instanceof ServerPlayer serverPlayer && !held.isEmpty()) {
            int menuSlot = HOTBAR_MENU_OFFSET + serverPlayer.getInventory().selected;
            serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                    serverPlayer.inventoryMenu.containerId,
                    serverPlayer.inventoryMenu.incrementStateId(),
                    menuSlot,
                    serverPlayer.getMainHandItem()));
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean take(Level level, BlockPos pos, BlockState state, CampfireBlockEntity campfire,
            Player player, boolean emptyHand) {
        if (!CookedFood.takeOne(level, pos, state, campfire, player)) {
            return false;
        }
        if (emptyHand && state.getValue(CampfireBlock.LIT)) {
            player.hurt(level.damageSources().inFire(), 1.0F);
            if (hasFireProtection(player) && player instanceof ServerPlayer serverPlayer) {
                CookingTooLongTriggers.BARE_HAND_TAKE.fire(serverPlayer);
            }
        }
        return true;
    }

    /** Fire resistance potion effect, or a Fire Protection enchantment on any worn armor. */
    private static boolean hasFireProtection(Player player) {
        if (player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return true;
        }
        for (ItemStack armor : player.getArmorSlots()) {
            for (net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment
                    : armor.getEnchantments().keySet()) {
                boolean fireProtection = enchantment.unwrapKey()
                        .filter(key -> key.equals(Enchantments.FIRE_PROTECTION)).isPresent();
                if (fireProtection) {
                    return true;
                }
            }
        }
        return false;
    }

    /** +200 ticks to every raw slot, +2 seconds to the burn clock of every finished slot. */
    private static boolean boost(Level level, BlockPos pos, BlockState state, CampfireBlockEntity campfire) {
        CampfireBlockEntityAccessor access = (CampfireBlockEntityAccessor) campfire;
        int[] progress = access.cooktoolong$getCookingProgress();
        int[] cookingTime = access.cooktoolong$getCookingTime();
        int[] timers = ((CharcoalTimers) campfire).cooktoolong$getCharcoalTimers();
        int[] durations = ((CharcoalTimers) campfire).cooktoolong$getCharcoalDurations();
        boolean[] boosted = ((CampfireState) campfire).cooktoolong$getBoostedSlots();
        var items = campfire.getItems();
        boolean changed = false;

        for (int slot = 0; slot < items.size(); slot++) {
            if (items.get(slot).isEmpty()) {
                continue;
            }
            if (CookedFood.isFinished(cookingTime[slot])) {
                if (durations[slot] > 0) {
                    timers[slot] = Math.min(timers[slot] + BOOST_CHARCOAL_TICKS, Math.max(0, durations[slot] - 1));
                    boosted[slot] = true;
                    changed = true;
                }
            } else {
                progress[slot] = Math.min(progress[slot] + BOOST_COOK_TICKS, cookingTime[slot]);
                changed = true;
            }
        }

        if (changed) {
            campfire.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
        return changed;
    }

    private static void consumeIgnition(Player player, ItemStack held, InteractionHand hand) {
        if (player.hasInfiniteMaterials()) {
            return;
        }
        if (held.is(Items.FLINT_AND_STEEL)) {
            held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        } else {
            held.shrink(1);
        }
    }

    private static boolean isCampfireFood(Level level, ItemStack stack) {
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), level)
                .isPresent();
    }

    private static boolean hasEmptySlot(CampfireBlockEntity campfire) {
        var items = campfire.getItems();
        for (int slot = 0; slot < items.size(); slot++) {
            if (items.get(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasFinished(CampfireBlockEntity campfire) {
        int[] cookingTime = ((CampfireBlockEntityAccessor) campfire).cooktoolong$getCookingTime();
        return CookedFood.countFinished(cookingTime, campfire.getItems()) > 0;
    }
}
