package net.follis.goldenscarabmod.entity.surface;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Route planning for crawlers, which vanilla ground pathfinding cannot do: A* over "surface nodes".
 *
 * A node is (cell, face): the entity is in that (empty) cell and clings to the block next to it in direction face
 * (face DOWN = standing on the floor). Moves:
 * <ul>
 *   <li>same surface: next cell along the surface, still with a block behind it</li>
 *   <li>inside corner: the next cell is solid, so turn onto that block's face (same cell, new face)</li>
 *   <li>outside corner: the surface ends, so go around the edge of the block (diagonal cell, opposite face)</li>
 * </ul>
 * The result is a list of nodes; SurfaceNavigation walks them with the normal crawl logic.
 */
public final class SurfaceRouter {
    public record Node(BlockPos pos, Direction face) {}

    private record Entry(Node node, double f) {}

    private static final int MAX_EXPANDED = 1500;
    private static final int RADIUS = 24;
    /** Goal reached when a node's cell is within this many blocks (squared) of the goal cell. */
    private static final double GOAL_RADIUS_SQ = 4.0;

    private SurfaceRouter() {}

    /**
     * Route from (startCell, startFace) toward goal. If the goal cannot be reached within the search limits, the route
     * leads to the explored node closest to it, as long as that is clearly closer than the start. null = no useful route.
     */
    @Nullable
    public static List<Node> findRoute(World world, BlockPos startCell, Direction startFace, BlockPos goal) {
        return findRoute(world, startCell, startFace, goal, false);
    }

    /**
     * touch = false: a route to "close enough" (within 2 blocks of goal), for walking to a spot on the floor.
     * touch = true:  goal is a SOLID block to work on: the route must end in a cell face-adjacent to it, exactly.
     *                No partial routes: "the closest we got" in mid-air is not connected to the block.
     */
    private static final double HEURISTIC_WEIGHT = 1.6;

    @Nullable
    public static List<Node> findRoute(World world, BlockPos startCell, Direction startFace, BlockPos goal, boolean touch) {
        BlockPos origin = startCell.toImmutable();
        Node start = new Node(origin, startFace);
        double startH = heuristic(start, goal, touch);
        if (isGoal(origin, goal, touch)) {
            return null; // already there
        }

        Map<Node, Node> cameFrom = new HashMap<>();
        Map<Node, Double> cost = new HashMap<>();
        PriorityQueue<Entry> open = new PriorityQueue<>(Comparator.comparingDouble(Entry::f));
        cost.put(start, 0.0);
        open.add(new Entry(start, startH));

        Node best = start;
        double bestH = startH;
        boolean reached = false;
        int expanded = 0;

        while (!open.isEmpty() && expanded++ < MAX_EXPANDED) {
            Entry entry = open.poll();
            Node cur = entry.node();
            double g = cost.get(cur);
            double h = heuristic(cur, goal, touch);
            if (entry.f() > g + HEURISTIC_WEIGHT * h + 1.0E-9) {   // stale-entry check
                continue;
            }

            if (isGoal(cur.pos(), goal, touch)) {
                best = cur;
                reached = true;
                break;
            }
            if (h < bestH) {
                bestH = h;
                best = cur;
            }
            for (Node next : neighbours(world, cur, origin)) {
                double ng = g + (next.face() == cur.face() ? 1.0 : 1.5);
                if (ng < cost.getOrDefault(next, Double.MAX_VALUE)) {
                    cost.put(next, ng);
                    cameFrom.put(next, cur);
                    open.add(new Entry(next, ng + HEURISTIC_WEIGHT * heuristic(next, goal, touch)));
                }
            }
        }

        if (!reached && SurfaceNavigation.debug) {
            GoldenScarabMod.LOGGER.info("[router] {} -> {} ({}): {} after {} expansions, closest node {} {} (distance {})",
                    origin.toShortString(), goal.toShortString(), touch ? "touch" : "near",
                    open.isEmpty() ? "UNREACHABLE (nothing left to explore)" : "BUDGET exhausted",
                    expanded, best.pos().toShortString(), best.face(), String.format("%.1f", bestH));
        }

        // a touch route must end exactly next to the block, but a goal beyond the search box can only be approached in hops
        boolean farGoal = Math.abs(goal.getX() - origin.getX()) > RADIUS
                || Math.abs(goal.getY() - origin.getY()) > RADIUS
                || Math.abs(goal.getZ() - origin.getZ()) > RADIUS;
        if (!reached && ((touch && !farGoal) || bestH > startH - 1.5)) {
            return null;
        }

        List<Node> route = new ArrayList<>();
        for (Node n = best; n != null && !n.equals(start); n = cameFrom.get(n)) {
            route.add(n);
        }
        Collections.reverse(route);
        return route.isEmpty() ? null : route;
    }

    private static boolean isGoal(BlockPos cell, BlockPos goal, boolean touch) {
        return touch ? cell.getManhattanDistance(goal) == 1 : cell.getSquaredDistance(goal) <= GOAL_RADIUS_SQ;
    }

    private static double heuristic(Node n, BlockPos goal, boolean touch) {
        double dist = Math.sqrt(n.pos().getSquaredDistance(goal));
        return touch ? Math.max(0.0, dist - 1.0) : dist;
    }
    private static List<Node> neighbours(World world, Node n, BlockPos origin) {
        List<Node> out = new ArrayList<>(6);
        BlockPos pos = n.pos();
        Direction face = n.face();
        for (Direction d : Direction.values()) {
            if (d.getAxis() == face.getAxis()) {
                continue;
            }
            BlockPos np = pos.offset(d);
            if (Math.abs(np.getX() - origin.getX()) > RADIUS || Math.abs(np.getY() - origin.getY()) > RADIUS
                    || Math.abs(np.getZ() - origin.getZ()) > RADIUS) {
                continue;
            }
            if (solid(world, np)) {
                out.add(new Node(pos, d)); // inside corner: turn onto the face of that block
                continue;
            }
            BlockPos nf = np.offset(face);
            if (solid(world, nf)) {
                out.add(new Node(np, face)); // same surface
            } else {
                // outside corner: around the block's edge. From the floor (face DOWN) this is a ledge:
                // the ant wraps down onto the side face of the block it stands on
                out.add(new Node(nf.toImmutable(), d.getOpposite()));
            }
        }
        return out;
    }

    private static boolean solid(World world, BlockPos pos) {
        return !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
    }
}