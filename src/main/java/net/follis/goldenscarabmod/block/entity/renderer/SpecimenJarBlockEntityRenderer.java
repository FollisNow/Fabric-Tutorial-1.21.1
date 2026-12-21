package net.follis.goldenscarabmod.block.entity.renderer;

import net.follis.goldenscarabmod.block.custom.SpecimenJarBlock;
import net.follis.goldenscarabmod.block.entity.custom.SpecimenJarBlockEntity;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.custom.LarvaeEntity;
import net.follis.goldenscarabmod.entity.custom.MothEntity;
import net.follis.goldenscarabmod.entity.custom.SpiderlingEntity;
import net.follis.goldenscarabmod.mixin.EntityRenderDispatcherAccessorMixin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.AnimationState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.World;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Map;

public class SpecimenJarBlockEntityRenderer implements BlockEntityRenderer<SpecimenJarBlockEntity> {
    /** Slows the moth's flying animation to 2 flaps per second; 1.0F is its normal speed. */
    private static final float MOTH_SPEED = 1.0F / 3.0F;

    /** Models are often much wider than their hitbox, so tune the scale per bug here. */
    private static final Map<EntityType<?>, Float> SCALES = Map.of(
            ModEntities.MOTH, 0.35F,
            ModEntities.LARVAE, 0.55F,
            ModEntities.MANTIS, 0.22F,
            ModEntities.BEETLE, 0.6F,
            ModEntities.LOCUST, 0.6F,
            ModEntities.SCORPION, 0.33F,
            ModEntities.GOLDEN_SILVERFISH, 0.55F,
            ModEntities.ANT, 0.7F,
            EntityType.SPIDER, 0.24F,
            EntityType.CAVE_SPIDER, 0.34F // its renderer already shrinks it to 0.7
    );

    @Override
    public void render(SpecimenJarBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        Entity bug = entity.getRenderEntity();
        if (bug == null || entity.getWorld() == null) return;
        renderBug(bug, entity.getWorld(), entity.getCachedState().get(SpecimenJarBlock.FACING),
                tickDelta, matrices, vertexConsumers, light);
    }

    /** Draws the bug inside a jar occupying the block space 0..1. Shared with the item renderer. */
    public static void renderBug(Entity bug, World world, Direction facing, float tickDelta, MatrixStack matrices,
                                 VertexConsumerProvider vertexConsumers, int light) {
        // continuous looping time (the entity is never ticked)
        float speed = bug instanceof MothEntity ? MOTH_SPEED : 1.0F;
        float animationTicks = (Math.floorMod(world.getTime(), 24000L) + tickDelta) * speed;
        bug.age = (int) animationTicks;
        float animationDelta = animationTicks - bug.age;

        freezeRotation(bug);
        float y = 1.0F / 16.0F;
        if (bug instanceof MothEntity moth) {
            moth.flyingAnimationState.start(0);
            y = 0.25F;
        } else {
            startIdleAnimations(bug);
        }

        float fallback = Math.min(0.7F, Math.min(0.45F / bug.getWidth(), 0.6F / bug.getHeight()));
        float scale = bug instanceof SpiderlingEntity spiderling
                ? spiderlingScale(spiderling)
                : SCALES.getOrDefault(bug.getType(), fallback);

        matrices.push();
        matrices.translate(0.5, y, 0.5);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-facing.asRotation()));
        matrices.scale(scale, scale, scale);
        matrices.translate(0.0F, 0.0F, centeringOffset(bug));

        EntityRenderDispatcher dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
        EntityRenderDispatcherAccessorMixin accessor = (EntityRenderDispatcherAccessorMixin) dispatcher;
        accessor.setRenderShadows(false);
        try {
            dispatcher.render(bug, 0, 0, 0, 0.0F, animationDelta, matrices, vertexConsumers, light);
        } finally {
            accessor.setRenderShadows(true);
        }
        matrices.pop();
    }

    /** Leg span of a spider-shaped model at scale 1, in pixels. */
    private static final float SPIDER_SPAN = 31.0F;

    /**
     * Bigger spiderlings look bigger, from 4.5 to 7.5 pixels wide (the inside of the jar is 8).
     * The renderer already multiplies by getScale() and 0.7, so both are divided out here.
     */
    private static float spiderlingScale(SpiderlingEntity spiderling) {
        float size = MathHelper.clamp((spiderling.getScale() - SpiderlingEntity.MINIMUM_SIZE)
                / (float) (SpiderlingEntity.MAXIMUM_SIZE - SpiderlingEntity.MINIMUM_SIZE), 0.0F, 1.0F);
        float width = MathHelper.lerp(size, 4.5F, 7.5F);
        return width / (SPIDER_SPAN * 0.7F * spiderling.getScale());
    }

    /** How far (in blocks, before jar scaling) to move models whose middle is not at their origin. */
    private static float centeringOffset(Entity bug) {
        if (bug instanceof SpiderlingEntity spiderling) {
            return 2.0F / 16.0F * (spiderling.isBaby() ? 0.5F : 0.7F) * spiderling.getScale();
        }
        if (bug.getType() == ModEntities.GOLDEN_SILVERFISH) return 4.0F / 16.0F;
        if (bug.getType() == ModEntities.LARVAE) {
            return -0.75F / 16.0F * (((LarvaeEntity) bug).isBaby() ? 0.5F : 1.0F);
        }
        if (bug.getType() == EntityType.SPIDER) return 2.0F / 16.0F;
        if (bug.getType() == EntityType.CAVE_SPIDER) return 2.0F / 16.0F * 0.7F;
        return 0.0F;
    }

    /**
     * The delta passed to the renderer is animation time, not real frame time, so every "previous" rotation
     * must equal the current one or the entity gets interpolated between them (it spins).
     */
    private static void freezeRotation(Entity bug) {
        bug.setYaw(0F);
        bug.setPitch(0F);
        bug.prevYaw = 0F;
        bug.prevPitch = 0F;
        if (bug instanceof LivingEntity living) {
            living.bodyYaw = living.prevBodyYaw = 0F;
            living.headYaw = living.prevHeadYaw = 0F;
            living.hurtTime = 0;
            living.deathTime = 0;
        }
    }

    /** Restarts every public AnimationState with "idle" in its name, so its time is exactly age + delta. */
    private static void startIdleAnimations(Entity bug) {
        for (Field field : bug.getClass().getFields()) {
            if (field.getType() != AnimationState.class || !field.getName().toLowerCase(Locale.ROOT).contains("idle")) {
                continue;
            }
            try {
                ((AnimationState) field.get(bug)).start(0);
            } catch (IllegalAccessException ignored) {
                // public field: cannot happen
            }
        }
    }
}