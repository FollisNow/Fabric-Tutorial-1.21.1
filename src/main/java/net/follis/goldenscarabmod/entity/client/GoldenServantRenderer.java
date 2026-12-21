package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantPartsFeatureRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class GoldenServantRenderer extends MobEntityRenderer<GoldenServantEntity, GoldenServantModel<GoldenServantEntity>> {

    public GoldenServantRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new GoldenServantModel<>(ctx.getPart(GoldenServantModel.GOLDEN_SERVANT)), 0.35f);
        addFeature(new ServantPartsFeatureRenderer(this,
                new GoldenServantModel<>(ctx.getPart(GoldenServantModel.GOLDEN_SERVANT_FEATURES))));
    }

    @Override
    public Identifier getTexture(GoldenServantEntity entity) { return GoldenServantModel.TEXTURE; }

    @Override
    public void render(GoldenServantEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vcp, int light) {
        model.setTint(0xFF000000 | entity.getMaterialTint());
        super.render(entity, yaw, tickDelta, matrices, vcp, light);
    }
}
