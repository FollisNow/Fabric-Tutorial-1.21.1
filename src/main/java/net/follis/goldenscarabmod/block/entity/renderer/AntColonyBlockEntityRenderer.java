package net.follis.goldenscarabmod.block.entity.renderer;

import net.follis.goldenscarabmod.block.entity.custom.AntColonyBlockEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;

public class AntColonyBlockEntityRenderer implements BlockEntityRenderer<AntColonyBlockEntity> {
    public AntColonyBlockEntityRenderer(BlockEntityRendererFactory.Context context) {}

    @Override
    public void render(AntColonyBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {}
}
