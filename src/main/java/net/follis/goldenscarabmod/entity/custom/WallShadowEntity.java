package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.entity.shadow.ShadowSurface;
import net.follis.goldenscarabmod.entity.shadow.ShadowSurface.Node;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * A shadow cast on a wall, with a sense of gravity.
 *
 * Calm behaviour: it stands on a wall with its FEET ON THE GROUND (the lowest cell of the wall, right
 * where the wall meets the floor - exact for slabs, stairs and other partial blocks), and slides along
 * the wall to stay level with the target. When another wall would be clearly closer to the target it
 * travels there over whatever surfaces connect them (wall -> floor/ceiling -> wall) and settles again.
 *
 * Attack: it slips down onto the floor under the target (stalk), swells (telegraph), strikes, and goes
 * back to a wall. While on a wall the drawing stands on the entity position; on a floor it is centred on it
 * (the anchor ramps between the two).
 */
public class WallShadowEntity extends AbstractShadowEntity {
    /** Another resting place must be this much closer (blocks) before it is worth moving there. */
    private static final double GOAL_HYSTERESIS = 0.5;
    private static final int GOAL_REPLAN_TICKS = 8;
    private static final int GOAL_MAX_NODES = 2400;
    /** Do not shuffle for tiny movements of the target. */
    private static final double LATERAL_DEAD_ZONE = 0.25;
    /** Only rest at a wall whose ground is within this height of the target's feet. */
    private static final double MAX_HEIGHT_DIFF = 2.5;
    /** Blocks per tick it drops when it finds itself above the ground. */
    private static final double FALL_SPEED = 0.2;

    @Nullable private Node goal;
    private int goalAge = -1000;

    public WallShadowEntity(EntityType<? extends WallShadowEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createWallShadowAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)   // surface speed is derived from this
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 6.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0);
    }

    // ------------------------------------------------------------------ what makes it a *wall* shadow

    /** It can use every surface to get around: walls, floors and ceilings. */
    @Override
    protected boolean isNodeAllowed(Node n) {
        return true;
    }

    @Override
    protected boolean isRetreatGoal(Node n) {
        return n.face().getAxis().isHorizontal();
    }

    @Override
    protected int nextAttackCooldown() {
        return 120 + random.nextInt(240);   // mostly it just follows you
    }

    /** A shadow is not pitch black. It darkens when it attacks. */
    @Override
    public float getBaseAlpha() { return 0.6f; }

    /** On a wall the figure stands on the entity position (feet); elsewhere it is centred on it. */
    @Override
    protected float getAnchorTarget() {
        return pose().node().face().getAxis().isHorizontal() ? 1.0f : 0.0f;
    }

    // ------------------------------------------------------------------ idle: rest on a wall near the target

    @Override
    protected void tickIdle(@Nullable LivingEntity target) {
        Node cur = pose().node();

        // returns to a wall
        if (target == null) {
            goal = null;
            if (cur.face().getAxis().isHorizontal()) {
                settle(cur);
            } else {
                moveToward(n -> n.face().getAxis().isHorizontal(), "wall", speed(0.7));
            }
            return;
        }

        if (age - goalAge >= GOAL_REPLAN_TICKS) {
            replanGoal(cur, target);
        }

        // travels to another wall
        if (goal != null) {
            Node g = goal;
            if (moveToward(n -> n.equals(g), g, speed(0.8))) {
                goal = null;   // arrived
            }
            return;
        }

        // returns to a wall
        if (!cur.face().getAxis().isHorizontal()) {
            moveToward(n -> n.face().getAxis().isHorizontal(), "wall", speed(0.7));
            return;
        }

        trackLaterally(cur, target);
        settle(pose().node());
    }

    /** Picks the best resting place (a wall cell standing on the ground) and decides whether it is worth going there. */
    private void replanGoal(Node cur, LivingEntity target) {
        goalAge = age;
        Node best = ShadowSurface.bestNode(getWorld(), cur, this::isNodeAllowed, n -> restScore(n, target), GOAL_MAX_NODES);
        if (best == null || best.equals(cur)) {
            goal = null;
            return;
        }
        double curScore = restScore(cur, target);
        boolean worthIt = Double.isInfinite(curScore) || restScore(best, target) + GOAL_HYSTERESIS < curScore;
        goal = worthIt ? best : null;
    }

    /** Lower is better. Only wall cells that stand on the ground count. */
    private double restScore(Node n, LivingEntity target) {
        if (!isBaseWallNode(n)) return Double.POSITIVE_INFINITY;
        double groundY = n.cell().getY() * ShadowSurface.CELL;
        if (Math.abs(groundY - target.getY()) > MAX_HEIGHT_DIFF) return Double.POSITIVE_INFINITY;
        Vec3d c = n.center();
        double dx = c.x - target.getX();
        double dz = c.z - target.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** A wall cell whose bottom is exactly the ground in front of it (the cell below the front cell is solid). */
    private boolean isBaseWallNode(Node n) {
        if (!n.face().getAxis().isHorizontal()) return false;
        return ShadowSurface.isSolid(getWorld(), n.cell().offset(n.face()).down());
    }

    /** Slides along THIS wall (never folding onto another face by itself) to stay level with the target. */
    private void trackLaterally(Node cur, LivingEntity target) {
        Direction.Axis lateralAxis = cur.face().getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        Vec3d p = pose().pos();
        double d = lateralAxis.choose(target.getX(), target.getY(), target.getZ()) - lateralAxis.choose(p.x, p.y, p.z);
        if (Math.abs(d) <= LATERAL_DEAD_ZONE) return;
        double step = Math.min(Math.abs(d), speed(0.5)); // was 0.85
        tryMoveFlat(Direction.from(lateralAxis, d > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE), step);
    }

    /**
     * Gravity: if the cell is above the ground it falls down the wall; on the ground it sits right at the
     * bottom of its cell, i.e. the feet are exactly on the floor line.
     */
    private void settle(Node wall) {
        double bottom = wall.cell().getY() * ShadowSurface.CELL;
        double y = pose().pos().y;
        if (!isBaseWallNode(wall)) {
            tryMoveFlat(Direction.DOWN, FALL_SPEED);
        } else if (y - bottom > 0.01) {
            tryMoveFlat(Direction.DOWN, Math.min(y - bottom, FALL_SPEED));
        }
    }
}