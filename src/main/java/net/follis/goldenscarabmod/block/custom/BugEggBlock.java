package net.follis.goldenscarabmod.block.custom;

import com.mojang.serialization.MapCodec;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.block.entity.custom.BugEggBlockEntity;
import net.follis.goldenscarabmod.item.custom.BugEggItem;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.AmbientEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BugEggBlock extends BlockWithEntity {
    public static final MapCodec<BugEggBlock> CODEC = createCodec(BugEggBlock::new);
    /** The direction of the block the nest is attached to (DOWN = standing on the floor). */
    public static final DirectionProperty FACING = Properties.FACING;

    public BugEggBlock(Settings settings) {
        super(settings);
        this.setDefaultState(this.stateManager.getDefaultState().with(FACING, Direction.DOWN));
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE; // the block entity renderer draws the eggs
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Nullable
    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        for (Direction direction : ctx.getPlacementDirections()) {
            BlockState state = this.getDefaultState().with(FACING, direction);
            if (state.canPlaceAt(ctx.getWorld(), ctx.getBlockPos())) return state;
        }
        return null;
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        Direction facing = state.get(FACING);
        return Block.sideCoversSmallSquare(world, pos.offset(facing), facing.getOpposite());
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState,
                                                   WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        return state.canPlaceAt(world, pos) ? state : Blocks.AIR.getDefaultState();
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new BugEggBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient ? null
                : validateTicker(type, ModBlockEntities.BUG_EGG_BE, BugEggBlockEntity::serverTick);
    }

    // =====================================================================
    // Shape: also the collision shape, so entities can stand on (and trample) the eggs
    // =====================================================================

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        if (world.getBlockEntity(pos) instanceof BugEggBlockEntity nest && !nest.getEggs().isEmpty()) {
            return nest.getShape();
        }
        return BugEggBlockEntity.rotatedBox(state.get(FACING), 4, 0, 4, 12, 4, 12);
    }

    // =====================================================================
    // Placing / adding eggs, picking, drops
    // =====================================================================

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

    /** Middle click: the egg you are looking at (the first one if it cannot be told). */
    @Override
    public ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state) {
        if (world.getBlockEntity(pos) instanceof BugEggBlockEntity nest && !nest.getEggs().isEmpty()) {
            BugEggBlockEntity.Egg egg = nest.getEggs().get(0);
            if (world instanceof World w && w.isClient
                    && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult hit
                    && hit.getBlockPos().equals(pos)) {
                BugEggBlockEntity.Egg looked = nest.getEggNear(
                        hit.getPos().subtract(pos.getX(), pos.getY(), pos.getZ()).multiply(16));
                if (looked != null) egg = looked;
            }
            return BugEggItem.create(egg.type());
        }
        return super.getPickStack(world, pos, state);
    }

    @Override
    protected List<ItemStack> getDroppedStacks(BlockState state, LootContextParameterSet.Builder builder) {
        if (builder.getOptional(LootContextParameters.BLOCK_ENTITY) instanceof BugEggBlockEntity nest) {
            return nest.getEggs().stream().map(egg -> BugEggItem.create(egg.type())).toList();
        }
        return List.of();
    }

    // =====================================================================
    // Trampling (same rules as turtle eggs)
    // =====================================================================

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.bypassesSteppingEffects()) this.tryTrample(world, pos, entity, 100);
        super.onSteppedOn(world, pos, state, entity);
    }

    @Override
    public void onLandedUpon(World world, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        this.tryTrample(world, pos, entity, 3);
        super.onLandedUpon(world, state, pos, entity, fallDistance);
    }

    private void tryTrample(World world, BlockPos pos, Entity entity, int inverseChance) {
        if (world.isClient || !this.breaksEggs(world, entity) || world.random.nextInt(inverseChance) != 0) return;
        if (world.getBlockEntity(pos) instanceof BugEggBlockEntity nest) {
            nest.trampleEgg(entity.getPos());
        }
    }

    private boolean breaksEggs(World world, Entity entity) {
        if (!(entity instanceof LivingEntity)) return false;
        // bugs and bats walk over eggs without crushing them
        if (entity.getType().isIn(EntityTypeTags.ARTHROPOD) || entity instanceof AmbientEntity) return false;
        return entity instanceof PlayerEntity || world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING);
    }
}
