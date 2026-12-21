package net.follis.goldenscarabmod.entity.servant;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

public final class ServantParticleEmitter {
    private static final double MAX_DIST_SQ = 48.0 * 48.0;

    public static void register() { ClientTickEvents.END_WORLD_TICK.register(ServantParticleEmitter::tick); }

    private static void tick(ClientWorld world) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) return;
        for (Entity e : world.getEntities()) {
            if (!(e instanceof GoldenServantEntity servant) || servant.isInvisible()) continue;
            if (servant.squaredDistanceTo(player) > MAX_DIST_SQ) continue;
            for (ServantSlot slot : ServantSlot.values()) {
                servant.getPart(slot).flatMap(ServantPart::shape).map(ServantShapes::get)
                        .ifPresent(shape -> shape.particles().forEach(em -> emit(world, servant, em)));
            }
        }
    }

    private static void emit(ClientWorld world, GoldenServantEntity s, ParticleEmitter em) {
        if (em.onlyWhenMoving() && s.getVelocity().horizontalLengthSquared() < 1.0E-4) return;
        Random r = world.random;
        int count = (int) em.rate();
        if (r.nextFloat() < em.rate() - count) count++;   // the fractional part is a chance
        // Same turn the renderer applies to the model: 180 degrees minus the body yaw.
        float theta = (180.0F - s.bodyYaw) * MathHelper.RADIANS_PER_DEGREE;
        for (int i = 0; i < count; i++) {
            float[] o = em.offset(), sp = em.spread(), v = em.velocity();
            Vector3f p = new Vector3f(
                    -(o[0] + jitter(r, sp[0])) / 16.0F,
                    (24.0F - (o[1] + jitter(r, sp[1]))) / 16.0F,
                    (o[2] + jitter(r, sp[2])) / 16.0F).rotateY(theta);
            Vector3f d = new Vector3f(-v[0], v[1], v[2]).rotateY(theta);
            world.addParticle(em.effect(), s.getX() + p.x, s.getY() + p.y, s.getZ() + p.z, d.x, d.y, d.z);
        }
    }

    private static float jitter(Random r, float spread) { return (r.nextFloat() * 2.0F - 1.0F) * spread; }
    private ServantParticleEmitter() {}
}