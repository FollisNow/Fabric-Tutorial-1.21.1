package net.follis.goldenscarabmod.entity.colony;

import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** Shared plumbing for the colony work goals: gating, and moving through the surface-aware navigation. */
abstract class AntWorkGoal extends Goal {
    /** The move command is re-issued this often (pathfinding is the expensive part); in between it is kept alive. */
    protected static final int REPATH_INTERVAL = 10;

    protected final AntEntity ant;
    protected final double speed;
    protected int ticks;

    protected AntWorkGoal(AntEntity ant, double speed) {
        this.ant = ant;
        this.speed = speed;
        this.setControls(EnumSet.of(Goal.Control.MOVE));
    }

    /** Server side, adult and calm. */
    protected boolean fit() {
        return !this.ant.getWorld().isClient && !this.ant.isBaby() && !this.ant.hasAngerTime();
    }

    protected ServerWorld world() {
        return (ServerWorld) this.ant.getWorld();
    }

    protected double distanceSqTo(Vec3d point) {
        return this.ant.getBoundingBox().getCenter().squaredDistanceTo(point);
    }

    protected void goTo(Entity target) {
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            if (this.ticks % REPATH_INTERVAL == 0) {
                nav.startMovingTo(target, this.speed);
            } else {
                nav.keepEntityTargetAlive();
            }
        }
    }

    protected void goTo(BlockPos target) {
        this.goTo(target, false);
    }

    /** false = no way to get there (only reported on the ticks where the command is re-issued). */
    protected boolean goTo(BlockPos target, boolean touch) {
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            if (this.ticks % REPATH_INTERVAL == 0) {
                return nav.startMovingToBlock(target, this.speed, touch);
            }
            nav.keepEntityTargetAlive();
        }
        return true;
    }

    protected void halt() {
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            nav.cancel();
        }
    }

    /** Same as MeleeAttackGoal: the keep-alive above must run every tick, not every other tick. */
    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.ticks = 0;
    }

    @Override
    public final void tick() {
        this.work();
        this.ticks++;
    }

    protected abstract void work();

    @Override
    public void stop() {
        this.halt();
    }
}