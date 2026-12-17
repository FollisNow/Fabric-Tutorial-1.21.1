package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.entity.custom.AbstractShadowEntity;
import net.follis.goldenscarabmod.entity.shadow.ShadowProjector;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/**
 * Draws nothing but the shadow, for any shadow entity. The texture comes from the entity's silhouette, so
 * switching shape never touches this class.
 *
 *   EntityRendererRegistry.register(ModEntities.WALL_SHADOW, ShadowRenderer::new);
 *   EntityRendererRegistry.register(ModEntities.FLOOR_SHADOW, ShadowRenderer::new);
 */
public class ShadowRenderer<T extends AbstractShadowEntity> extends EntityRenderer<T> {

    public ShadowRenderer(EntityRendererFactory.Context context) {
        super(context);
        this.shadowRadius = 0.0f;   // a shadow entity casting a vanilla blob shadow would be silly
    }

    @Override
    public Identifier getTexture(T entity) {
        return entity.getSilhouette().texture();
    }

    @Override
    public void render(T entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        float alpha = ShadowAnimations.alpha(entity, tickDelta);
        if (alpha > 0.01f) {
            VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(getTexture(entity)));
            int overlay = OverlayTexture.getUv(0.0f, entity.hurtTime > 0);   // red flash when hit
            ShadowProjector.render(
                    entity, matrices, consumer, tickDelta,
                    LightmapTextureManager.MAX_LIGHT_COORDINATE,              // a shadow does not get lit
                    overlay,
                    alpha,
                    ShadowAnimations.scale(entity, tickDelta),
                    ShadowAnimations.rippleStrength(entity, tickDelta));
        }
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);   // name tag, if any
    }
}