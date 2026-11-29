package net.follis.goldenscarabmod.entity.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;

/**
 * Procedural walk cycle for the ant's six legs, computed every frame from limbSwing / limbSwingAmount exactly like the
 * vanilla spider does (no keyframes). The offsets are ADDED on top of each leg's rest pose, so call this after
 * resetTransform and after the keyframe animations.
 *
 * Insects walk with an alternating tripod gait, so instead of the spider's four phases there are two:
 * <ul>
 *   <li>tripod A: left front, right middle, left back</li>
 *   <li>tripod B: right front, left middle, right back (half a cycle later)</li>
 * </ul>
 * Each leg swings back and forth around the vertical axis (yaw) and is lifted (roll) only while it swings forward.
 */
public final class AntWalkAnimation {
    /** How fast the cycle runs per unit of limbSwing (the vanilla spider uses 0.6662 with a doubled yaw, ~1.33). */
    private static final float FREQUENCY = 1.3F;
    /** Forward/back swing of the foot, in radians. */
    private static final float SWING = 0.45F;
    /** How far a leg is raised while it swings forward, in radians. */
    private static final float LIFT = 0.45F;

    private AntWalkAnimation() {}

    public static void apply(ModelPart leftFront, ModelPart leftMid, ModelPart leftBack,
                             ModelPart rightFront, ModelPart rightMid, ModelPart rightBack,
                             float limbSwing, float limbSwingAmount) {
        if (limbSwingAmount < 0.001F) return; // standing still: keep the rest pose

        animateLeg(leftFront, true, 0.0F, limbSwing, limbSwingAmount);
        animateLeg(rightMid, false, 0.0F, limbSwing, limbSwingAmount);
        animateLeg(leftBack, true, 0.0F, limbSwing, limbSwingAmount);

        animateLeg(rightFront, false, (float) Math.PI, limbSwing, limbSwingAmount);
        animateLeg(leftMid, true, (float) Math.PI, limbSwing, limbSwingAmount);
        animateLeg(rightBack, false, (float) Math.PI, limbSwing, limbSwingAmount);
    }

    private static void animateLeg(ModelPart leg, boolean left, float phase, float limbSwing, float amount) {
        float angle = limbSwing * FREQUENCY + phase;

        // The foot moves forward while sin(angle) > 0 (that is when the leg is lifted) and back while it is on the ground.
        float forward = -MathHelper.cos(angle) * SWING * amount;
        float lift = Math.max(0.0F, MathHelper.sin(angle)) * LIFT * amount;

        // Model space: +Z is backwards, left legs stick out toward +X and right legs toward -X, so a positive yaw swings
        // a left leg forward and a right leg backward. The same mirroring applies to the roll that lifts the foot.
        leg.yaw += left ? forward : -forward;
        leg.roll += left ? -lift : lift;
    }
}