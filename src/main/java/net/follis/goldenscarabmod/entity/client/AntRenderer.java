package net.follis.goldenscarabmod.entity.client;

import com.google.common.collect.Maps;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.follis.goldenscarabmod.entity.custom.AntVariant;
import net.follis.goldenscarabmod.entity.surface.SurfaceRenderHelper;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.Map;

public class AntRenderer extends MobEntityRenderer<AntEntity, AntModel<AntEntity>> {
    private static final Map<AntVariant, Identifier> LOCATION_BY_VARIANT =
            Util.make(Maps.newEnumMap(AntVariant.class), map -> {
                map.put(AntVariant.GOLD,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/ant/ant_gold.png"));
                map.put(AntVariant.BROWN,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/ant/ant_brown.png"));
                map.put(AntVariant.TERMITE,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/ant/ant_white.png"));
            });

    public AntRenderer(EntityRendererFactory.Context context) {
        super(context, new AntModel<>(context.getPart(AntModel.ANT)), 0.0f); // no shadow: see the profile notes
    }

    @Override
    public Identifier getTexture(AntEntity entity) {
        return LOCATION_BY_VARIANT.get(entity.getVariant());
    }

    public static Identifier getTexture(AntVariant variant) {
        return LOCATION_BY_VARIANT.get(variant);
    }

    private static final double MAX_RENDER_DISTANCE_SQ = 48.0 * 48.0;

    /** Nothing to see beyond ~48 blocks. */
    @Override
    public boolean shouldRender(AntEntity entity, Frustum frustum, double x, double y, double z) {
        return entity.squaredDistanceTo(x, y, z) < MAX_RENDER_DISTANCE_SQ && super.shouldRender(entity, frustum, x, y, z);
    }

    /** The renderer's own scaling hook: no need to override render() just to scale babies. */
    @Override
    protected void scale(AntEntity entity, MatrixStack matrices, float amount) {
        if (entity.isBaby()) {
            matrices.scale(0.5F, 0.5F, 0.5F);
        }
        super.scale(entity, matrices, amount);
    }

    @Override
    protected void setupTransforms(AntEntity entity, MatrixStack matrices, float animationProgress,
                                   float bodyYaw, float tickDelta, float scale) {
        SurfaceRenderHelper.applyTilt(entity, matrices, tickDelta);
        super.setupTransforms(entity, matrices, animationProgress, 180.0F, tickDelta, scale);
    }
}