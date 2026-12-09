package net.follis.goldenscarabmod.item.custom;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;

public enum ChakramMode {
    /** Chains through nearby entities, never hitting the same one twice. */
    CHAIN("chain", false),
    /** Chains through nearby entities, may come back to one it already hit (never the one it just hit). */
    CHAIN_REPEAT("chain_repeat", true);

    private static final String KEY = "ChakramMode";

    private final String id;
    private final boolean allowsRepeatHits;

    ChakramMode(String id, boolean allowsRepeatHits) {
        this.id = id;
        this.allowsRepeatHits = allowsRepeatHits;
    }

    public boolean allowsRepeatHits() {
        return allowsRepeatHits;
    }

    public Text getDisplayName() {
        return Text.translatable("mode.goldenscarabmod.chakram." + id);
    }

    public ChakramMode next() {
        ChakramMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static ChakramMode fromStack(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data == null) return CHAIN;
        String name = data.copyNbt().getString(KEY);
        for (ChakramMode mode : values()) {
            if (mode.name().equals(name)) return mode;
        }
        return CHAIN;
    }

    public void applyTo(ItemStack stack) {
        NbtCompound nbt = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        nbt.putString(KEY, this.name());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
    }
}