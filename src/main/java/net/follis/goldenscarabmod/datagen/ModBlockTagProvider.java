package net.follis.goldenscarabmod.datagen;

import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagProvider;
import net.follis.goldenscarabmod.block.ModBlocks;
import net.follis.goldenscarabmod.util.ModTags;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;

import java.util.concurrent.CompletableFuture;

public class ModBlockTagProvider extends FabricTagProvider.BlockTagProvider {
    public ModBlockTagProvider(FabricDataOutput output, CompletableFuture<RegistryWrapper.WrapperLookup> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    protected void configure(RegistryWrapper.WrapperLookup wrapperLookup) {
        getOrCreateTagBuilder(BlockTags.PICKAXE_MINEABLE)
                .add(ModBlocks.PINK_GARNET_BLOCK)
                .add(ModBlocks.RAW_PINK_GARNET_BLOCK)
                .add(ModBlocks.PINK_GARNET_ORE)
                .add(ModBlocks.PINK_GARNET_DEEPSLATE_ORE)
                .add(ModBlocks.MAGIC_BLOCK)
                .add(ModBlocks.GROWTH_CHAMBER)
                .add(ModBlocks.GOLDEN_PEDESTAL)
                .add(ModBlocks.GOLDEN_HOTEL)
                .add(ModBlocks.GOLD_REPULSOR)
                .add(ModBlocks.GOLD_PRESS)
                .add(ModBlocks.JAW_TRAP_BLOCK)
                .add(ModBlocks.AMETHYST_BEE_HIVE)

                .add(ModBlocks.GOLD_CHAIN)
                .add(ModBlocks.GOLD_LANTERN)

                .add(ModBlocks.LAPIS_STAIRS)
                .add(ModBlocks.LAPIS_SLAB)
                .add(ModBlocks.LAPIS_WALL)

                .add(ModBlocks.GOLD_STAIRS)
                .add(ModBlocks.GOLD_SLAB)
                .add(ModBlocks.GOLD_WALL)

                .add(ModBlocks.GOLDEN_BRICKS)
                .add(ModBlocks.GOLDEN_BRICK_STAIRS)
                .add(ModBlocks.GOLDEN_BRICK_SLAB)
                .add(ModBlocks.GOLDEN_BRICK_WALL)

                .add(ModBlocks.GOLD_BRICKS)
                .add(ModBlocks.GOLD_BRICK_STAIRS)
                .add(ModBlocks.GOLD_BRICK_SLAB)
                .add(ModBlocks.GOLD_BRICK_WALL)

                .add(ModBlocks.COBBLED_GOLD)
                .add(ModBlocks.COBBLED_GOLD_STAIRS)
                .add(ModBlocks.COBBLED_GOLD_SLAB)
                .add(ModBlocks.COBBLED_GOLD_WALL)

                .add(ModBlocks.CUT_GOLD)
                .add(ModBlocks.CUT_GOLD_STAIRS)
                .add(ModBlocks.CUT_GOLD_SLAB)
                .add(ModBlocks.CUT_GOLD_WALL)

                .add(ModBlocks.GOLD_LARGE_BRICKS)
                .add(ModBlocks.GOLD_LARGE_BRICK_STAIRS)
                .add(ModBlocks.GOLD_LARGE_BRICK_SLAB)
                .add(ModBlocks.GOLD_LARGE_BRICK_WALL)


                .add(ModBlocks.CRUMBLED_GOLD)
                .add(ModBlocks.CHISELED_GOLD)
                .add(ModBlocks.CHISELED_GOLD_BRICKS)
                .add(ModBlocks.ORNED_GOLD)
                .add(ModBlocks.CONNECTED_GOLD)
                .add(ModBlocks.SHAPED_GOLD)
                .add(ModBlocks.ENGRAVED_GOLD)
                .add(ModBlocks.SCULPTED_GOLD)

                //Infested Gold
                .add(ModBlocks.INFESTED_GOLDEN_BRICKS)
                .add(ModBlocks.INFESTED_GOLD_BRICKS)
                .add(ModBlocks.INFESTED_COBBLED_GOLD)
                .add(ModBlocks.INFESTED_CUT_GOLD)
                .add(ModBlocks.INFESTED_GOLD_LARGE_BRICKS)
                .add(ModBlocks.INFESTED_CRUMBLED_GOLD)
                .add(ModBlocks.INFESTED_CHISELED_GOLD)
                .add(ModBlocks.INFESTED_CHISELED_GOLD_BRICKS)
                .add(ModBlocks.INFESTED_SHAPED_GOLD)
                .add(ModBlocks.INFESTED_ENGRAVED_GOLD)
                .add(ModBlocks.INFESTED_SCULPTED_GOLD)
                .add(ModBlocks.INFESTED_ORNED_GOLD)
                .add(ModBlocks.INFESTED_CONNECTED_GOLD)

        ;

        getOrCreateTagBuilder(BlockTags.WALLS)
                .add(ModBlocks.GOLD_WALL)
                .add(ModBlocks.LAPIS_WALL)
                .add(ModBlocks.GOLDEN_BRICK_WALL)
                .add(ModBlocks.GOLD_BRICK_WALL)
                .add(ModBlocks.COBBLED_GOLD_WALL)
                .add(ModBlocks.CUT_GOLD_WALL)
                .add(ModBlocks.GOLD_LARGE_BRICK_WALL)
        ;

        getOrCreateTagBuilder(BlockTags.FENCES)
                .add(ModBlocks.GOLD_FENCE)
                .add(ModBlocks.GOLDEN_FENCE)
                .add(ModBlocks.LAPIS_FENCE)
        ;

        getOrCreateTagBuilder(BlockTags.FENCE_GATES)
                .add(ModBlocks.GOLD_FENCE_GATE)
                .add(ModBlocks.GOLDEN_FENCE_GATE)
                .add(ModBlocks.LAPIS_FENCE_GATE)
        ;

        getOrCreateTagBuilder(ModTags.Blocks.NEEDS_GOLDEN_TOOL)
                .addTag(BlockTags.NEEDS_DIAMOND_TOOL);

        getOrCreateTagBuilder(BlockTags.BEEHIVES)
                .add(ModBlocks.AMETHYST_BEE_HIVE);

        getOrCreateTagBuilder(ModTags.Blocks.FOLLY_FLOWERS)
                .add(ModBlocks.FOLLY_DIANTHUS)
                .add(ModBlocks.FOLLY_GLADIOLUS)
                .add(ModBlocks.FOLLY_AMARANTHUS)
                .add(ModBlocks.FOLLY_CROCUS)
                .add(ModBlocks.FOLLY_PALULU)
                .add(ModBlocks.FOLLY_HYACINTH);

        getOrCreateTagBuilder(BlockTags.SMALL_FLOWERS)
                .add(ModBlocks.YELLOW_MARIGOLD)
                .add(ModBlocks.BLUE_MARIGOLD)
                .add(ModBlocks.AURORA_FIRE_MARIGOLD)
                .add(ModBlocks.PINK_DIANTHUS)
                .add(ModBlocks.PINK_GLADIOLUS)
                .add(ModBlocks.RED_AMARANTHUS)
                .add(ModBlocks.MAUVE_CROCUS)
                .add(ModBlocks.RED_PALULU)
                .add(ModBlocks.PURPLE_HYACINTH)
                .add(ModBlocks.HOOKERS_LIPS)
                .addTag(ModTags.Blocks.FOLLY_FLOWERS);




        getOrCreateTagBuilder(BlockTags.NEEDS_IRON_TOOL)
                .add(ModBlocks.PINK_GARNET_DEEPSLATE_ORE);

        getOrCreateTagBuilder(BlockTags.FENCES).add(ModBlocks.PINK_GARNET_FENCE);
        getOrCreateTagBuilder(BlockTags.FENCE_GATES).add(ModBlocks.PINK_GARNET_FENCE_GATE);
        getOrCreateTagBuilder(BlockTags.WALLS).add(ModBlocks.PINK_GARNET_WALL);

        getOrCreateTagBuilder(BlockTags.NEEDS_DIAMOND_TOOL)
                .add(ModBlocks.MAGIC_BLOCK);

        getOrCreateTagBuilder(ModTags.Blocks.NEEDS_PINK_GARNET_TOOL)
                .add(ModBlocks.MAGIC_BLOCK)
                .addTag(BlockTags.NEEDS_IRON_TOOL);

        getOrCreateTagBuilder(BlockTags.LOGS_THAT_BURN)
                .add(ModBlocks.GOLDEN_LOG)
                .add(ModBlocks.GOLDEN_WOOD)
                .add(ModBlocks.STRIPPED_GOLDEN_LOG)
                .add(ModBlocks.STRIPPED_GOLDEN_WOOD);

        getOrCreateTagBuilder(BlockTags.LEAVES)
                .add(ModBlocks.GOLDEN_LEAVES);

        getOrCreateTagBuilder(BlockTags.COMBINATION_STEP_SOUND_BLOCKS)
                .add(ModBlocks.GOLD_PILE);
    }
}
