package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.entity.custom.GoldenChakramProjectileEntity;
import net.follis.goldenscarabmod.item.ModItems;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public class GoldenChakramProjectileRenderer extends EntityRenderer<GoldenChakramProjectileEntity> {
    private static final float SPIN_DEGREES_PER_TICK = 30.0F; // avoid multiples of 45: wagon-wheel effect
    private static final float SCALE = 0.8F;

    private final ItemRenderer itemRenderer;
    private final ItemStack renderStack = new ItemStack(ModItems.GOLDEN_CHAKRAM);

    public GoldenChakramProjectileRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.itemRenderer = ctx.getItemRenderer();
    }

    @Override
    public void render(GoldenChakramProjectileEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();
        matrices.translate(0.0F, entity.getHeight() / 2.0F, 0.0F);

        // Outer rotation: spin around the world's vertical axis. Inner rotation: lay the item flat.
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((entity.getFlightTicks() + tickDelta) * SPIN_DEGREES_PER_TICK));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
        matrices.scale(SCALE, SCALE, SCALE);

        itemRenderer.renderItem(renderStack, ModelTransformationMode.FIXED, light, OverlayTexture.DEFAULT_UV,
                matrices, vertexConsumers, entity.getWorld(), entity.getId());

        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    public Identifier getTexture(GoldenChakramProjectileEntity entity) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }
}