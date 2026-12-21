package net.follis.goldenscarabmod.entity;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.*;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModEntities {

    // BUGS
    public static final EntityType<MantisEntity> MANTIS = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "mantis"),
            EntityType.Builder.create(MantisEntity::new, SpawnGroup.CREATURE)
                    .dimensions(1f, 2.5f).build());

    public static final EntityType<LarvaeEntity> LARVAE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "larvae"),
            EntityType.Builder.create(LarvaeEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.35f, 0.35f).build());

    public static final EntityType<LocustEntity> LOCUST = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "locust"),
            EntityType.Builder.create(LocustEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.5f, 0.5f).build());

    public static final EntityType<AmethystBeeEntity> AMETHYST_BEE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "amethyst_bee"),
            EntityType.Builder.create(AmethystBeeEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.5f, 0.5f).build());

    public static final EntityType<BeetleEntity> BEETLE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "beetle"),
            EntityType.Builder.create(BeetleEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.5f, 0.5f).build());

    public static final EntityType<SpiderlingEntity> SPIDERLING = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "spiderling"),
            EntityType.Builder.create(SpiderlingEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.7f, 0.7f).build());

    public static final EntityType<MothEntity> MOTH = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "moth"),
            EntityType.Builder.create(MothEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.35f, 0.75f).build());

    public static final EntityType<ScorpionEntity> SCORPION = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "scorpion"),
            EntityType.Builder.create(ScorpionEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.5f, 0.5f).build());

    public static final EntityType<GoldenSilverfishEntity> GOLDEN_SILVERFISH = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "golden_silverfish"),
            EntityType.Builder.create(GoldenSilverfishEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.5f, 0.5f).build());

    public static final EntityType<BookskitoEntity> BOOKSKITO = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "bookskito"),
            EntityType.Builder.create(BookskitoEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.30f, 0.55f).build());

    public static final EntityType<AntEntity> ANT = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "ant"),
            EntityType.Builder.create(AntEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.5f, 0.3f).build());


    // GOLD
    public static final EntityType<GoldCarverEntity> GOLD_CARVER = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "gold_carver"),
            EntityType.Builder.create(GoldCarverEntity::new, SpawnGroup.CREATURE)
                    .dimensions(1f, 2f).build());

    public static final EntityType<GoldPannerEntity> GOLD_PANNER = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "gold_panner"),
            EntityType.Builder.create(GoldPannerEntity::new, SpawnGroup.CREATURE)
                    .dimensions(1f, 1.1f).build());

    public static final EntityType<GoldChannelerEntity> GOLD_CHANNELER = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "gold_channeler"),
            EntityType.Builder.create(GoldChannelerEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.7f, 1.3f).build());

    public static final EntityType<GoldBreederEntity> GOLD_BREEDER = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "gold_breeder"),
            EntityType.Builder.create(GoldBreederEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.7f, 1.5f).build());

    public static final EntityType<GoldStalkerEntity> GOLD_STALKER = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "gold_stalker"),
            EntityType.Builder.create(GoldStalkerEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.7f, 1.3f).build());

    public static final EntityType<GoldStatueEntity> GOLD_STATUE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "gold_statue"),
            EntityType.Builder.create(GoldStatueEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.5f, 2f).build());

    public static final EntityType<GoldenServantEntity> GOLDEN_SERVANT = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "golden_servant"),
            EntityType.Builder.create(GoldenServantEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.6f, 1.25f).build());   // adjust to your model's height


    // BOSSES
    public static final EntityType<GoldenSwarmEntity> GOLDEN_SWARM = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "golden_swarm"),
            EntityType.Builder.create(GoldenSwarmEntity::new, SpawnGroup.CREATURE)
                    .dimensions(1.0f, 2.6f)
                    .eyeHeight(2.35f)
                    .maxTrackingRange(10)
                    .build());

    public static final EntityType<KingInYellowEntity> KING_IN_YELLOW = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "king_in_yellow"),
            EntityType.Builder.create(KingInYellowEntity::new, SpawnGroup.CREATURE)
                    .dimensions(2f, 5f).build());

    public static final EntityType<DominionEntity> DOMINION = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "dominion"),
            EntityType.Builder.create(DominionEntity::new, SpawnGroup.CREATURE)
                    .dimensions(3f, 3.5f).build());


    // UTILS
    public static final EntityType<ShapeEntity> SHAPE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "shape"),
            EntityType.Builder.create(ShapeEntity::new, SpawnGroup.MISC)
                    .dimensions(1, 1)
                    .maxTrackingRange(16)        // chunks: ~256 blocks, so long flights stay visible
                    .trackingTickInterval(1)
                    .build());

    public static final EntityType<FlyingSwordEntity> FLYING_SWORD = Registry.register(
            Registries.ENTITY_TYPE, Identifier.of(GoldenScarabMod.MOD_ID, "flying_sword"),
            EntityType.Builder.<FlyingSwordEntity>create(FlyingSwordEntity::new, SpawnGroup.MISC)
                    .dimensions(0.5F, 0.5F)
                    .maxTrackingRange(64)
                    .trackingTickInterval(1)
                    .disableSaving()
                    .build("flying_sword"));

    public static final EntityType<GroundSwordEntity> GROUND_SWORD = Registry.register(
            Registries.ENTITY_TYPE, Identifier.of(GoldenScarabMod.MOD_ID, "ground_sword"),
            EntityType.Builder.<GroundSwordEntity>create(GroundSwordEntity::new, SpawnGroup.MISC)
                    .dimensions(0.8F, 0.8F)
                    .maxTrackingRange(64)
                    .trackingTickInterval(20)
                    .disableSaving()
                    .build("ground_sword"));

    public static final EntityType<WallShadowEntity> WALL_SHADOW = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "wall_shadow"),
            EntityType.Builder.create(WallShadowEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.8f, 1.8f).maxTrackingRange(10).trackingTickInterval(1)
                    .makeFireImmune().build());

    public static final EntityType<FloorShadowEntity> FLOOR_SHADOW = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "floor_shadow"),
            EntityType.Builder.create(FloorShadowEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.8f, 1.8f).maxTrackingRange(10).trackingTickInterval(1)
                    .makeFireImmune().build());

    // ITEMS
    public static final EntityType<TomahawkProjectileEntity> TOMAHAWK = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "tomahawk"),
            EntityType.Builder.<TomahawkProjectileEntity>create(TomahawkProjectileEntity::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 1.15f).build());

    public static final EntityType<BambooTrapEntity> BAMBOO_TRAP = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "bamboo_trap"),
            EntityType.Builder.<BambooTrapEntity>create(BambooTrapEntity::new, SpawnGroup.MISC)
                    .dimensions(0.4f, 0.2f).build());

    public static final EntityType<DartEntity> DART = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "dart"),
            EntityType.Builder.<DartEntity>create(DartEntity::new, SpawnGroup.MISC)
                    .dimensions(0.25f, 0.2f).build());

    public static final EntityType<GoldenNeedleProjectileEntity> GOLDEN_NEEDLE = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "golden_needle"),
            EntityType.Builder.<GoldenNeedleProjectileEntity>create(GoldenNeedleProjectileEntity::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f).build());

    public static final EntityType<GoldenChakramProjectileEntity> GOLDEN_CHAKRAM = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "golden_chakram"),
            EntityType.Builder.<GoldenChakramProjectileEntity>create(GoldenChakramProjectileEntity::new, SpawnGroup.MISC)
                    .dimensions(0.75f, 0.15f)
                    .maxTrackingRange(8)
                    .trackingTickInterval(1)
                    .build());

    public static final EntityType<MiniSunProjectileEntity> MINI_SUN = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "mini_sun"),
            EntityType.Builder.<MiniSunProjectileEntity>create(MiniSunProjectileEntity::new, SpawnGroup.MISC)
                    .dimensions(0.25f, 0.25f).build());

    public static final EntityType<ChairEntity> CHAIR = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(GoldenScarabMod.MOD_ID, "chair_entity"),
            EntityType.Builder.create(ChairEntity::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f).build());



    public static void registerModEntities() {
        GoldenScarabMod.LOGGER.info("Registering Mod Entities for " + GoldenScarabMod.MOD_ID);
    }
}
