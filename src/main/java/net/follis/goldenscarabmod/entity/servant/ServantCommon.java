package net.follis.goldenscarabmod.entity.servant;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.minecraft.client.model.ModelPart;
import net.minecraft.item.Item;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.MathHelper;

import java.util.*;

public class ServantCommon {
    public enum ServantSlot implements StringIdentifiable {
        MATERIAL, HEAD, ARMS, LEGS, ADDON;
        public static final Codec<ServantSlot> CODEC = StringIdentifiable.createCodec(ServantSlot::values);
        @Override public String asString() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum ServantTrait implements StringIdentifiable {
        FLYER, CLIMBER, WHEELED, IMMOVABLE, // MOBILITY
        SMART, DEFT, CLUMSY, // DEXTERITY
        ARMORED, LIGHT, HEAVY, FIREPROOF, BLASTPROOF, SOUNDPROOF, BRITTLE, UNBREAKABLE, // TANKINESS
        SCOUT, FIGHTER, RANGED, BREAKER, HAULER, REPAIR,  // ABILITY
        COMPOSTABLE, CONDUCTIVE, // EXTRAS
        REAPER, BRUTAL, POISONOUS, FIERY,;// WEAPONIZED
        public static final Codec<ServantTrait> CODEC = StringIdentifiable.createCodec(ServantTrait::values);
        @Override public String asString() { return name().toLowerCase(Locale.ROOT); }
    }

    /** One line of a part's recipe: an item and how many of it. */
    public record PartCost(Item item, int count) {
        public static final Codec<PartCost> CODEC = RecordCodecBuilder.create(i -> i.group(
                Registries.ITEM.getCodec().fieldOf("item").forGetter(PartCost::item),
                Codec.intRange(1, 4096).optionalFieldOf("count", 1).forGetter(PartCost::count)
        ).apply(i, PartCost::new));
    }

    /** Only the material slot's tint is used: it colors the whole servant. */
    public record ServantPart(ServantSlot slot, Optional<Identifier> shape, int tint,
                              List<ServantTrait> traits, Stats stats, List<PartCost> recipe) {

        public record Stats(double maxHealth, double armor, double attackDamage, double speed, int carry) {
            public static final Stats ZERO = new Stats(0, 0, 0, 0, 0);
            public static final Codec<Stats> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Codec.DOUBLE.optionalFieldOf("max_health", 0.0).forGetter(Stats::maxHealth),
                    Codec.DOUBLE.optionalFieldOf("armor", 0.0).forGetter(Stats::armor),
                    Codec.DOUBLE.optionalFieldOf("attack_damage", 0.0).forGetter(Stats::attackDamage),
                    Codec.DOUBLE.optionalFieldOf("speed", 0.0).forGetter(Stats::speed),
                    Codec.INT.optionalFieldOf("carry", 0).forGetter(Stats::carry)
            ).apply(i, Stats::new));
        }

        private static final Codec<Integer> HEX = Codec.STRING.comapFlatMap(s -> {
            try {
                return DataResult.success(Integer.parseInt(s.startsWith("#") ? s.substring(1) : s, 16) & 0xFFFFFF);
            } catch (NumberFormatException e) {
                return DataResult.error(() -> "Bad hex color: " + s);
            }
        }, i -> String.format("%06X", i));

        public static final Codec<ServantPart> CODEC = RecordCodecBuilder.create(i -> i.group(
                ServantSlot.CODEC.fieldOf("slot").forGetter(ServantPart::slot),
                Identifier.CODEC.optionalFieldOf("shape").forGetter(ServantPart::shape),
                HEX.optionalFieldOf("tint", 0xFFFFFF).forGetter(ServantPart::tint),
                ServantTrait.CODEC.listOf().optionalFieldOf("traits", List.of()).forGetter(ServantPart::traits),
                Stats.CODEC.optionalFieldOf("stats", Stats.ZERO).forGetter(ServantPart::stats),
                PartCost.CODEC.listOf().optionalFieldOf("recipe", List.of()).forGetter(ServantPart::recipe)
        ).apply(i, ServantPart::new));
    }

    public static final class ServantRegistries {
        public static final RegistryKey<Registry<ServantPart>> PART =
                RegistryKey.ofRegistry(Identifier.of(GoldenScarabMod.MOD_ID, "servant_part"));

        public static void register() { DynamicRegistries.registerSynced(PART, ServantPart.CODEC); }
        private ServantRegistries() {}
    }

    public static final class ServantColors {
        public static int multiply(int a, int b) {
            return (mul(a >>> 24, b >>> 24) << 24) | (mul(a >> 16, b >> 16) << 16)
                    | (mul(a >> 8, b >> 8) << 8) | mul(a, b);
        }
        private static int mul(int x, int y) { return ((x & 255) * (y & 255)) / 255; }
        private ServantColors() {}
    }

    // ---- client-side only: never touch these from server code ----

    public record ParticleEmitter(SimpleParticleType effect, float[] offset, float[] spread, float[] velocity,
                                  float rate, boolean onlyWhenMoving) {}

    /** root = base layer, featuresRoot = same geometry sampling the right half of the sheet. */
    public record ServantShape(Identifier id, ServantSlot slot, boolean mirrored, ModelPart root,
                               ModelPart featuresRoot, Identifier texture, ServantAnimator animator,
                               List<ParticleEmitter> particles) {}

    @FunctionalInterface
    public interface ServantAnimator {
        ServantAnimator NONE = (root, limbAngle, limbDistance, age) -> {};

        void animate(ModelPart root, float limbAngle, float limbDistance, float age);

        static ServantAnimator biped(String leftPath, String rightPath) {
            return (root, la, ld, age) -> {
                float s = MathHelper.cos(la * 0.6662F) * 1.4F * ld;
                ModelPart l = find(root, leftPath), r = find(root, rightPath);
                if (l != null) l.pitch += s;
                if (r != null) r.pitch -= s;
            };
        }

        static ServantAnimator spin(String path, float factor) {
            return (root, la, ld, age) -> {
                ModelPart p = find(root, path);
                if (p != null) p.pitch += la * factor;
            };
        }

        static ModelPart find(ModelPart root, String path) {
            if (path == null || path.isEmpty()) return null;
            ModelPart cur = root;
            for (String name : path.split("/")) {
                if (!cur.hasChild(name)) return null;
                cur = cur.getChild(name);
            }
            return cur;
        }
    }

    public static final class ServantShapes {
        private static volatile Map<Identifier, ServantShape> shapes = Map.of();

        public static void replaceAll(Map<Identifier, ServantShape> map) { shapes = Map.copyOf(map); }
        public static ServantShape get(Identifier id) { return shapes.get(id); }
        public static Collection<ServantShape> all() { return shapes.values(); }
        private ServantShapes() {}
    }
}