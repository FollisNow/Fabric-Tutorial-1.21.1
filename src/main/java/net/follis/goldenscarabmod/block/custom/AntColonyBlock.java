package net.follis.goldenscarabmod.block.custom;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.block.entity.custom.AntColonyBlockEntity;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class AntColonyBlock extends BlockWithEntity {
    public static final MapCodec<AntColonyBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            AntColonyType.CODEC.fieldOf("colony_type").forGetter(AntColonyBlock::getColonyType),
            createSettingsCodec()
    ).apply(instance, AntColonyBlock::new));

    private final AntColonyType colonyType;

    public AntColonyBlock(AntColonyType colonyType, Settings settings) {
        super(settings);
        this.colonyType = colonyType;
    }

    public AntColonyType getColonyType() {
        return this.colonyType;
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    /** BlockWithEntity defaults to INVISIBLE: without this the stump has no model. */
    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public @Nullable BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new AntColonyBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient ? null : validateTicker(type, ModBlockEntities.ANT_COLONY_BE, AntColonyBlockEntity::tick);
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient
                && world.getBlockEntity(pos) instanceof AntColonyBlockEntity colony) {
            ItemScatterer.spawn(world, pos, colony.getStorage());
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    /** Debug: right-click shows the colony's stats. Remove once you have a real UI. */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient && world.getBlockEntity(pos) instanceof AntColonyBlockEntity colony) {
            player.sendMessage(colony.describe(), false);
        }
        return ActionResult.success(world.isClient);
    }
}