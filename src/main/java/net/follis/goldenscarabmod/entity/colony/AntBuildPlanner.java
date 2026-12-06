package net.follis.goldenscarabmod.entity.colony;

import net.follis.goldenscarabmod.block.ModBlocks;
import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Where the ants build. Stateless: the sites still MISSING are recomputed from the world, so a destroyed pile is
 * rebuilt on its own. Add new structures as new methods next to embankment() / dome(), and list them in sites().
 *
 * <ul>
 *   <li>embankment: a ring of piles around the nest, with a 3-wide entrance.</li>
 *   <li>dome: a crater-shaped bowl around the nest: thick flared foot, tapering wall, open roof, random holes.</li>
 * </ul>
 */
public final class AntBuildPlanner {
    // ---- embankment
    public static final int RING_RADIUS = 3;
    /** How many piles are stacked on top of each other along the ring. */
    public static final int WALL_HEIGHT = 1;
    private static final int SCAN_UP = 2;    // how far above / below the nest the ground is looked for
    private static final int SCAN_DOWN = 3;
    private static final int MAX_STACK_SCAN = 8;

    // ---- dome
    /** The colony tier from which the dome is built. */
    public static final int DOME_TIER = 3;
    /** Radius of the dome's OUTER foot, in blocks around the nest. */
    public static final int DOME_RADIUS = 20;
    /** Height of the ideal top of the wall's centre line: smaller = flatter bowl. The roof opening cuts it lower. */
    public static final double DOME_HEIGHT = 14.0;
    /** The open roof: the wall ends where the opening has this radius. */
    public static final int ROOF_HOLE_RADIUS = 10;
    /**
     * The wall's foundation goes down as far as this below the nest's level, wherever the ground is not already
     * there: on a hill or next to a cliff the wall reaches the real ground instead of hovering over it.
     */
    public static final int DOME_DEPTH = 16;
    /** Half thickness of the foundation at its deepest point (it tapers from BASE_R at the nest's level). */
    public static final double FOUNDATION_R = 1.5;
    /** Half thickness of the wall at its foot (the bevel, inside and out) and at the rim. */
    public static final double BASE_R = 2.2;
    public static final double TOP_R = 0.8;
    /** Holes in the wall so the ants can go through: random ones, and doorways at ground level. */
    public static final int HOLE_COUNT = 14;
    public static final double HOLE_MIN_R = 1.0;
    public static final double HOLE_MAX_R = 2.6;
    public static final int DOOR_COUNT = 3;
    public static final double DOOR_R = 1.8;

    private AntBuildPlanner() {}

    /** Every site that needs a pile right now, for a colony of this tier. */
    public static List<BlockPos> sites(ServerWorld world, BlockPos nest, int tier) {
        List<BlockPos> out = embankment(world, nest);
        if (tier >= DOME_TIER) {
            out.addAll(dome(world, nest));
        }
        return out;
    }

    /** The cells of the embankment that still need a pile (only in loaded chunks). */
    public static List<BlockPos> embankment(ServerWorld world, BlockPos nest) {
        List<BlockPos> out = new ArrayList<>();
        Direction gap = Direction.fromHorizontal(Math.floorMod(nest.hashCode(), 4));
        int r = RING_RADIUS + 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (Math.abs(d - RING_RADIUS) >= 0.5) {
                    continue;
                }
                int radial = dx * gap.getOffsetX() + dz * gap.getOffsetZ();
                int lateral = gap.getAxis() == Direction.Axis.X ? dz : dx;
                if (radial > 0 && Math.abs(lateral) <= 1) {
                    continue; // the entrance
                }
                int x = nest.getX() + dx;
                int z = nest.getZ() + dz;
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    continue; // never force-load a chunk
                }
                BlockPos site = findSite(world, x, z, nest.getY());
                if (site != null) {
                    out.add(site);
                }
            }
        }
        return out;
    }

    /**
     * The cells of the dome that are free AND touch something solid (bottom-up: the wall grows from the ground and
     * along itself, so nothing is ever placed floating). Holes are left open. Only in loaded chunks.
     */
    public static List<BlockPos> dome(ServerWorld world, BlockPos nest) {
        List<BlockPos> out = new ArrayList<>();
        double[][] holes = holes(nest);
        BlockPos.Mutable cell = new BlockPos.Mutable();
        for (int[] o : DomeShape.OFFSETS) {
            if (inHole(o, holes)) {
                continue;
            }
            int x = nest.getX() + o[0];
            int z = nest.getZ() + o[2];
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            cell.set(x, nest.getY() + o[1], z);
            if (isFree(world, cell) && isSupported(world, cell)) {
                out.add(cell.toImmutable());
            }
        }
        return out;
    }

    /** Free = air, a replaceable plant or leaves, no fluid: a pile may go there. A pile itself is never free. */
    public static boolean isFree(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isOf(ModBlocks.DIRT_PILE)) {
            return false; // a pile is never "free", whatever its settings say
        }
        return ((state.isAir() || state.isReplaceable()) && state.getFluidState().isEmpty())
                || state.isIn(BlockTags.LEAVES);
    }

    /** Touches a block with a collision shape on at least one of its six sides. */
    private static boolean isSupported(World world, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos n = pos.offset(dir);
            if (world.isChunkLoaded(n) && !world.getBlockState(n).getCollisionShape(world, n).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================
    // Dome shape
    // =====================================================================

    /**
     * Holes as {x, y, z, radius squared}, offsets from the nest. Seeded from the nest position: the same holes at
     * every refresh. They sit on the wall's centre line; each is at least as wide as the wall is thick there, so it
     * always goes all the way through. The last DOOR_COUNT are doorways at ground level.
     */
    private static double[][] holes(BlockPos nest) {
        Random rnd = new Random(nest.asLong() * 31L + 7L);
        double thetaLo = Math.toRadians(8.0);
        double thetaHi = DomeShape.THETA_MAX - Math.toRadians(6.0);
        double[][] out = new double[HOLE_COUNT + DOOR_COUNT][];
        for (int i = 0; i < out.length; i++) {
            boolean door = i >= HOLE_COUNT;
            double theta = door ? 0.0 : thetaLo + rnd.nextDouble() * (thetaHi - thetaLo);
            double phi = rnd.nextDouble() * Math.PI * 2.0;
            double rho = DomeShape.CENTRE_RADIUS * Math.cos(theta);
            double y = DOME_HEIGHT * Math.sin(theta);
            double wanted = door ? DOOR_R : HOLE_MIN_R + rnd.nextDouble() * (HOLE_MAX_R - HOLE_MIN_R);
            double radius = Math.max(wanted, DomeShape.radiusAt(y) + 0.9);
            out[i] = new double[]{rho * Math.cos(phi), y, rho * Math.sin(phi), radius * radius};
        }
        return out;
    }

    private static boolean inHole(int[] offset, double[][] holes) {
        for (double[] h : holes) {
            double dx = offset[0] - h[0];
            double dy = offset[1] - h[1];
            double dz = offset[2] - h[2];
            if (dx * dx + dy * dy + dz * dz <= h[3]) {
                return true;
            }
        }
        return false;
    }

    /**
     * The wall without holes, as offsets from the nest, lowest first. Built once, on first use.
     * It is a surface of revolution: a centre line (an ellipse arc in the "horizontal distance / height" plane)
     * swept with a disc whose radius shrinks from BASE_R to TOP_R. The shrink is cubic, so the wall flares sharply
     * near the ground: that is the bevel, on the outside AND on the inside (a fillet where the wall meets the floor).
     */
    private static final class DomeShape {
        /** Horizontal distance of the centre line at ground level: the outer foot is DOME_RADIUS. */
        static final double CENTRE_RADIUS = DOME_RADIUS - BASE_R;
        /** Where the centre line stops: its end is just outside the roof opening. */
        static final double THETA_MAX = Math.acos(Math.min(0.99, (ROOF_HOLE_RADIUS + TOP_R) / CENTRE_RADIUS));
        static final double Y_RIM = DOME_HEIGHT * Math.sin(THETA_MAX);
        static final int[][] OFFSETS = compute();

        /** Half thickness of the wall at this height. */
        static double radiusAt(double y) {
            if (y < 0.0) { // the foundation: tapers from the foot's thickness down to FOUNDATION_R
                double t = Math.min(1.0, -y / DOME_DEPTH);
                return BASE_R - (BASE_R - FOUNDATION_R) * t;
            }
            double k = 1.0 - Math.min(1.0, y / Y_RIM);
            return TOP_R + (BASE_R - TOP_R) * k * k * k;
        }

        private static int[][] compute() {
            int footN = DOME_DEPTH * 2; // the foundation: a vertical line, a sample every half block
            int arcN = (int) Math.ceil(THETA_MAX / Math.toRadians(0.5));
            int n = footN + arcN;
            double[] rho = new double[n + 1];
            double[] y = new double[n + 1];
            double[] r = new double[n + 1];
            for (int i = 0; i < footN; i++) {
                rho[i] = CENTRE_RADIUS;
                y[i] = -DOME_DEPTH + (double) DOME_DEPTH * i / footN;
            }
            for (int j = 0; j <= arcN; j++) { // the wall itself: an ellipse arc from the ground up to the rim
                double theta = THETA_MAX * j / arcN;
                rho[footN + j] = CENTRE_RADIUS * Math.cos(theta);
                y[footN + j] = DOME_HEIGHT * Math.sin(theta);
            }
            for (int i = 0; i <= n; i++) {
                r[i] = radiusAt(y[i]);
            }

            int reach = DOME_RADIUS + 1;
            int top = (int) Math.ceil(Y_RIM + TOP_R) + 1;
            List<int[]> list = new ArrayList<>();
            for (int dy = -DOME_DEPTH; dy <= top; dy++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        for (int i = 0; i <= n; i++) {
                            double dr = d - rho[i];
                            double dv = dy - y[i];
                            if (dr * dr + dv * dv <= r[i] * r[i]) {
                                list.add(new int[]{dx, dy, dz});
                                break;
                            }
                        }
                    }
                }
            }
            list.sort(Comparator.comparingInt((int[] o) -> o[1]));
            return list.toArray(new int[0][]);
        }
    }
    // =====================================================================
    // Embankment
    // =====================================================================

    /** The next cell to fill in this column, or null (column done, or no usable ground). */
    @Nullable
    private static BlockPos findSite(ServerWorld world, int x, int z, int nestY) {
        BlockPos.Mutable cell = new BlockPos.Mutable();
        for (int y = nestY + SCAN_UP; y >= nestY - SCAN_DOWN; y--) {
            cell.set(x, y, z);
            if (isFree(world, cell)) {
                continue; // still air: keep going down
            }
            // First solid cell seen from above: the ground, or a pile standing on it.
            BlockPos ground = cell.toImmutable();
            int layers = 0;
            while (layers < MAX_STACK_SCAN && world.getBlockState(ground).isOf(ModBlocks.DIRT_PILE)) {
                layers++;
                ground = ground.down();
            }
            if (layers >= WALL_HEIGHT) {
                return null; // this column is finished
            }
            BlockState groundState = world.getBlockState(ground);
            if (groundState.isIn(BlockTags.LOGS) || !groundState.isSideSolidFullSquare(world, ground, Direction.UP)) {
                return null; // a trunk, leaves, a slab...: not something to build on
            }
            BlockPos site = cell.up();
            return isFree(world, site) ? site : null;
        }
        return null;
    }
}