package net.follis.goldenscarabmod.entity.surface;

import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** Idle wandering while clinging to a wall or ceiling. Pair it with a ground wander goal that is off while clinging. */
public class SurfaceWanderGoal<T extends MobEntity & SurfaceClinger> extends Goal {
    private final T mob;
    private final double speed;
    private Vec3d target;
    private int ticks;
    private int noProgress;
    private double bestDistance;
    private Direction startSurface;

    public SurfaceWanderGoal(T mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setControls(EnumSet.of(Goal.Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (!this.mob.isOnSurface() || this.mob.getRandom().nextInt(120) != 0) { // idles ~6 s on average
            return false;
        }
        this.target = this.mob.getSurfaceCrawl().pickSurfacePoint(4.0);
        return this.target != null;
    }

    @Override
    public void start() {
        this.startSurface = this.mob.getSurface();
        // a leftover direct-walk target would override this goal
        if (this.mob.getNavigation() instanceof SurfaceNavigation nav) {
            nav.clearDirectTarget();
        }
        this.ticks = 0;
        this.noProgress = 0;
        this.bestDistance = Double.MAX_VALUE;
    }

    @Override
    public boolean shouldContinue() {
        return this.mob.isOnSurface() && this.ticks < 160 && this.noProgress < 30
                && this.mob.getSurfaceCrawl().surfaceDistanceTo(this.target) > 0.3 && this.mob.getSurface() == this.startSurface;
    }

    @Override
    public void tick() {
        this.ticks++;
        double d = this.mob.getSurfaceCrawl().surfaceDistanceTo(this.target);
        if (d < this.bestDistance - 0.02) {
            this.bestDistance = d;
            this.noProgress = 0;
        } else {
            this.noProgress++;
        }
        this.mob.getMoveControl().moveTo(this.target.x, this.target.y, this.target.z, this.speed);
    }
}