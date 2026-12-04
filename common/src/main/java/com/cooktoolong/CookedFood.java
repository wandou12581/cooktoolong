package com.cooktoolong;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

import com.cooktoolong.advancement.CookingTooLongTriggers;
import com.cooktoolong.config.ServerConfig;
import com.cooktoolong.mixin.CampfireBlockEntityAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

public final class CookedFood {
    /**
     * Value of a slot in {@code CampfireBlockEntity#cookingTime} that holds a finished result. It is
     * {@link Integer#MAX_VALUE} on purpose: vanilla then keeps seeing a non-empty slot that is still
     * "cooking" (progress never reaches the time), so the campfire stays awake. A negative sentinel
     * makes vanilla's own {@code hasItems} flag false and tick optimisers (Lithium's campfire
     * sleeping) put the whole block entity to sleep, which stops our charcoal timer.
     */
    private static final int COOKED = Integer.MAX_VALUE;
    /** Progress never needs to grow this far; resetting keeps it away from {@link #COOKED}. */
    private static final int PROGRESS_LIMIT = 1_000_000;
    private static final String STAGES_TAG = CookingTooLong.MODID + ":CookingStages";
    private static final String CHARCOAL_TIMERS_TAG = CookingTooLong.MODID + ":CharcoalTimers";
    private static final String CHARCOAL_DURATIONS_TAG = CookingTooLong.MODID + ":CharcoalDurations";

    private CookedFood() {
    }

    public static boolean staysOnCampfire(Level level, ItemStack result) {
        return ServerConfig.settings().cookInStages() || recipe(level, result).isEmpty();
    }

    /** True when the given {@code cookingTime} value means "finished waiting on the campfire". */
    public static boolean isFinished(int cookingTime) {
        return cookingTime == COOKED;
    }

    /** Number of non-empty slots whose result is finished (waiting to be taken or to turn). */
    public static int countFinished(int[] cookingTime, NonNullList<ItemStack> items) {
        int count = 0;
        for (int slot = 0; slot < items.size(); slot++) {
            if (!items.get(slot).isEmpty() && cookingTime[slot] == COOKED) {
                count++;
            }
        }
        return count;
    }

    /** Keeps a finished result in its slot: cooks it as the next stage, or marks it cooked. */
    public static void keep(Level level, CampfireBlockEntity blockEntity, int slot, ItemStack result) {
        ServerConfig.Settings settings = ServerConfig.settings();
        int[] stages = stages(blockEntity);
        stages[slot]++;
        Optional<RecipeHolder<CampfireCookingRecipe>> nextStage = settings.cookInStages() && stages[slot] < settings.maxStages()
                ? recipe(level, result) : Optional.empty();

        blockEntity.getItems().set(slot, result);
        ((CampfireBlockEntityAccessor) blockEntity).cooktoolong$getCookingProgress()[slot] = 0;
        cookingTime(blockEntity)[slot] = nextStage.map(recipe -> recipe.value().getCookingTime()).orElse(COOKED);
        charcoalTimers(blockEntity)[slot] = 0;
        ((CampfireState) blockEntity).cooktoolong$getBoostedSlots()[slot] = false;
        // Roll once when the result becomes final; the tick count is persisted, so reloads do not reroll.
        charcoalDurations(blockEntity)[slot] = nextStage.isEmpty() ? charcoalTicks(level, settings) : 0;
    }

    public static void thrownOff(CampfireBlockEntity blockEntity, int slot) {
        stages(blockEntity)[slot] = 0;
        charcoalTimers(blockEntity)[slot] = 0;
        charcoalDurations(blockEntity)[slot] = 0;
    }

    /**
     * Ticks the charcoal timers of all slots that hold a finished result. Once a result has been left on a lit
     * campfire for its own duration, it is replaced by a dropped item (charcoal, or bone meal on a soul campfire)
     * and the slot frees up.
     */
    public static void tickCharcoal(Level level, BlockPos pos, BlockState state, CampfireBlockEntity blockEntity) {
        int[] timers = charcoalTimers(blockEntity);
        int[] durations = charcoalDurations(blockEntity);
        int[] cookingTime = cookingTime(blockEntity);
        int[] cookingProgress = ((CampfireBlockEntityAccessor) blockEntity).cooktoolong$getCookingProgress();
        int[] stages = stages(blockEntity);
        NonNullList<ItemStack> items = blockEntity.getItems();
        boolean changed = false;

        for (int slot = 0; slot < items.size(); slot++) {
            if (items.get(slot).isEmpty() || cookingTime[slot] != COOKED || durations[slot] <= 0) {
                timers[slot] = 0;
                continue;
            }
            if (cookingProgress[slot] > PROGRESS_LIMIT) {
                cookingProgress[slot] = 0;
            }
            if (++timers[slot] < durations[slot]) {
                continue;
            }
            awardAdvancements(level, state, blockEntity, slot);
            timers[slot] = 0;
            durations[slot] = 0;
            ((CampfireState) blockEntity).cooktoolong$getBoostedSlots()[slot] = false;
            items.set(slot, ItemStack.EMPTY);
            cookingTime[slot] = 0;
            cookingProgress[slot] = 0;
            stages[slot] = 0;
            Containers.dropItemStack(level, pos.getX(), pos.getY() + 1.0, pos.getZ(), dropFor(state));
            changed = true;
        }

        if (changed) {
            blockEntity.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(state));
        }
    }

    /**
     * Takes a single finished result off the campfire and drops it as an item, like vanilla campfires do.
     * The slot closest to turning into its drop is taken first; raw food (never finished cooking) is not takeable.
     */
    public static boolean takeOne(Level level, BlockPos pos, BlockState state, CampfireBlockEntity blockEntity, Player player) {
        int[] cookingProgress = ((CampfireBlockEntityAccessor) blockEntity).cooktoolong$getCookingProgress();
        int[] cookingTime = cookingTime(blockEntity);
        int[] stages = stages(blockEntity);
        int[] timers = charcoalTimers(blockEntity);
        int[] durations = charcoalDurations(blockEntity);
        NonNullList<ItemStack> items = blockEntity.getItems();

        int bestSlot = -1;
        int bestRemaining = Integer.MAX_VALUE;
        for (int slot = 0; slot < items.size(); slot++) {
            if (items.get(slot).isEmpty() || (cookingTime[slot] != COOKED && stages[slot] <= 0)) {
                continue;
            }
            // Smallest remaining time to the drop wins; disabled conversion (duration 0) sorts last.
            int remaining = durations[slot] > 0 ? durations[slot] - timers[slot] : Integer.MAX_VALUE;
            if (remaining < bestRemaining) {
                bestRemaining = remaining;
                bestSlot = slot;
            }
        }

        if (bestSlot < 0) {
            return false;
        }

        ItemStack taken = items.set(bestSlot, ItemStack.EMPTY);
        cookingProgress[bestSlot] = 0;
        cookingTime[bestSlot] = 0;
        stages[bestSlot] = 0;
        timers[bestSlot] = 0;
        durations[bestSlot] = 0;
        ((CampfireState) blockEntity).cooktoolong$getBoostedSlots()[bestSlot] = false;

        Containers.dropItemStack(level, pos.getX(), pos.getY() + 1.0, pos.getZ(), taken);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, state));
        blockEntity.setChanged();
        level.sendBlockUpdated(pos, state, state, 3);
        return true;
    }

    /** Called before new food goes in: vanilla code (commands, {@code clearContent}) can empty a slot without resetting it. */
    public static void resetEmptySlots(int[] stages, int[] timers, int[] durations, NonNullList<ItemStack> items) {
        for (int slot = 0; slot < items.size(); slot++) {
            if (items.get(slot).isEmpty()) {
                stages[slot] = 0;
                timers[slot] = 0;
                durations[slot] = 0;
            }
        }
    }

    public static void loadStages(int[] stages, CompoundTag tag) {
        int[] saved = tag.getIntArray(STAGES_TAG);
        Arrays.fill(stages, 0);
        System.arraycopy(saved, 0, stages, 0, Math.min(stages.length, saved.length));
    }

    public static void saveStages(int[] stages, CompoundTag tag) {
        tag.putIntArray(STAGES_TAG, stages.clone());
    }

    public static void loadCharcoalTimers(int[] timers, CompoundTag tag) {
        int[] saved = tag.getIntArray(CHARCOAL_TIMERS_TAG);
        Arrays.fill(timers, 0);
        System.arraycopy(saved, 0, timers, 0, Math.min(timers.length, saved.length));
    }

    public static void saveCharcoalTimers(int[] timers, CompoundTag tag) {
        tag.putIntArray(CHARCOAL_TIMERS_TAG, timers.clone());
    }

    public static void loadCharcoalDurations(int[] durations, CompoundTag tag) {
        int[] saved = tag.getIntArray(CHARCOAL_DURATIONS_TAG);
        Arrays.fill(durations, 0);
        System.arraycopy(saved, 0, durations, 0, Math.min(durations.length, saved.length));
    }

    public static void saveCharcoalDurations(int[] durations, CompoundTag tag) {
        tag.putIntArray(CHARCOAL_DURATIONS_TAG, durations.clone());
    }

    private static int charcoalTicks(Level level, ServerConfig.Settings settings) {
        int ramp = settings.charcoalRampSeconds();
        if (ramp <= 0) {
            return 0;
        }
        return settings.charcoalRandom()
                ? CharcoalRandom.sample(level.getRandom(), ramp)
                : ramp * 20;
    }

    private static void awardAdvancements(Level level, BlockState state, CampfireBlockEntity blockEntity, int slot) {
        UUID actor = ((CampfireState) blockEntity).cooktoolong$getLastInteractor();
        if (actor == null || level.getServer() == null) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(actor);
        if (player == null) {
            return;
        }
        if (state.is(Blocks.SOUL_CAMPFIRE)) {
            CookingTooLongTriggers.SOUL_BONE_MEAL.fire(player);
        } else {
            CookingTooLongTriggers.BURNED.fire(player);
            if (((CampfireState) blockEntity).cooktoolong$getBoostedSlots()[slot]) {
                CookingTooLongTriggers.HASTE_BURN.fire(player);
            }
        }
    }

    private static ItemStack dropFor(BlockState state) {
        return new ItemStack(state.is(Blocks.SOUL_CAMPFIRE) ? Items.BONE_MEAL : Items.CHARCOAL);
    }

    private static Optional<RecipeHolder<CampfireCookingRecipe>> recipe(Level level, ItemStack stack) {
        return level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), level);
    }

    private static int[] cookingTime(CampfireBlockEntity blockEntity) {
        return ((CampfireBlockEntityAccessor) blockEntity).cooktoolong$getCookingTime();
    }

    private static int[] stages(CampfireBlockEntity blockEntity) {
        return ((CookingStages) blockEntity).cooktoolong$getCookingStages();
    }

    private static int[] charcoalTimers(CampfireBlockEntity blockEntity) {
        return ((CharcoalTimers) blockEntity).cooktoolong$getCharcoalTimers();
    }

    private static int[] charcoalDurations(CampfireBlockEntity blockEntity) {
        return ((CharcoalTimers) blockEntity).cooktoolong$getCharcoalDurations();
    }
}
