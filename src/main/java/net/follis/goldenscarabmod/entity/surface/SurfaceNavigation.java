package net.follis.goldenscarabmod.entity.surface;

import net.follis.goldenscarabmod.GoldenScarabMod;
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
    private boolean routeTouch;
    @Nullable
    private BlockPos blockTarget; // the block the current movement was planned for

    public static boolean debug = false;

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

    /** For goals that only call startMovingTo every few ticks (melee chase): keeps the entity-driven walk alive. */
    public void keepEntityTargetAlive() {
        if (this.entityDriven) {
            this.lastRefreshAge = this.entity.age;
        }
    }

    /** Only called on purpose. Goals call stop() when they end, and that must NOT cancel a climb. */
    public void clearDirectTarget() {
        this.blockTarget = null;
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
        this.entityDriven = true; // an entity target: expires unless a goal keeps asking for it
        this.lastRefreshAge = this.entity.age;
        return this.onSurface() ? null : super.findPathTo(entity, distance);
    }

    private void clearRoute() {
        this.route = null;
        this.routeGoal = null;
    }

    @Override
    public boolean startMovingTo(double x, double y, double z, double speed) {
        this.blockTarget = null;
        this.clearRoute();
        this.speed = speed; // kept even when there is no ground path: the direct walk uses it
        return super.startMovingTo(x, y, z, speed);
    }

    @Override
    public boolean startMovingTo(Entity entity, double speed) {
        this.blockTarget = null;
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
        this.ensureRoute(entity.getBlockPos(), false);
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
    /**
     * startMovingTo(Entity) for a block: a ground path if it really reaches the block, otherwise a surface route.
     * The path's end is checked against the real target because MobNavigation moves a mid-air target down to the
     * ground below it, which makes reachesTarget() true for a leaf block high in a tree.
     */
    public boolean startMovingToBlock(BlockPos target, double speed) {
        return this.startMovingToBlock(target, speed, false);
    }

    /**
     * touch = the target is a solid block to work on: success means standing in a cell next to it, so the router must
     * reach such a cell exactly. Returns false when there is neither a ground path nor a route: the caller should give
     * up instead of walking toward it blindly (which on a wall or ceiling just circles the nearest corner).
     */
    public boolean startMovingToBlock(BlockPos target, double speed, boolean touch) {
        this.speed = speed;
        // already on its way to this very block: keep the plan (planning AND the vanilla path search are the expensive part)
        if (target.equals(this.blockTarget) && (this.route != null || !this.isIdle())) {
            this.entityDriven = true;
            this.lastRefreshAge = this.entity.age;
            return true;
        }
        Path path = this.findPathTo(target, 0);
        this.entityDriven = true;
        this.lastRefreshAge = this.entity.age;
        // A jumping or falling ant has no floor under it: a plan made from here starts from a node that does not exist.
        if (!this.onSurface() && !this.entity.isOnGround() && !this.entity.isTouchingWater()) {
            return true; // plan at the next re-plan, once it has landed
        }
        this.blockTarget = target.toImmutable();

        boolean reaches = path != null && path.reachesTarget() && (touch
                ? path.getTarget().getManhattanDistance(target) <= 1
                : path.getTarget().getSquaredDistance(target) <= 4.0);
        if (!this.onSurface() && reaches) {
            this.clearRoute();
            return this.startMovingAlong(path, speed);
        }
        this.ensureRoute(target, touch);
        if (this.route != null) {
            if (!this.isIdle()) {
                this.stop();
            }
            return true;
        }
        if (touch) {
            return false;
        }
        if (path != null) {
            return this.startMovingAlong(path, speed);
        }
        return true;
    }

    /** Drops the path, the direct walk AND the planned route. For goals that end (clearDirectTarget keeps a route). */
    public void cancel() {
        this.clearDirectTarget();
        this.clearRoute();
        this.stop();
    }
    /** The ant left its surface in a way the plan did not foresee (fell, was pushed): the remaining nodes mean nothing. */
    public void dropRoute() {
        this.clearRoute();
    }
    private void ensureRoute(BlockPos goal, boolean touch) {
        int age = this.entity.age;
        boolean stale = this.route == null || this.routeGoal == null || this.routeTouch != touch
                || goal.getSquaredDistance(this.routeGoal) > 4.0 || age - this.routeAge > 60;
        if (!stale || age - this.lastPlanAge < 10) {
            return; // planning is throttled: goals call startMovingTo every tick
        }
        this.lastPlanAge = age;
        this.routeAge = age;
        if (!(this.entity instanceof SurfaceClinger clinger)) {
            return;
        }
        Direction surface = clinger.getSurface();
        List<SurfaceRouter.Node> planned = SurfaceRouter.findRoute(this.world, clinger.getSurfaceCrawl().cell(),
                surface == null ? Direction.DOWN : surface, goal, touch);
        this.routeGoal = goal;
        this.routeTouch = touch;

        if (debug) {
            GoldenScarabMod.LOGGER.info("[route #{}] from {} ({}) to {}: {}", this.entity.getId(),
                    clinger.getSurfaceCrawl().cell().toShortString(), surface == null ? "floor" : surface,
                    goal.toShortString(),
                    planned == null ? "none (already near, or nothing found)" : planned.size() + " nodes, last " + planned.get(planned.size() - 1));
        }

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
        if (this.routeIdx >= this.route.size() || this.entity.age - this.routeProgressAge > 30) {
            this.clearRoute(); // arrived, or stuck: the next startMovingTo plans again
            return;
        }

        SurfaceRouter.Node next = this.route.get(this.routeIdx);
        // Off route (fell, pushed, surface changed under us): the remaining nodes mean nothing from here.
        // a route always starts next to where the ant was when it was planned: a first node far away means the ant left (fell)
        boolean lost = next.pos().getManhattanDistance(cell) > 3;
        if (this.routeIdx > 0) {
            lost &= this.route.get(this.routeIdx - 1).pos().getManhattanDistance(cell) > 3;
        }
        if (lost) {
            this.clearRoute();
            return;
        }
        // ground -> wall: vanilla ground AI never climbs on purpose, so attach when we stand against the wall
        if (surface == null && next.face() != Direction.DOWN && next.pos().equals(cell) && crawl.tryAttach(next.face())) {
            return;
        }

        // A face change inside the same cell is an inside corner the router planned: the ban (meant for idle wandering) must not block it.
        if (next.pos().equals(cell) && next.face() != face) {
            crawl.allowSurface(next.face());
        }

        // floor -> wall by walking off an edge (platform, cliff): the crawl wraps us down onto the side face
        if (surface == null && next.face().getAxis().isHorizontal()
                && next.pos().equals(cell.offset(next.face().getOpposite()).down())
                && crawl.tryDescend(next.face().getOpposite())) {
            return;
        }
        Direction f = next.face();
        Vec3d goal = Vec3d.ofCenter(next.pos());
// Outside corner = different cell AND different face. The aim point must lie PAST the edge, or the ant
// stops on it and never crosses (the face-plane point IS the edge).
        boolean outsideCorner = f != face && !next.pos().equals(cell);
        if (!outsideCorner) {
            goal = goal.add(f.getOffsetX() * 0.5, f.getOffsetY() * 0.5, f.getOffsetZ() * 0.5);
        }
        if (debug && this.entity.age - this.routeProgressAge == 40) {
            GoldenScarabMod.LOGGER.info("[route #{}] no progress for 2 s | pos {} cell {} on {} | next {} ({}/{}) | aim {}",
                    this.entity.getId(), this.entity.getPos(), cell.toShortString(), face, next,
                    this.routeIdx + 1, this.route.size(), goal);
        }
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
            // On the ground: head for the target's column, but at OUR height. MoveControl turns "target above me and
            // close" into jump after jump, and a leaf two blocks up can never be reached by jumping: climbing is the
            // router's job. Arrival is horizontal only.
            Vec3d target = Vec3d.ofBottomCenter(this.directTarget);
            Vec3d pos = this.entity.getPos();
            double dx = target.x - pos.x;
            double dz = target.z - pos.z;
            goal = new Vec3d(target.x, pos.y, target.z);
            arrived = dx * dx + dz * dz < ARRIVE_DISTANCE * ARRIVE_DISTANCE;
        }

        if (arrived || ++this.directTicks > GIVE_UP_TICKS) {
            this.clearDirectTarget();
            return;
        }
        this.entity.getMoveControl().moveTo(goal.x, goal.y, goal.z, this.speed);
    }
}