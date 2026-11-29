package net.follis.goldenscarabmod.entity.surface;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Ground navigation, plus a "direct walk" used on walls and ceilings where there is no ground path: the entity just
 * crawls straight to the target cell.
 */
public class SurfaceNavigation extends MobNavigation {
    private static final int GIVE_UP_TICKS = 200;
    private static final double ARRIVE_DISTANCE = 0.35;
    /**
     * Goals that chase an entity (tempt, mate, ...) call startMovingTo(entity) every tick while they want to move, and
     * call stop() when they are close enough. stop() deliberately does not cancel the direct walk (a climb has to
     * survive it), so without this timeout the mobs kept walking onto the exact block of the food holder / partner and
     * piled up there. Not refreshed for this many ticks = the goal has let go = drop the walk.
     */
    private static final int ENTITY_TARGET_TIMEOUT = 3;

    @Nullable
    private BlockPos directTarget;
    private int directTicks;
    /** The direct target comes from startMovingTo(entity), so a goal is expected to keep refreshing it. */
    private boolean entityDriven;
    private int lastRefreshAge;

    // ---- surface route (planned by SurfaceRouter) for targets that need a wall / ceiling / floor change
    @Nullable
    private List<SurfaceRouter.Node> route;
    private int routeIdx;
    @Nullable
    private BlockPos routeGoal;
    private int routeAge;
    private int lastPlanAge = -100;
    private int routeProgressAge;

    public SurfaceNavigation(MobEntity entity, World world) {
        super(entity, world);
    }

    private boolean onSurface() {
        return this.entity instanceof SurfaceClinger clinger && clinger.isOnSurface();
    }

    private void setDirectTarget(@Nullable BlockPos target) {
        this.directTarget = target;
        this.directTicks = 0;
        this.entityDriven = false;
    }

    /** Only called on purpose. Goals call stop() when they end, and that must NOT cancel a climb. */
    public void clearDirectTarget() {
        this.directTarget = null;
        this.entityDriven = false;
    }

    @Nullable
    @Override
    public Path findPathTo(BlockPos target, int distance) {
        this.setDirectTarget(target);
        return this.onSurface() ? null : super.findPathTo(target, distance);
    }

    @Nullable
    @Override
    public Path findPathTo(Entity entity, int distance) {
        this.setDirectTarget(entity.getBlockPos());
        return this.onSurface() ? null : super.findPathTo(entity, distance);
    }

    private void clearRoute() {
        this.route = null;
        this.routeGoal = null;
    }

    @Override
    public boolean startMovingTo(double x, double y, double z, double speed) {
        this.clearRoute();
        this.speed = speed; // kept even when there is no ground path: the direct walk uses it
        return super.startMovingTo(x, y, z, speed);
    }

    @Override
    public boolean startMovingTo(Entity entity, double speed) {
        Path path = this.findPathTo(entity, 0); // also records the direct-walk target
        this.entityDriven = true;
        this.lastRefreshAge = this.entity.age;
        this.speed = speed;

        // Reachable on the ground: vanilla pathing does it. Otherwise (target above, on a wall, or we are already
        // clinging) plan a route that changes surface.
        if (!this.onSurface() && path != null && path.reachesTarget()) {
            this.clearRoute();
            return this.startMovingAlong(path, speed);
        }
        this.ensureRoute(entity.getBlockPos());
        if (this.route != null) {
            if (!this.isIdle()) {
                this.stop();
            }
            return true;
        }
        if (path != null) {
            return this.startMovingAlong(path, speed); // best effort: as close as the ground allows
        }
        return true;
    }

    private void ensureRoute(BlockPos goal) {
        int age = this.entity.age;
        boolean stale = this.route == null || this.routeGoal == null
                || goal.getSquaredDistance(this.routeGoal) > 4.0 || age - this.routeAge > 60;
        if (!stale || age - this.lastPlanAge < 10) {
            return; // planning is throttled: goals call startMovingTo every tick
        }
        this.lastPlanAge = age;
        if (!(this.entity instanceof SurfaceClinger clinger)) {
            return;
        }
        Direction surface = clinger.getSurface();
        List<SurfaceRouter.Node> planned = SurfaceRouter.findRoute(this.world, clinger.getSurfaceCrawl().cell(),
                surface == null ? Direction.DOWN : surface, goal);
        this.routeGoal = goal;
        this.routeAge = age;
        if (planned == null) {
            this.lastPlanAge = age + 30; // nothing useful found: back off before searching again
        }
        this.route = planned;
        this.routeIdx = 0;
        this.routeProgressAge = age;
    }

    /** Walk the planned route: aim at the next node, and let the crawl logic make the surface changes. */
    private void followRoute() {
        if (!(this.entity instanceof SurfaceClinger clinger) || this.route == null) {
            this.clearRoute();
            return;
        }
        SurfaceCrawl<?> crawl = clinger.getSurfaceCrawl();
        Direction surface = clinger.getSurface();
        Direction face = surface == null ? Direction.DOWN : surface;
        BlockPos cell = crawl.cell();

        // progress: the latest node we are standing on
        for (int j = this.route.size() - 1; j >= this.routeIdx; j--) {
            SurfaceRouter.Node n = this.route.get(j);
            if (n.face() == face && n.pos().equals(cell)) {
                this.routeIdx = j + 1;
                this.routeProgressAge = this.entity.age;
                break;
            }
        }
        if (this.routeIdx >= this.route.size() || this.entity.age - this.routeProgressAge > 80) {
            this.clearRoute(); // arrived, or stuck: the next startMovingTo plans again
            return;
        }

        SurfaceRouter.Node next = this.route.get(this.routeIdx);

        // ground -> wall: vanilla ground AI never climbs on purpose, so attach when we stand against the wall
        if (surface == null && next.face() != Direction.DOWN && next.pos().equals(cell) && crawl.tryAttach(next.face())) {
            return;
        }

        // aim at the node's face: for an inside corner that point is inside the next surface, so the step has a
        // component into it; for an outside corner it is around the edge
        Direction f = next.face();
        Vec3d goal = Vec3d.ofCenter(next.pos()).add(f.getOffsetX() * 0.5, f.getOffsetY() * 0.5, f.getOffsetZ() * 0.5);
        this.entity.getMoveControl().moveTo(goal.x, goal.y, goal.z, this.speed);
    }

    @Override
    public void tick() {
        if (this.directTarget != null && this.entityDriven
                && this.entity.age - this.lastRefreshAge > ENTITY_TARGET_TIMEOUT) {
            this.clearDirectTarget(); // the goal that wanted this walk has stopped asking for it
            this.clearRoute();
        }

        if (this.route != null) {
            this.followRoute();
            return;
        }

        if (!this.isIdle()) {
            super.tick();
            return;
        }
        if (this.directTarget == null) {
            return;
        }

        Vec3d goal;
        boolean arrived;
        if (this.onSurface()) {
            // on a wall/ceiling the whole cell is reachable: aim at its centre, measure in 3D
            goal = Vec3d.ofCenter(this.directTarget);
            arrived = this.entity.getBoundingBox().getCenter().squaredDistanceTo(goal) < 0.5 * 0.5;
        } else {
            // on the ground: aim at the block centre (never the corner), measure horizontally
            goal = Vec3d.ofBottomCenter(this.directTarget);
            Vec3d pos = this.entity.getPos();
            double dx = goal.x - pos.x;
            double dz = goal.z - pos.z;
            arrived = dx * dx + dz * dz < ARRIVE_DISTANCE * ARRIVE_DISTANCE && Math.abs(goal.y - pos.y) < 1.0;
        }

        if (arrived || ++this.directTicks > GIVE_UP_TICKS) {
            this.clearDirectTarget();
            return;
        }
        this.entity.getMoveControl().moveTo(goal.x, goal.y, goal.z, this.speed);
    }
}