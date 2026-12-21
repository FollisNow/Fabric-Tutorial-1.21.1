package net.follis.goldenscarabmod.entity.servant;

import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * How a FLYER moves: like a jetpack, not like a bird. Given a destination it lifts off quickly, flies a smooth arc
 * (a bump of at most MAX_APEX blocks over the straight line) and comes down onto the target, slowing near the end.
 * Once it has arrived, or while a task keeps it in place, it hovers where it is; after IDLE_TICKS with nothing to do
 * it lowers itself to the ground.
 * It sets the entity's velocity directly (the entity has no gravity while it is a flyer), so it needs no navigation.
 * <p>
 * Going around things: every REPLAN_TICKS it checks that the straight line to the target is free (and that the arc
 * would be, otherwise it flies flat). If something is in the way (a roof over the target, a wall, a tunnel) it
 * searches a route through open air, straightens it, and follows its waypoints before the final approach.
 * If there is no route it falls back to the old behaviour (climb while blocked by a wall).
 */
public final class JetpackFlight {
    private static final double MAX_APEX = 3.0;          // highest bump over the straight line, in blocks
    private static final double APEX_PER_BLOCK = 0.35;   // short hops stay low
    private static final double SPEED_FACTOR = 0.55;     // blocks per tick = flying speed attribute x this
    private static final double ARRIVE_DISTANCE = 0.3;
    private static final double VERTICAL_GAIN = 0.25, MAX_VERTICAL = 0.3;
    private static final double SMOOTHING = 0.2;         // 1 = instant, lower = floatier acceleration
    private static final double LANDING_SPEED = 0.1;
    private static final int IDLE_TICKS = 40;
    private static final double SAME_DESTINATION_SQ = 2.25;

    // ---- going around things ----
    private static final double LINE_STEP = 0.4;          // spacing of the clearance checks along a line, in blocks
    private static final double STOP_SHORT = 1.0;         // the last block before a target is not checked: the task stops it in reach anyway
    private static final int REPLAN_TICKS = 20, FAILED_REPLAN_TICKS = 60;
    private static final int SEARCH_RADIUS = 20, SEARCH_HEIGHT = 10, MAX_EXPANDED = 1200;
    private static final int SMOOTH_LOOKAHEAD = 8;        // how many route points ahead a shortcut may skip
    private static final double WAYPOINT_REACHED = 0.35;

    private final GoldenServantEntity entity;
    private @Nullable Vec3d target;
    private Vec3d origin = Vec3d.ZERO;
    private double totalHorizontal;
    private int lastOrder;
    private int blockedTicks;

    private @Nullable List<Vec3d> route;   // waypoints to follow before the final approach; null = fly straight
    private int routeIndex;
    private boolean arc = true;            // false = fly flat (something is in the way of the arc)
    private int replanTimer;

    public JetpackFlight(GoldenServantEntity entity) { this.entity = entity; }

    /** Fly there. Repeating the same destination keeps the arc going instead of restarting it. */
    public void setTarget(Vec3d destination) {
        lastOrder = entity.age;
        if (target != null && target.squaredDistanceTo(destination) < SAME_DESTINATION_SQ) { target = destination; return; }
        target = destination;
        origin = entity.getPos();
        totalHorizontal = Math.hypot(destination.x - origin.x, destination.z - origin.z);
        blockedTicks = 0;
        route = null;
        routeIndex = 0;
        arc = true;
        replanTimer = 0;   // look at what is in the way on the next tick
    }

    /** Stop where it is and hover (it lands by itself if nothing else comes up). */
    public void stop() {
        target = null;
        route = null;
        lastOrder = entity.age;
    }

    /** Call once per tick on the server, before the entity moves. */
    public void tick() {
        Vec3d pos = entity.getPos();
        Vec3d current = entity.getVelocity();
        double vx = 0, vy = 0, vz = 0;

        if (target != null) {
            if (--replanTimer <= 0) plan(pos);
            double speed = entity.getAttributeValue(EntityAttributes.GENERIC_FLYING_SPEED) * SPEED_FACTOR;
            Vec3d waypoint = currentWaypoint();

            if (waypoint != null) {
                // following a route around an obstacle: no arc, no wall climbing, just waypoint to waypoint
                double dx = waypoint.x - pos.x, dz = waypoint.z - pos.z;
                double dist = Math.hypot(dx, dz);
                if (dist > 0.05) {
                    double slow = MathHelper.clamp(dist, 0.4, 1.0);
                    vx = dx / dist * speed * slow;
                    vz = dz / dist * speed * slow;
                }
                vy = MathHelper.clamp((waypoint.y - pos.y) * VERTICAL_GAIN, -MAX_VERTICAL, MAX_VERTICAL);
                if (dist < WAYPOINT_REACHED && Math.abs(waypoint.y - pos.y) < 0.6) routeIndex++;
            } else {
                double dx = target.x - pos.x, dz = target.z - pos.z;
                double dist = Math.hypot(dx, dz);

                double s = totalHorizontal < 0.5 ? 1.0 : MathHelper.clamp(1.0 - dist / totalHorizontal, 0.0, 1.0);
                // s^0.65 makes the climb quick at take-off; the sine brings it back down onto the target
                double bump = arc ? Math.min(MAX_APEX, totalHorizontal * APEX_PER_BLOCK) * Math.sin(Math.PI * Math.pow(s, 0.65)) : 0.0;
                double wantedY = MathHelper.lerp(s, origin.y, target.y) + bump;

                if (dist > ARRIVE_DISTANCE) {
                    double slow = MathHelper.clamp(dist / 2.0, 0.25, 1.0);   // ease off near the end
                    vx = dx / dist * speed * slow;
                    vz = dz / dist * speed * slow;
                }
                vy = MathHelper.clamp((wantedY - pos.y) * VERTICAL_GAIN, -MAX_VERTICAL, MAX_VERTICAL);

                // blocked by a wall with no route around it: rise until it clears the top
                if (entity.horizontalCollision) blockedTicks++; else blockedTicks = Math.max(0, blockedTicks - 2);
                if (blockedTicks > 0) vy = Math.max(vy, Math.min(0.12 + blockedTicks * 0.01, MAX_VERTICAL));

                if (dist <= ARRIVE_DISTANCE && Math.abs(target.y - pos.y) < 0.4) target = null;   // arrived: hover here
            }
        } else if (entity.age - lastOrder > IDLE_TICKS && !entity.isOnGround()) {
            vy = -LANDING_SPEED;   // nothing to do for a while: come down
        }

        entity.setVelocity(
                MathHelper.lerp(SMOOTHING, current.x, vx),
                MathHelper.lerp(SMOOTHING, current.y, vy),
                MathHelper.lerp(SMOOTHING, current.z, vz));

        if (vx * vx + vz * vz > 4.0E-4) {   // face where it is going
            float wanted = (float) (MathHelper.atan2(vz, vx) * 180.0 / Math.PI) - 90.0F;
            float diff = MathHelper.wrapDegrees(wanted - entity.getYaw());
            entity.setYaw(entity.getYaw() + MathHelper.clamp(diff, -20.0F, 20.0F));
        }
    }

    // ---- planning ----

    /** The next waypoint of the route, or null to fly straight. When the route ends, the final approach is flat. */
    private @Nullable Vec3d currentWaypoint() {
        if (route == null) return null;
        if (routeIndex < route.size()) return route.get(routeIndex);
        route = null;                       // done: fly the last stretch straight at the target, without the arc
        arc = false;
        origin = entity.getPos();
        totalHorizontal = Math.hypot(target.x - origin.x, target.z - origin.z);
        replanTimer = REPLAN_TICKS;
        return null;
    }

    private void plan(Vec3d pos) {
        replanTimer = REPLAN_TICKS;
        if (clearLine(pos, target, STOP_SHORT)) {   // nothing in the way: fly straight at it
            route = null;
            routeIndex = 0;
            arc = arc && arcIsClear(pos);
            return;
        }
        arc = false;
        if (route != null && routeIndex < route.size() && clearLine(pos, route.get(routeIndex), 0.0)) return;   // the route we are on still works
        route = findRoute(pos, target);
        routeIndex = 0;
        if (route == null) replanTimer = FAILED_REPLAN_TICKS;   // nothing found: do not search again at once
    }

    /** Would the arc (the bump over the straight line) stay in open air? */
    private boolean arcIsClear(Vec3d from) {
        if (target == null) return true;
        double horizontal = Math.hypot(target.x - from.x, target.z - from.z);
        double apex = Math.min(MAX_APEX, horizontal * APEX_PER_BLOCK);
        for (int i = 1; i <= 9; i++) {   // up to 90 percent of the way: the end is the target's own business
            double s = i / 10.0;
            Vec3d p = new Vec3d(MathHelper.lerp(s, from.x, target.x),
                    MathHelper.lerp(s, from.y, target.y) + apex * Math.sin(Math.PI * Math.pow(s, 0.65)),
                    MathHelper.lerp(s, from.z, target.z));
            if (!fits(p)) return false;
        }
        return true;
    }

    /** Is there room for the entity's body at this spot (feet at the given point)? */
    private boolean fits(Vec3d p) {
        double half = entity.getWidth() / 2.0 - 0.01;
        Box box = new Box(p.x - half, p.y + 0.01, p.z - half, p.x + half, p.y + entity.getHeight() - 0.01, p.z + half);
        return entity.getWorld().isSpaceEmpty(entity, box);
    }

    /** Is the body free all along the segment? The last stopShort blocks before b are not checked. */
    private boolean clearLine(Vec3d a, Vec3d b, double stopShort) {
        double length = a.distanceTo(b) - stopShort;
        if (length <= 0) return true;
        Vec3d dir = b.subtract(a).normalize();
        int steps = (int) Math.ceil(length / LINE_STEP);
        for (int i = 1; i <= steps; i++) {
            if (!fits(a.add(dir.multiply(Math.min(length, i * LINE_STEP))))) return false;
        }
        return true;
    }

    private static final class Cell implements Comparable<Cell> {
        final BlockPos pos;
        final double g, f;
        final @Nullable Cell parent;

        Cell(BlockPos pos, double g, double f, @Nullable Cell parent) {
            this.pos = pos;
            this.g = g;
            this.f = f;
            this.parent = parent;
        }

        @Override public int compareTo(Cell o) { return Double.compare(f, o.f); }
    }

    /**
     * A* through open air on the block grid (six directions), ending next to the target: the same idea as a walker's
     * "reached" (within one block of the target's cell), so a target inside a solid block still gets a route.
     * Returns the waypoints (bottom centres of cells), straightened, or null if none was found within the budget.
     */
    private @Nullable List<Vec3d> findRoute(Vec3d from, Vec3d to) {
        World world = entity.getWorld();
        BlockPos start = BlockPos.ofFloored(from), goal = BlockPos.ofFloored(to);
        Map<Long, Boolean> fitCache = new HashMap<>();
        Map<Long, Cell> best = new HashMap<>();
        Set<Long> closed = new HashSet<>();
        PriorityQueue<Cell> open = new PriorityQueue<>();

        Cell first = new Cell(start, 0.0, distance(start, goal), null);
        open.add(first);
        best.put(start.asLong(), first);
        int expanded = 0;

        while (!open.isEmpty() && expanded < MAX_EXPANDED) {
            Cell c = open.poll();
            if (!closed.add(c.pos.asLong())) continue;
            if (Math.abs(c.pos.getX() - goal.getX()) + Math.abs(c.pos.getY() - goal.getY())
                    + Math.abs(c.pos.getZ() - goal.getZ()) <= 1) {
                return straighten(from, c);
            }
            expanded++;
            for (Direction d : Direction.values()) {
                BlockPos n = c.pos.offset(d);
                if (Math.abs(n.getX() - start.getX()) > SEARCH_RADIUS || Math.abs(n.getZ() - start.getZ()) > SEARCH_RADIUS
                        || Math.abs(n.getY() - start.getY()) > SEARCH_HEIGHT || n.getY() <= world.getBottomY()
                        || n.getY() >= world.getTopY() || !world.isChunkLoaded(n)) continue;
                long key = n.asLong();
                if (closed.contains(key)) continue;
                if (!fitCache.computeIfAbsent(key, k -> fits(Vec3d.ofBottomCenter(n)))) continue;
                double g = c.g + (d.getAxis().isVertical() ? 1.2 : 1.0);   // level flight is a little cheaper
                Cell old = best.get(key);
                if (old != null && old.g <= g) continue;
                Cell next = new Cell(n, g, g + distance(n, goal), c);
                best.put(key, next);
                open.add(next);
            }
        }
        return null;
    }

    private static double distance(BlockPos a, BlockPos b) { return Math.sqrt(a.getSquaredDistance(b)); }

    /** Turns the chain of cells into waypoints, skipping any point a straight, clear line can bypass. */
    private List<Vec3d> straighten(Vec3d from, Cell end) {
        List<Vec3d> points = new ArrayList<>();
        for (Cell c = end; c != null; c = c.parent) points.add(0, Vec3d.ofBottomCenter(c.pos));
        points.set(0, from);   // the first cell is the one we are in: start from where we really are

        List<Vec3d> out = new ArrayList<>();
        int i = 0;
        while (i < points.size() - 1) {
            int j = Math.min(i + SMOOTH_LOOKAHEAD, points.size() - 1);
            while (j > i + 1 && !clearLine(points.get(i), points.get(j), 0.0)) j--;
            out.add(points.get(j));
            i = j;
        }
        return out;
    }
}