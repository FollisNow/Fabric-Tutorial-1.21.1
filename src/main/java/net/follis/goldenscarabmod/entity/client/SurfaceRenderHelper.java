package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.entity.surface.SurfaceClinger;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Client-side half of surface crawling: call from the renderer's setupTransforms, BEFORE super.setupTransforms. */
public final class SurfaceRenderHelper {
    private SurfaceRenderHelper() {}

    /**
     * Puts the model's feet (its origin) on the hitbox face the entity clings to, then tilts the model around them.
     * The renderer must then call super.setupTransforms(..., 180.0F, ...): the yaw is already part of the orientation.
     */
    public static <T extends LivingEntity & SurfaceClinger> void applyTilt(T entity, MatrixStack matrices, float tickDelta) {
        Quaternionf orientation = entity.getSurfaceCrawl().getRenderOrientation(tickDelta);

        // where the feet point after the tilt, and how far that is from the hitbox centre
        Vector3f down = orientation.transform(new Vector3f(0.0F, -1.0F, 0.0F));
        float hw = entity.getWidth() * 0.5F;
        float hh = entity.getHeight() * 0.5F;
        float extent = hw * Math.abs(down.x) + hh * Math.abs(down.y) + hw * Math.abs(down.z);

        matrices.translate(down.x * extent, hh + down.y * extent, down.z * extent);
        matrices.multiply(orientation);
    }
}