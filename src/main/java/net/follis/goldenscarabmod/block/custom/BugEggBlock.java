package net.follis.goldenscarabmod.block.custom;

import com.mojang.serialization.MapCodec;
import net.follis.goldenscarabmod.block.entity.custom.BugEggBlockEntity;
import net.follis.goldenscarabmod.item.custom.BugEggItem;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BugEggBlock extends BlockWithEntity {
    public static final MapCodec<BugEggBlock> CODEC = createCodec(BugEggBlock::new);
    private static final VoxelShape FALLBACK_SHAPE = Block.createCuboidShape(4, 0, 4, 12, 4, 12);

    public BugEggBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE; // the block entity renderer draws the eggs
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new BugEggBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        if (world.getBlockEntity(pos) instanceof BugEggBlockEntity nest && !nest.getEggs().isEmpty()) {
            return nest.getShape();
        }
        return FALLBACK_SHAPE;
    }

    /** The first egg of a freshly placed nest. */
    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!world.isClient && world.getBlockEntity(pos) instanceof BugEggBlockEntity nest) {
            EntityType<?> type = BugEggItem.getOrRandomType(stack, world.random);
            if (type != null) nest.addEgg(type, world.random);
        }
    }

    /** Right click with a bug egg or an arthropod spawn egg to add an egg. */
    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos,
                                             PlayerEntity player, Hand hand, BlockHitResult hit) {
        boolean isBugEgg = stack.getItem() instanceof BugEggItem;
        boolean isSpawnEgg = stack.getItem() instanceof SpawnEggItem spawnEgg
                && spawnEgg.getEntityType(stack).isIn(EntityTypeTags.ARTHROPOD);
        if ((!isBugEgg && !isSpawnEgg)
                || !(world.getBlockEntity(pos) instanceof BugEggBlockEntity nest) || nest.isFull()) {
            return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!world.isClient) {
            EntityType<?> type = stack.getItem() instanceof SpawnEggItem spawnEgg
                    ? spawnEgg.getEntityType(stack)
                    : BugEggItem.getOrRandomType(stack, world.random);
            if (type == null || !nest.addEgg(type, world.random)) return ItemActionResult.FAIL;
            stack.decrementUnlessCreative(1, player);
            world.playSound(null, pos, SoundEvents.ENTITY_TURTLE_LAY_EGG, SoundCategory.BLOCKS, 0.6F, 1.2F);
        }
        return ItemActionResult.success(world.isClient);
    }

    @Override
    protected List<ItemStack> getDroppedStacks(BlockState state, LootContextParameterSet.Builder builder) {
        if (builder.getOptional(LootContextParameters.BLOCK_ENTITY) instanceof BugEggBlockEntity nest) {
            return nest.getEggs().stream().map(egg -> BugEggItem.create(egg.type())).toList();
        }
        return List.of();
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return Block.sideCoversSmallSquare(world, pos.down(), Direction.UP);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState,
                                                   WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        return state.canPlaceAt(world, pos) ? state : Blocks.AIR.getDefaultState();
    }
}
