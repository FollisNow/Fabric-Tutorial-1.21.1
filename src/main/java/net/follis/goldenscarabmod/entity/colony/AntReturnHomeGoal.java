package net.follis.goldenscarabmod.entity.colony;

import net.follis.goldenscarabmod.block.entity.custom.AntColonyBlockEntity;
import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * An idle ant that ended up outside its colony's area (it chased a mob and was called off at the leash, ...) walks
 * back toward the nest. Starts beyond the colony radius, stops at half of it (so it does not flicker at the border).
 * Lower priority number than the wander goals, higher number than the work goal: real jobs still win.
 */
public class AntReturnHomeGoal extends Goal {
    private static final int REPATH_INTERVAL = 10;
    private static final int GIVE_UP_TICKS = 600;

    private final AntEntity ant;
    private final double speed;
    @Nullable private AntColonyBlockEntity colony;
    private int ticks;

    public AntReturnHomeGoal(AntEntity ant, double speed) {
        this.ant = ant;
        this.speed = speed;
        this.setControls(EnumSet.of(Goal.Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (this.ant.getWorld().isClient || this.ant.hasAngerTime() || this.ant.getRandom().nextInt(10) != 0) {
            return false;
        }
        AntColonyBlockEntity colony = this.ant.getColony();
        if (colony == null) {
            return false; // wild, or the nest's chunk is not loaded: nothing to go back to
        }
        double radius = colony.getColonyRadius();
        if (this.distanceSqToNest(colony) <= radius * radius) {
            return false;
        }
        this.colony = colony;
        return true;
    }

    @Override
    public boolean shouldContinue() {
        if (this.colony == null || this.colony.isRemoved() || this.ant.hasAngerTime() || this.ticks > GIVE_UP_TICKS) {
            return false;
        }
        double home = Math.max(2.0, this.colony.getColonyRadius() * 0.5);
        return this.distanceSqToNest(this.colony) > home * home;
    }

    @Override
    public void start() {
        this.ticks = 0;
    }

    /** The move command is re-issued every REPATH_INTERVAL ticks and kept alive in between: needs every tick. */
    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.colony == null) { // stop() already ran on an even tick; vanilla still ticks us on the odd one
            return;
        }
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            if (this.ticks % REPATH_INTERVAL == 0) {
                nav.startMovingToBlock(this.colony.getPos(), this.speed, false);
            } else {
                nav.keepEntityTargetAlive();
            }
        }
        this.ticks++;
    }

    @Override
    public void stop() {
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            nav.cancel();
        }
        this.colony = null;
    }

    private double distanceSqToNest(AntColonyBlockEntity colony) {
        return this.ant.getPos().squaredDistanceTo(Vec3d.ofCenter(colony.getPos()));
    }
}