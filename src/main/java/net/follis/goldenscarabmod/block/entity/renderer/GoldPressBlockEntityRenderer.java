package net.follis.goldenscarabmod.block.entity.renderer;

import net.follis.goldenscarabmod.block.entity.custom.GoldPressBlockEntity;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantSlot;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** While a build runs, shows the servant forming above the station: it grows and spins faster. */
public class GoldPressBlockEntityRenderer implements BlockEntityRenderer<GoldPressBlockEntity> {
    private final EntityRenderDispatcher dispatcher;
    private GoldenServantEntity preview;

    public GoldPressBlockEntityRenderer(BlockEntityRendererFactory.Context ctx) {
        this.dispatcher = ctx.getEntityRenderDispatcher();
    }

    @Override
    public void render(GoldPressBlockEntity station, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vcp, int light, int overlay) {
        World world = station.getWorld();
        if (world == null || !station.isCrafting()) return;
        if (preview == null || preview.getWorld() != world) preview = ModEntities.GOLDEN_SERVANT.create(world);
        if (preview == null) return;

        Identifier[] parts = station.craftingParts();
        for (int i = 0; i < GoldPressBlockEntity.SLOTS.length; i++) {
            ServantSlot slot = GoldPressBlockEntity.SLOTS[i];
            if (parts[i] == null) {
                if (preview.getPartId(slot).isPresent()) preview.clearPart(slot);
            } else if (!parts[i].equals(preview.getPartId(slot).orElse(null))) {
                preview.setPart(slot, parts[i]);
            }
        }

        float elapsed = Math.max(0F, world.getTime() + tickDelta - station.craftStart());
        float t = MathHelper.clamp(elapsed / GoldPressBlockEntity.CRAFT_TICKS, 0F, 1F);
// speed = 2 + 10*t degrees per tick; the angle is its integral over time
        float spin = 2.0F * elapsed + 0.05F * elapsed * elapsed;
        preview.bodyYaw = preview.prevBodyYaw = spin;
        preview.headYaw = preview.prevHeadYaw = spin;
        preview.setPosition(station.getPos().toCenterPos());

        matrices.push();
        matrices.translate(0.5, 1.1, 0.5);
        float scale = MathHelper.lerp(t, 0.3F, 0.75F);
        matrices.scale(scale, scale, scale);
        dispatcher.setRenderShadows(false);   // the dummy sits at the world origin, so a shadow would be wrong
        dispatcher.render(preview, 0, 0, 0, 0.0F, tickDelta, matrices, vcp, light);
        dispatcher.setRenderShadows(true);
        matrices.pop();
    }
}