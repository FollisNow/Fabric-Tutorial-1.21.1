package net.follis.goldenscarabmod.effect;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import org.jetbrains.annotations.Nullable;

/**
 * Stacking bleed. The amplifier is the stack count minus one (amplifier 0 = 1 stack).
 * Every {@value #TICK_INTERVAL} ticks it deals (stacks) magic damage, but never kills:
 * it stops at 1 HP.
 *
 * Apply it with {@link #addStacks(LivingEntity, int, Entity)}, never by adding a
 * StatusEffectInstance by hand, so the stack cap and refresh rules stay in one place.
 */
public class BleedStackingEffect extends StatusEffect {
    /** How long (in ticks) the bleed lasts after the last stack was added. */
    public static final int DURATION = 100;
    /** Highest amplifier allowed (9 = 10 stacks). Must stay well below 127: amplifiers are saved as bytes. */
    public static final int MAX_AMPLIFIER = 9;
    /** Ticks between two bleed damage ticks. */
    public static final int TICK_INTERVAL = 10;

    protected BleedStackingEffect(StatusEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean applyUpdateEffect(LivingEntity entity, int amplifier) {
        // Never lethal: leave the entity at 1 HP at minimum
        float damage = Math.min(amplifier + 1, entity.getHealth() - 1.0F);
        if (damage > 0.0F) {
            entity.damage(entity.getDamageSources().magic(), damage);
            // Stop the bleed tick from giving the victim invulnerability frames against other attacks
            entity.timeUntilRegen = 0;
        }
        return true;
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return duration % TICK_INTERVAL == 0;
    }

    /**
     * Adds bleed stacks to the target (server side only) and refreshes the duration.
     * Safe to call from weapons, mixins, projectiles and mobs. Do NOT call it from inside
     * an effect's own tick: it modifies the target's active effects.
     *
     * @param source who caused the bleed (may be null); forwarded to addStatusEffect
     */
    public static void addStacks(LivingEntity target, int stacks, @Nullable Entity source) {
        if (target.getWorld().isClient || stacks <= 0) {
            return;
        }

        StatusEffectInstance current = target.getStatusEffect(ModEffects.BLEEDING);
        int currentAmplifier = current == null ? -1 : current.getAmplifier();
        int amplifier = Math.min(currentAmplifier + stacks, MAX_AMPLIFIER);

        // ambient = false, particles = false, icon = true
        target.addStatusEffect(
                new StatusEffectInstance(ModEffects.BLEEDING, DURATION, amplifier, false, false, true),
                source);
    }

    public static void addStacks(LivingEntity target, int stacks) {
        addStacks(target, stacks, null);
    }
}