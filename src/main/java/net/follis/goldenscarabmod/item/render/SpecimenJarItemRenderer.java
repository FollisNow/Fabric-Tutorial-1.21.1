package net.follis.goldenscarabmod.item.render;

import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.follis.goldenscarabmod.block.ModBlocks;
import net.follis.goldenscarabmod.block.entity.renderer.SpecimenJarBlockEntityRenderer;
import net.follis.goldenscarabmod.component.ModDataComponentTypes;
import net.follis.goldenscarabmod.item.custom.AbstractEntityJarItem.BugData;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;

import java.util.LinkedHashMap;
import java.util.Map;

public class SpecimenJarItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
    private static final int MAX_CACHE_SIZE = 256;
    // separate from the figurine cache: figurines pose moths differently
    private static final Map<BugData, Entity> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<BugData, Entity> eldest) {
            return size() > MAX_CACHE_SIZE;
        }
    };

    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        MinecraftClient client = MinecraftClient.getInstance();
        int effectiveLight = mode == ModelTransformationMode.GUI
                ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light;

        // bug first, so the translucent glass is drawn over it
        BugData data = stack.get(ModDataComponentTypes.CAPTURED_BUG);
        if (data != null && client.world != null) {
            Entity bug = CACHE.get(data);
            if (bug == null || bug.getWorld() != client.world) { // reload after changing world
                bug = data.loadEntity(client.world);
                if (bug != null) CACHE.put(data, bug);
            }
            if (bug != null) {
                SpecimenJarBlockEntityRenderer.renderBug(bug, client.world, Direction.NORTH,
                        client.getRenderTickCounter().getTickDelta(false),
                        matrices, vertexConsumers, effectiveLight);
            }
        }

        // draw the jar's block model ourselves, on a layer that also shows up in GUIs
        BlockState state = ModBlocks.SPECIMEN_JAR.getDefaultState();
        BlockRenderManager blocks = client.getBlockRenderManager();
        blocks.getModelRenderer().render(matrices.peek(),
                vertexConsumers.getBuffer(TexturedRenderLayers.getEntityTranslucentCull()),
                state, blocks.getModel(state), 1.0F, 1.0F, 1.0F, effectiveLight, overlay);
    }
}
