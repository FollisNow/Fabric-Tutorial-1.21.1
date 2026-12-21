package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.util.IVariant;
import net.minecraft.util.StringIdentifiable;

public enum BeetleVariant implements IVariant, StringIdentifiable {
    GOLD(0, "Gold"),
    ROSE_CHAFER(1, "Rose Chafer"),
    LADYBUG(2, "Ladybug"),
    BARK(3, "Bark"),
    RHINOCEROS(4, "Rhinoceros"),
    WEEVIL(5, "Weevil");

    private final int id;
    private final String name; // Associated name

    BeetleVariant(int id, String name) {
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

    public static BeetleVariant byId(int id) {
        return IVariant.byId(BeetleVariant.class, id); // Call the generic method
    }

    @Override
    public String asString() {
        return this.name;
    }
}
