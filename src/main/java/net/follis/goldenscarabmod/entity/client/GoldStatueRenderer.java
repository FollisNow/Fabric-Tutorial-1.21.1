package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.GoldStatueEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

public class GoldStatueRenderer extends MobEntityRenderer<GoldStatueEntity, GoldStatueModel<GoldStatueEntity>> {
    public static final Identifier TEXTURE =
            Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/gold_statue/gold_statue.png");

    public GoldStatueRenderer(EntityRendererFactory.Context context) {
        // shadow radius 0.75 is large for an 8px wide body: tweak to taste
        super(context, new GoldStatueModel<>(context.getPart(GoldStatueModel.GOLD_STATUE)), 0.75f);
    }

    @Override
    public Identifier getTexture(GoldStatueEntity entity) {
        return TEXTURE;
    }
}