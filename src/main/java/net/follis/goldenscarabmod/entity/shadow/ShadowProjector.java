package net.follis.goldenscarabmod.entity.shadow;

import net.follis.goldenscarabmod.entity.client.ShadowAnimations;
import net.follis.goldenscarabmod.entity.custom.AbstractShadowEntity;
import net.follis.goldenscarabmod.entity.shadow.ShadowSurface.Node;
import net.follis.goldenscarabmod.entity.shadow.ShadowSurface.Spot;
import net.follis.goldenscarabmod.entity.shadow.ShadowSurface.Step;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.function.Predicate;

/**
 * Lays the silhouette onto the surfaces, one pixel ("part") at a time.
 *
 * The texture is cut into its pixels. Each opaque pixel is a small square (1 / pixelsPerBlock blocks, i.e.
 * 1/16 block by default: exactly one pixel of a block texture). For each one:
 *
 *  1. work out where it sits relative to the shadow's anchor point, in the surface's own frame
 *     (scale, anchor, tilt, ripple);
 *  2. slide a point from the anchor by that offset in a straight line over the surface, folding over
 *     every edge on the way (ShadowSurface.walk) - this is where the pixel lands, on a wall, a floor, a
 *     stair tread, a riser...;
 *  3. draw the square there. If it overlaps a cell edge it is cut along the edge and the overhanging piece
 *     is drawn on the neighbouring surface (and so on, for corners), so a pixel that sits on a fold is drawn
 *     on every surface it touches, with no gap and no overlap.
 *
 * Because every pixel finds its own place, there are no per-cell placements to conflict: no pieces of the
 * shadow end up on the wrong surface or blocks away, and nothing flickers when the shadow crosses an edge.
 * Near a corner where three surfaces meet, a pixel can land on two neighbouring surfaces (walking along x
 * first or y first); then it is drawn on both, so it is visible from either side - but only if they are close.
 *
 * FLAT: pieces lie exactly on the surface and are nudged a hair towards the camera along the line of sight
 * (depth bias) so they never z-fight and never look raised.
 */
public final class ShadowProjector {
    /** A pixel whose straight-line distance is less than this fraction of its surface distance is "behind" something. */
    private static final double MIN_STRAIGHTNESS = 0.6;
    /** Two landings of the same pixel both count if they are at most this far apart (blocks). */
    private static final double MAX_LANDING_SEPARATION = 0.8;
    /** How far off a face the interpolated position may be and still count as standing on it. */
    private static final double MAX_PLANE_DISTANCE = 0.3;
    /** How many times an overhanging piece may be passed on to the next surface (2 handles corners). */
    private static final int SPILL_DEPTH = 2;
    private static final double MIN_AREA = 1.0E-9;
    /** Depth bias towards the camera: constant part and part per block of distance (blocks). */
    private static final double BIAS_BASE = 0.003;
    private static final double BIAS_PER_BLOCK = 0.0004;

    private static final double C = ShadowSurface.CELL;
    private static final double H = ShadowSurface.CELL * 0.5;

    private record Start(Node node, Direction up) {}

    /** Everything needed to put quads into the vertex buffer. */
    private static final class Sink {
        VertexConsumer vc;
        MatrixStack.Entry entry;
        Matrix4f matrix;
        Vec3d origin;
        Vec3d camera;
        int alpha;
        int overlay;
        int light;
        Predicate<BlockPos> solid;
        float u;
        float v;
    }

    private ShadowProjector() {}

    public static void render(AbstractShadowEntity entity, MatrixStack matrices, VertexConsumer vc, float tickDelta,
                              int light, int overlay, float alpha, float animScale, float rippleStrength) {
        World world = entity.getWorld();
        Vec3d origin = entity.getLerpedPos(tickDelta);   // the matrix stack is already translated to this point

        Start start = resolveStart(entity, world, origin);
        if (start == null) return;
        Direction startRight = ShadowSurface.cross(start.up(), start.node().face());
        if (startRight == null) return;

        WallShadowSilhouette silhouette = entity.getSilhouette();
        SilhouetteMasks.Mask mask = SilhouetteMasks.get(silhouette);
        double ppb = silhouette.pixelsPerBlock();
        double entityScale = entity.getScale();
        double texel = entityScale * animScale / ppb;                       // size of one pixel, in blocks
        double anchorUp = entity.getRenderAnchor(tickDelta) * silhouette.feetBelowCenter() * entityScale;
        float tilt = entity.getRenderTilt(tickDelta);
        double cos = Math.cos(tilt);
        double sin = Math.sin(tilt);
        float time = entity.age + tickDelta;

        Sink sink = new Sink();
        sink.vc = vc;
        sink.entry = matrices.peek();
        sink.matrix = sink.entry.getPositionMatrix();
        sink.origin = origin;
        sink.camera = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        sink.alpha = (int) (MathHelper.clamp(alpha, 0f, 1f) * 255f);
        sink.overlay = overlay;
        sink.light = light;
        sink.solid = ShadowSurface.memoizedSolid(world);

        // where the anchor point is inside the start cell
        Vec3d rel = origin.subtract(start.node().center());
        double a0 = MathHelper.clamp(rel.dotProduct(ShadowSurface.vec(startRight)), -H, H);
        double b0 = MathHelper.clamp(rel.dotProduct(ShadowSurface.vec(start.up())), -H, H);
        Spot spot = new Spot(start.node(), start.up(), a0, b0);

        int w = mask.width();
        int h = mask.height();
        for (int j = 0; j < h; j++) {
            double qy = (h * 0.5 - (j + 0.5)) / ppb;                         // pixel row height from the figure's centre
            int shift = ShadowAnimations.rowShift((float) qy, time, rippleStrength);
            for (int i = 0; i < w; i++) {
                if (!mask.isOpaque(i, j)) continue;
                double qx = ((i + 0.5) - w * 0.5 + shift) / ppb;

                // offset from the anchor in the silhouette's own axes (scaled about the anchor)...
                double sx = animScale * entityScale * qx;
                double sy = animScale * (entityScale * qy + anchorUp);
                // ...turned into the surface frame by the tilt
                double x = sx * cos + sy * sin;
                double y = -sx * sin + sy * cos;

                sink.u = (float) ((i + 0.5) / w);
                sink.v = (float) ((j + 0.5) / h);
                place(sink, spot, x, y, texel, cos, sin);
            }
        }
    }

    /** Finds where the pixel lands (walking along x first and y first) and draws it there. */
    private static void place(Sink sink, Spot spot, double x, double y, double texel, double cos, double sin) {
        Spot xFirst = null;
        Spot yFirst = null;
        Spot t = ShadowSurface.walk(sink.solid, spot, x, 0.0);
        if (t != null) xFirst = ShadowSurface.walk(sink.solid, t, 0.0, y);
        t = ShadowSurface.walk(sink.solid, spot, 0.0, y);
        if (t != null) yFirst = ShadowSurface.walk(sink.solid, t, x, 0.0);

        double reach = Math.hypot(x, y);
        xFirst = plausible(sink, xFirst, reach);
        yFirst = plausible(sink, yFirst, reach);
        if (xFirst == null && yFirst == null) return;

        if (xFirst != null && yFirst != null) {
            Vec3d p1 = xFirst.toWorld();
            Vec3d p2 = yFirst.toWorld();
            double apart = p1.distanceTo(p2);
            if (apart < 1.0E-5 && xFirst.node().equals(yFirst.node())) {
                emitPixel(sink, xFirst, texel, cos, sin);                  // same place: draw once
            } else if (apart <= MAX_LANDING_SEPARATION) {
                emitPixel(sink, xFirst, texel, cos, sin);                  // neighbouring surfaces at a corner: both
                emitPixel(sink, yFirst, texel, cos, sin);
            } else if (p1.distanceTo(sink.origin) <= p2.distanceTo(sink.origin)) {
                emitPixel(sink, xFirst, texel, cos, sin);                  // far apart: only the nearer one
            } else {
                emitPixel(sink, yFirst, texel, cos, sin);
            }
        } else {
            emitPixel(sink, xFirst != null ? xFirst : yFirst, texel, cos, sin);
        }
    }

    /** Rejects landings that are "behind" something: much closer in a straight line than along the surface. */
    @Nullable
    private static Spot plausible(Sink sink, @Nullable Spot landing, double reach) {
        if (landing == null) return null;
        if (reach > 0.6 && landing.toWorld().distanceTo(sink.origin) < MIN_STRAIGHTNESS * reach) return null;
        return landing;
    }

    // ------------------------------------------------------------------ drawing one pixel

    private static void emitPixel(Sink sink, Spot at, double texel, double cos, double sin) {
        double hs = texel * 0.5;
        // the pixel is a square turned by the tilt: corners are +-hs along (cos, -sin) and (sin, cos)
        double[] poly = new double[8];
        int k = 0;
        double[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (double[] c : corners) {
            poly[k++] = at.a() + c[0] * hs * cos + c[1] * hs * sin;
            poly[k++] = at.b() - c[0] * hs * sin + c[1] * hs * cos;
        }
        emit(sink, poly, at.node(), at.up(), SPILL_DEPTH);
    }

    /**
     * Draws the part of `poly` (in the frame of `node`, offsets from the face centre) that lies on this cell,
     * and passes the parts that stick out over an edge on to the neighbouring surface.
     */
    private static void emit(Sink sink, double[] poly, Node node, Direction up, int depth) {
        double[] inside = clip(clip(clip(clip(poly, 0, -H, true), 0, H, false), 1, -H, true), 1, H, false);
        if (area(inside) > MIN_AREA) draw(sink, inside, node, up);
        if (depth == 0) return;

        Direction right = ShadowSurface.cross(up, node.face());
        if (right == null) return;

        // sideways spills take the full height of the piece; up/down spills only the part above/below the cell,
        // so the corner is never passed on twice
        spill(sink, clip(poly, 0, H, true), node, up, right, -C, 0.0, depth);
        spill(sink, clip(poly, 0, -H, false), node, up, right.getOpposite(), C, 0.0, depth);
        double[] band = clip(clip(poly, 0, -H, true), 0, H, false);
        spill(sink, clip(band, 1, H, true), node, up, up, 0.0, -C, depth);
        spill(sink, clip(band, 1, -H, false), node, up, up.getOpposite(), 0.0, C, depth);
    }

    private static void spill(Sink sink, double[] part, Node node, Direction up, Direction edge,
                              double shiftA, double shiftB, int depth) {
        if (area(part) <= MIN_AREA) return;
        Step step = ShadowSurface.neighbor(sink.solid, node, edge);
        if (step == null) return;   // nothing there: the piece simply ends at the edge
        double[] moved = new double[part.length];
        for (int i = 0; i < part.length; i += 2) {
            moved[i] = part[i] + shiftA;
            moved[i + 1] = part[i + 1] + shiftB;
        }
        emit(sink, moved, step.node(), ShadowSurface.turnHeading(up, edge, node.face(), step.turn()), depth - 1);
    }

    /** Sends a convex polygon (in cell-face coordinates) to the vertex buffer, as quads. */
    private static void draw(Sink sink, double[] poly, Node node, Direction up) {
        Direction right = ShadowSurface.cross(up, node.face());
        if (right == null) return;
        int n = poly.length / 2;
        if (n < 3) return;

        Vec3d centre = node.center().subtract(sink.origin);
        Vec3d rv = ShadowSurface.vec(right);
        Vec3d uv = ShadowSurface.vec(up);
        Vec3d nv = ShadowSurface.vec(node.face());

        float[] vx = new float[n];
        float[] vy = new float[n];
        float[] vz = new float[n];
        for (int i = 0; i < n; i++) {
            double a = poly[2 * i];
            double b = poly[2 * i + 1];
            double lx = centre.x + rv.x * a + uv.x * b;
            double ly = centre.y + rv.y * a + uv.y * b;
            double lz = centre.z + rv.z * a + uv.z * b;

            // depth bias: nudge towards the camera along the line of sight (no sideways shift)
            double toX = sink.camera.x - (sink.origin.x + lx);
            double toY = sink.camera.y - (sink.origin.y + ly);
            double toZ = sink.camera.z - (sink.origin.z + lz);
            double dist = Math.sqrt(toX * toX + toY * toY + toZ * toZ);
            if (dist > 1.0E-4) {
                double bias = (BIAS_BASE + BIAS_PER_BLOCK * dist) / dist;
                lx += toX * bias;
                ly += toY * bias;
                lz += toZ * bias;
            }
            vx[i] = (float) lx;
            vy[i] = (float) ly;
            vz[i] = (float) lz;
        }

        float nx = (float) nv.x;
        float ny = (float) nv.y;
        float nz = (float) nv.z;
        for (int i = 1; i + 1 < n; i++) {
            vertex(sink, vx[0], vy[0], vz[0], nx, ny, nz);
            vertex(sink, vx[i], vy[i], vz[i], nx, ny, nz);
            vertex(sink, vx[i + 1], vy[i + 1], vz[i + 1], nx, ny, nz);
            vertex(sink, vx[i + 1], vy[i + 1], vz[i + 1], nx, ny, nz);   // a triangle sent as a quad
        }
    }

    private static void vertex(Sink sink, float x, float y, float z, float nx, float ny, float nz) {
        sink.vc.vertex(sink.matrix, x, y, z)
                .color(0, 0, 0, sink.alpha)
                .texture(sink.u, sink.v)
                .overlay(sink.overlay)
                .light(sink.light)
                .normal(sink.entry, nx, ny, nz);
    }

    // ------------------------------------------------------------------ tiny polygon helpers (flat x,y arrays)

    /** Keeps the part of the polygon with coordinate `axis` (0 = a, 1 = b) >= bound (or <= bound). */
    private static double[] clip(double[] poly, int axis, double bound, boolean keepGreater) {
        int n = poly.length / 2;
        if (n == 0) return poly;
        double[] out = new double[4 * n + 4];
        int m = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double px = poly[2 * i];
            double py = poly[2 * i + 1];
            double qx = poly[2 * j];
            double qy = poly[2 * j + 1];
            double pv = axis == 0 ? px : py;
            double qv = axis == 0 ? qx : qy;
            boolean pin = keepGreater ? pv >= bound : pv <= bound;
            boolean qin = keepGreater ? qv >= bound : qv <= bound;
            if (pin) {
                out[m++] = px;
                out[m++] = py;
            }
            if (pin != qin) {
                double t = (bound - pv) / (qv - pv);
                out[m++] = px + (qx - px) * t;
                out[m++] = py + (qy - py) * t;
            }
        }
        return Arrays.copyOf(out, m);
    }

    private static double area(double[] poly) {
        int n = poly.length / 2;
        if (n < 3) return 0.0;
        double s = 0.0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            s += poly[2 * i] * poly[2 * j + 1] - poly[2 * j] * poly[2 * i + 1];
        }
        return Math.abs(s) * 0.5;
    }

    // ------------------------------------------------------------------ where does the drawing start?

    /**
     * Finds the surface face the (interpolated) position is on.
     *
     * The tracked face flips the moment the server crosses a corner, but the client position needs a few
     * ticks to catch up, so for a moment the new face does not match the position. We therefore also try
     * the face it was on before, and finally whichever face is closest. A face only counts if the position
     * is within a few centimetres of its plane, so a wrong-but-valid cell elsewhere is never picked.
     *
     * To stop it flip-flopping between two faces right at an edge (where both qualify) the face used last
     * frame is kept for as long as it still qualifies.
     */
    @Nullable
    private static Start resolveStart(AbstractShadowEntity entity, World world, Vec3d origin) {
        Direction face = entity.getFace();
        Direction up = entity.getUp();
        Direction oldFace = entity.getRecentOldFace();
        Direction oldUp = entity.getRecentOldUp();
        Vec3d[] points = {origin, entity.getPos()};

        // candidate (face, up) pairs, in order of preference
        Direction[][] candidates = new Direction[3][];
        int count = 0;
        Direction cachedFace = entity.renderFace;
        Direction cachedUp = entity.renderUp;
        boolean cacheIsCurrent = cachedFace == face && cachedUp == up;
        boolean cacheIsOld = cachedFace != null && cachedFace == oldFace && cachedUp == oldUp;
        if (cacheIsCurrent || cacheIsOld) candidates[count++] = new Direction[]{cachedFace, cachedUp};
        candidates[count++] = new Direction[]{face, up};
        if (oldFace != null && oldUp != null) candidates[count++] = new Direction[]{oldFace, oldUp};

        for (int c = 0; c < count; c++) {
            Direction[] candidate = candidates[c];
            if (ShadowSurface.cross(candidate[1], candidate[0]) == null) continue;
            for (Vec3d p : points) {
                Node node = nodeNear(world, p, candidate[0]);
                if (node != null) {
                    entity.renderFace = candidate[0];
                    entity.renderUp = candidate[1];
                    return new Start(node, candidate[1]);
                }
            }
        }

        // last resort: the closest face of any orientation
        Node best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction f : Direction.values()) {
            Node node = nodeNear(world, origin, f);
            if (node == null) continue;
            double d = planeDistance(origin, node);
            if (d < bestDistance) {
                bestDistance = d;
                best = node;
            }
        }
        if (best == null) return null;
        Direction bestFace = best.face();
        Direction chosenUp = ShadowSurface.cross(up, bestFace) != null
                ? up
                : (bestFace.getAxis().isHorizontal() ? Direction.UP : Direction.NORTH);
        return new Start(best, chosenUp);
    }

    @Nullable
    private static Node nodeNear(World world, Vec3d p, Direction face) {
        Node node = ShadowSurface.nodeAt(world, p, face);
        if (node == null) return null;
        return planeDistance(p, node) <= MAX_PLANE_DISTANCE ? node : null;
    }

    private static double planeDistance(Vec3d p, Node node) {
        return Math.abs(p.subtract(node.center()).dotProduct(ShadowSurface.vec(node.face())));
    }
}