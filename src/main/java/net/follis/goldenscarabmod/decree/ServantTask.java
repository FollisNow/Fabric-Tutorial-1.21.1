package net.follis.goldenscarabmod.decree;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.entity.custom.DecreeBlockEntity;
import net.follis.goldenscarabmod.decree.DecreeUtil.ContainerAnimation;
import net.follis.goldenscarabmod.decree.DecreeUtil.DecreeReach;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** What a servant is doing for a decree. DecreeTaskGoal calls start(), then tick() until isDone(), then stop(). */
public abstract class ServantTask {
    protected final GoldenServantEntity servant;
    protected final DecreeBlockEntity decree;
    protected final World world;

    protected static final int OPEN_TICKS = 8, CLOSE_TICKS = 8;   // lid opening, then closing, as seen by players
    private final List<BlockPos> openContainers = new ArrayList<>();
    private int usePhase, useTimer;

    protected ServantTask(GoldenServantEntity servant, DecreeBlockEntity decree) {
        this.servant = servant;
        this.decree = decree;
        this.world = servant.getWorld();
    }

    public void start() {}
    public abstract void tick();
    public abstract boolean isDone();
    /** Always called at the end, finished or interrupted: release claims, stop moving. */
    public void stop() {
        servant.stopMoving();
        for (BlockPos p : new ArrayList<>(openContainers)) closeContainer(p);   // never leave a lid open
    }

    protected void openContainer(BlockPos pos) {
        if (openContainers.contains(pos)) return;
        openContainers.add(pos.toImmutable());
        ContainerAnimation.open(world, pos);
    }

    protected void closeContainer(BlockPos pos) {
        if (openContainers.remove(pos)) ContainerAnimation.close(world, pos);
    }

    /**
     * Takes from or fills a container with the chest animation: open the lid, wait a moment, run the action (with
     * the arm swing), wait again, close the lid. Call it every tick while in reach; true once the lid is closed.
     */
    protected boolean useContainer(BlockPos container, Runnable action) {
        switch (usePhase) {
            case 0 -> {
                servant.stopMoving();
                openContainer(container);
                usePhase = 1;
                useTimer = OPEN_TICKS;
            }
            case 1 -> {
                if (--useTimer <= 0) {
                    servant.swingHand(Hand.MAIN_HAND);
                    action.run();
                    usePhase = 2;
                    useTimer = CLOSE_TICKS;
                }
            }
            default -> {
                if (--useTimer <= 0) {
                    closeContainer(container);
                    usePhase = 0;
                    return true;
                }
            }
        }
        return false;
    }

    /** Close enough to act on it: within one block (see DecreeReach). */
    protected boolean inReach(Box target) { return DecreeReach.within(servant, target); }

    // ---- walking up to a target ----

    protected enum Approach { MOVING, ARRIVED, FAILED }

    private static final int REPATH_TICKS = 10, SAMPLE_TICKS = 20, STALLS_TO_FAIL = 2, MAX_APPROACH_TICKS = 600;
    private static final double MIN_PROGRESS_SQ = 0.3 * 0.3;   // less than 0.3 blocks of movement in a sample = no progress
    private @Nullable Object approachKey;
    private Vec3d samplePos = Vec3d.ZERO;
    private int approachAge, approachRepath, sampleTimer, stalls;

    /**
     * Walks the servant up to a target; call it every tick while the target is not yet in reach. The pathfinder
     * says "found a path" even when the path only goes to the closest dead end (behind a wall, a fence, water,
     * or out of its search budget), so success cannot be trusted: this watches what the servant really does.
     * ARRIVED = in reach (it has stopped moving), MOVING = keep calling, FAILED = it stood still for about two
     * seconds out of reach, took 30 seconds, or cannot move at all: mark the target with
     * DecreeIndex.markUnreachable and pick something else.
     * key identifies the target (a block key, an entity UUID...): a different key starts a fresh attempt.
     */
    protected Approach approach(Object key, Vec3d spot, Box target) {
        if (!Objects.equals(key, approachKey)) {
            approachKey = key;
            approachAge = 0;
            approachRepath = 0;
            stalls = 0;
            sampleTimer = SAMPLE_TICKS;
            samplePos = servant.getPos();
        }
        if (inReach(target)) {
            servant.stopMoving();
            approachKey = null;
            return Approach.ARRIVED;
        }
        if (!servant.canMove()) return giveUp("cannot move", spot);
        if (++approachAge > MAX_APPROACH_TICKS) return giveUp("took too long", spot);
        if (--approachRepath <= 0) {
            servant.travelTo(spot, 1.0);
            approachRepath = REPATH_TICKS;
        }
        if (--sampleTimer <= 0) {
            sampleTimer = SAMPLE_TICKS;
            Vec3d now = servant.getPos();
            stalls = now.squaredDistanceTo(samplePos) < MIN_PROGRESS_SQ ? stalls + 1 : 0;
            samplePos = now;
            if (stalls >= STALLS_TO_FAIL) return giveUp("stopped out of reach", spot);
        }
        return Approach.MOVING;
    }

    private Approach giveUp(String why, Vec3d spot) {
        GoldenScarabMod.LOGGER.debug("Servant {} gave up reaching {} ({}), standing at {}", servant.getUuid(), spot, why, servant.getPos());
        approachKey = null;
        return Approach.FAILED;
    }
}