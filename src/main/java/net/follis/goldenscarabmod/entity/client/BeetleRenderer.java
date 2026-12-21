package net.follis.goldenscarabmod.entity.client;

import com.google.common.collect.Maps;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.BeetleEntity;
import net.follis.goldenscarabmod.entity.custom.BeetleVariant;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.Map;

public class BeetleRenderer extends MobEntityRenderer<BeetleEntity, BeetleModel<BeetleEntity>> {
    private static final Map<BeetleVariant, Identifier> LOCATION_BY_VARIANT =
            Util.make(Maps.newEnumMap(BeetleVariant.class), map -> {
                map.put(BeetleVariant.GOLD,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/beetle/beetle_omen.png"));
                map.put(BeetleVariant.ROSE_CHAFER,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/beetle/beetle_rose_chafer.png"));
                map.put(BeetleVariant.LADYBUG,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/beetle/beetle_ladybug.png"));
                map.put(BeetleVariant.BARK,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/beetle/beetle_bark.png"));
                map.put(BeetleVariant.RHINOCEROS,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/beetle/beetle_rhinoceros.png"));
                map.put(BeetleVariant.WEEVIL,
                        Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/beetle/beetle_weevil.png"));
            });

    public BeetleRenderer(EntityRendererFactory.Context context) {
        super(context, new BeetleModel<>(context.getPart(BeetleModel.BEETLE)), 0.4f);
    }

    @Override
    public Identifier getTexture(BeetleEntity entity) {
        return LOCATION_BY_VARIANT.get(entity.getVariant());
    }
    public static Identifier getTexture(BeetleVariant variant) { return LOCATION_BY_VARIANT.get(variant); }

    @Override
    public void render(BeetleEntity livingEntity, float f, float g, MatrixStack matrixStack,
                       VertexConsumerProvider vertexConsumerProvider, int i) {
        if(livingEntity.isBaby()) {
            matrixStack.scale(0.5f, 0.5f, 0.5f);
        } else {
            matrixStack.scale(1f, 1f, 1f);
        }

        super.render(livingEntity, f, g, matrixStack, vertexConsumerProvider, i);
    }
}
