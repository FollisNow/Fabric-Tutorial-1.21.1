package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.entity.shadow.ShadowSurface.Node;
import net.follis.goldenscarabmod.entity.shadow.ShadowSurface.Pose;
import net.follis.goldenscarabmod.entity.shadow.ShadowSurface;
import net.follis.goldenscarabmod.entity.shadow.WallShadowSilhouette;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Everything a shadow without a model needs, shared by WallShadowEntity and FloorShadowEntity.
 *
 * The shadow lives on the surface of blocks (see ShadowSurface). getPos() is the "anchor" point ON the
 * surface plane. The drawing is anchored to it either at the FEET (anchor = 1: the figure stands on the
 * point, used by the wall shadow on a wall) or at the CENTRE (anchor = 0: the figure is centred on it,
 * used when lying on a floor). The anchor ramps smoothly between the two.
 *
 * The hitbox is a thin slab standing out of the surface plane, covering the figure.
 *
 * Shared: pose + movement, hitbox, networking, targeting and the attack
 *   STALK (go under the target) -> TELEGRAPH (stop and swell, dodgeable) -> STRIKE (damage pulse) -> RETREAT.
 * A subclass decides: which surfaces it may use, what it does while IDLE, where it retreats to.
 */
public abstract class AbstractShadowEntity extends MobEntity {
    // ------------------------------------------------------------------ tuning
    public static final int TELEGRAPH_TICKS = 20;
    public static final int STRIKE_TICKS = 8;
    public static final float BASE_ALPHA = 0.85f;
    /** Upper bound of the animated scale (used for the render culling box). */
    public static final float MAX_ANIM_SCALE = 1.8f;
    /** The strike only reaches targets whose feet are at most this far above the floor it is on. */
    public static final double STRIKE_REACH_HEIGHT = 1.3;

    /** Like your boss tests: true = ignore players and go for hostile mobs instead. */
    protected static final boolean TEST_TARGET_HOSTILE_MOBS = false;

    private static final double HIT_THICKNESS = 0.05;   // thin: the shadow is flat
    private static final double TARGET_RANGE = 24.0;
    private static final double STRIKE_RADIUS = 1.5;
    private static final int STALK_TIMEOUT = 240;
    private static final int RETREAT_TIMEOUT = 200;
    private static final int PATH_REPLAN_TICKS = 8;
    private static final int PATH_MAX_NODES = 2400;   // cells are half blocks, so 4x the nodes per area
    private static final int FLOOR_RETRY_TICKS = 20;
    private static final float TURN_RATE = 0.35f;     // radians per tick
    private static final float ANCHOR_RATE = 0.06f;   // per tick

    public enum ShadowState {
        IDLE, STALK, TELEGRAPH, STRIKE, RETREAT;

        public static ShadowState byOrdinal(int i) {
            ShadowState[] all = values();
            return all[Math.floorMod(i, all.length)];
        }
    }

    // ------------------------------------------------------------------ synced data
    private static final TrackedData<Direction> FACE = DataTracker.registerData(AbstractShadowEntity.class, TrackedDataHandlerRegistry.FACING);
    private static final TrackedData<Direction> UP = DataTracker.registerData(AbstractShadowEntity.class, TrackedDataHandlerRegistry.FACING);
    private static final TrackedData<Float> TILT = DataTracker.registerData(AbstractShadowEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> STATE = DataTracker.registerData(AbstractShadowEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> SILHOUETTE = DataTracker.registerData(AbstractShadowEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> ANCHOR = DataTracker.registerData(AbstractShadowEntity.class, TrackedDataHandlerRegistry.FLOAT);

    // ------------------------------------------------------------------ state
    /** False while the super constructor runs (attributes / our fields do not exist yet). */
    private boolean ready;

    // both sides
    private int stateStartAge;
    private ShadowState cachedState = ShadowState.IDLE;
    private ShadowState previousState = ShadowState.IDLE;

    // client only
    private float tiltPrev;
    private float tiltRender;
    private float anchorPrev;
    private float anchorRender;
    private boolean smoothingInitialised;
    // The tracked face flips as soon as the server crosses a corner, but the client position needs a few
    // ticks to catch up. The renderer may need the previous face for that short while.
    private Direction lastFace = Direction.UP;
    private Direction lastUp = Direction.NORTH;
    @Nullable private Direction oldFace;
    @Nullable private Direction oldUp;
    private int oldSinceAge;
    /** Client only: render cache that stops the drawing's start face from flip-flopping at an edge. */
    @Nullable public Direction renderFace;
    @Nullable public Direction renderUp;

    // server only
    @Nullable private Pose pose;
    @Nullable private LivingEntity shadowTarget;
    private int attackCooldown = 40;
    @Nullable private Vec3d desiredHeading;
    @Nullable private Direction cachedEdge;
    @Nullable private Node cachedNode;
    @Nullable private Object cachedKey;
    private int cachedAge = -1000;
    private boolean pathFailed;
    private int floorRetryAge = -1000;

    protected AbstractShadowEntity(EntityType<? extends AbstractShadowEntity> type, World world) {
        super(type, world);
        this.noClip = true;
        this.setNoGravity(true);
        this.experiencePoints = 10;
        this.ready = true;
        this.setBoundingBox(this.calculateBoundingBox());
    }

    // ------------------------------------------------------------------ what subclasses decide

    /** May the shadow stand on / travel over this face? (Also used to filter pathfinding.) */
    protected abstract boolean isNodeAllowed(Node node);

    /** Behaviour while no attack is running. `target` can be null. */
    protected abstract void tickIdle(@Nullable LivingEntity target);

    /** Where to go after a strike. */
    protected abstract boolean isRetreatGoal(Node node);

    /** Ticks to wait after an attack before the next one. */
    protected abstract int nextAttackCooldown();

    protected double attackRange() { return 14.0; }

    /** Opacity when calm (it goes to 1 while attacking). */
    public float getBaseAlpha() { return BASE_ALPHA; }

    /** 1 = the drawing stands on the entity position (feet), 0 = it is centred on it. Ramps smoothly. */
    protected float getAnchorTarget() { return 0.0f; }

    // ------------------------------------------------------------------ data tracker

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(FACE, Direction.UP);
        builder.add(UP, Direction.NORTH);
        builder.add(TILT, 0.0f);
        builder.add(STATE, ShadowState.IDLE.ordinal());
        builder.add(SILHOUETTE, WallShadowSilhouette.PLAYER.ordinal());
        builder.add(ANCHOR, 0.0f);
    }

    public Direction getFace() { return this.dataTracker.get(FACE); }
    public Direction getUp() { return this.dataTracker.get(UP); }
    public ShadowState getShadowState() { return ShadowState.byOrdinal(this.dataTracker.get(STATE)); }
    public ShadowState getPreviousShadowState() { return previousState; }
    public float getAnchor() { return this.dataTracker.get(ANCHOR); }

    public WallShadowSilhouette getSilhouette() {
        return WallShadowSilhouette.byOrdinal(this.dataTracker.get(SILHOUETTE));
    }

    public void setSilhouette(WallShadowSilhouette silhouette) {
        this.dataTracker.set(SILHOUETTE, silhouette.ordinal());
    }

    /** Ticks since the current state began, with partial tick. */
    public float getStateAge(float tickDelta) {
        return this.age - this.stateStartAge + tickDelta;
    }

    /** Smoothed rotation of the silhouette inside its surface plane (radians, from "up" towards "right"). */
    public float getRenderTilt(float tickDelta) {
        return tiltPrev + wrapRad(tiltRender - tiltPrev) * tickDelta;
    }

    /** Smoothed anchor (see getAnchorTarget). */
    public float getRenderAnchor(float tickDelta) {
        return anchorPrev + (anchorRender - anchorPrev) * tickDelta;
    }

    /** The face this shadow was on just before the latest corner, for a few ticks after crossing it (else null). */
    @Nullable
    public Direction getRecentOldFace() {
        return age - oldSinceAge <= 8 ? oldFace : null;
    }

    @Nullable
    public Direction getRecentOldUp() {
        return age - oldSinceAge <= 8 ? oldUp : null;
    }

    protected void setShadowState(ShadowState state) {
        this.dataTracker.set(STATE, state.ordinal());
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (!ready) return;
        if (FACE.equals(data) || UP.equals(data) || TILT.equals(data) || SILHOUETTE.equals(data) || ANCHOR.equals(data)) {
            this.setBoundingBox(this.calculateBoundingBox());
        }
        if (STATE.equals(data)) {
            this.previousState = this.cachedState;
            this.cachedState = getShadowState();
            this.stateStartAge = this.age;
        }
    }

    // ------------------------------------------------------------------ hitbox

    /**
     * A thin slab standing out of the surface plane, covering the figure (centred on it, or standing on the
     * anchor point, depending on the anchor).
     *
     * A hitbox is always aligned with the world axes, so it cannot turn. It follows the drawing like this:
     * the figure's centre is moved along the figure's own "up" (which includes the tilt), and the box is the
     * smallest axis-aligned box around the figure's rectangle turned by the tilt. At 0, 90, 180 and 270 degrees
     * it is exactly the figure; in between it is a little bigger than the figure (the corners of a turned
     * rectangle).
     *
     * If the compiler says this method does not exist in your mappings, it is the one that
     * Entity#setPosition calls to rebuild the box (the one AbstractDecorationEntity overrides) - use
     * that name instead.
     */
    @Override
    protected Box calculateBoundingBox() {
        if (!ready) return super.calculateBoundingBox();
        Direction face = getFace();
        Direction up = getUp();
        Direction right = ShadowSurface.cross(up, face);
        if (right == null) return super.calculateBoundingBox();

        WallShadowSilhouette silhouette = getSilhouette();
        double scale = getScale();
        double halfH = silhouette.hitHeight() * scale * 0.5;
        double halfW = silhouette.hitWidth() * scale * 0.5;

        // the figure's own axes: up' = cos*up + sin*right (same convention as the drawing)
        float tilt = this.dataTracker.get(TILT);
        double cos = Math.cos(tilt);
        double sin = Math.sin(tilt);
        Vec3d figureUp = ShadowSurface.vec(up).multiply(cos).add(ShadowSurface.vec(right).multiply(sin));

        // half sizes of the box around the turned rectangle, along the face's own `right` and `up` axes
        double extentRight = halfW * Math.abs(cos) + halfH * Math.abs(sin);
        double extentUp = halfW * Math.abs(sin) + halfH * Math.abs(cos);

        // the figure's centre sits this far along its own up from the anchor point
        double centreUp = getAnchor() * silhouette.feetBelowCenter() * scale;
        Vec3d p = getPos();
        Vec3d centre = p.add(figureUp.multiply(centreUp));

        double[] lo = new double[3];
        double[] hi = new double[3];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int i = axis.ordinal();
            if (axis == face.getAxis()) {
                double c = axis.choose(p.x, p.y, p.z);
                if (face.getDirection() == Direction.AxisDirection.POSITIVE) {
                    lo[i] = c;
                    hi[i] = c + HIT_THICKNESS;
                } else {
                    lo[i] = c - HIT_THICKNESS;
                    hi[i] = c;
                }
            } else {
                double c = axis.choose(centre.x, centre.y, centre.z);
                double half = axis == up.getAxis() ? extentUp : extentRight;
                lo[i] = c - half;
                hi[i] = c + half;
            }
        }
        return new Box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }

    /** The drawing can reach well past the hitbox, so cull against a bigger box to avoid popping at screen edges. */
    @Override
    public Box getVisibilityBoundingBox() {
        WallShadowSilhouette s = getSilhouette();
        double reach = Math.hypot(s.width(), s.height()) * getScale() * MAX_ANIM_SCALE;
        return getBoundingBox().expand(reach);
    }

    // ------------------------------------------------------------------ "it is not a body" behaviour

    @Override public boolean isPushable() { return false; }
    @Override public void pushAwayFrom(Entity entity) { }
    @Override public void takeKnockback(double strength, double x, double z) { }
    @Override public boolean isFireImmune() { return true; }
    @Override public boolean isDisallowedInPeaceful() { return true; }

    @Override
    public void travel(Vec3d movementInput) {
        // all movement is done by hand on the surface graph
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source)
                || source.isOf(DamageTypes.IN_WALL)
                || source.isOf(DamageTypes.DROWN)
                || source.isOf(DamageTypes.CRAMMING)
                || source.isIn(DamageTypeTags.IS_FALL)
                || source.isIn(DamageTypeTags.IS_FIRE);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_ENDERMAN_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_ENDERMAN_DEATH; }

    // ------------------------------------------------------------------ save / load

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putString("Silhouette", getSilhouette().id());
        nbt.putString("Face", getFace().asString());
        nbt.putString("Up", getUp().asString());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Silhouette")) {
            setSilhouette(WallShadowSilhouette.byId(nbt.getString("Silhouette")));
        }
        Direction face = Direction.byName(nbt.getString("Face"));
        if (face != null) this.dataTracker.set(FACE, face);
        Direction up = Direction.byName(nbt.getString("Up"));
        if (up != null) this.dataTracker.set(UP, up);
        this.pose = null; // re-validated against the world on the next server tick
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient) {
            shadowClientTick();
        } else {
            shadowServerTick();
        }
    }

    private void shadowClientTick() {
        Direction face = getFace();
        Direction up = getUp();
        if (face != lastFace || up != lastUp) {
            oldFace = lastFace;
            oldUp = lastUp;
            oldSinceAge = age;
            lastFace = face;
            lastUp = up;
        }

        float tiltTarget = this.dataTracker.get(TILT);
        float anchorTarget = this.dataTracker.get(ANCHOR);
        if (!smoothingInitialised) {
            smoothingInitialised = true;
            tiltPrev = tiltRender = tiltTarget;
            anchorPrev = anchorRender = anchorTarget;
            return;
        }
        tiltPrev = tiltRender;
        tiltRender = wrapRad(tiltRender + wrapRad(tiltTarget - tiltRender) * 0.5f);
        anchorPrev = anchorRender;
        anchorRender += (anchorTarget - anchorRender) * 0.5f;
    }

    private void shadowServerTick() {
        if (!ready || !isAlive()) return;
        World world = getWorld();

        if (pose == null) {
            if (!restoreOrSnap()) {
                discard();
                return;
            }
        } else if (age % 10 == 0 && !ShadowSurface.isValid(world, pose.node())) {
            if (!snapToSurface()) {
                discard();
                return;
            }
        }

        if (shadowTarget != null && !shadowTarget.isAlive()) shadowTarget = null;
        if (age % 10 == 0) shadowTarget = findTarget();
        if (attackCooldown > 0) attackCooldown--;
        desiredHeading = null;

        switch (getShadowState()) {
            case IDLE -> tickIdleState();
            case STALK -> tickStalk();
            case TELEGRAPH -> tickTelegraph();
            case STRIKE -> tickStrike();
            case RETREAT -> tickRetreat();
        }

        steerTilt(desiredHeading);

        // anchor: ease towards the wanted value (1 = feet on the point, 0 = centred on it)
        float anchor = getAnchor();
        float wanted = MathHelper.clamp(getAnchorTarget(), 0.0f, 1.0f);
        float next = Math.round((anchor + MathHelper.clamp(wanted - anchor, -ANCHOR_RATE, ANCHOR_RATE)) * 1000.0f) / 1000.0f;
        if (next != anchor) this.dataTracker.set(ANCHOR, next);
    }

    // ------------------------------------------------------------------ states

    private void tickIdleState() {
        LivingEntity t = shadowTarget;
        if (t != null && attackCooldown <= 0 && squaredDistanceTo(t) <= attackRange() * attackRange()) {
            pathFailed = false;
            floorRetryAge = -1000;
            setShadowState(ShadowState.STALK);
            return;
        }
        tickIdle(t);
    }

    private void tickStalk() {
        LivingEntity t = shadowTarget;
        if (t == null) {
            setShadowState(ShadowState.IDLE);
            return;
        }
        int stateAge = age - stateStartAge;
        Node floor = floorNodeUnder(t);
        if (stateAge > STALK_TIMEOUT || floor == null) {
            attackCooldown = 60;
            setShadowState(ShadowState.RETREAT);
            return;
        }

        Node cur = pose.node();
        Vec3d p = pose.pos();
        double dx = p.x - t.getX();
        double dz = p.z - t.getZ();
        double dy = t.getY() - p.y;
        // under the target, on the floor, and the target is within reach above that floor: wind up
        if (cur.face() == Direction.UP && dx * dx + dz * dz < 0.8 * 0.8 && dy >= -0.6 && dy <= STRIKE_REACH_HEIGHT) {
            playSound(SoundEvents.ENTITY_ENDERMAN_STARE, 0.7f, 0.5f);
            setShadowState(ShadowState.TELEGRAPH);
            return;
        }

        if (cur.equals(floor)) {
            // on the right floor cell: home in on the exact spot
            moveByLimited(new Vec3d(t.getX() - p.x, 0, t.getZ() - p.z), speed(0.8));
            return;
        }

        if (age >= floorRetryAge) {
            moveToward(n -> n.equals(floor), floor, speed(0.8));
            if (pathFailed) floorRetryAge = age + FLOOR_RETRY_TICKS;   // cannot get there (e.g. 2 blocks up): do not search every tick
        } else {
            approachNearest(t, stateAge);
        }
    }

    /** The target cannot be reached: get as close as the surfaces allow, and wait there. */
    private void approachNearest(LivingEntity t, int stateAge) {
        Vec3d targetPos = t.getPos();
        Node near = ShadowSurface.bestNode(getWorld(), pose.node(), this::isNodeAllowed,
                n -> n.face() == Direction.UP ? n.center().squaredDistanceTo(targetPos) : Double.POSITIVE_INFINITY,
                PATH_MAX_NODES);
        if (near != null && !near.equals(pose.node())) {
            moveToward(n -> n.equals(near), near, speed(0.8));
        } else if (stateAge > 80) {
            attackCooldown = 60;
            setShadowState(ShadowState.RETREAT);
        }
    }

    private void tickTelegraph() {
        // frozen on the floor: the player can step away
        if (shadowTarget != null) {
            desiredHeading = shadowTarget.getPos().subtract(pose.pos());
        }
        if (age - stateStartAge >= TELEGRAPH_TICKS) {
            setShadowState(ShadowState.STRIKE);
            doStrike();
        }
    }

    private void tickStrike() {
        if (age - stateStartAge >= STRIKE_TICKS) {
            attackCooldown = nextAttackCooldown();
            setShadowState(ShadowState.RETREAT);
        }
    }

    private void tickRetreat() {
        boolean arrived = isRetreatGoal(pose.node()) || moveToward(this::isRetreatGoal, "retreat", speed(0.6));
        if (arrived || age - stateStartAge > RETREAT_TIMEOUT) {
            setShadowState(ShadowState.IDLE);
        }
    }

    private void doStrike() {
        Vec3d c = pose.pos();
        double r = STRIKE_RADIUS * getScale();
        // only reaches what stands on this floor (or a jump above it), not something 2 blocks up
        Box zone = new Box(c.x - r, c.y - 0.5, c.z - r, c.x + r, c.y + STRIKE_REACH_HEIGHT, c.z + r);
        float damage = (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);

        for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, zone, this::isValidTarget)) {
            double dx = e.getX() - c.x;
            double dz = e.getZ() - c.z;
            double reach = r + e.getWidth() * 0.5;
            if (dx * dx + dz * dz > reach * reach) continue;
            if (e.damage(getDamageSources().mobAttack(this), damage)) {
                e.setVelocity(e.getVelocity().add(0.0, 0.5, 0.0));
                e.velocityModified = true;
            }
        }

        playSound(SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 1.0f, 0.7f);
        if (getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 0.1, c.z, 20, 0.6, 0.1, 0.6, 0.02);
        }
    }

    // ------------------------------------------------------------------ targeting

    protected boolean isValidTarget(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof AbstractShadowEntity) return false;
        if (TEST_TARGET_HOSTILE_MOBS) return e instanceof HostileEntity;
        return e instanceof PlayerEntity player && !player.isCreative() && !player.isSpectator();
    }

    @Nullable
    private LivingEntity findTarget() {
        Box box = getBoundingBox().expand(TARGET_RANGE);
        List<LivingEntity> candidates = getWorld().getEntitiesByClass(LivingEntity.class, box, this::isValidTarget);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity e : candidates) {
            double d = squaredDistanceTo(e);
            if (d < bestDistance) {
                bestDistance = d;
                best = e;
            }
        }
        return best;
    }

    /** The floor face the target is standing on (exact slab / stair tread), searching a few blocks down. */
    @Nullable
    protected Node floorNodeUnder(LivingEntity t) {
        return ShadowSurface.floorNodeAt(getWorld(), t.getX(), t.getY(), t.getZ(), 1, 14);
    }

    // ------------------------------------------------------------------ surface movement (for subclasses too)

    protected Pose pose() { return Objects.requireNonNull(pose); }

    @Nullable
    protected LivingEntity getShadowTarget() { return shadowTarget; }

    /** True when the last path search found no way to its goal. */
    protected boolean isPathFailed() { return pathFailed; }

    protected double speed(double factor) {
        return getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED) * factor;
    }

    /**
     * Walks one step along the shortest allowed surface path to a node that satisfies `goal`.
     * `key` identifies the goal so the cached path is dropped when the goal changes.
     * Returns true if already standing on a goal node. Sets pathFailed when there is no path.
     */
    protected boolean moveToward(Predicate<Node> goal, Object key, double speed) {
        Node cur = pose.node();
        if (goal.test(cur)) return true;

        boolean stale = cachedNode == null
                || !cachedNode.equals(cur)
                || !Objects.equals(cachedKey, key)
                || age - cachedAge >= PATH_REPLAN_TICKS;
        if (stale) {
            cachedEdge = ShadowSurface.nextEdge(getWorld(), cur, goal, this::isNodeAllowed, PATH_MAX_NODES);
            cachedNode = cur;
            cachedKey = key;
            cachedAge = age;
            pathFailed = cachedEdge == null;
        }
        if (cachedEdge == null) return false;

        // aim for the centre of the neighbouring cell, measured in the unfolded plane
        Vec3d normal = ShadowSurface.vec(cur.face());
        Vec3d aim = cur.center().add(ShadowSurface.vec(cachedEdge));
        Vec3d delta = aim.subtract(pose.pos());
        delta = delta.subtract(normal.multiply(delta.dotProduct(normal)));
        moveByLimited(delta, speed);
        return false;
    }

    /** Moves towards `delta` (a tangent vector), at most `speed` blocks this tick, and turns to face it. */
    protected void moveByLimited(Vec3d delta, double speed) {
        double len = delta.length();
        if (len < 1.0E-5) return;
        desiredHeading = delta;
        tryMove(delta.multiply(Math.min(1.0, speed / len)));
    }

    /** Moves by exactly this tangent vector (no speed limit), skipping parts that would leave allowed surfaces. */
    protected void tryMove(Vec3d move) {
        pose = ShadowSurface.moveBy(getWorld(), pose, move, this::isNodeAllowed);
        applyPose();
    }

    /** Nudges along one direction without ever leaving the current plane (stops at edges that would fold). */
    protected void tryMoveFlat(Direction dir, double dist) {
        if (dist < 1.0E-6) return;
        Pose next = ShadowSurface.moveAlong(getWorld(), pose, dir, dist, true);
        if (isNodeAllowed(next.node())) {
            pose = next;
            applyPose();
        }
    }

    private void applyPose() {
        // face and up first, so the hitbox that setPosition rebuilds already matches
        this.dataTracker.set(FACE, pose.node().face());
        this.dataTracker.set(UP, pose.up());
        this.setPosition(pose.pos());
    }

    /** Turns the silhouette smoothly towards the wanted heading (walls: always upright, like gravity). */
    private void steerTilt(@Nullable Vec3d wanted) {
        Node node = pose.node();
        if (node.face().getAxis().isHorizontal()) {
            wanted = new Vec3d(0, 1, 0);
        }
        if (wanted == null || wanted.lengthSquared() < 1.0E-6) return;
        Direction right = ShadowSurface.cross(pose.up(), node.face());
        if (right == null) return;

        double goal = Math.atan2(
                wanted.dotProduct(ShadowSurface.vec(right)),
                wanted.dotProduct(ShadowSurface.vec(pose.up())));
        float tilt = this.dataTracker.get(TILT);
        float diff = wrapRad((float) goal - tilt);
        tilt = wrapRad(tilt + MathHelper.clamp(diff, -TURN_RATE, TURN_RATE));
        this.dataTracker.set(TILT, tilt);
    }

    // ------------------------------------------------------------------ placing on a surface

    private boolean restoreOrSnap() {
        Direction face = getFace();
        Direction up = getUp();
        Node node = ShadowSurface.nodeAt(getWorld(), getPos(), face);
        if (node != null && ShadowSurface.cross(up, face) != null) {
            pose = new Pose(getPos(), node, up);
            applyPose();
            return true;
        }
        return snapToSurface();
    }

    /** Finds the nearest surface (touching cells first, then straight down) and sits on it. */
    private boolean snapToSurface() {
        World world = getWorld();
        BlockPos here = ShadowSurface.cellOf(getPos());
        Direction[] order = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP};

        for (Direction d : order) {
            Node n = new Node(here.offset(d), d.getOpposite());
            if (ShadowSurface.isValid(world, n)) {
                placeOn(n);
                return true;
            }
        }
        Node floor = ShadowSurface.floorNodeAt(world, getX(), getY(), getZ(), 0, 48);
        if (floor != null) {
            placeOn(floor);
            return true;
        }
        return false;
    }

    private void placeOn(Node node) {
        Direction up = node.face().getAxis().isHorizontal() ? Direction.UP : Direction.NORTH;
        pose = new Pose(node.center(), node, up);
        cachedNode = null;
        this.dataTracker.set(TILT, 0.0f);
        applyPose();
    }

    private static float wrapRad(float a) {
        while (a > Math.PI) a -= (float) (Math.PI * 2);
        while (a < -Math.PI) a += (float) (Math.PI * 2);
        return a;
    }
}