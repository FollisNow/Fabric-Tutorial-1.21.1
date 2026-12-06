package net.follis.goldenscarabmod.entity.colony;

import net.follis.goldenscarabmod.block.ModBlocks;
import net.minecraft.block.ComposterBlock;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** What a colony can make. Add a recipe here and it works. Earlier in the list = tried first. */
public final class AntRecipes {
    /** Composter levels needed to fill a vanilla composter. */
    public static final double COMPOST_LEVELS = 7.0;

    public static final List<AntRecipe> ALL = List.of(
            // sugar: fuel for the speed boost
            new AntRecipe("sugar", List.of(new AntRecipe.Input(Items.SUGAR_CANE, 1)),
                    new ItemStack(Items.SUGAR), null, 0, 40, 64),
            // cobweb: kept in storage until ants can place them
            new AntRecipe("cobweb", List.of(new AntRecipe.Input(Items.STRING, 4)),
                    new ItemStack(Items.COBWEB), null, 3, 80, 16),
            // armor: the crafting ant puts it on
            new AntRecipe("leather_helmet", List.of(new AntRecipe.Input(Items.LEATHER, 2)),
                    new ItemStack(Items.LEATHER_HELMET), EquipmentSlot.HEAD, 2, 200, 0),
            // dirt pile: 4 sticks + one full composter worth of compostable items (any mix)
            new AntRecipe("dirt_pile", List.of(new AntRecipe.Input(Items.STICK, 4)),
                    new ItemStack(ModBlocks.DIRT_PILE, 32), null, 1, 80, 64, COMPOST_LEVELS)
    );

    /** Every item some recipe asks for by name: never used as compost, so recipes do not steal from each other. */
    private static final Set<Item> RECIPE_INPUTS = ALL.stream()
            .flatMap(recipe -> recipe.inputs().stream())
            .map(AntRecipe.Input::item)
            .collect(Collectors.toSet());

    private AntRecipes() {}

    /** The composter's chance (= levels) for one of this item, 0 when it is not compostable. */
    public static float compostChance(ItemStack stack) {
        float chance = ComposterBlock.ITEM_TO_LEVEL_INCREASE_CHANCE.getFloat(stack.getItem());
        return chance > 0.0F ? chance : 0.0F;
    }

    public static boolean isRecipeInput(Item item) {
        return RECIPE_INPUTS.contains(item);
    }

    /**
     * inputs:      consumed (matched by item) when the work is done, not before.
     * output:      goes into colony storage, or onto the crafting ant when wearSlot is set.
     * wearSlot:    null = storage. Otherwise the ant that did the work wears the result, and only an ant with that slot
     *              empty is given the job.
     * stockCap:    storage recipes pause while the colony holds this many of the output (0 = no limit).
     * compostCost: 0 = none. Otherwise, on top of inputs, compostable items from the storage worth this many composter
     *              levels are consumed (see AntColonyBlockEntity.planCompost).
     */
    public record AntRecipe(String id, List<Input> inputs, ItemStack output, @Nullable EquipmentSlot wearSlot,
                            int minTier, int workTicks, int stockCap, double compostCost) {
        public AntRecipe(String id, List<Input> inputs, ItemStack output, @Nullable EquipmentSlot wearSlot,
                         int minTier, int workTicks, int stockCap) {
            this(id, inputs, output, wearSlot, minTier, workTicks, stockCap, 0.0);
        }

        public record Input(Item item, int count) {}

        /** Nothing is reserved while an ant works, so two jobs may not run on the same materials at once. */
        public boolean sharesInputsWith(AntRecipe other) {
            if (this.compostCost > 0 && other.compostCost > 0) {
                return true; // both would draw from the same compostables
            }
            for (Input a : this.inputs) {
                for (Input b : other.inputs) {
                    if (a.item() == b.item()) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}