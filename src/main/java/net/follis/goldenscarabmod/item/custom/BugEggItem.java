package net.follis.goldenscarabmod.item.custom;

import net.follis.goldenscarabmod.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BugEggItem extends BlockItem {
    private static final String KEY = "EggType";

    public BugEggItem(Block block, Settings settings) {
        super(block, settings);
    }

    public static ItemStack create(Identifier type) {
        ItemStack stack = new ItemStack(ModBlocks.BUG_EGG);
        NbtCompound nbt = new NbtCompound();
        nbt.putString(KEY, type.toString());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
        return stack;
    }

    @Nullable
    public static EntityType<?> getType(ItemStack stack) {
        NbtComponent data = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT);
        Identifier id = Identifier.tryParse(data.copyNbt().getString(KEY));
        return id != null && Registries.ENTITY_TYPE.containsId(id) ? Registries.ENTITY_TYPE.get(id) : null;
    }

    /** Eggs without a stored type (creative menu) get a random arthropod that has a spawn egg. */
    @Nullable
    public static EntityType<?> getOrRandomType(ItemStack stack, Random random) {
        EntityType<?> stored = getType(stack);
        if (stored != null) return stored;
        List<EntityType<?>> options = Registries.ENTITY_TYPE.stream()
                .filter(type -> type.isIn(EntityTypeTags.ARTHROPOD) && SpawnEggItem.forEntity(type) != null)
                .toList();
        return options.isEmpty() ? null : options.get(random.nextInt(options.size()));
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType tooltipType) {
        EntityType<?> type = getType(stack);
        if (type != null) tooltip.add(type.getName().copy().formatted(Formatting.GRAY));
        else tooltip.add(Text.translatable("toolip.goldenscarabmod.bug_egg.random").formatted(Formatting.GRAY));
        super.appendTooltip(stack, context, tooltip, tooltipType);
    }
}
