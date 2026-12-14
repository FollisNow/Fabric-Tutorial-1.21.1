package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.effect.BleedStackingEffect;
import net.follis.goldenscarabmod.effect.ModEffects;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.item.ModItems;
import net.follis.goldenscarabmod.item.custom.ChakramMode;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public class GoldenChakramProjectileEntity extends ProjectileEntity {

    private static final TrackedData<Boolean> RETURNING =
            DataTracker.registerData(GoldenChakramProjectileEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    // ---- Tuning: blocks ----
    public static final double BOUNCE_RETENTION = 0.95;          // -5% per block bounce
    public static final double RETURN_SPEED_FRACTION = 0.5;      // starts coming back at 50% of launch speed
    private static final double SURFACE_OFFSET = 0.05;

    // ---- Tuning: chaining ----
    public static final double CHAIN_RADIUS = 6.0;
    public static final int MAX_CHAIN_HITS = 8;
    public static final double ENTITY_BOUNCE_RETENTION = 1.0;
    private static final double HIT_MARGIN = 0.3;

    // ---- Tuning: lifetime ----
    public static final int MAX_FLIGHT_TICKS = 50;               // initial flight budget
    public static final int CHAIN_FLIGHT_BONUS = 20;             // extra ticks per entity hit
    public static final int PICKUP_DELAY_TICKS = 10;

    // ---- Tuning: return ----
    public static final double RETURN_ACCELERATION = 0.12;       // blocks/tick gained per tick
    public static final double MIN_RETURN_SPEED = 0.9;           // top speed is max(launch speed, this)
    public static final double CATCH_DISTANCE = 1.0;
    public static final int MAX_RETURN_TICKS = 120;              // give up and drop as an item after this

    private ItemStack stack = new ItemStack(ModItems.GOLDEN_CHAKRAM);
    private ChakramMode mode = ChakramMode.CHAIN;
    private float damage = 2.0F;
    private double launchSpeed = 0.0;
    private int flightTicks = 0;
    private int flightBudget = MAX_FLIGHT_TICKS;
    private int chainHits = 0;
    private int returnTicks = 0;
    private boolean creativeThrown = false;

    // Runtime-only chain state (entity ids are not stable across reloads, so none of this is saved).
    private final Set<Integer> hitIds = new HashSet<>();
    private int lastHitId = -1;
    private int chainTargetId = -1;

    /** Used by the EntityType factory (must be public). */
    public GoldenChakramProjectileEntity(EntityType<? extends GoldenChakramProjectileEntity> type, World world) {
        super(type, world);
    }

    /** Thrown by a living entity. The mode is read from the stack. */
    public GoldenChakramProjectileEntity(World world, LivingEntity owner, ItemStack stack, float damage) {
        super(ModEntities.GOLDEN_CHAKRAM, world);
        this.stack = stack.copyWithCount(1);
        this.mode = ChakramMode.fromStack(stack);
        this.damage = damage;
        this.setOwner(owner);
        this.setPosition(owner.getX(), owner.getEyeY() - 0.1, owner.getZ());
        this.creativeThrown = owner instanceof PlayerEntity player && player.isCreative();
    }

    /** Fired by a dispenser (no owner, so it can't come back: it drops as an item at the end of its course). */
    public GoldenChakramProjectileEntity(World world, double x, double y, double z, ItemStack stack, float damage) {
        super(ModEntities.GOLDEN_CHAKRAM, world);
        this.stack = stack.copyWithCount(1);
        this.mode = ChakramMode.fromStack(stack);
        this.damage = damage;
        this.setPosition(x, y, z);
    }

    public int getFlightTicks() {
        return flightTicks;
    }

    public boolean isReturning() {
        return getDataTracker().get(RETURNING);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(RETURNING, false);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        flightTicks++;

        World world = getWorld();

        if (isReturning()) {
            tickReturn();
            return;
        }

        if (launchSpeed == 0.0) {
            launchSpeed = getVelocity().length();
        }

        if (!world.isClient) {
            if (flightTicks > flightBudget || getVelocity().lengthSquared() < 1.0E-6
                    || getY() < world.getBottomY() - 16) {
                startReturning();
                return;
            }
            steerTowardChainTarget();
        }

        Vec3d velocity = getVelocity();
        Vec3d start = getPos();
        Vec3d end = start.add(velocity);

        BlockHitResult blockHit = world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
        boolean hitBlock = blockHit.getType() == HitResult.Type.BLOCK;

        if (!world.isClient) {
            Vec3d limit = hitBlock ? blockHit.getPos() : end;
            if (hitFirstEntityAlong(start, limit, velocity)) {
                checkBlockCollision();
                return;
            }
        }

        if (hitBlock) {
            if (blockHit.isInsideBlock()) { // stuck in a block: fly out of it on the way back
                if (!world.isClient) startReturning();
                return;
            }
            bounceOffBlock(blockHit);
        } else {
            setPosition(end);
        }
        checkBlockCollision();
    }

    // ------------------------------------------------------------------ blocks

    private void bounceOffBlock(BlockHitResult hit) {
        Vec3d velocity = getVelocity();
        Vec3d normal = Vec3d.of(hit.getSide().getVector());

        Vec3d reflected = velocity
                .subtract(normal.multiply(2.0 * velocity.dotProduct(normal)))
                .multiply(BOUNCE_RETENTION);

        setVelocity(reflected);
        setPosition(hit.getPos().add(normal.multiply(SURFACE_OFFSET)));
        velocityDirty = true;

        if (getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_CHAIN_HIT,
                    SoundCategory.NEUTRAL, 0.8F, 1.2F + random.nextFloat() * 0.4F);
            serverWorld.spawnParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 4, 0.1, 0.1, 0.1, 0.1);

            if (reflected.length() <= launchSpeed * RETURN_SPEED_FRACTION) {
                startReturning(); // end of its course
                return;
            }
            // The old target may now be behind a wall: pick a fresh one if the chain is still going.
            chainTargetId = (chainHits > 0 && chainHits < MAX_CHAIN_HITS)
                    ? acquireTarget(getPos(), getPos())
                    : -1;
        }
    }

    // ------------------------------------------------------------------ entities / chaining

    @Override
    protected boolean canHit(Entity entity) {
        if (isReturning()) return false;
        if (!super.canHit(entity) || entity == getOwner()) return false;
        if (entity instanceof PlayerEntity victim && getOwner() instanceof PlayerEntity attacker
                && !attacker.shouldDamagePlayer(victim)) {
            return false;
        }
        return mode.allowsRepeatHits()
                ? entity.getId() != lastHitId
                : !hitIds.contains(entity.getId());
    }

    private boolean isValidChainTarget(LivingEntity candidate) {
        if (!canHit(candidate)) return false;
        return !(candidate instanceof TameableEntity pet && getOwner() instanceof LivingEntity owner && pet.isOwner(owner));
    }

    private boolean hitFirstEntityAlong(Vec3d start, Vec3d end, Vec3d velocity) {
        Box area = getBoundingBox().stretch(velocity).expand(1.0);
        Entity best = null;
        Vec3d bestContact = start;
        double bestDistance = Double.MAX_VALUE;

        for (Entity candidate : getWorld().getOtherEntities(this, area, this::canHit)) {
            Box box = candidate.getBoundingBox().expand(HIT_MARGIN);
            Vec3d contact;
            if (box.contains(start)) {
                contact = start;
            } else {
                Optional<Vec3d> clip = box.raycast(start, end);
                if (clip.isEmpty()) continue;
                contact = clip.get();
            }
            double distance = start.squaredDistanceTo(contact);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
                bestContact = contact;
            }
        }

        if (best == null) return false;
        chainHit(best, bestContact);
        return true;
    }

    private void chainHit(Entity target, Vec3d contact) {
        hitIds.add(target.getId());
        lastHitId = target.getId();
        chainHits++;
        flightBudget += CHAIN_FLIGHT_BONUS;
        setPosition(contact);

        damageTarget(target);

        chainTargetId = chainHits < MAX_CHAIN_HITS
                ? acquireTarget(target.getBoundingBox().getCenter(), contact)
                : -1;

        if (chainTargetId >= 0) {
            Entity next = getWorld().getEntityById(chainTargetId);
            if (next != null) aimAt(next.getBoundingBox().getCenter(), ENTITY_BOUNCE_RETENTION);
        }
        velocityDirty = true;
    }

    private void damageTarget(Entity target) {
        DamageSource source = getDamageSources().thrown(this, getOwner());
        float amount = damage;
        if (getWorld() instanceof ServerWorld serverWorld) {
            amount = EnchantmentHelper.getDamage(serverWorld, stack, target, source, amount);
        }

        // Ignore invulnerability frames: clear the victim's hurt cooldown so this hit always lands.
        target.timeUntilRegen = 0;

        if (target.damage(source, amount)) {
            if (getWorld() instanceof ServerWorld serverWorld) {
                EnchantmentHelper.onTargetDamaged(serverWorld, target, source, stack);
            }

            // One stack of bleeding per hit, applied the same way as in your bamboo trap.
            if (target instanceof LivingEntity living) {
                BleedStackingEffect.addStacks(living, 1, getOwner());
            }

            getWorld().playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.ENTITY_ARROW_HIT, SoundCategory.NEUTRAL, 0.8F, 1.0F);
        }
    }

    private int acquireTarget(Vec3d searchCenter, Vec3d from) {
        World world = getWorld();
        Box area = new Box(searchCenter, searchCenter).expand(CHAIN_RADIUS);
        double bestDistance = CHAIN_RADIUS * CHAIN_RADIUS;
        LivingEntity best = null;

        for (LivingEntity candidate : world.getEntitiesByClass(LivingEntity.class, area, this::isValidChainTarget)) {
            Vec3d center = candidate.getBoundingBox().getCenter();
            double distance = center.squaredDistanceTo(searchCenter);
            if (distance >= bestDistance) continue;

            HitResult sight = world.raycast(new RaycastContext(
                    from, center, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
            if (sight.getType() != HitResult.Type.MISS) continue;

            bestDistance = distance;
            best = candidate;
        }
        return best == null ? -1 : best.getId();
    }

    private void steerTowardChainTarget() {
        if (chainTargetId < 0) return;

        Entity target = getWorld().getEntityById(chainTargetId);
        if (target == null || !target.isAlive()) {
            chainTargetId = acquireTarget(getPos(), getPos());
            target = chainTargetId >= 0 ? getWorld().getEntityById(chainTargetId) : null;
        }
        if (target != null) {
            aimAt(target.getBoundingBox().getCenter(), 1.0);
            velocityDirty = true;
        }
    }

    private void aimAt(Vec3d point, double speedFactor) {
        Vec3d direction = point.subtract(getPos());
        if (direction.lengthSquared() < 1.0E-6) return;
        setVelocity(direction.normalize().multiply(getVelocity().length() * speedFactor));
    }

    // ------------------------------------------------------------------ return

    /** End of the course: come back to the owner (or drop as an item if there is nobody to come back to). */
    private void startReturning() {
        if (getWorld().isClient || isReturning()) return;

        if (getOwner() == null) { // dispenser-fired: nobody to return to
            dropAsItem(true);
            return;
        }
        getDataTracker().set(RETURNING, true);
        chainTargetId = -1;
        returnTicks = 0;
        getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                SoundCategory.NEUTRAL, 0.8F, 1.4F);
        velocityDirty = true;
    }

    /** Runs on both sides; only the server steers. Passes through blocks and entities. */
    private void tickReturn() {
        World world = getWorld();
        if (world.isClient) {
            setPosition(getPos().add(getVelocity())); // dead-reckoning between velocity packets
            return;
        }

        returnTicks++;
        Entity owner = getOwner();
        if (owner == null || !owner.isAlive() || owner.getWorld() != world || returnTicks > MAX_RETURN_TICKS) {
            dropAsItem(true);
            return;
        }

        Vec3d toOwner = owner.getBoundingBox().getCenter().subtract(getPos());
        double distance = toOwner.length();

        double topSpeed = Math.max(launchSpeed, MIN_RETURN_SPEED);
        double speed = Math.min(topSpeed, Math.max(getVelocity().length(), 0.2) + RETURN_ACCELERATION);

        if (distance <= Math.max(CATCH_DISTANCE, speed)) {
            catchBy(owner);
            return;
        }

        Vec3d velocity = toOwner.normalize().multiply(speed);
        setVelocity(velocity);
        setPosition(getPos().add(velocity));
        velocityDirty = true;
    }

    private void catchBy(Entity owner) {
        if (owner instanceof PlayerEntity player && tryGiveTo(player)) return;
        // Full inventory (or a non-player owner): leave it at their feet.
        setPosition(owner.getPos());
        dropAsItem(false);
    }

    /** Hands the chakram to a player. Main hand first if empty (so it can be thrown again right away). */
    private boolean tryGiveTo(PlayerEntity player) {
        if (creativeThrown) { // the item was never consumed
            discard();
            return true;
        }
        ItemStack returned = stack.copy();
        if (player.getMainHandStack().isEmpty()) {
            player.setStackInHand(Hand.MAIN_HAND, returned);
        } else if (!player.getInventory().insertStack(returned)) {
            return false;
        }
        player.sendPickup(this, 1);
        getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_ITEM_PICKUP,
                SoundCategory.PLAYERS, 0.4F, 1.2F);
        discard();
        return true;
    }

    private void dropAsItem(boolean withEffects) {
        if (!(getWorld() instanceof ServerWorld serverWorld)) return;

        if (!creativeThrown) {
            ItemEntity drop = new ItemEntity(serverWorld, getX(), getY(), getZ(), stack.copy());
            drop.setToDefaultPickupDelay();
            serverWorld.spawnEntity(drop);
        }
        if (withEffects) {
            serverWorld.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, stack),
                    getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0.05);
            serverWorld.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ITEM_BREAK,
                    SoundCategory.NEUTRAL, 0.8F, 1.0F);
        }
        discard();
    }

    /** Walking into it also catches it (flying or returning), owner only. */
    @Override
    public void onPlayerCollision(PlayerEntity player) {
        if (getWorld().isClient || flightTicks < PICKUP_DELAY_TICKS) return;

        Entity owner = getOwner();
        if (owner != null && !owner.getUuid().equals(player.getUuid())) return;

        tryGiveTo(player);
    }

    // ------------------------------------------------------------------ NBT

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.put("Chakram", stack.encode(getRegistryManager()));
        nbt.putString("Mode", mode.name());
        nbt.putFloat("Damage", damage);
        nbt.putDouble("LaunchSpeed", launchSpeed);
        nbt.putInt("FlightTicks", flightTicks);
        nbt.putInt("FlightBudget", flightBudget);
        nbt.putInt("ChainHits", chainHits);
        nbt.putInt("ReturnTicks", returnTicks);
        nbt.putBoolean("Returning", isReturning());
        nbt.putBoolean("CreativeThrown", creativeThrown);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Chakram")) {
            ItemStack.fromNbt(getRegistryManager(), nbt.get("Chakram")).ifPresent(s -> this.stack = s);
        }
        this.mode = ChakramMode.fromStack(this.stack);
        if (nbt.contains("Mode")) {
            for (ChakramMode m : ChakramMode.values()) {
                if (m.name().equals(nbt.getString("Mode"))) this.mode = m;
            }
        }
        damage = nbt.getFloat("Damage");
        launchSpeed = nbt.getDouble("LaunchSpeed");
        flightTicks = nbt.getInt("FlightTicks");
        flightBudget = nbt.contains("FlightBudget") ? nbt.getInt("FlightBudget") : MAX_FLIGHT_TICKS;
        chainHits = nbt.getInt("ChainHits");
        returnTicks = nbt.getInt("ReturnTicks");
        getDataTracker().set(RETURNING, nbt.getBoolean("Returning"));
        creativeThrown = nbt.getBoolean("CreativeThrown");
    }
}