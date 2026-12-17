package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.entity.custom.AbstractShadowEntity;
import net.minecraft.util.math.MathHelper;

/**
 * There is no skeleton to animate, so "animation" means three things applied to the drawing:
 *  - alpha  (fade in / out, darkening while winding up, flicker when hurt)
 *  - scale  (breathing, growing during the telegraph, punch on the strike) - around the anchor point
 *  - ripple (whole rows of pixels slide sideways by a pixel or two, like heat haze; whole pixels only, so
 *            the drawing never tears)
 *
 * All functions are stateless: they only read the entity's state and age.
 */
public final class ShadowAnimations {
    private static final float FADE_IN_TICKS = 12f;

    private ShadowAnimations() {}

    public static float alpha(AbstractShadowEntity e, float tickDelta) {
        float t = e.age + tickDelta;
        float a = e.getBaseAlpha() * MathHelper.clamp(t / FADE_IN_TICKS, 0f, 1f);

        if (e.deathTime > 0) {
            a *= 1f - MathHelper.clamp((e.deathTime + tickDelta) / 20f, 0f, 1f);
        }

        float stateAge = e.getStateAge(tickDelta);
        switch (e.getShadowState()) {
            case STALK -> a = MathHelper.lerp(MathHelper.clamp(stateAge / 10f, 0f, 1f), a, Math.max(a, 0.85f));
            case TELEGRAPH -> {
                float p = MathHelper.clamp(stateAge / AbstractShadowEntity.TELEGRAPH_TICKS, 0f, 1f);
                a = MathHelper.lerp(p, Math.max(a, 0.85f), 1f);              // gets darker...
                a *= 0.88f + 0.12f * MathHelper.sin(t * (0.6f + 1.4f * p));   // ...and pulses faster
            }
            case STRIKE -> a = 1f;
            default -> { }
        }

        if (e.hurtTime > 0) {
            a *= 0.55f + 0.45f * Math.abs(MathHelper.sin(t * 1.7f));
        }
        return MathHelper.clamp(a, 0f, 1f);
    }

    /** Multiplier on the drawn size (the hitbox is not affected). */
    public static float scale(AbstractShadowEntity e, float tickDelta) {
        float t = e.age + tickDelta;
        float s = 1f + 0.025f * MathHelper.sin(t * 0.12f);   // slow breathing
        float stateAge = e.getStateAge(tickDelta);

        switch (e.getShadowState()) {
            case TELEGRAPH -> {
                float p = MathHelper.clamp(stateAge / AbstractShadowEntity.TELEGRAPH_TICKS, 0f, 1f);
                s *= 1f + 0.35f * p * p;                                   // swells under the target
            }
            case STRIKE -> {
                float p = MathHelper.clamp(stateAge / AbstractShadowEntity.STRIKE_TICKS, 0f, 1f);
                s *= 1.35f + 0.35f * MathHelper.sin(p * (float) Math.PI);  // punch, then settle
            }
            case RETREAT -> {
                if (e.getPreviousShadowState() == AbstractShadowEntity.ShadowState.STRIKE) {
                    float p = MathHelper.clamp(stateAge / 12f, 0f, 1f);
                    s *= MathHelper.lerp(p, 1.35f, 1f);                    // shrink back after an attack
                }
            }
            default -> { }
        }
        return Math.min(s, AbstractShadowEntity.MAX_ANIM_SCALE);
    }

    /** How strong the ripple is right now (0.35 = barely, 3 = violent). */
    public static float rippleStrength(AbstractShadowEntity e, float tickDelta) {
        float stateAge = e.getStateAge(tickDelta);
        float strength = switch (e.getShadowState()) {
            case IDLE -> 0.35f;
            case STALK -> 1.0f;
            case TELEGRAPH -> 1.4f + 1.2f * MathHelper.clamp(stateAge / AbstractShadowEntity.TELEGRAPH_TICKS, 0f, 1f);
            case STRIKE -> 2.5f;
            case RETREAT -> 0.9f;
        };
        if (e.hurtTime > 0) strength += 2f;
        return strength;
    }

    /**
     * How many pixels the row at height `qy` (blocks, from the figure's centre) slides sideways right now.
     * Whole pixels only: with a small strength it is almost always 0.
     */
    public static int rowShift(float qy, float time, float strength) {
        return Math.round(strength * 1.5f * MathHelper.sin(qy * 9.0f + time * 0.25f));
    }
}