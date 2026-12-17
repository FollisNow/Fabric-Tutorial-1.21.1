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
 * A shadow that swims in the floor like a piranha: it circles its target at a distance, then dashes under
 * their feet, swells (dodgeable), strikes and darts away again.
 *
 * It is grounded: it only uses floors, and can climb ONE block at a time (a full block, a slab, a stair
 * tread - anything with a rise of at most 1 block). It never climbs a 2-block wall, and its strike only
 * reaches targets standing on its floor (or jumping just above it), so it cannot hit you 2 blocks up. It
 * still tries to get to you: it goes as close as the floor allows and waits there.
 */
public class FloorShadowEntity extends AbstractShadowEntity {
    private static final double ORBIT_RADIUS = 5.5;
    private static final float ORBIT_SPEED = 0.05f;        // radians per tick, while it keeps pace
    private static final double RETREAT_DISTANCE = 5.0;

    private float orbitAngle;
    private int orbitDirection;

    public FloorShadowEntity(EntityType<? extends FloorShadowEntity> type, World world) {
        super(type, world);
        this.orbitDirection = random.nextBoolean() ? 1 : -1;
        this.orbitAngle = random.nextFloat() * (float) (Math.PI * 2);
    }

    public static DefaultAttributeContainer.Builder createFloorShadowAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 16.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.26)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0);
    }

    // ------------------------------------------------------------------ where it may swim

    @Override
    protected boolean isNodeAllowed(Node n) {
        if (n.face() == Direction.UP) return true;
        // a vertical face is only allowed when it is a rise of at most 1 block (slab, stair tread, full block):
        // the cell two cells (= 1 block) above it must be free
        return n.face().getAxis().isHorizontal() && !ShadowSurface.isSolid(getWorld(), n.cell().up(2));
    }

    @Override
    protected boolean isRetreatGoal(Node n) {
        LivingEntity t = getShadowTarget();
        return n.face() == Direction.UP
                && (t == null || horizontalDistanceSq(n.center(), t) >= RETREAT_DISTANCE * RETREAT_DISTANCE);
    }

    @Override
    protected int nextAttackCooldown() {
        orbitDirection = -orbitDirection;      // change its mind about which way to circle
        return 50 + random.nextInt(50);        // a restless piranha
    }

    @Override
    protected double attackRange() { return 12.0; }

    // ------------------------------------------------------------------ idle: circle the target

    @Override
    protected void tickIdle(@Nullable LivingEntity target) {
        if (target == null) return;

        double radius = ORBIT_RADIUS + Math.sin(age * 0.07);
        double gx = target.getX() + Math.cos(orbitAngle) * radius;
        double gz = target.getZ() + Math.sin(orbitAngle) * radius;
        Node goal = ShadowSurface.floorNodeAt(getWorld(), gx, target.getY(), gz, 4, 10);
        if (goal == null) {
            orbitAngle += orbitDirection * 0.3f;   // a hole or a wall is in the way: skip ahead
            return;
        }

        // only advance round the circle once it has (nearly) caught up with its orbit point
        Vec3d here = pose().pos();
        Vec3d there = goal.center();
        double dx = there.x - here.x;
        double dz = there.z - here.z;
        if (dx * dx + dz * dz < 2.5 * 2.5) {
            orbitAngle += orbitDirection * ORBIT_SPEED;
        }
        moveToward(n -> n.equals(goal), goal, speed(0.6));
        if (isPathFailed()) {
            orbitAngle += orbitDirection * 0.3f;   // that spot is out of reach (too high): try another
        }
    }

    private static double horizontalDistanceSq(Vec3d p, LivingEntity e) {
        double dx = p.x - e.getX();
        double dz = p.z - e.getZ();
        return dx * dx + dz * dz;
    }
}