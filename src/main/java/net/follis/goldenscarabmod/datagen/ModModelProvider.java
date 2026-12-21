package net.follis.goldenscarabmod.datagen;

import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricModelProvider;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.ModBlocks;
import net.follis.goldenscarabmod.block.custom.*;
import net.follis.goldenscarabmod.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.data.client.*;
import net.minecraft.item.ArmorItem;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;

import java.lang.reflect.Field;
import java.util.Optional;

import static net.minecraft.data.client.BlockStateModelGenerator.createSingletonBlockState;

public class ModModelProvider extends FabricModelProvider {
    public ModModelProvider(FabricDataOutput output) {
        super(output);
    }

    @Override
    public void generateBlockStateModels(BlockStateModelGenerator blockStateModelGenerator) {
        BlockStateModelGenerator.BlockTexturePool pinkGarnetPool = blockStateModelGenerator.registerCubeAllModelTexturePool(ModBlocks.PINK_GARNET_BLOCK);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.RAW_PINK_GARNET_BLOCK);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.PINK_GARNET_ORE);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.PINK_GARNET_DEEPSLATE_ORE);

        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.PINK_GARNET_NETHER_ORE);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.PINK_GARNET_END_ORE);

        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.MAGIC_BLOCK);

        pinkGarnetPool.stairs(ModBlocks.PINK_GARNET_STAIRS);
        pinkGarnetPool.slab(ModBlocks.PINK_GARNET_SLAB);

        pinkGarnetPool.button(ModBlocks.PINK_GARNET_BUTTON);
        pinkGarnetPool.pressurePlate(ModBlocks.PINK_GARNET_PRESSURE_PLATE);

        pinkGarnetPool.fence(ModBlocks.PINK_GARNET_FENCE);
        pinkGarnetPool.fenceGate(ModBlocks.PINK_GARNET_FENCE_GATE);
        pinkGarnetPool.wall(ModBlocks.PINK_GARNET_WALL);

        blockStateModelGenerator.registerDoor(ModBlocks.PINK_GARNET_DOOR);
        blockStateModelGenerator.registerTrapdoor(ModBlocks.PINK_GARNET_TRAPDOOR);

        Identifier lampOffIdentifier = TexturedModel.CUBE_ALL.upload(ModBlocks.PINK_GARNET_LAMP, blockStateModelGenerator.modelCollector);
        Identifier lampOnIdentifier = blockStateModelGenerator.createSubModel(ModBlocks.PINK_GARNET_LAMP, "_on", Models.CUBE_ALL, TextureMap::all);
        blockStateModelGenerator.blockStateCollector.accept(VariantsBlockStateSupplier.create(ModBlocks.PINK_GARNET_LAMP)
                .coordinate(BlockStateModelGenerator.createBooleanModelMap(PinkGarnetLampBlock.CLICKED, lampOnIdentifier, lampOffIdentifier)));

        blockStateModelGenerator.registerCrop(ModBlocks.CAULIFLOWER_CROP, CauliflowerCropBlock.AGE, 0, 1, 2, 3, 4, 5, 6);
        blockStateModelGenerator.registerCrop(ModBlocks.GOLDEN_CARAT_CROP, GoldenCaratCropBlock.AGE, 0, 1, 2, 3);

        blockStateModelGenerator.registerTintableCrossBlockStateWithStages(ModBlocks.HONEY_BERRY_BUSH, BlockStateModelGenerator.TintType.NOT_TINTED,
                HoneyBerryBushBlock.AGE, 0, 1, 2, 3);

        blockStateModelGenerator.registerTintableCross(ModBlocks.CRYSTAL_MUSHROOM, BlockStateModelGenerator.TintType.NOT_TINTED);

        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.GOLDEN_SAPLING, ModBlocks.POTTED_GOLDEN_SAPLING, BlockStateModelGenerator.TintType.NOT_TINTED);

        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.YELLOW_MARIGOLD, ModBlocks.POTTED_YELLOW_MARIGOLD, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.AURORA_FIRE_MARIGOLD, ModBlocks.POTTED_AURORA_FIRE_MARIGOLD, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.BLUE_MARIGOLD, ModBlocks.POTTED_BLUE_MARIGOLD, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.FOLLY_DIANTHUS, ModBlocks.POTTED_FOLLY_DIANTHUS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.PINK_DIANTHUS, ModBlocks.POTTED_PINK_DIANTHUS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.MAUVE_CROCUS, ModBlocks.POTTED_MAUVE_CROCUS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.HOOKERS_LIPS, ModBlocks.POTTED_HOOKERS_LIPS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.PURPLE_HYACINTH, ModBlocks.POTTED_PURPLE_HYACINTH, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.PINK_GLADIOLUS, ModBlocks.POTTED_PINK_GLADIOLUS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.FOLLY_CROCUS, ModBlocks.POTTED_FOLLY_CROCUS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.FOLLY_GLADIOLUS, ModBlocks.POTTED_FOLLY_GLADIOLUS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.FOLLY_HYACINTH, ModBlocks.POTTED_FOLLY_HYACINTH, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.RED_PALULU, ModBlocks.POTTED_RED_PALULU, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.FOLLY_PALULU, ModBlocks.POTTED_FOLLY_PALULU, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.RED_AMARANTHUS, ModBlocks.POTTED_RED_AMARANTHUS, BlockStateModelGenerator.TintType.NOT_TINTED);
        blockStateModelGenerator.registerFlowerPotPlant(ModBlocks.FOLLY_AMARANTHUS, ModBlocks.POTTED_FOLLY_AMARANTHUS, BlockStateModelGenerator.TintType.NOT_TINTED);

        blockStateModelGenerator.registerDoubleBlock(ModBlocks.GOLD_ROSE_BUSH, BlockStateModelGenerator.TintType.NOT_TINTED);

        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.GOLDEN_DIRT);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.GOLDEN_SAND);

        blockStateModelGenerator.registerLog(ModBlocks.GOLDEN_LOG).log(ModBlocks.GOLDEN_LOG).wood(ModBlocks.GOLDEN_WOOD);
        blockStateModelGenerator.registerLog(ModBlocks.STRIPPED_GOLDEN_LOG).log(ModBlocks.STRIPPED_GOLDEN_LOG).wood(ModBlocks.STRIPPED_GOLDEN_WOOD);
        blockStateModelGenerator.registerSingleton(ModBlocks.GOLDEN_LEAVES, TexturedModel.LEAVES);

        registerBlockModelsWithStairsSlabWall(blockStateModelGenerator, "GOLDEN_BRICKS");
        registerBlockModelsWithStairsSlabWall(blockStateModelGenerator, "GOLD_BRICKS");
        registerBlockModelsWithStairsSlabWall(blockStateModelGenerator, "COBBLED_GOLD");
        registerBlockModelsWithStairsSlabWall(blockStateModelGenerator, "CUT_GOLD");
        registerBlockModelsWithStairsSlabWall(blockStateModelGenerator, "GOLD_LARGE_BRICKS");
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.CRUMBLED_GOLD);
        blockStateModelGenerator.registerSingleton(ModBlocks.CHISELED_GOLD, TexturedModel.CUBE_COLUMN);
        blockStateModelGenerator.registerSingleton(ModBlocks.CHISELED_GOLD_BRICKS, TexturedModel.CUBE_COLUMN);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.ORNED_GOLD);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.CONNECTED_GOLD);
        blockStateModelGenerator.registerSingleton(ModBlocks.SHAPED_GOLD, TexturedModel.CUBE_BOTTOM_TOP);
        blockStateModelGenerator.registerSingleton(ModBlocks.ENGRAVED_GOLD, TexturedModel.CUBE_COLUMN);
        blockStateModelGenerator.registerSingleton(ModBlocks.SCULPTED_GOLD, TexturedModel.CUBE_COLUMN);
        blockStateModelGenerator.registerItemModel(ModItems.GOLD_CHAIN);
        blockStateModelGenerator.registerAxisRotated(ModBlocks.GOLD_CHAIN, ModelIds.getBlockModelId(ModBlocks.GOLD_CHAIN));
        blockStateModelGenerator.registerLantern(ModBlocks.GOLD_LANTERN);
        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.CROWN_BLOCK);

        Identifier armedModel = TexturedModel.CUBE_ALL.upload(ModBlocks.JAW_TRAP_BLOCK, blockStateModelGenerator.modelCollector);
        Identifier disarmedModel = blockStateModelGenerator.createSubModel(ModBlocks.JAW_TRAP_BLOCK, "_disarmed", Models.CUBE_ALL, TextureMap::all);
        blockStateModelGenerator.blockStateCollector.accept(VariantsBlockStateSupplier.create(ModBlocks.JAW_TRAP_BLOCK)
                .coordinate(BlockStateModelGenerator.createBooleanModelMap(JawTrapBlock.ARMED, armedModel, disarmedModel)));

        blockStateModelGenerator.registerParented(ModBlocks.GOLDEN_BRICKS, ModBlocks.INFESTED_GOLDEN_BRICKS);
        blockStateModelGenerator.registerParented(ModBlocks.GOLD_BRICKS, ModBlocks.INFESTED_GOLD_BRICKS);
        blockStateModelGenerator.registerParented(ModBlocks.COBBLED_GOLD, ModBlocks.INFESTED_COBBLED_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.CUT_GOLD, ModBlocks.INFESTED_CUT_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.GOLD_LARGE_BRICKS, ModBlocks.INFESTED_GOLD_LARGE_BRICKS);
        blockStateModelGenerator.registerParented(ModBlocks.CRUMBLED_GOLD, ModBlocks.INFESTED_CRUMBLED_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.CHISELED_GOLD, ModBlocks.INFESTED_CHISELED_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.CHISELED_GOLD_BRICKS, ModBlocks.INFESTED_CHISELED_GOLD_BRICKS);
        blockStateModelGenerator.registerParented(ModBlocks.SHAPED_GOLD, ModBlocks.INFESTED_SHAPED_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.ENGRAVED_GOLD, ModBlocks.INFESTED_ENGRAVED_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.SCULPTED_GOLD, ModBlocks.INFESTED_SCULPTED_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.ORNED_GOLD, ModBlocks.INFESTED_ORNED_GOLD);
        blockStateModelGenerator.registerParented(ModBlocks.CONNECTED_GOLD, ModBlocks.INFESTED_CONNECTED_GOLD);


        BlockStateModelGenerator.BlockTexturePool goldPool = blockStateModelGenerator.registerCubeAllModelTexturePool(Blocks.GOLD_BLOCK);
        goldPool.stairs(ModBlocks.GOLD_STAIRS);
        goldPool.slab(ModBlocks.GOLD_SLAB);
        goldPool.button(ModBlocks.GOLD_BUTTON);
        goldPool.fence(ModBlocks.GOLD_FENCE);
        goldPool.fenceGate(ModBlocks.GOLD_FENCE_GATE);
        goldPool.wall(ModBlocks.GOLD_WALL);

        BlockStateModelGenerator.BlockTexturePool lapisPool = blockStateModelGenerator.registerCubeAllModelTexturePool(Blocks.LAPIS_BLOCK);
        lapisPool.stairs(ModBlocks.LAPIS_STAIRS);
        lapisPool.slab(ModBlocks.LAPIS_SLAB);
        lapisPool.button(ModBlocks.LAPIS_BUTTON);
        lapisPool.fence(ModBlocks.LAPIS_FENCE);
        lapisPool.fenceGate(ModBlocks.LAPIS_FENCE_GATE);
        lapisPool.wall(ModBlocks.LAPIS_WALL);

        BlockStateModelGenerator.BlockTexturePool goldenWoodPool = blockStateModelGenerator.registerCubeAllModelTexturePool(ModBlocks.GOLDEN_PLANKS);
        goldenWoodPool.stairs(ModBlocks.GOLDEN_STAIRS);
        goldenWoodPool.slab(ModBlocks.GOLDEN_SLAB);
        goldenWoodPool.fence(ModBlocks.GOLDEN_FENCE);
        goldenWoodPool.fenceGate(ModBlocks.GOLDEN_FENCE_GATE);

        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.DIRT_PILE);

        registerGoldPiles(blockStateModelGenerator);

        blockStateModelGenerator.registerNorthDefaultHorizontalRotation(ModBlocks.CHAIR);

        blockStateModelGenerator.registerSimpleCubeAll(ModBlocks.GROWTH_CHAMBER);

        blockStateModelGenerator.registerBeehive(ModBlocks.AMETHYST_BEE_HIVE, TextureMap::sideFrontEnd);

        // Particle-only model, like vanilla's block/skull.json (the renderer draws the head itself)
        Model skullModel = new Model(Optional.empty(), Optional.empty(), TextureKey.PARTICLE);
        Identifier trappedSkullModelId = skullModel.upload(
                Identifier.of(GoldenScarabMod.MOD_ID, "block/trapped_skull"),
                new TextureMap().put(TextureKey.PARTICLE, Identifier.of("block/soul_sand")),
                blockStateModelGenerator.modelCollector);

        blockStateModelGenerator.blockStateCollector.accept(createSingletonBlockState(ModBlocks.TRAPPED_SKELETON_SKULL, trappedSkullModelId));
        blockStateModelGenerator.blockStateCollector.accept(createSingletonBlockState(ModBlocks.TRAPPED_SKELETON_WALL_SKULL, trappedSkullModelId));
        blockStateModelGenerator.blockStateCollector.accept(createSingletonBlockState(ModBlocks.TRAPPED_ZOMBIE_HEAD, trappedSkullModelId));
        blockStateModelGenerator.blockStateCollector.accept(createSingletonBlockState(ModBlocks.TRAPPED_ZOMBIE_WALL_HEAD, trappedSkullModelId));

        blockStateModelGenerator.registerParentedItemModel(ModBlocks.TRAPPED_SKELETON_SKULL, Identifier.of("item/template_skull"));
        blockStateModelGenerator.registerParentedItemModel(ModBlocks.TRAPPED_ZOMBIE_HEAD, Identifier.of("item/template_skull"));
    }
    public void registerBlockModelsWithStairsSlabWall(BlockStateModelGenerator blockStateModelGenerator, String inputName) {
        String singularName = inputName.endsWith("S") ? inputName.substring(0, inputName.length() - 1) : inputName;

        Block inputBlock = getBlockByName(inputName);

        // Register the cube all model texture pool for the input block
        BlockStateModelGenerator.BlockTexturePool texturePool = blockStateModelGenerator.registerCubeAllModelTexturePool(inputBlock);

        // Register stairs, slab, and wall models
        texturePool.stairs(getBlockByName(singularName + "_STAIRS"));
        texturePool.slab(getBlockByName(singularName + "_SLAB"));
        texturePool.wall(getBlockByName(singularName + "_WALL"));
    }

    private void registerGoldPiles(BlockStateModelGenerator blockStateModelGenerator) {
        TextureMap textureMap = TextureMap.all(ModBlocks.GOLD_PILE);
        Identifier identifier = Models.CUBE_ALL.upload(ModBlocks.GOLD_PILE_BLOCK, textureMap, blockStateModelGenerator.modelCollector);
        blockStateModelGenerator.blockStateCollector
                .accept(
                        VariantsBlockStateSupplier.create(ModBlocks.GOLD_PILE)
                                .coordinate(
                                        BlockStateVariantMap.create(Properties.LAYERS)
                                                .register(
                                                        height -> BlockStateVariant.create()
                                                                .put(VariantSettings.MODEL, height < 8 ? ModelIds.getBlockSubModelId(ModBlocks.GOLD_PILE, "_height" + height * 2) : identifier)
                                                )
                                )
                );
        blockStateModelGenerator.registerParentedItemModel(ModBlocks.GOLD_PILE, ModelIds.getBlockSubModelId(ModBlocks.GOLD_PILE, "_height2"));
        blockStateModelGenerator.blockStateCollector.accept(createSingletonBlockState(ModBlocks.GOLD_PILE_BLOCK, identifier));
    }

    private Block getBlockByName(String name) {
        // Return the corresponding block from ModBlocks using reflection or a mapping strategy
        try {
            Field field = ModBlocks.class.getField(name);
            return (Block) field.get(null);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new RuntimeException("Block not found: " + name, e);
        }
    }

    @Override
    public void generateItemModels(ItemModelGenerator itemModelGenerator) {
        itemModelGenerator.register(ModItems.PINK_GARNET, Models.GENERATED);
        itemModelGenerator.register(ModItems.RAW_PINK_GARNET, Models.GENERATED);

        itemModelGenerator.register(ModItems.CAULIFLOWER, Models.GENERATED);
        itemModelGenerator.register(ModItems.LOCUST_GOLD, Models.GENERATED);
        itemModelGenerator.register(ModItems.LOCUST_DREAM, Models.GENERATED);
        itemModelGenerator.register(ModItems.LOCUST_GRASSHOPPER, Models.GENERATED);
        itemModelGenerator.register(ModItems.LOCUST_RED, Models.GENERATED);
        itemModelGenerator.register(ModItems.GRILLED_LOCUST, Models.GENERATED);

        itemModelGenerator.register(ModItems.GOLDEN_GLOW_BERRIES, Models.GENERATED);
        itemModelGenerator.register(ModItems.GOLDEN_SWEET_BERRIES, Models.GENERATED);
        itemModelGenerator.register(ModItems.GOLDEN_SPIDER_EYE, Models.GENERATED);

        itemModelGenerator.register(ModItems.BUG_JAR, Models.GENERATED);
        itemModelGenerator.register(ModItems.CURSED_JAR, Models.GENERATED);
        itemModelGenerator.register(ModItems.BAMBOO_TRAP, Models.GENERATED);
        itemModelGenerator.register(ModItems.CHITIN, Models.GENERATED);
        itemModelGenerator.register(ModItems.DART, Models.GENERATED);
        itemModelGenerator.register(ModItems.DART_SHOOTER, Models.GENERATED);

//        itemModelGenerator.register(ModItems.MOTH_ITEM, Models.GENERATED);

        itemModelGenerator.register(ModItems.ZAMPONA, Models.GENERATED);
        itemModelGenerator.register(ModItems.BUG_NET, Models.GENERATED);
        itemModelGenerator.register(ModItems.LORD_OF_THE_FLIES_STAFF, Models.HANDHELD);
        itemModelGenerator.register(ModItems.LIGHT_STAFF, Models.HANDHELD);
        itemModelGenerator.register(ModItems.GOLDEN_SWORDS_STAFF, Models.HANDHELD);
        itemModelGenerator.register(ModItems.FIRE_RING_STAFF, Models.HANDHELD);
        // itemModelGenerator.register(ModItems.CHISEL, Models.GENERATED);
        itemModelGenerator.register(ModItems.STARLIGHT_ASHES, Models.GENERATED);


        itemModelGenerator.register(ModItems.PINK_GARNET_HAMMER, Models.HANDHELD);

        itemModelGenerator.registerArmor(((ArmorItem) ModItems.PINK_GARNET_HELMET));
        itemModelGenerator.registerArmor(((ArmorItem) ModItems.PINK_GARNET_CHESTPLATE));
        itemModelGenerator.registerArmor(((ArmorItem) ModItems.PINK_GARNET_LEGGINGS));
        itemModelGenerator.registerArmor(((ArmorItem) ModItems.PINK_GARNET_BOOTS));

        itemModelGenerator.register(ModItems.PINK_GARNET_HORSE_ARMOR, Models.GENERATED);
        itemModelGenerator.register(ModItems.KAUPEN_SMITHING_TEMPLATE, Models.GENERATED);

        itemModelGenerator.register(ModItems.BAR_BRAWL_MUSIC_DISC, Models.GENERATED);

        itemModelGenerator.register(ModItems.MANTIS_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.BEETLE_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.SPIDERLING_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.SCORPION_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

      itemModelGenerator.register(ModItems.MOTH_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.LOCUST_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.LARVAE_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLDEN_SILVERFISH_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.AMETHYST_BEE_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.BOOKSKITO_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.ANT_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLD_CARVER_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLD_PANNER_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLD_CHANNELER_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLD_BREEDER_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLD_STALKER_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLD_STATUE_SPAWN_EGG,
                new Model(Optional.of(Identifier.of("item/template_spawn_egg")), Optional.empty()));

        itemModelGenerator.register(ModItems.GOLDEN_NEEDLE, Models.HANDHELD);
        itemModelGenerator.register(ModItems.GOLDEN_CHAKRAM, Models.HANDHELD);
        itemModelGenerator.register(ModItems.WOODEN_MACUAHUITL, Models.HANDHELD);
        itemModelGenerator.register(ModItems.GOLDEN_MACUAHUITL, Models.HANDHELD);
        itemModelGenerator.register(ModItems.GOLDEN_KNIFE, Models.HANDHELD);

        itemModelGenerator.register(ModItems.MINI_SUN, Models.GENERATED);
    }
}