package net.follis.goldenscarabmod.block;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.custom.*;
import net.follis.goldenscarabmod.decree.DecreeType;
import net.follis.goldenscarabmod.decree.DecreeTypes;
import net.follis.goldenscarabmod.item.custom.DecreeItem;
import net.follis.goldenscarabmod.sound.ModSounds;
import net.follis.goldenscarabmod.world.tree.ModSaplingGenerators;
import net.minecraft.block.*;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.ColorCode;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;

import java.util.ArrayList;
import java.util.List;

public class ModBlocks {
    public static final Block PINK_GARNET_BLOCK = registerBlock("pink_garnet_block",
            new Block(AbstractBlock.Settings.create().strength(4f)
                    .requiresTool().sounds(BlockSoundGroup.AMETHYST_BLOCK)));
    public static final Block RAW_PINK_GARNET_BLOCK = registerBlock("raw_pink_garnet_block",
            new Block(AbstractBlock.Settings.create().strength(3f)
                    .requiresTool()));

    public static final Block PINK_GARNET_ORE = registerBlock("pink_garnet_ore",
            new ExperienceDroppingBlock(UniformIntProvider.create(2, 5),
                    AbstractBlock.Settings.create().strength(3f).requiresTool()));
    public static final Block PINK_GARNET_DEEPSLATE_ORE = registerBlock("pink_garnet_deepslate_ore",
            new ExperienceDroppingBlock(UniformIntProvider.create(3, 6),
                    AbstractBlock.Settings.create().strength(4f).requiresTool().sounds(BlockSoundGroup.DEEPSLATE)));

    public static final Block PINK_GARNET_END_ORE = registerBlock("pink_garnet_end_ore",
            new ExperienceDroppingBlock(UniformIntProvider.create(4, 8),
                    AbstractBlock.Settings.create().strength(7f).requiresTool()));
    public static final Block PINK_GARNET_NETHER_ORE = registerBlock("pink_garnet_nether_ore",
            new ExperienceDroppingBlock(UniformIntProvider.create(1, 5),
                    AbstractBlock.Settings.create().strength(3f).requiresTool()));

    public static final Block MAGIC_BLOCK = registerBlock("magic_block",
            new MagicBlock(AbstractBlock.Settings.create().strength(1f).requiresTool().sounds(ModSounds.MAGIC_BLOCK_SOUNDS)));

    public static final Block PINK_GARNET_STAIRS = registerBlock("pink_garnet_stairs",
            new StairsBlock(ModBlocks.PINK_GARNET_BLOCK.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block PINK_GARNET_SLAB = registerBlock("pink_garnet_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    public static final Block PINK_GARNET_BUTTON = registerBlock("pink_garnet_button",
            new ButtonBlock(BlockSetType.IRON, 2, AbstractBlock.Settings.create().strength(2f).requiresTool().noCollision()));
    public static final Block PINK_GARNET_PRESSURE_PLATE = registerBlock("pink_garnet_pressure_plate",
            new PressurePlateBlock(BlockSetType.IRON, AbstractBlock.Settings.create().strength(2f).requiresTool()));

    public static final Block PINK_GARNET_FENCE = registerBlock("pink_garnet_fence",
            new FenceBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block PINK_GARNET_FENCE_GATE = registerBlock("pink_garnet_fence_gate",
            new FenceGateBlock(WoodType.ACACIA, AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block PINK_GARNET_WALL = registerBlock("pink_garnet_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    public static final Block PINK_GARNET_DOOR = registerBlock("pink_garnet_door",
            new DoorBlock(BlockSetType.IRON, AbstractBlock.Settings.create().strength(2f).requiresTool().nonOpaque()));
    public static final Block PINK_GARNET_TRAPDOOR = registerBlock("pink_garnet_trapdoor",
            new TrapdoorBlock(BlockSetType.IRON, AbstractBlock.Settings.create().strength(2f).requiresTool().nonOpaque()));

    public static final Block PINK_GARNET_LAMP = registerBlock("pink_garnet_lamp",
            new PinkGarnetLampBlock(AbstractBlock.Settings.create()
                    .strength(1f).requiresTool().luminance(state -> state.get(PinkGarnetLampBlock.CLICKED) ? 15 : 0)));

    public static final Block CAULIFLOWER_CROP = registerBlockWithoutBlockItem("cauliflower_crop",
            new CauliflowerCropBlock(AbstractBlock.Settings.create().noCollision()
                    .ticksRandomly().breakInstantly().sounds(BlockSoundGroup.CROP).pistonBehavior(PistonBehavior.DESTROY).mapColor(MapColor.DARK_GREEN)));

    public static final Block GOLDEN_CARAT_CROP = registerBlockWithoutBlockItem("golden_carat_crop",
            new GoldenCaratCropBlock(AbstractBlock.Settings.create().noCollision()
                    .ticksRandomly().breakInstantly().sounds(BlockSoundGroup.CROP).pistonBehavior(PistonBehavior.DESTROY).mapColor(MapColor.DARK_GREEN)));

    public static final Block HONEY_BERRY_BUSH = registerBlockWithoutBlockItem("honey_berry_bush",
            new HoneyBerryBushBlock(AbstractBlock.Settings.copy(Blocks.SWEET_BERRY_BUSH)));

    public static final Block CRYSTAL_MUSHROOM = registerBlock("crystal_mushroom",
            new MushroomPlantBlock(TreeConfiguredFeatures.HUGE_BROWN_MUSHROOM, AbstractBlock.Settings.create().mapColor(MapColor.PURPLE).noCollision().ticksRandomly().breakInstantly().sounds(BlockSoundGroup.GRASS).luminance((state) -> 1).postProcess(Blocks::always).pistonBehavior(PistonBehavior.DESTROY)));


    // The Goldening

    public static final Block GOLDEN_DIRT = registerBlock("golden_dirt",
            new Block(AbstractBlock.Settings.copy(Blocks.DIRT)));
    public static final Block GOLDEN_SAND = registerBlock("golden_sand",
            new ColoredFallingBlock(new ColorCode(14406560),AbstractBlock.Settings.copy(Blocks.SAND)));

    public static final Block GOLDEN_LEAVES = registerBlock("golden_leaves",
            new GoldenLeavesBlock(AbstractBlock.Settings.copy(Blocks.CHERRY_LEAVES)));

    public static final Block GOLDEN_LOG = registerBlock("golden_log",
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.OAK_LOG)));
    public static final Block GOLDEN_WOOD = registerBlock("golden_wood",
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.OAK_WOOD)));
    public static final Block STRIPPED_GOLDEN_LOG = registerBlock("stripped_golden_log",
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.STRIPPED_OAK_LOG)));
    public static final Block STRIPPED_GOLDEN_WOOD = registerBlock("stripped_golden_wood",
            new PillarBlock(AbstractBlock.Settings.copy(Blocks.STRIPPED_OAK_WOOD)));

    // GOLDEN WOOD
    public static final Block GOLDEN_PLANKS = registerBlock("golden_planks",
            new Block(AbstractBlock.Settings.copy(Blocks.OAK_PLANKS)));
    public static final Block GOLDEN_STAIRS = registerBlock("golden_stairs",
            new StairsBlock(ModBlocks.GOLDEN_PLANKS.getDefaultState(), AbstractBlock.Settings.create().strength(2f)));
    public static final Block GOLDEN_SLAB = registerBlock("golden_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f)));
    public static final Block GOLDEN_FENCE = registerBlock("golden_fence",
            new FenceBlock(AbstractBlock.Settings.create().strength(2f)));
    public static final Block GOLDEN_FENCE_GATE = registerBlock("golden_fence_gate",
            new FenceGateBlock(WoodType.ACACIA, AbstractBlock.Settings.create().strength(2f)));

    //GOLD
    public static final Block GOLD_STAIRS = registerBlock("gold_stairs",
            new StairsBlock(Blocks.GOLD_BLOCK.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_SLAB = registerBlock("gold_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_BUTTON = registerBlock("gold_button",
            new ButtonBlock(BlockSetType.IRON, 2, AbstractBlock.Settings.create().strength(2f).requiresTool().noCollision()));
    public static final Block GOLD_FENCE = registerBlock("gold_fence",
            new FenceBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_FENCE_GATE = registerBlock("gold_fence_gate",
            new FenceGateBlock(WoodType.ACACIA, AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_WALL = registerBlock("gold_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    //LAPIS
    public static final Block LAPIS_STAIRS = registerBlock("lapis_stairs",
            new StairsBlock(Blocks.LAPIS_BLOCK.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block LAPIS_SLAB = registerBlock("lapis_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block LAPIS_BUTTON = registerBlock("lapis_button",
            new ButtonBlock(BlockSetType.IRON, 100, AbstractBlock.Settings.create().strength(2f).requiresTool().noCollision()));
    public static final Block LAPIS_FENCE = registerBlock("lapis_fence",
            new FenceBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block LAPIS_FENCE_GATE = registerBlock("lapis_fence_gate",
            new FenceGateBlock(WoodType.ACACIA, AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block LAPIS_WALL = registerBlock("lapis_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    // GOLDEN BRICKS
    public static final Block GOLDEN_BRICKS = registerBlock("golden_bricks",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).strength(4).requiresTool()));
    public static final Block GOLDEN_BRICK_STAIRS = registerBlock("golden_brick_stairs",
            new StairsBlock(ModBlocks.GOLDEN_BRICKS.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLDEN_BRICK_SLAB = registerBlock("golden_brick_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLDEN_BRICK_WALL = registerBlock("golden_brick_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    // GOLD BRICKS
    public static final Block GOLD_BRICKS = registerBlock("gold_bricks",
            new Block(AbstractBlock.Settings.copy(Blocks.BRICKS).strength(4).requiresTool()));
    public static final Block GOLD_BRICK_STAIRS = registerBlock("gold_brick_stairs",
            new StairsBlock(ModBlocks.GOLD_BRICKS.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_BRICK_SLAB = registerBlock("gold_brick_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_BRICK_WALL = registerBlock("gold_brick_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    // COBBLED GOLD
    public static final Block COBBLED_GOLD = registerBlock("cobbled_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.COBBLESTONE).strength(4).requiresTool()));
    public static final Block COBBLED_GOLD_STAIRS = registerBlock("cobbled_gold_stairs",
            new StairsBlock(ModBlocks.COBBLED_GOLD.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block COBBLED_GOLD_SLAB = registerBlock("cobbled_gold_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block COBBLED_GOLD_WALL = registerBlock("cobbled_gold_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    // CUT GOLD
    public static final Block CUT_GOLD = registerBlock("cut_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.CUT_COPPER).strength(4).requiresTool()));
    public static final Block CUT_GOLD_STAIRS = registerBlock("cut_gold_stairs",
            new StairsBlock(ModBlocks.CUT_GOLD.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block CUT_GOLD_SLAB = registerBlock("cut_gold_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block CUT_GOLD_WALL = registerBlock("cut_gold_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    // GOLD LARGE BRICKS
    public static final Block GOLD_LARGE_BRICKS = registerBlock("gold_large_bricks",
            new Block(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).strength(4).requiresTool()));
    public static final Block GOLD_LARGE_BRICK_STAIRS = registerBlock("gold_large_brick_stairs",
            new StairsBlock(ModBlocks.GOLD_LARGE_BRICKS.getDefaultState(),
                    AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_LARGE_BRICK_SLAB = registerBlock("gold_large_brick_slab",
            new SlabBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));
    public static final Block GOLD_LARGE_BRICK_WALL = registerBlock("gold_large_brick_wall",
            new WallBlock(AbstractBlock.Settings.create().strength(2f).requiresTool()));

    //GOLD MISC
    public static final Block CRUMBLED_GOLD = registerBlock("crumbled_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.COBBLED_DEEPSLATE).strength(4).requiresTool()));
    public static final Block CHISELED_GOLD = registerBlock("chiseled_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF).strength(4).requiresTool()));
    public static final Block CHISELED_GOLD_BRICKS = registerBlock("chiseled_gold_bricks",
            new Block(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF_BRICKS).strength(4).requiresTool()));
    public static final Block ORNED_GOLD = registerBlock("orned_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF_BRICKS).strength(4).requiresTool()));
    public static final Block CONNECTED_GOLD = registerBlock("connected_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.CHISELED_TUFF_BRICKS).strength(4).requiresTool()));

    public static final Block SHAPED_GOLD = registerBlock("shaped_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.SANDSTONE).strength(4).requiresTool()));
    public static final Block ENGRAVED_GOLD = registerBlock("engraved_gold",
            new EngravedGoldBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_SANDSTONE).strength(4).requiresTool()));
    public static final Block SCULPTED_GOLD = registerBlock("sculpted_gold",
            new Block(AbstractBlock.Settings.copy(Blocks.CUT_SANDSTONE).strength(4).requiresTool()));
    public static final Block GOLD_CHAIN = registerBlockWithoutBlockItem("gold_chain",
            new ChainBlock(AbstractBlock.Settings.copy(Blocks.CHAIN).nonOpaque()));
    public static final Block GOLD_LANTERN = registerBlock("gold_lantern",
            new LanternBlock(AbstractBlock.Settings.copy(Blocks.LANTERN)));

    public static final Block GOLD_PILE = registerBlock("gold_pile",
            new GoldPileBlock(AbstractBlock.Settings.create().mapColor(MapColor.YELLOW).notSolid().sounds(ModSounds.GOLD_PILE_SOUNDS)
                    .strength(0.1F).blockVision((state, world, pos) ->
                            state.get(GoldPileBlock.LAYERS) >= 8).pistonBehavior(PistonBehavior.DESTROY)
            )
    );
    public static final Block GOLD_PILE_BLOCK = registerBlock("gold_pile_block",
            new Block(AbstractBlock.Settings.create().mapColor(MapColor.YELLOW).strength(0.2F).sounds(ModSounds.GOLD_PILE_SOUNDS))
    );

    //Golden Infested Blocks
    public static final Block INFESTED_GOLDEN_BRICKS = registerBlock("infested_golden_bricks",
            new InfestedGoldenBlocks(GOLDEN_BRICKS, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_GOLD_BRICKS = registerBlock("infested_gold_bricks",
            new InfestedGoldenBlocks(GOLD_BRICKS, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_COBBLED_GOLD = registerBlock("infested_cobbled_gold",
            new InfestedGoldenBlocks(COBBLED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_CUT_GOLD = registerBlock("infested_cut_gold",
            new InfestedGoldenBlocks(CUT_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_GOLD_LARGE_BRICKS = registerBlock("infested_gold_large_bricks",
            new InfestedGoldenBlocks(GOLD_LARGE_BRICKS, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_CRUMBLED_GOLD = registerBlock("infested_crumbled_gold",
            new InfestedGoldenBlocks(CRUMBLED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_CHISELED_GOLD = registerBlock("infested_chiseled_gold",
            new InfestedGoldenBlocks(CHISELED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_CHISELED_GOLD_BRICKS = registerBlock("infested_chiseled_gold_bricks",
            new InfestedGoldenBlocks(CHISELED_GOLD_BRICKS, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_SHAPED_GOLD = registerBlock("infested_shaped_gold",
            new InfestedGoldenBlocks(SHAPED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_ENGRAVED_GOLD = registerBlock("infested_engraved_gold",
            new InfestedGoldenBlocks(ENGRAVED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_SCULPTED_GOLD = registerBlock("infested_sculpted_gold",
            new InfestedGoldenBlocks(SCULPTED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_ORNED_GOLD = registerBlock("infested_orned_gold",
            new InfestedGoldenBlocks(ORNED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));
    public static final Block INFESTED_CONNECTED_GOLD = registerBlock("infested_connected_gold",
            new InfestedGoldenBlocks(CONNECTED_GOLD, AbstractBlock.Settings.create().mapColor(MapColor.GOLD)));

    // Nature
    public static final Block GOLDEN_SAPLING = registerBlock("golden_sapling",
            new ModSaplingBlock(ModSaplingGenerators.GOLDEN_TREE, AbstractBlock.Settings.copy(Blocks.OAK_SAPLING), ModBlocks.GOLDEN_DIRT));
    public static final Block POTTED_GOLDEN_SAPLING = registerBlockWithoutBlockItem("potted_golden_sapling",
            new FlowerPotBlock(GOLDEN_SAPLING, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM)));

    public static final Block YELLOW_MARIGOLD = registerBlock("yellow_marigold",
            new FlowerBlock(StatusEffects.ABSORPTION, 100, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_YELLOW_MARIGOLD = registerBlockWithoutBlockItem("potted_yellow_marigold",
            new FlowerPotBlock(YELLOW_MARIGOLD, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));
    public static final Block AURORA_FIRE_MARIGOLD = registerBlock("aurora_fire_marigold",
            new FlowerBlock(StatusEffects.FIRE_RESISTANCE, 200, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_AURORA_FIRE_MARIGOLD = registerBlockWithoutBlockItem("potted_aurora_fire_marigold",
            new FlowerPotBlock(AURORA_FIRE_MARIGOLD, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));
    public static final Block BLUE_MARIGOLD = registerBlock("blue_marigold",
            new FlowerBlock(StatusEffects.WATER_BREATHING, 200, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_BLUE_MARIGOLD = registerBlockWithoutBlockItem("potted_blue_marigold",
            new FlowerPotBlock(BLUE_MARIGOLD, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block FOLLY_DIANTHUS = registerBlock("folly_dianthus",
            new FlowerBlock(StatusEffects.INSTANT_HEALTH, 20, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_FOLLY_DIANTHUS = registerBlockWithoutBlockItem("potted_folly_dianthus",
            new FlowerPotBlock(FOLLY_DIANTHUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));
    public static final Block PINK_DIANTHUS = registerBlock("pink_dianthus",
            new FlowerBlock(StatusEffects.REGENERATION, 100, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_PINK_DIANTHUS = registerBlockWithoutBlockItem("potted_pink_dianthus",
            new FlowerPotBlock(PINK_DIANTHUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block GOLD_ROSE_BUSH = registerBlock("gold_rose_bush",
            new TallFlowerBlock(AbstractBlock.Settings.copy(Blocks.ROSE_BUSH)));

    public static final Block MAUVE_CROCUS = registerBlock("mauve_crocus",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_MAUVE_CROCUS = registerBlockWithoutBlockItem("potted_mauve_crocus",
            new FlowerPotBlock(MAUVE_CROCUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block HOOKERS_LIPS = registerBlock("hookers_lips",
            new FlowerBlock(StatusEffects.NIGHT_VISION, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_HOOKERS_LIPS = registerBlockWithoutBlockItem("potted_hookers_lips",
            new FlowerPotBlock(HOOKERS_LIPS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block PURPLE_HYACINTH = registerBlock("purple_hyacinth",
            new FlowerBlock(StatusEffects.RESISTANCE, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_PURPLE_HYACINTH = registerBlockWithoutBlockItem("potted_purple_hyacinth",
            new FlowerPotBlock(PURPLE_HYACINTH, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block PINK_GLADIOLUS = registerBlock("pink_gladiolus",
            new FlowerBlock(StatusEffects.ABSORPTION, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_PINK_GLADIOLUS = registerBlockWithoutBlockItem("potted_pink_gladiolus",
            new FlowerPotBlock(PINK_GLADIOLUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block FOLLY_CROCUS = registerBlock("folly_crocus",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_FOLLY_CROCUS = registerBlockWithoutBlockItem("potted_folly_crocus",
            new FlowerPotBlock(FOLLY_CROCUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block FOLLY_GLADIOLUS = registerBlock("folly_gladiolus",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_FOLLY_GLADIOLUS = registerBlockWithoutBlockItem("potted_folly_gladiolus",
            new FlowerPotBlock(FOLLY_GLADIOLUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block FOLLY_HYACINTH = registerBlock("folly_hyacinth",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_FOLLY_HYACINTH = registerBlockWithoutBlockItem("potted_folly_hyacinth",
            new FlowerPotBlock(FOLLY_HYACINTH, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));
    public static final Block RED_PALULU = registerBlock("red_palulu",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_RED_PALULU = registerBlockWithoutBlockItem("potted_red_palulu",
            new FlowerPotBlock(RED_PALULU, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block FOLLY_PALULU = registerBlock("folly_palulu",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_FOLLY_PALULU = registerBlockWithoutBlockItem("potted_folly_palulu",
            new FlowerPotBlock(FOLLY_PALULU, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block RED_AMARANTHUS = registerBlock("red_amaranthus",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_RED_AMARANTHUS = registerBlockWithoutBlockItem("potted_red_amaranthus",
            new FlowerPotBlock(RED_AMARANTHUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    public static final Block FOLLY_AMARANTHUS = registerBlock("folly_amaranthus",
            new FlowerBlock(StatusEffects.SPEED, 5, AbstractBlock.Settings.copy(Blocks.ALLIUM).nonOpaque().noCollision()));
    public static final Block POTTED_FOLLY_AMARANTHUS = registerBlockWithoutBlockItem("potted_folly_amaranthus",
            new FlowerPotBlock(FOLLY_AMARANTHUS, AbstractBlock.Settings.copy(Blocks.POTTED_ALLIUM).nonOpaque()));

    // Furnitures
    public static final Block CHAIR = registerBlock("chair",
            new ChairBlock(AbstractBlock.Settings.create().nonOpaque()));

    public static final Block GOLDEN_PEDESTAL = registerBlock("golden_pedestal",
            new GoldenPedestalBlock(AbstractBlock.Settings.create().nonOpaque().strength(3f).requiresTool()));

    public static final Block GOLDEN_HOTEL = registerBlock("golden_hotel",
            new GoldenHotelBlock(AbstractBlock.Settings.create().nonOpaque().strength(3f).requiresTool()));

    public static final Block GOLD_PRESS = registerBlock("gold_press",
            new GoldPressBlock(AbstractBlock.Settings.create().nonOpaque().strength(3f).requiresTool()));

    public static final Block RITUAL_DRUM = registerBlock("ritual_drum",
            new RitualDrumBlock(AbstractBlock.Settings.create().strength(2.0f).sounds(BlockSoundGroup.WOOD)));

    public static final Block SPECIMEN_JAR = Registry.register(Registries.BLOCK,
            Identifier.of(GoldenScarabMod.MOD_ID, "specimen_jar"),
            new SpecimenJarBlock(AbstractBlock.Settings.create()
                    .strength(0.3f).sounds(BlockSoundGroup.GLASS).nonOpaque()));

    public static final Block BUG_EGG = Registry.register(Registries.BLOCK,
            Identifier.of(GoldenScarabMod.MOD_ID, "bug_egg"),
            new BugEggBlock(AbstractBlock.Settings.create()
                    .strength(0.3f).sounds(BlockSoundGroup.SLIME).nonOpaque().noCollision()));

    //Colonies
    public static final Block ANT_COLONY_STUMP = registerBlock("ant_colony_stump",
            new AntColonyBlock(AntColonyType.STUMP, AbstractBlock.Settings.create().nonOpaque().strength(3f).requiresTool()));
    public static final Block ANT_COLONY_GOLDEN_STUMP = registerBlock("ant_colony_golden_stump",
            new AntColonyBlock(AntColonyType.GOLDEN_STUMP, AbstractBlock.Settings.create().nonOpaque().strength(3f).requiresTool()));

    public static final Block DIRT_PILE = registerBlock("dirt_pile",
            new Block(AbstractBlock.Settings.copy(Blocks.DIRT)));


    public static final Block GROWTH_CHAMBER = registerBlock("growth_chamber",
            new GrowthChamberBlock(AbstractBlock.Settings.create().strength(3f).requiresTool()));

    public static final Block AMETHYST_BEE_HIVE = registerBlock("amethyst_bee_hive",
            new AmethystBeeHiveBlock(AbstractBlock.Settings.create().strength(4f).requiresTool()));

    // Temple Components
    public static final Block GOLD_REPULSOR = registerBlock("gold_repulsor",
            new GoldRepulsorBlock(AbstractBlock.Settings.copy(Blocks.STONE).requiresTool()));

    public static final Block JAW_TRAP_BLOCK = registerBlock("jaw_trap_block",
            new JawTrapBlock(AbstractBlock.Settings.copy(Blocks.STONE).requiresTool()));

    public static final Block TRAPPED_SKELETON_SKULL = registerBlockWithoutBlockItem("trapped_skeleton_skull",
            new TrappedSkullBlock(SkullBlock.Type.SKELETON,
                    AbstractBlock.Settings.create().instrument(NoteBlockInstrument.SKELETON).strength(1.0F).pistonBehavior(PistonBehavior.DESTROY)));

    public static final Block TRAPPED_SKELETON_WALL_SKULL = registerBlockWithoutBlockItem("trapped_skeleton_wall_skull",
            new TrappedWallSkullBlock(SkullBlock.Type.SKELETON,
                    AbstractBlock.Settings.create().strength(1.0F).dropsLike(TRAPPED_SKELETON_SKULL).pistonBehavior(PistonBehavior.DESTROY)));

    public static final Block TRAPPED_ZOMBIE_HEAD = registerBlockWithoutBlockItem("trapped_zombie_head",
            new TrappedSkullBlock(SkullBlock.Type.ZOMBIE,
                    AbstractBlock.Settings.create().instrument(NoteBlockInstrument.ZOMBIE).strength(1.0F).pistonBehavior(PistonBehavior.DESTROY)));

    public static final Block TRAPPED_ZOMBIE_WALL_HEAD = registerBlockWithoutBlockItem("trapped_zombie_wall_head",
            new TrappedWallSkullBlock(SkullBlock.Type.ZOMBIE,
                    AbstractBlock.Settings.create().strength(1.0F).dropsLike(TRAPPED_ZOMBIE_HEAD).pistonBehavior(PistonBehavior.DESTROY)));

    public static final Block CROWN_BLOCK = registerBlock("crown_block",
            new CrownBlock(AbstractBlock.Settings.copy(Blocks.STONE).strength(-1.0F, 3600000.0F).dropsNothing().allowsSpawning(Blocks::never)));

// creeper and dragon follow the same pattern

    // KING'S DECREES: one flat plate block and one item per DecreeType (see DecreeTypes). The ids are decree_<type id>.
    public static final List<Block> DECREE_BLOCKS = registerDecreeBlocks();

    private static List<Block> registerDecreeBlocks() {
        List<Block> blocks = new ArrayList<>();
        for (DecreeType type : DecreeTypes.all()) {
            Identifier id = Identifier.of(GoldenScarabMod.MOD_ID, "decree_" + type.id());
            Block block = Registry.register(Registries.BLOCK, id, new DecreeBlock(AbstractBlock.Settings.create()
                    .noCollision().nonOpaque().strength(0.5F).sounds(BlockSoundGroup.METAL)
                    .pistonBehavior(PistonBehavior.DESTROY), type));
            Item item = Registry.register(Registries.ITEM, id, new DecreeItem(block, new Item.Settings(), type));
            type.bind(block, item);
            blocks.add(block);
        }
        return List.copyOf(blocks);
    }

    private static Block registerBlockWithoutBlockItem(String name, Block block) {
        return Registry.register(Registries.BLOCK, Identifier.of(GoldenScarabMod.MOD_ID, name), block);
    }

    private static Block registerBlock(String name, Block block) {
        registerBlockItem(name, block);
        return Registry.register(Registries.BLOCK, Identifier.of(GoldenScarabMod.MOD_ID, name), block);
    }

    private static void registerBlockItem(String name, Block block) {
        Registry.register(Registries.ITEM, Identifier.of(GoldenScarabMod.MOD_ID, name),
                new BlockItem(block, new Item.Settings()));
    }

    public static void registerModBlocks() {
        GoldenScarabMod.LOGGER.info("Registering Mod Blocks for " + GoldenScarabMod.MOD_ID);

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.BUILDING_BLOCKS).register(entries -> {
            entries.add(ModBlocks.PINK_GARNET_BLOCK);
            entries.add(ModBlocks.RAW_PINK_GARNET_BLOCK);
        });
    }
}