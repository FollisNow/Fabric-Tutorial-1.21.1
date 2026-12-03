package net.follis.goldenscarabmod.block.custom;

import com.mojang.serialization.Codec;
import net.follis.goldenscarabmod.entity.custom.AntVariant;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.random.Random;

/** One entry per colony block. Add TERMITE here later. */
public enum AntColonyType implements StringIdentifiable {
    //            id              ants spawned    target  intelligence range
    STUMP("stump",               AntVariant.BROWN, 8,      10, 50),
    GOLDEN_STUMP("golden_stump", AntVariant.GOLD,  8,      40, 100);

    public static final Codec<AntColonyType> CODEC = StringIdentifiable.createCodec(AntColonyType::values);

    private final String id;
    private final AntVariant antVariant;
    private final int targetPopulation;
    private final int minIntelligence;
    private final int maxIntelligence;

    AntColonyType(String id, AntVariant antVariant, int targetPopulation, int minIntelligence, int maxIntelligence) {
        this.id = id;
        this.antVariant = antVariant;
        this.targetPopulation = targetPopulation;
        this.minIntelligence = minIntelligence;
        this.maxIntelligence = maxIntelligence;
    }

    public AntVariant getAntVariant() { return this.antVariant; }
    public int getTargetPopulation() { return this.targetPopulation; }

    public int rollIntelligence(Random random) {
        return this.minIntelligence + random.nextInt(this.maxIntelligence - this.minIntelligence + 1);
    }
    public boolean accepts(AntVariant variant) {
        return variant == this.antVariant;
    }
    @Override
    public String asString() { return this.id; }
}