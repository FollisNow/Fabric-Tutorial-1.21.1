package net.follis.goldenscarabmod.entity.colony;

import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.BlockPos;
import net.follis.goldenscarabmod.entity.colony.AntRecipes.AntRecipe;
/** A job handed out by the colony. */
public sealed interface AntTask {
    /** Pick up an item lying around. */
    record Fetch(ItemEntity item) implements AntTask {}

    /** Gather something from a block. */
    record Harvest(BlockPos pos, AntHarvestRules.Rule rule) implements AntTask {}

    /** Take a dirt pile out of the storage and place it at pos (see AntBuildPlanner). */
    record Build(BlockPos pos) implements AntTask {}

    /** Work at the nest. Nothing is reserved: inputs are only taken when the work is done. */
    final class Craft implements AntTask {
        private final AntRecipe recipe;
        private final long expiresAt;

        public Craft(AntRecipe recipe, long expiresAt) {
            this.recipe = recipe;
            this.expiresAt = expiresAt;
        }

        public AntRecipe recipe() { return this.recipe; }

        /** A craft whose ant died frees itself after this game time. */
        public long expiresAt() { return this.expiresAt; }
    }
}