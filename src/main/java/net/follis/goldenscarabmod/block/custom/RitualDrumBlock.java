package net.follis.goldenscarabmod.block.custom;

import com.mojang.serialization.MapCodec;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.block.entity.custom.RitualDrumBlockEntity;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class RitualDrumBlock extends BlockWithEntity {
	public static final MapCodec<RitualDrumBlock> CODEC = createCodec(RitualDrumBlock::new);

	/** true = still able to summon. Set by structures; crafted drums are false. */
	public static final BooleanProperty CHARGED = BooleanProperty.of("charged");

	public RitualDrumBlock(Settings settings) {
		super(settings);
		setDefaultState(getStateManager().getDefaultState().with(CHARGED, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<net.minecraft.block.Block, BlockState> builder) {
		builder.add(CHARGED);
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return CODEC;
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.MODEL;
	}

	@Nullable
	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new RitualDrumBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		if (world.isClient) return null;
		return validateTicker(type, ModBlockEntities.RITUAL_DRUM_BE, RitualDrumBlockEntity::tick);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world.isClient) return ActionResult.SUCCESS;

		if (world.getBlockEntity(pos) instanceof RitualDrumBlockEntity drum && world instanceof ServerWorld sw) {
			if (drum.isRunning()) return ActionResult.CONSUME;

			if (state.get(CHARGED)) {
				drum.startRitual();
			} else {
				drum.playBeat(sw, 6, 1.0f); // plain furniture: just a drum hit
			}
		}
		return ActionResult.CONSUME;
	}
}