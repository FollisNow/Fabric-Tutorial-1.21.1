package net.follis.goldenscarabmod.entity.shadow;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * The surface the shadows live on, seen as a graph.
 *
 * THE GRID: the world is split into half-block cells (CELL = 0.5), so every block is 2x2x2 cells. A cell
 * counts as solid when the block's collision shape fills enough of it. That is what makes slabs, stairs
 * and other partial blocks work: a bottom slab is 4 solid cells, a stair is 6, and surface heights come
 * out right on their own (slab top = y+0.5, a stair has two treads). Very thin shapes (carpet, pressure
 * plates, fence posts...) are ignored.
 *
 * A Node is one exposed face of one solid cell: (cell, face normal). Leaving a node through one of its
 * four edges gives one of three cases (checked in this order):
 *
 *   CONCAVE  the cell in front of the edge is solid  -> the surface climbs onto that wall   (inner corner)
 *   FLAT     the cell beside is solid                -> same plane, next cell
 *   CONVEX   otherwise                               -> wrap around the edge to the cell's side face (outer corner)
 *
 * Moving across the graph "unfolds" the surface like a paper net: distances are preserved and the
 * (right, up) frame is carried along (turnHeading), so a displacement keeps the same numbers on every
 * face it crosses. That is what lets walk() slide a point along a straight line over any folded surface.
 *
 * Only depends on World/BlockPos so the server (movement, AI) and the client (rendering) share it.
 * NOTE: a cell is stored in a BlockPos, but its coordinates are in cell units, not block units.
 */
public final class ShadowSurface {
    /** Size of one surface cell, in blocks. The code assumes 0.5 (2 cells per block). */
    public static final double CELL = 0.5;

    private static final int CELLS_PER_BLOCK = 2;
    /** A cell is solid when the collision shape fills at least this fraction of it. */
    private static final double SOLID_FRACTION = 0.2;
    private static final double EDGE_EPS = 1.0E-3;
    private static final int MAX_CROSSINGS = 32;
    private static final int MAX_WALK_STEPS = 40;

    private ShadowSurface() {}

    public enum Turn { FLAT, CONCAVE, CONVEX }

    /** One exposed cell face. */
    public record Node(BlockPos cell, Direction face) {
        public Node {
            cell = cell.toImmutable();
        }

        /** Centre of the face, on the surface plane. */
        public Vec3d center() {
            return new Vec3d((cell.getX() + 0.5 + 0.5 * face.getOffsetX()) * CELL,
                    (cell.getY() + 0.5 + 0.5 * face.getOffsetY()) * CELL,
                    (cell.getZ() + 0.5 + 0.5 * face.getOffsetZ()) * CELL);
        }
    }

    /** Result of crossing one edge. */
    public record Step(Node node, Turn turn) {}

    /**
     * Where a shadow is: a point on the surface plane, the face it is on, and the direction its head
     * points to (a Direction tangent to the face; finer rotation is the separate "tilt" angle).
     */
    public record Pose(Vec3d pos, Node node, Direction up) {}

    /**
     * A point inside a cell face, as an offset (a, b) from the face centre along that face's frame:
     * right = cross(up, face), and up. Used by walk().
     */
    public record Spot(Node node, Direction up, double a, double b) {
        /** The point in the world. */
        public Vec3d toWorld() {
            Direction right = cross(up, node.face());
            Vec3d c = node.center();
            if (right == null) return c;
            return c.add(vec(right).multiply(a)).add(vec(up).multiply(b));
        }
    }

    // ------------------------------------------------------------------ small helpers

    public static Vec3d vec(Direction d) {
        return new Vec3d(d.getOffsetX(), d.getOffsetY(), d.getOffsetZ());
    }

    /** Cross product of two unit directions, or null if they are parallel. */
    @Nullable
    public static Direction cross(Direction a, Direction b) {
        int x = a.getOffsetY() * b.getOffsetZ() - a.getOffsetZ() * b.getOffsetY();
        int y = a.getOffsetZ() * b.getOffsetX() - a.getOffsetX() * b.getOffsetZ();
        int z = a.getOffsetX() * b.getOffsetY() - a.getOffsetY() * b.getOffsetX();
        for (Direction d : Direction.values()) {
            if (d.getOffsetX() == x && d.getOffsetY() == y && d.getOffsetZ() == z) return d;
        }
        return null;
    }

    /** The cell that contains a point. */
    public static BlockPos cellOf(Vec3d p) {
        return new BlockPos(MathHelper.floor(p.x / CELL), MathHelper.floor(p.y / CELL), MathHelper.floor(p.z / CELL));
    }

    // ------------------------------------------------------------------ solidity

    /** Is this half-block cell (coordinates in cell units) filled by its block's collision shape? */
    public static boolean isSolid(World world, BlockPos cell) {
        int bx = Math.floorDiv(cell.getX(), CELLS_PER_BLOCK);
        int by = Math.floorDiv(cell.getY(), CELLS_PER_BLOCK);
        int bz = Math.floorDiv(cell.getZ(), CELLS_PER_BLOCK);
        BlockPos block = new BlockPos(bx, by, bz);

        if (!world.isChunkLoaded(block)) return false;   // never force-load chunks from the AI / renderer
        BlockState state = world.getBlockState(block);
        if (state.isAir()) return false;
        if (state.isFullCube(world, block)) return true;

        VoxelShape shape = state.getCollisionShape(world, block);
        if (shape.isEmpty()) return false;

        double x0 = (cell.getX() - bx * CELLS_PER_BLOCK) * CELL;
        double y0 = (cell.getY() - by * CELLS_PER_BLOCK) * CELL;
        double z0 = (cell.getZ() - bz * CELLS_PER_BLOCK) * CELL;
        double covered = 0.0;
        for (Box box : shape.getBoundingBoxes()) {
            double dx = Math.min(box.maxX, x0 + CELL) - Math.max(box.minX, x0);
            double dy = Math.min(box.maxY, y0 + CELL) - Math.max(box.minY, y0);
            double dz = Math.min(box.maxZ, z0 + CELL) - Math.max(box.minZ, z0);
            if (dx > 0 && dy > 0 && dz > 0) covered += dx * dy * dz;
        }
        return covered >= CELL * CELL * CELL * SOLID_FRACTION;
    }

    /** The same query as a predicate, remembering answers (use for one frame / one search only). */
    public static Predicate<BlockPos> memoizedSolid(World world) {
        Map<Long, Boolean> memo = new HashMap<>();
        return cell -> memo.computeIfAbsent(cell.asLong(), k -> isSolid(world, cell));
    }

    /** A node is valid when its cell is solid and the cell in front of the face is not. */
    public static boolean isValid(Predicate<BlockPos> solid, Node node) {
        return solid.test(node.cell()) && !solid.test(node.cell().offset(node.face()));
    }

    public static boolean isValid(World world, Node node) {
        return isSolid(world, node.cell()) && !isSolid(world, node.cell().offset(node.face()));
    }

    /** The node that contains the point p (which lies on the surface plane of the given face). */
    @Nullable
    public static Node nodeAt(World world, Vec3d p, Direction face) {
        BlockPos cell = new BlockPos(
                MathHelper.floor((p.x - face.getOffsetX() * CELL * 0.5) / CELL),
                MathHelper.floor((p.y - face.getOffsetY() * CELL * 0.5) / CELL),
                MathHelper.floor((p.z - face.getOffsetZ() * CELL * 0.5) / CELL));
        Node node = new Node(cell, face);
        return isValid(world, node) ? node : null;
    }

    /**
     * The highest floor face in the column of (x, z), searching from `cellsUp` cells above `referenceY`
     * down to `cellsDown` cells below it. Exact for slabs and stairs: the answer is the tread under that point.
     */
    @Nullable
    public static Node floorNodeAt(World world, double x, double referenceY, double z, int cellsUp, int cellsDown) {
        int cx = MathHelper.floor(x / CELL);
        int cz = MathHelper.floor(z / CELL);
        int cy = MathHelper.floor(referenceY / CELL);
        for (int dy = cellsUp; dy >= -cellsDown; dy--) {
            Node node = new Node(new BlockPos(cx, cy + dy, cz), Direction.UP);
            if (isValid(world, node)) return node;
        }
        return null;
    }

    // ------------------------------------------------------------------ graph

    /**
     * The face you end up on when leaving `node` through its edge in direction `e` (e must be tangent),
     * or null when there is nowhere valid to go.
     */
    @Nullable
    public static Step neighbor(Predicate<BlockPos> solid, Node node, Direction e) {
        BlockPos c = node.cell();
        Direction f = node.face();

        Step result;
        BlockPos concave = c.offset(f).offset(e);
        if (solid.test(concave)) {
            result = new Step(new Node(concave, e.getOpposite()), Turn.CONCAVE);
        } else {
            BlockPos flat = c.offset(e);
            if (solid.test(flat)) {
                result = new Step(new Node(flat, f), Turn.FLAT);
            } else {
                result = new Step(new Node(c, e), Turn.CONVEX);
            }
        }
        return isValid(solid, result.node()) ? result : null;
    }

    @Nullable
    public static Step neighbor(World world, Node node, Direction e) {
        return neighbor(cell -> isSolid(world, cell), node, e);
    }

    /** Rotates a heading with the fold when crossing the edge `e` out of a face whose normal was `oldFace`. */
    public static Direction turnHeading(Direction heading, Direction e, Direction oldFace, Turn turn) {
        if (turn == Turn.FLAT) return heading;
        if (heading == e) return turn == Turn.CONCAVE ? oldFace : oldFace.getOpposite();
        if (heading == e.getOpposite()) return turn == Turn.CONCAVE ? oldFace.getOpposite() : oldFace;
        return heading;
    }

    // ------------------------------------------------------------------ straight lines over folded surfaces

    /**
     * Slides a point by (dx, dy), given in the point's own (right, up) frame, along a straight line over the
     * surface, folding over every edge it meets. Because folds preserve the frame, the same (dx, dy) keeps
     * its meaning on every face. Returns null if the line runs off the surface.
     * Tested: reversible and length preserving on stairs, pillars, thin walls and random terrain.
     */
    @Nullable
    public static Spot walk(Predicate<BlockPos> solid, Spot from, double dx, double dy) {
        Node node = from.node();
        Direction up = from.up();
        double a = from.a();
        double b = from.b();
        final double h = CELL * 0.5;

        for (int i = 0; i < MAX_WALK_STEPS; i++) {
            if (Math.abs(dx) < 1.0E-12 && Math.abs(dy) < 1.0E-12) break;
            double tx = dx > 0 ? (h - a) / dx : dx < 0 ? (-h - a) / dx : Double.POSITIVE_INFINITY;
            double ty = dy > 0 ? (h - b) / dy : dy < 0 ? (-h - b) / dy : Double.POSITIVE_INFINITY;
            double t = Math.min(1.0, Math.min(tx, ty));
            if (t >= 1.0) {
                a += dx;
                b += dy;
                break;
            }
            a += dx * t;
            b += dy * t;
            double rest = 1.0 - t;
            dx *= rest;
            dy *= rest;

            Direction right = cross(up, node.face());
            if (right == null) return null;
            boolean crossX = tx <= ty;
            Direction e = crossX ? (dx > 0 ? right : right.getOpposite()) : (dy > 0 ? up : up.getOpposite());
            Step step = neighbor(solid, node, e);
            if (step == null) return null;
            up = turnHeading(up, e, node.face(), step.turn());
            node = step.node();
            if (crossX) a = dx > 0 ? -h : h;
            else b = dy > 0 ? -h : h;
        }
        return new Spot(node, up, a, b);
    }

    // ------------------------------------------------------------------ movement of an entity

    /** Moves along one tangent direction, crossing corners and steps as needed. */
    public static Pose moveAlong(World world, Pose pose, Direction dir, double dist) {
        return moveAlong(world, pose, dir, dist, false);
    }

    /**
     * Like moveAlong, but with flatOnly it never changes plane: it just stops at an edge that would fold
     * (used for fine adjustments, so a small nudge can never flip the shadow onto another face).
     */
    public static Pose moveAlong(World world, Pose pose, Direction dir, double dist, boolean flatOnly) {
        Predicate<BlockPos> solid = cell -> isSolid(world, cell);
        Vec3d pos = pose.pos();
        Node node = pose.node();
        Direction up = pose.up();

        for (int i = 0; i < MAX_CROSSINGS && dist > 1.0E-9; i++) {
            Direction.Axis axis = dir.getAxis();
            double coord = axis.choose(pos.x, pos.y, pos.z);
            int index = axis.choose(node.cell().getX(), node.cell().getY(), node.cell().getZ());
            double lo = index * CELL;
            double toEdge = dir.getDirection() == Direction.AxisDirection.POSITIVE ? (lo + CELL) - coord : coord - lo;

            if (dist <= toEdge) {
                pos = pos.offset(dir, dist);
                dist = 0;
                break;
            }
            // walk to the edge, then fold over it and carry on with what is left
            pos = pos.offset(dir, toEdge);
            dist -= toEdge;
            Step step = neighbor(solid, node, dir);
            if (step == null || (flatOnly && step.turn() != Turn.FLAT)) {   // dead end / not allowed to fold: stay at the edge
                dist = 0;
                break;
            }
            up = turnHeading(up, dir, node.face(), step.turn());
            dir = switch (step.turn()) {
                case FLAT -> dir;
                case CONCAVE -> node.face();
                case CONVEX -> node.face().getOpposite();
            };
            node = step.node();
        }

        // keep the point strictly inside its cell so it never sits exactly on an edge
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == node.face().getAxis()) continue;
            double lo = axis.choose(node.cell().getX(), node.cell().getY(), node.cell().getZ()) * CELL + EDGE_EPS;
            double hi = lo + CELL - 2 * EDGE_EPS;
            pos = pos.withAxis(axis, MathHelper.clamp(axis.choose(pos.x, pos.y, pos.z), lo, hi));
        }
        return new Pose(pos, node, up);
    }

    /**
     * Moves by a vector that is tangent to the current face (its component along the normal is ignored).
     * Each axis is applied separately and skipped if it would leave the surfaces the shadow may use.
     */
    public static Pose moveBy(World world, Pose pose, Vec3d move, Predicate<Node> allowed) {
        Direction.Axis normal = pose.node().face().getAxis();
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == normal) continue;
            double v = axis.choose(move.x, move.y, move.z);
            if (Math.abs(v) < 1.0E-9) continue;
            Direction dir = Direction.from(axis, v > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
            Pose next = moveAlong(world, pose, dir, Math.abs(v));
            if (allowed.test(next.node())) {
                pose = next;
            }
        }
        return pose;
    }

    // ------------------------------------------------------------------ pathfinding

    /**
     * Looks over every node reachable from `start` (nearest first, at most `maxNodes`) and returns the one with
     * the lowest score (ties: the nearest). Nodes scoring infinity are ignored. Null if nothing scores.
     */
    @Nullable
    public static Node bestNode(World world, Node start, Predicate<Node> allowed, ToDoubleFunction<Node> score, int maxNodes) {
        Predicate<BlockPos> solid = memoizedSolid(world);
        ArrayDeque<Node> queue = new ArrayDeque<>();
        Set<Node> seen = new HashSet<>();
        queue.add(start);
        seen.add(start);
        Node best = null;
        double bestScore = Double.POSITIVE_INFINITY;

        while (!queue.isEmpty() && seen.size() < maxNodes) {
            Node current = queue.poll();
            double s = score.applyAsDouble(current);
            if (s < bestScore) {
                bestScore = s;
                best = current;
            }
            for (Direction e : Direction.values()) {
                if (e.getAxis() == current.face().getAxis()) continue;
                Step step = neighbor(solid, current, e);
                if (step == null) continue;
                Node next = step.node();
                if (seen.contains(next) || !allowed.test(next)) continue;
                seen.add(next);
                queue.add(next);
            }
        }
        return best;
    }

    /**
     * Breadth-first search over the surface graph, only stepping onto nodes that satisfy `allowed`.
     * Returns the first edge to cross on the shortest path to any node satisfying `goal`, or null if
     * there is none within `maxNodes` nodes.
     * (The caller must check that `start` itself is not already a goal.)
     */
    @Nullable
    public static Direction nextEdge(World world, Node start, Predicate<Node> goal, Predicate<Node> allowed, int maxNodes) {
        Predicate<BlockPos> solid = memoizedSolid(world);
        ArrayDeque<Node> queue = new ArrayDeque<>();
        Map<Node, Node> parent = new HashMap<>();
        Map<Node, Direction> via = new HashMap<>();
        queue.add(start);
        parent.put(start, start);

        while (!queue.isEmpty() && parent.size() < maxNodes) {
            Node current = queue.poll();
            for (Direction e : Direction.values()) {
                if (e.getAxis() == current.face().getAxis()) continue;
                Step step = neighbor(solid, current, e);
                if (step == null) continue;
                Node next = step.node();
                if (parent.containsKey(next) || !allowed.test(next)) continue;
                parent.put(next, current);
                via.put(next, e);
                if (goal.test(next)) {
                    Node n = next;
                    while (!parent.get(n).equals(start)) {
                        n = parent.get(n);
                    }
                    return via.get(n);
                }
                queue.add(next);
            }
        }
        return null;
    }
}