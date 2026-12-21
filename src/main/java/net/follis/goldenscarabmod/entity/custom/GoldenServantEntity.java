package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.decree.DecreeTaskGoal;
import net.follis.goldenscarabmod.effect.BleedStackingEffect;   // <- adjust to your package
import net.follis.goldenscarabmod.entity.servant.ServantCommon.*;
import net.follis.goldenscarabmod.entity.servant.JetpackFlight;
import net.follis.goldenscarabmod.entity.servant.ServantTraits;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.control.MoveControl;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.PrioritizedGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.ai.pathing.SpiderNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class GoldenServantEntity extends PathAwareEntity {
    private static final TrackedData<NbtCompound> LOADOUT =
            DataTracker.registerData(GoldenServantEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);

    public static final double BASE_HEALTH = 10.0, BASE_SPEED = 0.25, BASE_DAMAGE = 1.0, BASE_FOLLOW_RANGE = 16.0;

    // ---- what the traits give (tune here; the press GUI reads the same numbers through totals()) ----
    private static final double ARMORED_ARMOR = 2.0;
    private static final double LIGHT_SPEED = 0.03, LIGHT_HEALTH = 4.0;     // LIGHT and HEAVY cancel in ServantTraits,
    private static final double HEAVY_SPEED = 0.03, HEAVY_HEALTH = 4.0;     // so only the one that is left applies
    private static final double BRITTLE_HEALTH = 4.0;
    private static final double WHEELED_SPEED = 0.10;
    private static final double BRUTAL_DAMAGE = 2.0;
    private static final int HAULER_CARRY = 3;
    private static final double SCOUT_RANGE = 16.0;
    private static final double FLYING_SPEED_FACTOR = 1.6;
    private static final float BRITTLE_SONIC_MULTIPLIER = 3.0F;
    private static final int COMPOST_RADIUS = 3;
    private static final double SAFE_FALL_DISTANCE = 8.0;   // blocks it can drop without damage (vanilla mobs: 3)
    private static final int WHEELED_MAX_DROP = 1;          // the deepest step down a wheeled servant will path through

    // Used by spawn eggs only; rename to match your datapack ids.
    private static final Map<ServantSlot, Identifier> DEFAULT_PARTS = new EnumMap<>(Map.of(
            ServantSlot.MATERIAL, id("wood"),
            ServantSlot.HEAD, id("head_basic"),
            ServantSlot.ARMS, id("arm_basic"),
            ServantSlot.LEGS, id("leg_basic")
    ));

    private Map<ServantSlot, ServantPart> resolved;   // null = needs resolving
    private Set<ServantTrait> traits;
    private boolean statsDirty = true;
    private int mobilityMode = -1;                    // 0 walker, 1 climber, 2 flyer
    private final JetpackFlight jetpack = new JetpackFlight(this);

    // ---- action swing: our own signal for the arm animation, independent of the vanilla swing ----
    private static final byte STATUS_ACTION_SWING = 120;   // entity status byte, sent server -> clients
    private static final int ACTION_SWING_DURATION = 8;    // ticks
    private int actionSwingTicks;                          // counts down on the client

    private @Nullable DyeColor color;                 // matched against the colour of a King's Decree
    private ItemStack carried = ItemStack.EMPTY;      // one stack, up to getCarryCapacity() items

    public GoldenServantEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        setPersistent();   // servants must never despawn
    }

    private static Identifier id(String path) { return Identifier.of(GoldenScarabMod.MOD_ID, path); }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, BASE_HEALTH)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, BASE_SPEED)
                .add(EntityAttributes.GENERIC_FLYING_SPEED, BASE_SPEED * FLYING_SPEED_FACTOR)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, BASE_DAMAGE)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, BASE_FOLLOW_RANGE)
                .add(EntityAttributes.GENERIC_ARMOR, 0.0)
                .add(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, SAFE_FALL_DISTANCE);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(LOADOUT, new NbtCompound());
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(3, new DecreeTaskGoal(this));   // King's Decrees
        goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 6.0F));
        goalSelector.add(9, new LookAroundGoal(this));
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty,
                                 SpawnReason reason, @Nullable EntityData data) {
        for (var e : DEFAULT_PARTS.entrySet()) {
            if (getPartId(e.getKey()).isEmpty()) setPart(e.getKey(), e.getValue());
        }
        return super.initialize(world, difficulty, reason, data);
    }

    // ---- parts ----------------------------------------------------------

    public Optional<Identifier> getPartId(ServantSlot slot) {
        String s = dataTracker.get(LOADOUT).getString(slot.asString());
        return s.isEmpty() ? Optional.empty() : Optional.ofNullable(Identifier.tryParse(s));
    }

    public Optional<ServantPart> getPart(ServantSlot slot) {
        return Optional.ofNullable(resolve().get(slot));
    }

    public boolean setPart(ServantSlot slot, Identifier partId) {
        Optional<Registry<ServantPart>> reg = getWorld().getRegistryManager().getOptional(ServantRegistries.PART);
        if (reg.isEmpty()) return false;
        ServantPart part = reg.get().get(partId);
        if (part == null || part.slot() != slot) return false;
        NbtCompound c = dataTracker.get(LOADOUT).copy();
        c.putString(slot.asString(), partId.toString());
        dataTracker.set(LOADOUT, c);
        invalidate();
        return true;
    }
    public void clearPart(ServantSlot slot) {
        NbtCompound c = dataTracker.get(LOADOUT).copy();
        c.remove(slot.asString());
        dataTracker.set(LOADOUT, c);
        invalidate();
    }
    public boolean hasTrait(ServantTrait t) { resolve(); return traits.contains(t); }

    public int getMaterialTint() {
        return getPart(ServantSlot.MATERIAL).map(ServantPart::tint).orElse(0xFFFFFF);
    }

    /** Items it can hold at once (a single stack), from the parts and the HAULER trait. */
    public int getCarryCapacity() { return totals(resolve().values()).carry(); }

    private void invalidate() { resolved = null; traits = null; statsDirty = true; }

    private Map<ServantSlot, ServantPart> resolve() {
        if (resolved != null) return resolved;
        Map<ServantSlot, ServantPart> map = new EnumMap<>(ServantSlot.class);
        Optional<Registry<ServantPart>> reg = getWorld().getRegistryManager().getOptional(ServantRegistries.PART);
        if (reg.isEmpty()) { traits = EnumSet.noneOf(ServantTrait.class); return map; } // not synced yet, don't cache
        for (ServantSlot s : ServantSlot.values()) {
            getPartId(s).map(reg.get()::get).filter(p -> p.slot() == s).ifPresent(p -> map.put(s, p));
        }
        traits = ServantTraits.net(map.values());   // opposite traits (LIGHT/HEAVY, DEFT/CLUMSY) cancel out
        return resolved = map;
    }

    // ---- stats ----------------------------------------------------------

    /** Everything a set of parts adds up to, trait bonuses included. Used by the entity AND the press GUI. */
    public record Totals(double health, double armor, double damage, double speed, int carry, Set<ServantTrait> traits) {}

    public static Totals totals(Iterable<ServantPart> parts) {
        double health = BASE_HEALTH, armor = 0, damage = BASE_DAMAGE, speed = BASE_SPEED;
        int carry = 0;
        for (ServantPart p : parts) {
            health += p.stats().maxHealth();
            armor += p.stats().armor();
            damage += p.stats().attackDamage();
            speed += p.stats().speed();
            carry += p.stats().carry();
        }
        Set<ServantTrait> traits = ServantTraits.net(parts);   // what is left after opposites cancel
        for (ServantTrait t : traits) {
            switch (t) {
                case ARMORED -> armor += ARMORED_ARMOR;
                case LIGHT -> { speed += LIGHT_SPEED; health -= LIGHT_HEALTH; }
                case HEAVY -> { health += HEAVY_HEALTH; speed -= HEAVY_SPEED; }
                case BRITTLE -> health -= BRITTLE_HEALTH;
                case WHEELED -> speed += WHEELED_SPEED;
                case HAULER -> carry += HAULER_CARRY;
                case BRUTAL -> damage += BRUTAL_DAMAGE;
                default -> {}
            }
        }
        boolean immovable = traits.contains(ServantTrait.IMMOVABLE);
        return new Totals(Math.max(1.0, health), Math.max(0.0, armor), Math.max(0.0, damage),
                immovable ? 0.0 : Math.max(0.05, speed), Math.max(0, carry), traits);
    }

    private void recalculateStats() {
        Totals t = totals(resolve().values());
        boolean wasFull = getHealth() >= getMaxHealth();
        setBase(EntityAttributes.GENERIC_MAX_HEALTH, t.health());
        setBase(EntityAttributes.GENERIC_ARMOR, t.armor());
        setBase(EntityAttributes.GENERIC_ATTACK_DAMAGE, t.damage());
        setBase(EntityAttributes.GENERIC_MOVEMENT_SPEED, t.speed());
        setBase(EntityAttributes.GENERIC_FLYING_SPEED, t.speed() * FLYING_SPEED_FACTOR);
        setBase(EntityAttributes.GENERIC_FOLLOW_RANGE, BASE_FOLLOW_RANGE + (t.traits().contains(ServantTrait.SCOUT) ? SCOUT_RANGE : 0));
        setHealth(wasFull ? getMaxHealth() : Math.min(getHealth(), getMaxHealth()));
        applyMobility();
    }

    private void setBase(RegistryEntry<EntityAttribute> attr, double value) {
        EntityAttributeInstance inst = getAttributeInstance(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    // ---- mobility: FLYER / CLIMBER / IMMOVABLE ---------------------------

    public boolean canMove() { return !hasTrait(ServantTrait.IMMOVABLE); }

    /** Walks, climbs or flies there. False when it cannot move (IMMOVABLE) or no path was found. */
    public boolean travelTo(Vec3d target, double speed) {
        if (!canMove()) return false;
        if (mobilityMode == 2) { jetpack.setTarget(target); return true; }   // flyers do not pathfind, see JetpackFlight
        return getNavigation().startMovingTo(target.x, target.y, target.z, speed);
    }

    /** Stop walking or flying (a flyer hovers where it is). Tasks call this when they are in reach. */
    public void stopMoving() {
        getNavigation().stop();
        jetpack.stop();
    }

    /** How far away it looks for King's Decrees: three times its follow range (so SCOUT triples the extra reach). */
    public double getTaskRange() { return getAttributeValue(EntityAttributes.GENERIC_FOLLOW_RANGE) * 3.0; }

    private void applyMobility() {
        int mode = hasTrait(ServantTrait.FLYER) ? 2 : hasTrait(ServantTrait.CLIMBER) ? 1 : 0;
        if (mode == mobilityMode) return;
        mobilityMode = mode;
        navigation.stop();
        switch (mode) {
            case 2 -> {   // flying is steered by JetpackFlight, not by a navigation
                moveControl = new MoveControl(this);
                navigation = new MobNavigation(this, getWorld());
                setNoGravity(true);
            }
            case 1 -> {
                moveControl = new MoveControl(this);
                navigation = new SpiderNavigation(this, getWorld());
                setNoGravity(false);
            }
            default -> {
                moveControl = new MoveControl(this);
                navigation = new MobNavigation(this, getWorld());
                setNoGravity(false);
            }
        }
    }

    /**
     * How far a drop the pathfinder will route through. Everybody else uses the vanilla rule, which follows the safe
     * fall distance attribute; a WHEELED servant stays on the level and never goes down more than one block, so it
     * cannot roll off a ledge by itself.
     */
    @Override
    public int getSafeFallDistance() {
        return hasTrait(ServantTrait.WHEELED) ? WHEELED_MAX_DROP : super.getSafeFallDistance();
    }

    /** Climbers stick to any wall they walk into, like spiders. */
    @Override
    public boolean isClimbing() {
        return (hasTrait(ServantTrait.CLIMBER) && horizontalCollision) || super.isClimbing();
    }

    @Override public boolean isPushable() { return canMove() && super.isPushable(); }

    @Override
    public void takeKnockback(double strength, double x, double z) {
        if (canMove()) super.takeKnockback(strength, x, z);
    }

    // ---- defences --------------------------------------------------------

    @Override
    public boolean isFireImmune() {
        return hasTrait(ServantTrait.FIREPROOF) || hasTrait(ServantTrait.FIERY) || super.isFireImmune();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (super.isInvulnerableTo(source)) return true;
        // UNBREAKABLE shrugs off everything except the void and /kill
        if (hasTrait(ServantTrait.UNBREAKABLE)) return !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (hasTrait(ServantTrait.BLASTPROOF) && source.isIn(DamageTypeTags.IS_EXPLOSION)) return true;
        if (hasTrait(ServantTrait.SOUNDPROOF) && source.isOf(DamageTypes.SONIC_BOOM)) return true;
        if (hasTrait(ServantTrait.CONDUCTIVE) && source.isOf(DamageTypes.LIGHTNING_BOLT)) return true;
        if (hasTrait(ServantTrait.FLYER) && source.isIn(DamageTypeTags.IS_FALL)) return true;
        return false;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (hasTrait(ServantTrait.BRITTLE) && source.isOf(DamageTypes.SONIC_BOOM)) amount *= BRITTLE_SONIC_MULTIPLIER;
        return super.damage(source, amount);
    }

    @Override
    public void onStruckByLightning(ServerWorld world, LightningEntity lightning) {
        if (hasTrait(ServantTrait.CONDUCTIVE)) return;   // no fire, no damage
        super.onStruckByLightning(world, lightning);
    }

    // ---- offence ---------------------------------------------------------

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit && target instanceof LivingEntity living) {
            if (hasTrait(ServantTrait.REAPER)) BleedStackingEffect.addStacks(living, 1, this);
            if (hasTrait(ServantTrait.POISONOUS)) living.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 100, 0), this);
            if (hasTrait(ServantTrait.FIERY)) living.setOnFireFor(4);
        }
        return hit;
    }

    /** The RANGED attack: an arrow that cannot be picked up, hitting for the servant's attack damage. */
    public void shootArrow(LivingEntity target) {
        ArrowEntity arrow = new ArrowEntity(getWorld(), this, new ItemStack(Items.ARROW), null);
        double dx = target.getX() - getX();
        double dy = target.getBodyY(0.3333) - arrow.getY();
        double dz = target.getZ() - getZ();
        arrow.setVelocity(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 8.0F);
        arrow.setDamage(Math.max(1.0, getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE)));
        arrow.pickupType = PersistentProjectileEntity.PickupPermission.DISALLOWED;
        if (hasTrait(ServantTrait.POISONOUS)) arrow.addEffect(new StatusEffectInstance(StatusEffects.POISON, 100, 0));
        if (hasTrait(ServantTrait.FIERY)) arrow.setOnFireFor(100);
        playSound(SoundEvents.ENTITY_SKELETON_SHOOT, 1.0F, 1.0F / (getRandom().nextFloat() * 0.4F + 0.8F));
        getWorld().spawnEntity(arrow);
    }

    // ---- King's Decree support: colour and carried stack ------------------

    public @Nullable DyeColor getColor() { return color; }
    public void setColor(@Nullable DyeColor c) { color = c; }

    public ItemStack getCarried() { return carried; }
    public void setCarried(ItemStack stack) { carried = stack; }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack held = player.getStackInHand(hand);
        if (held.getItem() instanceof DyeItem dye) {
            if (!getWorld().isClient) {
                color = dye.getColor();
                if (!player.isCreative()) held.decrement(1);
                player.sendMessage(Text.translatable("message.goldenscarabmod.servant_color",
                        Text.translatable("color.minecraft." + color.getName())), true);
            }
            return ActionResult.success(getWorld().isClient);
        }
        return super.interactMob(player, hand);
    }

    @Override
    protected void dropInventory() {
        super.dropInventory();
        if (!carried.isEmpty()) { dropStack(carried); carried = ItemStack.EMPTY; }
    }

    // ---- ticking ---------------------------------------------------------

    /** If it dies or unloads in the middle of a task, stop the goals so containers get their lids closed. */
    @Override
    public void remove(RemovalReason reason) {
        if (!getWorld().isClient) goalSelector.getGoals().iterator().forEachRemaining(PrioritizedGoal::stop);
        super.remove(reason);
    }

    /** Any swingHand (tasks call it) also tells the clients to play the action animation. */
    @Override
    public void swingHand(Hand hand, boolean fromServerPlayer) {
        super.swingHand(hand, fromServerPlayer);
        if (!getWorld().isClient) getWorld().sendEntityStatus(this, STATUS_ACTION_SWING);
    }

    @Override
    public void handleStatus(byte status) {
        if (status == STATUS_ACTION_SWING) actionSwingTicks = ACTION_SWING_DURATION;
        else super.handleStatus(status);
    }

    /** 0 when idle, then 0 to 1 over the swing. Read by the model on the client. */
    public float getActionSwingProgress(float tickDelta) {
        if (actionSwingTicks <= 0) return 0.0F;
        return MathHelper.clamp(1.0F - (actionSwingTicks - tickDelta) / ACTION_SWING_DURATION, 0.0F, 1.0F);
    }

    @Override
    public void tick() {
        if (actionSwingTicks > 0) actionSwingTicks--;
        if (!getWorld().isClient && mobilityMode == 2 && canMove()) jetpack.tick();
        if (mobilityMode == 2) fallDistance = 0.0F;   // a flyer never "falls": no big-fall crunch when it touches down
        super.tick();
        if (!(getWorld() instanceof ServerWorld sw)) return;
        if (statsDirty) {
            statsDirty = false;
            recalculateStats();
        }
        if (!canMove()) {                              // scarecrow / turret: stays where it is, still falls
            Vec3d v = getVelocity();
            setVelocity(0, v.y, 0);
        }
        if (age % 20 == 0) {
            if (hasTrait(ServantTrait.COMPOSTABLE)) fertilizeNearby(sw);
            if (hasTrait(ServantTrait.CONDUCTIVE)) attractLightning(sw);
        }
    }

    /** COMPOSTABLE: crops within a few blocks get extra random ticks (roughly eight times the normal growth). */
    private void fertilizeNearby(ServerWorld sw) {
        BlockPos c = getBlockPos();
        for (BlockPos p : BlockPos.iterate(c.add(-COMPOST_RADIUS, -1, -COMPOST_RADIUS), c.add(COMPOST_RADIUS, 1, COMPOST_RADIUS))) {
            BlockState s = sw.getBlockState(p);
            if (s.isIn(BlockTags.CROPS) && s.hasRandomTicks() && random.nextInt(8) == 0) {
                s.randomTick(sw, p.toImmutable(), random);
            }
        }
    }

    /** CONDUCTIVE: in a thunderstorm, under open sky, lightning is drawn to it (about once every three minutes). */
    private void attractLightning(ServerWorld sw) {
        if (!sw.isThundering() || !sw.isSkyVisible(getBlockPos()) || random.nextInt(180) != 0) return;
        LightningEntity bolt = net.minecraft.entity.EntityType.LIGHTNING_BOLT.create(sw);
        if (bolt == null) return;
        bolt.refreshPositionAfterTeleport(Vec3d.ofBottomCenter(getBlockPos()));
        sw.spawnEntity(bolt);
    }

    // ---- sync / save ----------------------------------------------------

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (LOADOUT.equals(data)) invalidate();
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.put("Parts", dataTracker.get(LOADOUT).copy());
        if (color != null) nbt.putInt("Color", color.getId());
        if (!carried.isEmpty()) nbt.put("Carried", carried.encode(getWorld().getRegistryManager()));
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("Parts", NbtElement.COMPOUND_TYPE)) {
            dataTracker.set(LOADOUT, nbt.getCompound("Parts").copy());
        }
        color = nbt.contains("Color") ? DyeColor.byId(nbt.getInt("Color")) : null;
        carried = nbt.contains("Carried", NbtElement.COMPOUND_TYPE)
                ? ItemStack.fromNbt(getWorld().getRegistryManager(), nbt.getCompound("Carried")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        invalidate();
    }
}