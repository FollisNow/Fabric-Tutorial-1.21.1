package net.follis.goldenscarabmod.entity.colony;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What a colony can make. Add a recipe here and it works. Earlier in the list = tried first. */
public final class AntRecipes {
    public static final List<AntRecipe> ALL = List.of(
            // sugar: fuel for the speed boost
            new AntRecipe("sugar", List.of(new AntRecipe.Input(Items.SUGAR_CANE, 1)),
                    new ItemStack(Items.SUGAR), null, 1, 80, 64),
            // cobweb: kept in storage until ants can place them
            new AntRecipe("cobweb", List.of(new AntRecipe.Input(Items.STRING, 4)),
                    new ItemStack(Items.COBWEB), null, 1, 120, 16),
            // armor: the crafting ant puts it on
            new AntRecipe("leather_helmet", List.of(new AntRecipe.Input(Items.LEATHER, 2)),
                    new ItemStack(Items.LEATHER_HELMET), EquipmentSlot.HEAD, 2, 200, 0)
    );

    private AntRecipes() {}

    /**
     * inputs:    consumed (matched by item) when the work is done, not before.
     * output:    goes into colony storage, or onto the crafting ant when wearSlot is set.
     * wearSlot:  null = storage. Otherwise the ant that did the work wears the result, and only an ant with that slot
     *            empty is given the job.
     * stockCap:  storage recipes pause while the colony holds this many of the output (0 = no limit).
     */
    public record AntRecipe(String id, List<Input> inputs, ItemStack output, @Nullable EquipmentSlot wearSlot,
                            int minTier, int workTicks, int stockCap) {
        public record Input(Item item, int count) {}

        /** Nothing is reserved while an ant works, so two jobs may not run on the same materials at once. */
        public boolean sharesInputsWith(AntRecipe other) {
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
