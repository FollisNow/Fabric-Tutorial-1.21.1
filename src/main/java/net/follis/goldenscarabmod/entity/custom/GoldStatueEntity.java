package net.follis.goldenscarabmod.entity.custom;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.Optional;
import java.util.UUID;

public class GoldStatueEntity extends MobEntity {
    private static final double VIEW_DISTANCE = 48.0;   // players further than this are ignored
    private static final double HEAD_WIDTH = 0.6;       // size of the "eye contact" box, centered on the eyes
    private static final double HEAD_HEIGHT = 0.8;
    private static final double LOOK_MARGIN = 0.1;      // extra forgiveness around the head box
    private static final int CHANNEL_TICKS = 30;        // how long the player must hold eye contact (20 ticks = 1 s)
    private static final int COOLDOWN_TICKS = 10;       // short pause after a swap

    private static final int HITS_TO_BREAK = 5;         // hits needed in a burst to break the statue
    private static final int HIT_WINDOW_TICKS = 10;     // max gap between hits before the count resets

    private int cooldown = 0;
    private UUID channelTarget = null;                  // player currently being channeled on
    private int channelTicks = 0;

    private int hitCount = 0;
    private long lastHitTime = -1000;

    public GoldStatueEntity(EntityType<? extends MobEntity> entityType, World world) {
        super(entityType, world);
        this.setPersistent();      // never despawns
        this.setAiDisabled(true);  // no goals/navigation ticking, it's a statue
    }

    public static DefaultAttributeContainer.Builder createStatueAttributes() {
        return MobEntity.createMobAttributes();
    }

    // ---------- Swap behaviour ----------

    @Override
    public void tick() {
        super.tick();
        if (!(getWorld() instanceof ServerWorld world)) return;

        if (cooldown > 0) {
            cooldown--;
            return;
        }
        // idle: only look for viewers every other tick. While channeling: every tick.
        if (channelTarget == null && age % 2 != 0) return;

        ServerPlayerEntity viewer = findViewer(world);
        if (viewer == null) {
            stopChanneling(); // eye contact broken
            return;
        }

        // new viewer (or first one): restart the channel
        if (!viewer.getUuid().equals(channelTarget)) {
            channelTarget = viewer.getUuid();
            channelTicks = 0;
        }

        channelTicks++;
        spawnChannelEffects(world, viewer);

        if (channelTicks >= CHANNEL_TICKS) {
            swapWith(viewer, world);
            stopChanneling();
            cooldown = COOLDOWN_TICKS;
        }
    }

    private void stopChanneling() {
        channelTarget = null;
        channelTicks = 0;
    }

    /** Prefers the player we're already channeling on, otherwise the first player looking at us. */
    private ServerPlayerEntity findViewer(ServerWorld world) {
        if (channelTarget != null
                && world.getPlayerByUuid(channelTarget) instanceof ServerPlayerEntity current
                && canBeViewedBy(current) && isLookedAtBy(current)) {
            return current;
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (canBeViewedBy(player) && isLookedAtBy(player)) return player;
        }
        return null;
    }

    private boolean canBeViewedBy(ServerPlayerEntity player) {
        return !player.isSpectator() && player.isAlive()
                && player.squaredDistanceTo(this) <= VIEW_DISTANCE * VIEW_DISTANCE;
    }

    /** True if the player's crosshair ray hits the statue's head with no block in between. */
    private boolean isLookedAtBy(ServerPlayerEntity player) {
        Vec3d eye = player.getEyePos();
        Vec3d end = eye.add(player.getRotationVec(1.0F).multiply(VIEW_DISTANCE));

        Box headBox = Box.of(getEyePos(), HEAD_WIDTH, HEAD_HEIGHT, HEAD_WIDTH).expand(LOOK_MARGIN);
        Optional<Vec3d> hit = headBox.raycast(eye, end);
        if (hit.isEmpty()) return false;

        return getWorld().raycast(new RaycastContext(eye, hit.get(),
                        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player))
                .getType() == HitResult.Type.MISS;
    }

    private void spawnChannelEffects(ServerWorld world, ServerPlayerEntity viewer) {
        float progress = (float) channelTicks / CHANNEL_TICKS; // 0 -> 1

        // portal particles swirl around the statue, denser as the channel fills up
        world.spawnParticles(ParticleTypes.PORTAL,
                getX(), getBodyY(0.5), getZ(),
                2 + (int) (progress * 8), 0.3, 0.7, 0.3, 0.2);

        // rising tone every 3 ticks: pitch 0.5 (lowest allowed) -> 2.0 (highest allowed)
        if (channelTicks % 3 == 1) {
            float pitch = 0.5F + progress * 1.5F;

            // heard at the statue by everyone nearby, except the viewer (avoids hearing it twice)...
            world.playSound(viewer, getX(), getY(), getZ(),
                    SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.NEUTRAL, 1.0F, pitch);
            // ...and heard at the viewer's own position, so they always hear it however far away they are
            world.playSound(null, viewer.getX(), viewer.getY(), viewer.getZ(),
                    SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.NEUTRAL, 1.0F, pitch);
        }
    }

    private void swapWith(ServerPlayerEntity player, ServerWorld world) {
        Vec3d statuePos = getPos();
        Vec3d playerPos = player.getPos();

        // statue ends up where the player was, facing the player's new position
        float yaw = (float) MathHelper.wrapDegrees(Math.toDegrees(
                MathHelper.atan2(-(statuePos.x - playerPos.x), statuePos.z - playerPos.z)));

        // player takes the statue's place, keeping their own view direction
        player.teleport(world, statuePos.x, statuePos.y, statuePos.z, player.getYaw(), player.getPitch());
        player.fallDistance = 0;

        refreshPositionAndAngles(playerPos.x, playerPos.y, playerPos.z, yaw, 0.0F);
        setBodyYaw(yaw);
        setHeadYaw(yaw);
        prevBodyYaw = yaw;
        prevHeadYaw = yaw;

        // sound + particle burst at both ends of the swap
        float pitch = 0.8F + random.nextFloat() * 0.4F;
        for (Vec3d pos : new Vec3d[]{playerPos, statuePos}) {
            world.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.NEUTRAL, 1.0F, pitch);
            world.spawnParticles(ParticleTypes.PORTAL,
                    pos.x, pos.y + 1.0, pos.z, 30, 0.3, 0.8, 0.3, 0.3);
        }
    }

    // ---------- Damage: armor-stand style ----------

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (getWorld().isClient || isRemoved()) return false;

        // /kill and the void always work
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            breakStatue();
            return false;
        }

        // only players can hurt it (no mobs, fire, explosions, drowning...)
        if (!(source.getAttacker() instanceof PlayerEntity player)) return false;
        // adventure mode can't break it, like armor stands
        if (!player.getAbilities().allowModifyWorld) return false;

        // creative players break it instantly
        if (source.isSourceCreativePlayer()) {
            breakStatue();
            return true;
        }

        // survival: it only breaks if hit repeatedly in quick succession
        long now = getWorld().getTime();
        hitCount = (now - lastHitTime > HIT_WINDOW_TICKS) ? 1 : hitCount + 1;
        lastHitTime = now;

        if (hitCount >= HITS_TO_BREAK) {
            breakStatue();
        } else {
            // pitch climbs with each hit so the player hears it "about to give"
            getWorld().playSound(null, getX(), getY(), getZ(),
                    SoundEvents.BLOCK_METAL_HIT, SoundCategory.BLOCKS, 1.0F, 0.8F + 0.1F * hitCount);
        }
        return true;
    }

    private void breakStatue() {
        if (getWorld() instanceof ServerWorld world) {
            world.spawnParticles(
                    new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.getDefaultState()),
                    getX(), getBodyY(0.5), getZ(), 25, 0.3, 0.6, 0.3, 0.1);
            world.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.BLOCK_METAL_BREAK, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        discard(); // not kill(): LivingEntity.kill() calls damage() and would loop back here
    }

    // ---------- Statues stay put ----------

    @Override
    public void takeKnockback(double strength, double x, double z) {
        // no knockback, even though damage() returns true for player hits
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluids() {
        return false;
    }

    @Override
    protected void pushAway(Entity entity) {
    }
}