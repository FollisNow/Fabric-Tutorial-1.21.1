package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.util.IVariant;
import net.minecraft.util.StringIdentifiable;

public enum AntVariant implements IVariant, StringIdentifiable {
    GOLD(0, "Gold"),
    BROWN(1, "Brown"),
    TERMITE(2, "Termite");

    private final int id;
    private final String name; // Associated name

    AntVariant(int id, String name) {
        this.id = id;
        this.name = name;
    }

    @Override
    public int getId() {
        return this.id;
    }

    @Override
    public String getName() {
        return this.name; // Return the associated name
    }

    public static AntVariant byId(int id) {
        return IVariant.byId(AntVariant.class, id); // Call the generic method
    }

    @Override
    public String asString() {
        return this.name;
    }
}
