package net.follis.goldenscarabmod.block.custom;

import com.mojang.serialization.MapCodec;
import net.follis.goldenscarabmod.block.entity.custom.DecreeBlockEntity;
import net.follis.goldenscarabmod.decree.DecreeType;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

/** A flat plate stuck on a floor, wall or ceiling, like a button. One block per DecreeType. */
public class DecreeBlock extends WallMountedBlock implements BlockEntityProvider {
    public static final MapCodec<DecreeBlock> CODEC = createCodec(settings -> {
        throw new UnsupportedOperationException("Decree blocks are created in ModBlocks");
    });

    private static final VoxelShape FLOOR = Block.createCuboidShape(2, 0, 2, 14, 1, 14);
    private static final VoxelShape CEILING = Block.createCuboidShape(2, 15, 2, 14, 16, 14);
    // On a wall the plate sits on the side of the block that touches its support, so it is on the OPPOSITE side
    // of the way it faces: facing north = stuck on the block to the south, in the z 15..16 slice of this block.
    private static final VoxelShape FACING_NORTH = Block.createCuboidShape(2, 2, 15, 14, 14, 16);
    private static final VoxelShape FACING_SOUTH = Block.createCuboidShape(2, 2, 0, 14, 14, 1);
    private static final VoxelShape FACING_EAST = Block.createCuboidShape(0, 2, 2, 1, 14, 14);
    private static final VoxelShape FACING_WEST = Block.createCuboidShape(15, 2, 2, 16, 14, 14);

    private final DecreeType type;

    public DecreeBlock(Settings settings, DecreeType type) {
        super(settings);
        this.type = type;
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(FACE, BlockFace.WALL));
    }

    public DecreeType type() { return type; }

    /** The way the plate faces: up from a floor, down from a ceiling, or its facing on a wall. */
    public static Direction facingOf(BlockState state) { return getDirection(state); }

    @Override protected MapCodec<? extends WallMountedBlock> getCodec() { return CODEC; }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, FACE); }

    /**
     * A plate sticks to any full solid face (like a button) and also to any container (chest, barrel, hopper,
     * furnace, shulker box...), even though those are not full cubes.
     */
    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        BlockPos support = pos.offset(getDirection(state).getOpposite());
        return world.getBlockState(support).isSideSolidFullSquare(world, support, getDirection(state))
                || world.getBlockEntity(support) instanceof Inventory;
    }

    @Override
    public @Nullable BlockState getPlacementState(ItemPlacementContext ctx) {
        for (Direction dir : ctx.getPlacementDirections()) {
            BlockState state = dir.getAxis() == Direction.Axis.Y
                    ? getDefaultState().with(FACE, dir == Direction.UP ? BlockFace.CEILING : BlockFace.FLOOR)
                    .with(FACING, ctx.getHorizontalPlayerFacing())
                    : getDefaultState().with(FACE, BlockFace.WALL).with(FACING, dir.getOpposite());
            if (state.canPlaceAt(ctx.getWorld(), ctx.getBlockPos())) return state;
        }
        return null;
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && placer instanceof PlayerEntity player && world.getBlockEntity(pos) instanceof DecreeBlockEntity d) {
            d.setOwner(player.getUuid());
        }
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState,
                                                   WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        return getDirection(state).getOpposite() == direction && !state.canPlaceAt(world, pos)
                ? Blocks.AIR.getDefaultState()
                : super.getStateForNeighborUpdate(state, direction, neighborState, world, pos, neighborPos);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return switch (state.get(FACE)) {
            case FLOOR -> FLOOR;
            case CEILING -> CEILING;
            case WALL -> switch (state.get(FACING)) {
                case EAST -> FACING_EAST;
                case SOUTH -> FACING_SOUTH;
                case WEST -> FACING_WEST;
                default -> FACING_NORTH;
            };
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return VoxelShapes.empty();
    }

    @Override
    public @Nullable BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new DecreeBlockEntity(pos, state);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient && world.getBlockEntity(pos) instanceof DecreeBlockEntity decree) {
            if (decree.canConfigure(player)) player.openHandledScreen(decree);
            else player.sendMessage(Text.translatable("message.goldenscarabmod.decree.locked"), true);
        }
        return ActionResult.SUCCESS;
    }
}