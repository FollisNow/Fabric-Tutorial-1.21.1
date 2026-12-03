package net.follis.goldenscarabmod.entity.surface;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Wall / ceiling crawling for any MobEntity that implements SurfaceClinger.
 *
 * <h3>Checklist for a host entity</h3>
 * <ol>
 *   <li>Register a tracked Integer (-1 = ground) and implement getSurface / setSurface with it.</li>
 *   <li>Create the instance in the constructor: {@code this.surfaceCrawl = new SurfaceCrawl<>(this)}, and set
 *       {@code this.moveControl = new SurfaceMoveControl(this)}.</li>
 *   <li>Override createNavigation to return a {@link SurfaceNavigation}.</li>
 *   <li>Call {@link #tick()} at the end of tick().</li>
 *   <li>{@code hasNoGravity()}: {@code super.hasNoGravity() || this.isOnSurface()}</li>
 *   <li>{@code writeCustomDataToNbt / readCustomDataFromNbt}: call {@link #writeNbt} / {@link #readNbt}.</li>
 *   <li>{@code writeNbt}: return {@code crawl.protectNoGravity(super.writeNbt(nbt), super.hasNoGravity())}. Vanilla saves
 *       "NoGravity" as hasNoGravity(), which is true while clinging; without this the entity is reloaded with gravity
 *       permanently off and hovers as soon as it lets go of a wall.</li>
 *   <li>Add a {@link SurfaceWanderGoal} (and make the ground wander goal not start while on a surface).</li>
 *   <li>Client: use SurfaceRenderHelper in the renderer's setupTransforms; models can read the wall limb values.</li>
 * </ol>
 */
public class SurfaceCrawl<T extends MobEntity & SurfaceClinger> {
    private static final double STICK = 0.04;              // constant push toward the surface
    private static final double CRAWL_SPEED_FACTOR = 0.4;  // blocks per tick = speed attribute * this
    /** How far from the hitbox a surface can be and still count as "touching" it (must be > STICK). */
    private static final double REACH = 0.08;
    /** Half-size of the thin probe fired from the hitbox centre: the entity's "foot point". */
    private static final double FOOT = 0.05;
    /** After an inside-corner switch the entity may not go back to the surface it just left until it has crawled this far. */
    private static final double BOUNCE_TRAVEL = 0.75;
    /** A wrap phase is finished when what is left is below this. Tiny on purpose: the hitbox must be clear of the block. */
    private static final double WRAP_EPS = 0.001;
    /** An outside-corner wrap is spread over several ticks: at most this many blocks per tick. */
    private static final double WRAP_STEP = 0.15;

    /** true: log every surface transition (attach / inside corner / outside corner / detach / land) to the console. */
    public static boolean debug = false;

    private final T host;

    // ---- server state
    private Vec3d crawlHeading = Vec3d.ZERO; // unit vector, where the entity is heading along its surface
    private int wallCooldown;
    private int wallPushTicks;
    /** World-space collision box of the surface under the entity's centre, as of the last tick it had one. */
    @Nullable
    private Box lastSupport;
    @Nullable
    private Direction bounceBan;
    private double bounceTravel;
    private Vec3d stuckCheckPos = Vec3d.ZERO;
    private int stuckTicks;
    /** Idle and already pressed against the surface once: no need to run a collision-resolved move() every tick. */
    private boolean settled;
    /** An outside-corner wrap in progress (see wrapAround / continueWrap). */
    @Nullable
    private WrapState wrap;

    private static final class WrapState {
        final Direction surface, next, edge;
        final Vec3d[] phases; // 1) slide past the edge, 2) tuck in against the new face
        int phase;
        int blocked;

        WrapState(Direction surface, Direction next, Direction edge, Vec3d[] phases) {
            this.surface = surface;
            this.next = next;
            this.edge = edge;
            this.phases = phases;
        }
    }

    // ---- client state: smoothed orientation (tilt AND yaw) used by the renderer
    private final Quaternionf renderOrientation = new Quaternionf();
    private final Quaternionf prevRenderOrientation = new Quaternionf();
    private boolean orientationReady;

    // client-only: leg cycle driven by real 3D movement while on a wall
    private float wallLimbPos;
    private float wallLimbSpeed;
    private float prevWallLimbSpeed;
    private double lastTickX, lastTickY, lastTickZ;

    public SurfaceCrawl(T host) {
        this.host = host;
    }

    // =====================================================================
    // Entry points
    // =====================================================================

    /** Call at the END of the host's tick(), after super.tick(). */
    public void tick() {
        if (!this.host.getWorld().isClient) {
            this.updateSurface();
            this.updateStuckRecovery();
        }

        Direction surface = this.host.getSurface();
        if (surface != null) {
            if (!this.host.getWorld().isClient) {
                this.host.setYaw(this.headingYaw(surface)); // the client receives this yaw by packet
            }
            this.host.bodyYaw = this.host.getYaw();
            this.host.headYaw = this.host.getYaw();
        }

        if (this.host.getWorld().isClient) {
            this.updateRenderOrientation(surface);

            // distance moved this tick, including vertical movement
            double dx = this.host.getX() - this.lastTickX;
            double dy = this.host.getY() - this.lastTickY;
            double dz = this.host.getZ() - this.lastTickZ;
            this.lastTickX = this.host.getX();
            this.lastTickY = this.host.getY();
            this.lastTickZ = this.host.getZ();

            float moved = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            this.prevWallLimbSpeed = this.wallLimbSpeed;
            this.wallLimbSpeed += (Math.min(moved * 4.0F, 1.0F) - this.wallLimbSpeed) * 0.4F;
            this.wallLimbPos += this.wallLimbSpeed;
        }
    }

    public void writeNbt(NbtCompound nbt) {
        Direction surface = this.host.getSurface();
        nbt.putInt("Surface", surface == null ? -1 : surface.getId());
    }

    public void readNbt(NbtCompound nbt) {
        int id = nbt.contains("Surface") ? nbt.getInt("Surface") : -1;
        this.host.setSurface(id < 0 ? null : Direction.byId(id));
        Direction saved = this.host.getSurface();
        if (saved != null) {
            this.crawlHeading = this.defaultHeading(saved);
        }
        // Heals entities saved by the old code, whose "NoGravity" was stored as true because they were clinging.
        this.host.setNoGravity(false);
    }

    /**
     * Use in the host's writeNbt override, with super.hasNoGravity() (the REAL flag, not the surface-derived one):
     * the surface-induced no-gravity is derived state and must not be saved.
     */
    public NbtCompound protectNoGravity(NbtCompound saved, boolean realNoGravity) {
        saved.putBoolean("NoGravity", realNoGravity);
        return saved;
    }

    // ---- accessors for renderers / models / goals

    public float getWallLimbPos(float tickDelta) {
        return this.wallLimbPos - this.wallLimbSpeed * (1.0F - tickDelta);
    }

    public float getWallLimbSpeed(float tickDelta) {
        return Math.min(MathHelper.lerp(tickDelta, this.prevWallLimbSpeed, this.wallLimbSpeed), 1.0F);
    }

    public Quaternionf getRenderOrientation(float tickDelta) {
        return this.prevRenderOrientation.slerp(this.renderOrientation, tickDelta, new Quaternionf());
    }

    /** The cell holding the hitbox centre (used by the router to know where the entity is). */
    public BlockPos cell() {
        return this.centerCell();
    }

    /** Ground -> wall on purpose (route following): attach to face if the hitbox is against it. */
    public boolean tryAttach(Direction face) {
        if (this.host.isOnSurface() || !this.touching(face) || !this.hasSupport(face)) {
            return false;
        }
        this.attach(face);
        return true;
    }
    /**
     * Floor -> wall on purpose (route following): the ant is standing on a block and walks off its edge in direction
     * edge, wrapping down onto the block's side face instead of falling. Only starts once the centre is at the edge.
     */
    public boolean tryDescend(Direction edge) {
        if (this.host.isOnSurface() || !this.host.isOnGround() || edge.getAxis().isVertical()) {
            return false;
        }
        Vec3d centre = this.host.getBoundingBox().getCenter();
        Box support = this.supportAt(centre, Direction.DOWN);
        if (support == null) {
            return false;
        }
        Vec3d step = Vec3d.of(edge.getVector());
        if (this.hasSupportAt(centre.add(step.multiply(0.35)), Direction.DOWN)) {
            return false; // not at the edge yet: keep walking
        }
        this.attach(Direction.DOWN);   // surface mode on the floor, transient: the wrap lands us on the side face
        this.lastSupport = support;
        this.wrapAround(Direction.DOWN, step.multiply(0.1), centre);
        return true;
    }
    /** A random point on the plane the entity is clinging to, within range blocks. */
    @Nullable
    public Vec3d pickSurfacePoint(double range) {
        Direction surface = this.host.getSurface();
        if (surface == null) {
            return null;
        }
        Vec3d u;
        Vec3d v;
        if (surface.getAxis().isHorizontal()) {
            u = new Vec3d(0, 1, 0);
            v = Vec3d.of(surface.rotateYClockwise().getVector());
        } else {
            u = new Vec3d(1, 0, 0);
            v = new Vec3d(0, 0, 1);
        }
        return this.host.getBoundingBox().getCenter()
                .add(u.multiply((this.host.getRandom().nextDouble() * 2 - 1) * range))
                .add(v.multiply((this.host.getRandom().nextDouble() * 2 - 1) * range));
    }

    /** Distance to a point measured along the surface only. */
    public double surfaceDistanceTo(Vec3d point) {
        Vec3d to = point.subtract(this.host.getBoundingBox().getCenter());
        Direction surface = this.host.getSurface();
        if (surface != null) {
            Vec3d n = Vec3d.of(surface.getVector());
            to = to.subtract(n.multiply(to.dotProduct(n)));
        }
        return to.length();
    }

    // =====================================================================
    // Surface detection (works on real collision geometry: slabs, stairs, ... not just full cubes)
    // =====================================================================

    private BlockPos centerCell() {
        return BlockPos.ofFloored(this.host.getBoundingBox().getCenter());
    }

    /**
     * A thin column fired from c (a hitbox centre) through the hitbox face in direction dir, plus REACH.
     * "Is there something under the entity's centre?" - this is what decides when an edge has been crossed.
     */
    private Box footProbeAt(Vec3d c, Direction dir) {
        double reach = this.halfExtent(dir.getAxis()) + REACH;
        return new Box(c, c).expand(FOOT)
                .stretch(dir.getOffsetX() * reach, dir.getOffsetY() * reach, dir.getOffsetZ() * reach);
    }

    @Nullable
    private Box supportAt(Vec3d centre, Direction dir) {
        return this.findSurface(this.footProbeAt(centre, dir), dir, centre.getComponentAlongAxis(dir.getAxis()));
    }

    private boolean hasSupportAt(Vec3d centre, Direction dir) {
        return this.supportAt(centre, dir) != null;
    }

    private boolean hasSupport(Direction dir) {
        return this.hasSupportAt(this.host.getBoundingBox().getCenter(), dir);
    }

    /**
     * The hitbox face in direction dir, shrunk a little sideways so the surface the entity is already clinging to
     * (flush with the hitbox, possibly overlapping it by float noise) is never picked up.
     */
    private Box faceProbe(Direction dir) {
        double reach = 0.02 + REACH;
        return this.host.getBoundingBox().expand(-0.02)
                .stretch(dir.getOffsetX() * reach, dir.getOffsetY() * reach, dir.getOffsetZ() * reach);
    }

    private boolean touching(Direction dir) {
        double origin = this.host.getBoundingBox().getCenter().getComponentAlongAxis(dir.getAxis());
        return this.findSurface(this.faceProbe(dir), dir, origin) != null;
    }

    /** The collision box hit by the probe whose face turned toward the entity is closest to origin (along dir's axis). */
    @Nullable
    private Box findSurface(Box probe, Direction dir, double origin) {
        World world = this.host.getWorld();
        Direction.Axis axis = dir.getAxis();
        boolean positive = dir.getDirection() == Direction.AxisDirection.POSITIVE;

        Box best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(
                MathHelper.floor(probe.minX), MathHelper.floor(probe.minY), MathHelper.floor(probe.minZ),
                MathHelper.floor(probe.maxX), MathHelper.floor(probe.maxY), MathHelper.floor(probe.maxZ))) {
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
            if (shape.isEmpty()) {
                continue;
            }
            for (Box local : shape.getBoundingBoxes()) {
                Box box = local.offset(pos);
                if (!box.intersects(probe)) {
                    continue;
                }
                double face = positive ? box.getMin(axis) : box.getMax(axis);
                double dist = Math.abs(face - origin);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = box;
                }
            }
        }
        return best;
    }

    private double halfExtent(Direction.Axis axis) {
        return axis == Direction.Axis.Y ? this.host.getHeight() * 0.5 : this.host.getWidth() * 0.5;
    }

    private static Vec3d axisVector(Direction.Axis axis, double v) {
        return new Vec3d(axis == Direction.Axis.X ? v : 0, axis == Direction.Axis.Y ? v : 0, axis == Direction.Axis.Z ? v : 0);
    }

    /** The rotation that turns the model's feet (down) onto the surface it clings to. */
    private static Quaternionf surfaceRotation(@Nullable Direction surface) {
        if (surface == null || surface == Direction.DOWN) {
            return new Quaternionf();
        }
        if (surface == Direction.UP) {
            return new Quaternionf().rotationX((float) Math.PI);
        }
        return RotationAxis.of(new Vector3f(-surface.getOffsetZ(), 0.0F, surface.getOffsetX())).rotationDegrees(90.0F);
    }

    private Vec3d defaultHeading(Direction surface) {
        return surface.getAxis().isHorizontal()
                ? new Vec3d(0, 1, 0)                                         // up the wall
                : Vec3d.of(this.host.getHorizontalFacing().getVector());     // along the ceiling
    }

    /** True at a diagonal pinch: two perpendicular sides are solid but the block diagonally between them is open. */
    private boolean isCornerPinch() {
        BlockPos base = this.centerCell();
        for (Direction a : Direction.Type.HORIZONTAL) {
            Direction b = a.rotateYClockwise();
            if (this.hasSupport(a) && this.hasSupport(b)) {
                BlockPos diag = base.offset(a).offset(b);
                if (!this.host.getWorld().getBlockState(diag).isFullCube(this.host.getWorld(), diag)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void debug(String what) {
        if (debug) {
            GoldenScarabMod.LOGGER.info("[{} #{}] {} | surface now {} | pos {}",
                    this.host.getType().getUntranslatedName(), this.host.getId(), what, this.host.getSurface(), this.host.getPos());
        }
    }

    // =====================================================================
    // State machine (server)
    // =====================================================================

    private void updateSurface() {
        if (this.wallCooldown > 0) {
            this.wallCooldown--;
        }
        if (this.host.isOnSurface()) {
            this.crawl();
            return;
        }

        // ground mode: start climbing when pushed head-on into a flat wall for several ticks in a row
        Direction facing = this.host.getHorizontalFacing();
        if (this.wallCooldown == 0 && this.host.horizontalCollision && this.hasSupport(facing) && !this.isCornerPinch()) {
            this.wallPushTicks++;
        } else {
            this.wallPushTicks = 0;
        }
        if (this.wallPushTicks >= 6) {
            this.attach(facing);
        }
    }

    private void updateStuckRecovery() {
        if (this.host.getNavigation().isIdle()
                || this.host.getPos().squaredDistanceTo(this.stuckCheckPos) > 0.0025) {
            this.stuckCheckPos = this.host.getPos();
            this.stuckTicks = 0;
            return;
        }

        if (++this.stuckTicks >= 20) {
            this.stuckTicks = 0;
            this.host.getNavigation().stop();
            if (this.host.getNavigation() instanceof SurfaceNavigation nav) {
                nav.clearDirectTarget();
                nav.dropRoute();
            }
            this.host.setSurface(null);
            this.wallCooldown = 60;        // no re-attaching for 3 seconds
            // small hop toward the centre of the block we're in, which takes us off the corner
            Vec3d toCentre = Vec3d.ofBottomCenter(this.host.getBlockPos()).subtract(this.host.getPos());
            this.host.addVelocity(toCentre.x * 0.4, 0.25, toCentre.z * 0.4);
        }
    }

    /** The route asks for this surface on purpose (an inside corner it was planned through): the anti-bounce ban must not refuse it. */
    public void allowSurface(Direction face) {
        if (this.bounceBan == face) {
            this.bounceBan = null;
        }
    }

    private void attach(Direction surface) {
        this.host.setSurface(surface);
        this.crawlHeading = this.defaultHeading(surface);
        this.wallPushTicks = 0;
        this.bounceBan = null;
        this.wrap = null;
        this.settled = false;
        this.host.getNavigation().stop(); // the direct-walk target survives stop(), so the climb continues toward it
        if (debug) this.debug("attach to " + surface);
    }

    public static boolean debugDetach = true;

    private void detach(String why) {
        Direction was = this.host.getSurface();
        this.host.setSurface(null);
        this.lastSupport = null;
        this.bounceBan = null;
        this.wrap = null;
        this.wallCooldown = 20;
        if (this.host.getNavigation() instanceof SurfaceNavigation nav) {
            nav.dropRoute();
        }
        if (debugDetach) {
            GoldenScarabMod.LOGGER.info("[detach #{}] {} | was on {} | pos {}",
                    this.host.getId(), why, was, this.host.getPos());
        }
        this.debug("detach: " + why);
    }

    /**
     * Back to normal ground walking. The surface-mode targets are dropped: the move control / direct-walk target
     * were aimed at a point on the wall or ceiling, and left alone they make the ground AI jump at it.
     */
    private void land() {
        this.host.setSurface(null);
        this.lastSupport = null;
        this.bounceBan = null;
        this.wrap = null;
        this.wallCooldown = 10;
        if (this.host.getNavigation() instanceof SurfaceNavigation nav) {
            nav.clearDirectTarget();
        }
        this.host.getNavigation().stop();
        this.host.setForwardSpeed(0.0F);
    }

    private void crawl() {
        Direction surface = this.host.getSurface();
        if (surface == null) {
            return;
        }
        this.host.fallDistance = 0;

        if (this.wrap != null) { // going around an edge: no support checks until it is done
            this.continueWrap();
            return;
        }

        Box support = this.supportAt(this.host.getBoundingBox().getCenter(), surface);
        if (support == null) { // the block we were holding on to is gone
            this.detach("nothing under the centre");
            return;
        }
        this.lastSupport = support; // remembered so wrapAround() knows what geometry it is going around

        Vec3d toSurface = Vec3d.of(surface.getVector());
        Vec3d step = this.computeCrawlStep(toSurface);

        // Pressed into the surface we just came from (the anti-bounce ban stops us switching back): don't push into
        // it, slide along the corner with the rest of the step. Otherwise it just stands there facing the wall.
        if (this.bounceBan != null && step.lengthSquared() > 1.0E-6 && this.touching(this.bounceBan)) {
            Vec3d ban = Vec3d.of(this.bounceBan.getVector());
            double into = step.dotProduct(ban);
            if (into > 0.0) {
                step = step.subtract(ban.multiply(into));
                if (step.lengthSquared() > 1.0E-6) {
                    this.steerHeading(step.normalize());
                }
            }
        }

        Vec3d before = this.host.getBoundingBox().getCenter();
        boolean idle = step.lengthSquared() < 1.0E-6;
        if (!idle || !this.settled) {
            // move() is the expensive part (it queries every entity around us); an idle ant needs it only once
            this.slide(step.add(toSurface.multiply(STICK)));
            this.settled = idle;
        }
        this.host.setVelocity(Vec3d.ZERO);

        // the surface we just switched away from stays off limits until we have really crawled away from the corner
        if (this.bounceBan != null) {
            this.bounceTravel += before.distanceTo(this.host.getBoundingBox().getCenter());
            if (this.bounceTravel >= BOUNCE_TRAVEL) {
                this.bounceBan = null;
            }
        }

        if (step.lengthSquared() < 1.0E-6) {
            return; // idle on the surface: nothing to transition
        }

        // inside corner: we are walking into another surface -> switch to it
        for (Direction dir : Direction.values()) {
            if (dir.getAxis() == surface.getAxis() || dir == this.bounceBan) {
                continue;
            }
            if (step.dotProduct(Vec3d.of(dir.getVector())) > 0.01 && this.touching(dir) && this.hasSupport(dir)) {
                this.switchSurface(dir, surface);
                return;
            }
        }

        // outside corner: the surface ended under our centre -> wrap around the edge
        if (!this.hasSupport(surface)) {
            this.wrapAround(surface, step, before);
        }
    }

    /** In-plane movement toward the target the AI gave the move control (zero when nothing is commanded). */
    private Vec3d computeCrawlStep(Vec3d toSurface) {
        if (!(this.host.getMoveControl() instanceof SurfaceMoveControl control) || !control.isCommanded()) {
            return Vec3d.ZERO;
        }
        Vec3d to = new Vec3d(control.getCrawlX(), control.getCrawlY(), control.getCrawlZ())
                .subtract(this.host.getBoundingBox().getCenter());
        to = to.subtract(toSurface.multiply(to.dotProduct(toSurface))); // keep only the part along the surface
        double dist = to.length();
        if (dist < 0.05) {
            return Vec3d.ZERO; // already in front of the target
        }
        Vec3d desired = to.multiply(1.0 / dist);
        // The visible heading follows the move direction smoothly, and is frozen when the target is close: the
        // projected direction of a nearby target is noisy (typically right after a wall-to-wall switch) and made the
        // model jitter.
        if (dist > 0.3) {
            this.steerHeading(desired);
        }
        double speed = this.host.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED)
                * control.getCrawlSpeed() * CRAWL_SPEED_FACTOR;
        return desired.multiply(Math.min(dist, speed));
    }

    /**
     * Collision move against blocks only. Vanilla move() also asks the world for every entity around the box, which
     * with crowds of ants is O(n^2) and was the biggest server cost in the profile. Crawling ants never need to
     * collide with entities (they don't block each other anyway).
     */
    private void slide(Vec3d m) {
        if (m.lengthSquared() < 1.0E-14) {
            return;
        }
        Box box = this.host.getBoundingBox();
        List<VoxelShape> shapes = new ArrayList<>();
        for (VoxelShape shape : this.host.getWorld().getBlockCollisions(this.host, box.stretch(m))) {
            shapes.add(shape);
        }
        double x = m.x;
        double y = m.y;
        double z = m.z;
        if (y != 0.0) {
            y = VoxelShapes.calculateMaxOffset(Direction.Axis.Y, box, shapes, y);
            box = box.offset(0.0, y, 0.0);
        }
        boolean zFirst = Math.abs(x) < Math.abs(z);
        if (zFirst && z != 0.0) {
            z = VoxelShapes.calculateMaxOffset(Direction.Axis.Z, box, shapes, z);
            box = box.offset(0.0, 0.0, z);
        }
        if (x != 0.0) {
            x = VoxelShapes.calculateMaxOffset(Direction.Axis.X, box, shapes, x);
            box = box.offset(x, 0.0, 0.0);
        }
        if (!zFirst && z != 0.0) {
            z = VoxelShapes.calculateMaxOffset(Direction.Axis.Z, box, shapes, z);
        }
        this.host.setPosition(this.host.getX() + x, this.host.getY() + y, this.host.getZ() + z);
    }

    private void steerHeading(Vec3d desired) {
        Vec3d mixed = this.crawlHeading.multiply(0.6).add(desired.multiply(0.4));
        this.crawlHeading = mixed.lengthSquared() < 1.0E-4 ? desired : mixed.normalize();
    }

    private void switchSurface(Direction next, Direction previous) {
        this.crawlHeading = Vec3d.of(previous.getOpposite().getVector()); // keep going, away from the face we left
        if (next == Direction.DOWN) {
            this.land(); // reached the floor: back to normal walking
            this.host.setYaw(previous.getOpposite().asRotation());
        } else {
            this.host.setSurface(next);
            this.bounceBan = previous;
            this.bounceTravel = 0.0;
        }
        this.debug("inside corner " + previous + " -> " + next);
    }

    /**
     * Walk around the edge of the block we were on, onto its side/top/underside.
     *
     * Works from the real collision box we were clinging to (lastSupport), so slabs and other partial shapes put the
     * entity at the right height. The two moves are done one after the other on purpose: first slide past the edge
     * (free, we are still in front of the face), THEN tuck in against the new face. Doing both in a single move() lets
     * the collision resolver block the tuck for horizontal edges and the entity bounces back.
     */
    private void wrapAround(Direction surface, Vec3d step, Vec3d before) {
        Box block = this.lastSupport;

        // Which way did we leave the surface? Moving diagonally, the biggest component is NOT necessarily the one that
        // carried the centre past the edge, so test each component on its own from where the entity started this tick.
        Direction edge = null;
        double best = 0.0;
        Direction fallback = null;
        double fallbackBest = 0.0;
        for (Direction dir : Direction.values()) {
            if (dir.getAxis() == surface.getAxis()) {
                continue;
            }
            double along = step.dotProduct(Vec3d.of(dir.getVector()));
            if (along <= 1.0E-4) {
                continue;
            }
            if (along > fallbackBest) {
                fallbackBest = along;
                fallback = dir;
            }
            Vec3d onlyThisWay = before.add(Vec3d.of(dir.getVector()).multiply(along));
            if (along > best && !this.hasSupportAt(onlyThisWay, surface)) {
                best = along;
                edge = dir;
            }
        }
        if (edge == null) {
            edge = fallback;
        }
        if (edge == null || block == null) {
            this.detach("wrap without edge or support box");
            return;
        }

        Direction next = edge.getOpposite(); // the face we end up on, seen from the entity
        Direction.Axis sAxis = surface.getAxis();
        Direction.Axis eAxis = edge.getAxis();

        Vec3d c = this.host.getBoundingBox().getCenter();
        double cs = c.getComponentAlongAxis(sAxis);
        double ce = c.getComponentAlongAxis(eAxis);

        // plane of the face we were on, and of the face the edge leads to
        double sPlane = surface.getDirection() == Direction.AxisDirection.POSITIVE ? block.getMin(sAxis) : block.getMax(sAxis);
        double ePlane = edge.getDirection() == Direction.AxisDirection.POSITIVE ? block.getMax(eAxis) : block.getMin(eAxis);

        // new centre: flush with the new face along the edge axis, and flush with the old face along the old axis
        double eGoal = ePlane + edge.getDirection().offset() * this.halfExtent(eAxis);
        double sGoal = sPlane + surface.getDirection().offset() * this.halfExtent(sAxis);

        // Spread over several ticks (continueWrap) instead of teleporting around the corner: the instant version popped
        // the entity half a block at every outside corner.
        this.lastSupport = null;
        this.wrap = new WrapState(surface, next, edge, new Vec3d[]{
                axisVector(eAxis, eGoal - ce),  // 1) slide past the edge
                axisVector(sAxis, sGoal - cs)   // 2) tuck in against the new face
        });
        this.debug("outside corner " + surface + " -> " + next + " around " + edge + " (start)");
    }

    private void continueWrap() {
        WrapState w = this.wrap;
        this.host.setVelocity(Vec3d.ZERO);

        Vec3d rem = w.phases[w.phase];
        double len = rem.length();
        if (len > WRAP_EPS) {                      // was 0.02
            Vec3d wanted = len > WRAP_STEP ? rem.multiply(WRAP_STEP / len) : rem;
            Vec3d before = this.host.getBoundingBox().getCenter();
            this.slide(wanted);
            Vec3d moved = this.host.getBoundingBox().getCenter().subtract(before);
            w.phases[w.phase] = rem.subtract(moved);
            w.blocked = moved.length() < wanted.length() * 0.5 ? w.blocked + 1 : 0;
            if (w.blocked > 8) {
                Direction edge = w.edge;
                Direction from = w.surface;
                this.wrap = null;
                if (w.phase == 0 && edge != this.bounceBan && this.touching(edge)) {
                    this.switchSurface(edge, from); // something solid is in the way: it is a wall we did not detect
                    return;
                }
                this.detach("wrap blocked, phase " + w.phase + " (" + from + " around " + edge + ")");
                return;
            }
            if (w.phases[w.phase].length() > WRAP_EPS) {   // was 0.02
                return;
            }
        }

        w.phase++;
        if (w.phase == 1) { // past the edge: start turning toward the new face
            this.crawlHeading = Vec3d.of(w.surface.getVector()); // continue over the edge
            if (w.next != Direction.DOWN) {
                this.host.setSurface(w.next);
            }
            return;
        }

        // finished
        this.wrap = null;
        if (w.next != Direction.DOWN && !this.hasSupport(w.next)) {
            this.detach("wrapped onto nothing (" + w.surface + " around " + w.edge + ")");
            return;
        }
        this.bounceBan = null;
        if (w.next == Direction.DOWN) {
            this.land(); // walked over the top of a wall: ground again
            this.host.setYaw(w.surface.asRotation());
        }
        this.debug("outside corner " + w.surface + " -> " + w.next + " around " + w.edge + " (done)");
    }

    /** Yaw that makes the tilted model point along crawlHeading (inverse of the renderer's tilt). */
    private float headingYaw(Direction surface) {
        if (this.crawlHeading.lengthSquared() < 1.0E-6) {
            return this.host.getYaw();
        }
        Vector3f h = new Vector3f((float) this.crawlHeading.x, (float) this.crawlHeading.y, (float) this.crawlHeading.z);
        surfaceRotation(surface).conjugate().transform(h);
        return (float) (MathHelper.atan2(-h.x, h.z) * 57.29577951308232);
    }

    // =====================================================================
    // Client rendering state
    // =====================================================================

    private void updateRenderOrientation(@Nullable Direction surface) {
        Quaternionf target = surfaceRotation(surface)
                .mul(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - this.host.bodyYaw));
        this.prevRenderOrientation.set(this.renderOrientation);

        boolean upright = this.renderOrientation.transform(new Vector3f(0, 1, 0)).y > 0.999F;
        if (!this.orientationReady || (surface == null && upright)) {
            this.renderOrientation.set(target);   // ground: identical to vanilla rendering
        } else {
            this.renderOrientation.slerp(target, 0.3F); // glide between floor/wall/ceiling
        }
        if (!this.orientationReady) {
            this.prevRenderOrientation.set(this.renderOrientation);
            this.orientationReady = true;
        }
    }
}