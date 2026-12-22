package net.follis.goldenscarabmod.block.entity.renderer;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.custom.BugEggBlock;
import net.follis.goldenscarabmod.block.entity.custom.BugEggBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

public class BugEggBlockEntityRenderer implements BlockEntityRenderer<BugEggBlockEntity> {
    public static final Identifier[] MODEL_IDS = {id("xs"), id("s"), id("m"), id("l"), id("xl")};

    private static Identifier id(String size) {
        return Identifier.of(GoldenScarabMod.MOD_ID, "block/bug_egg_" + size);
    }

    @Override
    public void render(BugEggBlockEntity nest, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        VertexConsumer buffer = vertexConsumers.getBuffer(TexturedRenderLayers.getEntityCutout());

        // eggs are modelled standing on a floor: rotate the whole nest around the block center for walls and ceilings
        matrices.push();
        matrices.translate(0.5, 0.5, 0.5);
        switch (nest.getCachedState().get(BugEggBlock.FACING)) {
            case UP -> matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
            case NORTH -> matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));
            case SOUTH -> matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
            case WEST -> matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-90));
            case EAST -> matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90));
            default -> { }
        }
        matrices.translate(-0.5, -0.5, -0.5);

        for (BugEggBlockEntity.Egg egg : nest.getEggs()) {
            BakedModel model = MinecraftClient.getInstance().getBakedModelManager().getModel(MODEL_IDS[egg.size()]);
            SpawnEggItem spawnEgg = SpawnEggItem.forEntity(Registries.ENTITY_TYPE.get(egg.type()));

            Random random = Random.create(0);
            List<BakedQuad> quads = new ArrayList<>(model.getQuads(null, null, random));
            for (Direction side : Direction.values()) quads.addAll(model.getQuads(null, side, random));

            matrices.push();
            matrices.translate(egg.x() / 16.0F, 0.0F, egg.z() / 16.0F);
            for (BakedQuad quad : quads) {
                int color = spawnEgg != null && quad.hasColor() ? spawnEgg.getColor(quad.getColorIndex()) : 0xFFFFFF;
                buffer.quad(matrices.peek(), quad,
                        (color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, 1.0F,
                        light, overlay);
            }
            matrices.pop();
        }
        matrices.pop();
    }
}
