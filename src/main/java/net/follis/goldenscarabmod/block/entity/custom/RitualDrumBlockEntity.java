package net.follis.goldenscarabmod.block.entity.custom;

import net.follis.goldenscarabmod.block.custom.RitualDrumBlock;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

public class RitualDrumBlockEntity extends BlockEntity {
    private static final int DURATION = 50;
    private static final int BEAT_INTERVAL = 10;
    private static final int[] NOTES = {6, 9, 12, 15, 18};

    private boolean running = false;
    private int ticks = 0;

    public RitualDrumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RITUAL_DRUM_BE, pos, state);
    }

    public boolean isRunning() {
        return running;
    }

    public void startRitual() {
        if (!(world instanceof ServerWorld sw)) return;
        if (!getCachedState().get(RitualDrumBlock.CHARGED)) return;
        running = true;
        ticks = 0;
        markDirty();
        playBeat(sw, NOTES[0], 1.0f);
    }

    public static void tick(World world, BlockPos pos, BlockState state, RitualDrumBlockEntity be) {
        if (!be.running || !(world instanceof ServerWorld sw)) return;

        // Safety: if the drum was discharged some other way, cancel
        if (!state.get(RitualDrumBlock.CHARGED)) {
            be.running = false;
            be.markDirty();
            return;
        }

        be.ticks++;

        double angle = be.ticks * 0.6;
        double progress = be.ticks / (double) DURATION;
        double radius = 0.7 - progress * 0.4;
        double height = 1.05 + progress * 1.2;
        for (int i = 0; i < 2; i++) {
            double a = angle + i * Math.PI;
            sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    pos.getX() + 0.5 + Math.cos(a) * radius, pos.getY() + height, pos.getZ() + 0.5 + Math.sin(a) * radius,
                    1, 0, 0, 0, 0.0);
        }

        if (be.ticks % BEAT_INTERVAL == 0 && be.ticks < DURATION) {
            int idx = Math.min(be.ticks / BEAT_INTERVAL, NOTES.length - 1);
            be.playBeat(sw, NOTES[idx], 1.0f);
        }

        if (be.ticks >= DURATION) {
            be.finishRitual(sw, state);
        }
        be.markDirty();
    }

    private void finishRitual(ServerWorld sw, BlockState state) {
        running = false;
        ticks = 0;

        BlockPos spawnPos = pos.up();
        sw.playSound(null, pos, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 1.0f, 0.6f);
        sw.spawnParticles(ParticleTypes.EXPLOSION, spawnPos.getX() + 0.5, spawnPos.getY() + 0.5, spawnPos.getZ() + 0.5, 1, 0, 0, 0, 0);
        sw.spawnParticles(ParticleTypes.SOUL, spawnPos.getX() + 0.5, spawnPos.getY() + 0.5, spawnPos.getZ() + 0.5, 40, 0.5, 0.8, 0.5, 0.05);

        if (ModEntities.GOLD_STATUE.spawn(sw, spawnPos, SpawnReason.EVENT) != null) {
            // Spent: the drum becomes plain furniture
            sw.setBlockState(pos, state.with(RitualDrumBlock.CHARGED, false), 3);
        }
        // If the spawn failed, the drum stays charged and can be tried again
    }

    public void playBeat(ServerWorld sw, int note, float volume) {
        float pitch = (float) Math.pow(2.0, (note - 12) / 12.0);
        sw.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), SoundCategory.BLOCKS, volume * 3.0f, pitch);
        sw.spawnParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                0, note / 24.0, 0, 0, 1.0);
        sw.emitGameEvent(null, GameEvent.NOTE_BLOCK_PLAY, pos);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup);
        nbt.putBoolean("Running", running);
        nbt.putInt("Ticks", ticks);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        running = nbt.getBoolean("Running");
        ticks = nbt.getInt("Ticks");
    }
}