package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.entity.custom.AntColonyBlockEntity;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.colony.AntColonyWorkGoal;
import net.follis.goldenscarabmod.entity.colony.AntReturnHomeGoal;
import net.follis.goldenscarabmod.entity.surface.SurfaceClinger;
import net.follis.goldenscarabmod.entity.surface.SurfaceCrawl;
import net.follis.goldenscarabmod.entity.surface.SurfaceMoveControl;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.follis.goldenscarabmod.entity.surface.SurfaceWanderGoal;
import net.follis.goldenscarabmod.util.ModTags;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.TargetPredicate;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class AntEntity extends AngerableBugEntity implements SurfaceClinger {
    private static final TrackedData<Integer> DATA_ID_TYPE_VARIANT =
            DataTracker.registerData(AntEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private static final TrackedData<ItemStack> CARRIED =
            DataTracker.registerData(AntEntity.class, TrackedDataHandlerRegistry.ITEM_STACK);
    private static final TrackedData<Integer> RANK =
            DataTracker.registerData(AntEntity.class, TrackedDataHandlerRegistry.INTEGER);

    public static final int MAX_RANK = 5;
    // per rank: +5 % size, +15 % speed, +15 % work speed, +0.25 damage, +2 max health
    private static final double RANK_SIZE = 0.05;
    private static final double RANK_SPEED = 0.15;
    private static final double RANK_WORK = 0.15;
    private static final double RANK_DAMAGE = 0.25;
    private static final double RANK_HEALTH = 2.0;
    private static final Identifier RANK_SIZE_ID = Identifier.of(GoldenScarabMod.MOD_ID, "ant_rank_size");
    private static final Identifier RANK_SPEED_ID = Identifier.of(GoldenScarabMod.MOD_ID, "ant_rank_speed");
    private static final Identifier RANK_DAMAGE_ID = Identifier.of(GoldenScarabMod.MOD_ID, "ant_rank_damage");
    private static final Identifier RANK_HEALTH_ID = Identifier.of(GoldenScarabMod.MOD_ID, "ant_rank_health");

    /** Client only: the scale last used for the hitbox (see tick). */
    private float lastScale = 1.0F;
    /** Items an ant carries per trip. */
    public static final int CARRY_CAPACITY = 4;

    /** A target that gets this far outside the colony radius is let go (so it does not flicker at the border). */
    private static final double COLONY_LEASH = 6.0;

    /** Server only: age value at which the ant may work again */
    private int workReadyAge;

    /** The face the ant clings to: the direction from the ant TOWARD its block. -1 = normal ground mode. */
    private static final TrackedData<Integer> SURFACE =
            DataTracker.registerData(AntEntity.class, TrackedDataHandlerRegistry.INTEGER);

    /** Wall / ceiling crawling: all the logic lives in the surface package. */
    private final SurfaceCrawl<AntEntity> surfaceCrawl;

    /** true: log (with a stack trace) every time something tries to make an ant fight another ant. */
    private static final boolean LOG_ANT_VS_ANT = true;

    /** Entity status that starts the attack animation on the clients. */
    private static final byte STATUS_ATTACK = 100;

    /** Every variant except GOLD, which is the rare one: used for the random fallback at spawn. */
    private static final List<AntVariant> NORMAL_VARIANTS = Arrays.stream(AntVariant.values())
            .filter(variant -> variant != AntVariant.GOLD)
            .toList();

    private static final Map<RegistryKey<Biome>, AntVariant> BIOME_VARIANTS = Map.ofEntries(
            Map.entry(BiomeKeys.PLAINS, AntVariant.BROWN),
            Map.entry(BiomeKeys.SUNFLOWER_PLAINS, AntVariant.BROWN),
            Map.entry(BiomeKeys.FLOWER_FOREST, AntVariant.BROWN),
            Map.entry(BiomeKeys.CHERRY_GROVE, AntVariant.BROWN),
            Map.entry(BiomeKeys.FOREST, AntVariant.BROWN),
            Map.entry(BiomeKeys.GROVE, AntVariant.BROWN),
            Map.entry(BiomeKeys.MEADOW, AntVariant.BROWN),
            Map.entry(BiomeKeys.DESERT, AntVariant.TERMITE),
            Map.entry(BiomeKeys.JUNGLE, AntVariant.TERMITE),
            Map.entry(BiomeKeys.SPARSE_JUNGLE, AntVariant.TERMITE),
            Map.entry(BiomeKeys.BAMBOO_JUNGLE, AntVariant.TERMITE)
    );

    // client animation states (read by AntModel)
    public final AnimationState idleAnimationState = new AnimationState();
    public final AnimationState attackAnimationState = new AnimationState();

    public AntEntity(EntityType<? extends AnimalEntity> entityType, World world) {
        super(entityType, world);
        this.moveControl = new SurfaceMoveControl(this);
        this.surfaceCrawl = new SurfaceCrawl<>(this);
    }

    // =====================================================================
    // Goals / attributes
    // =====================================================================

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new AntMeleeGoal(this, 1.2D)); // only runs while angry (see AngerableBugEntity)
        this.goalSelector.add(2, new AntColonyWorkGoal(this, 1.0D));
        this.goalSelector.add(3, new AntMateGoal(this, 1.15D));
        this.goalSelector.add(4, new TemptGoal(this, 1.25D, this::foodSelector, false));
        this.goalSelector.add(4, new AntReturnHomeGoal(this, 1.0D));
        this.goalSelector.add(5, new SurfaceWanderGoal<>(this, 1.0D));
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 1.0D) {
            @Override
            public boolean canStart() {
                return !AntEntity.this.isOnSurface() && super.canStart();
            }

            /** Idle ants stay inside their colony's area: a target outside it is simply not taken. */
            @Nullable
            @Override
            protected Vec3d getWanderTarget() {
                Vec3d target = super.getWanderTarget();
                return target != null && AntEntity.this.isInHomeRange(target) ? target : null;
            }
        });

        this.addCombatTargetGoals(); // revenge (group), players while angry, monsters: same as the other bugs
    }

    /** Babies never fight. Add a variant check here if only some ants should (e.g. variant == GOLD). */
    @Override
    public boolean canFight() {
        return !this.isBaby();
    }

    /** With thousands of ants every target scan is a world query: scan far less often than the base default (10). */
    @Override
    protected int targetCheckInterval() {
        return 40;
    }

    /**
     * Melee goal that also works while clinging. Vanilla's canStart() needs a ground path to the target, and there is
     * none on a wall or ceiling, so an angry ant on a surface would never start the chase. The chase itself
     * (startMovingTo -> SurfaceNavigation) plans the surface changes needed to reach the target.
     */
    static class AntMeleeGoal extends BugMeleeGoal {
        private final AntEntity ant;

        AntMeleeGoal(AntEntity ant, double speed) {
            super(ant, speed, true);
            this.ant = ant;
        }

        @Override
        public boolean canStart() {
            if (super.canStart()) {
                return true;
            }
            LivingEntity target = this.ant.getTarget();
            return this.ant.isOnSurface() && this.ant.canFight() && this.ant.hasAngerTime()
                    && target != null && target.isAlive();
        }

        @Override
        public void tick() {
            super.tick();
            // the chase calls startMovingTo only every few ticks: keep the entity-driven walk alive in between
            if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
                nav.keepEntityTargetAlive();
            }
        }
    }

    private boolean foodSelector(ItemStack stack) {
        if (this.getVariant() == AntVariant.GOLD) {
            return stack.isIn(ModTags.Items.GOLDEN_VEGETAL_FOOD);
        }
        return stack.isIn(ItemTags.BEE_FOOD);
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return foodSelector(stack);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 4)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.35)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 0.5)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 20);
    }

    // =====================================================================
    // Attack + animations
    // =====================================================================

    /** Every melee attempt (MeleeAttackGoal and friends call this) plays the bite animation on the clients. */
    @Override
    public boolean tryAttack(Entity target) {
        this.playBiteAnimation();
        // Clear the victim's invulnerability frames first: every ant of the swarm deals its full damage.
        if (target instanceof LivingEntity) {
            target.timeUntilRegen = 0;
        }
        return super.tryAttack(target);
    }
    /** Starts the bite animation on the clients (fights, and the colony work goal when it harvests or builds). */
    public void playBiteAnimation() {
        if (!this.getWorld().isClient) {
            this.getWorld().sendEntityStatus(this, STATUS_ATTACK);
        }
    }
    @Override
    public void handleStatus(byte status) {
        if (status == STATUS_ATTACK) {
            this.attackAnimationState.start(this.age);
        } else {
            super.handleStatus(status);
        }
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    /**
     * Ants never fight each other. Whatever sets the target (revenge, a goal, another mod) is refused here, and the
     * stack trace in the log says who tried.
     */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target instanceof AntEntity) {
            if (LOG_ANT_VS_ANT) {
                GoldenScarabMod.LOGGER.warn("Ant #{} was given ant #{} as a target", this.getId(), target.getId(),
                        new Throwable("who set the target"));
            }
            return;
        }
        if (target != null && !this.isInColonyZone(target, 0.0)) {
            return; // outside the colony's area: not worth fighting
        }
        super.setTarget(target);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.getAttacker() instanceof AntEntity && source.getAttacker() != this) {
            if (LOG_ANT_VS_ANT) {
                GoldenScarabMod.LOGGER.warn("Ant #{} was damaged by ant #{} ({})", this.getId(),
                        source.getAttacker().getId(), source.getName());
            }
            return false;
        }
        return super.damage(source, amount);
    }
    /** Ants get buried by their own construction work (and by each other's): that must not hurt them. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.isOf(DamageTypes.IN_WALL) || super.isInvulnerableTo(source);
    }
    @Override
    public void tick() {
        super.tick();
        if (!this.getWorld().isClient && (this.age + this.getId()) % 10 == 0) {
            LivingEntity target = this.getTarget();
            if (target != null && !this.isInColonyZone(target, COLONY_LEASH)) {
                this.stopAnger(); // it ran out of the area: stop chasing
            }
        }
        if (!this.getWorld().isClient && (this.age + this.getId()) % 100 == 0) {
            this.checkColonyStillExists();
        }
        this.surfaceCrawl.tick();
        if (this.getWorld().isClient) {
            float scale = (float) this.getAttributeValue(EntityAttributes.GENERIC_SCALE);
            if (scale != this.lastScale) {
                this.lastScale = scale;
                this.calculateDimensions();
            }
        }
        if (this.getWorld().isClient()) {
            this.idleAnimationState.startIfNotRunning(this.age);
        }
    }

    // =====================================================================
    // Colony
    // =====================================================================
    @Nullable private UUID colonyId;
    @Nullable private BlockPos colonyPos;

    public void joinColony(UUID id, BlockPos nest) {
        this.colonyId = id;
        this.colonyPos = nest.toImmutable();
    }

    public boolean belongsTo(UUID id, BlockPos nest) {
        return id.equals(this.colonyId) && nest.equals(this.colonyPos);
    }

    /** null = wild (no colony, broken nest, or its chunk is not loaded). Server side only. */
    @Nullable
    public AntColonyBlockEntity getColony() {
        return AntColonyBlockEntity.find(this.getWorld(), this.colonyPos, this.colonyId);
    }

    public boolean isStray() {
        return this.colonyId == null;
    }

    public void leaveColony() {
        this.colonyId = null;
        this.colonyPos = null;
    }

    /**
     * Nest destroyed (or replaced by a new one with a new id): the ant becomes a stray again, so a nearby colony can
     * adopt it. If the nest's chunk is not loaded we cannot tell, so we keep the membership.
     */
    private void checkColonyStillExists() {
        if (this.colonyId == null || this.colonyPos == null || !this.getWorld().isChunkLoaded(this.colonyPos)) {
            return;
        }
        if (this.getColony() == null) {
            this.leaveColony();
        }
    }

    /** true if the entity is inside the area this ant's colony defends. Ants without a colony have no area. */
    public boolean isInColonyZone(Entity entity, double extra) {
        BlockPos nest = this.colonyPos;
        if (nest == null) {
            return true;
        }
        AntColonyBlockEntity colony = this.getColony();
        double radius = (colony != null ? colony.getColonyRadius() : AntColonyBlockEntity.RADIUS_MIN) + extra;
        return entity.squaredDistanceTo(Vec3d.ofCenter(nest)) <= radius * radius;
    }
    /** Is this point inside the area of this ant's colony? Always true for wild ants and when the nest is not loaded. */
    public boolean isInHomeRange(Vec3d point) {
        BlockPos nest = this.colonyPos;
        AntColonyBlockEntity colony = nest == null ? null : this.getColony();
        if (colony == null) {
            return true;
        }
        double radius = colony.getColonyRadius();
        return point.squaredDistanceTo(Vec3d.ofCenter(nest)) <= radius * radius;
    }
    @Override
    public boolean shouldAngerAt(LivingEntity entity) {
        return super.shouldAngerAt(entity) && this.isInColonyZone(entity, 0.0);
    }

    public ItemStack getCarried() { return this.dataTracker.get(CARRIED); }

    public void setCarried(ItemStack stack) { this.dataTracker.set(CARRIED, stack); }

    public boolean canWork() { return this.age >= this.workReadyAge; }
    public void setWorkCooldown(int ticks) { this.workReadyAge = this.age + ticks; }

    /** What an ant carried when it died is left on the ground (and the colony will fetch it again). */
    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!this.getWorld().isClient && !this.getCarried().isEmpty()) {
            this.dropStack(this.getCarried());
            this.setCarried(ItemStack.EMPTY);
        }
    }
    // =====================================================================
    // Breeding
    // =====================================================================

    @Override
    public @Nullable PassiveEntity createChild(ServerWorld world, PassiveEntity entity) {
        AntEntity baby = ModEntities.ANT.create(world);
        if (baby != null && entity instanceof AntEntity ant) {
            if (((this.getVariant() != AntVariant.GOLD || ant.getVariant() != AntVariant.GOLD) && random.nextInt(100) == 0) ||
                    (this.getVariant() == AntVariant.GOLD && ant.getVariant() == AntVariant.GOLD)) {
                baby.setVariant(AntVariant.GOLD);
            } else {
                baby.setVariant(this.getVariant());
            }

            if (baby.getVariant() == AntVariant.GOLD) {
                world.playSound(null, this.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.NEUTRAL, 1.0F, 1.0F);
            }
            if (this.colonyId != null) baby.joinColony(this.colonyId, this.colonyPos);
        }
        return baby;
    }

    // =====================================================================
    // Rank (see AntColonyBlockEntity.promoteAnts)
    // =====================================================================

    public int getRank() { return this.dataTracker.get(RANK); }

    /** Sets the rank and re-applies its bonuses. A promotion also heals by the max health it gives. */
    public void setRank(int rank) {
        int clamped = MathHelper.clamp(rank, 0, MAX_RANK);
        int before = this.getRank();
        this.dataTracker.set(RANK, clamped);
        this.applyRank();
        if (clamped > before) {
            this.setHealth(this.getHealth() + (float) (RANK_HEALTH * (clamped - before)));
        }
    }

    /** 1.0 at rank 0, +0.15 per rank: jobs of the work goal take that much less time. */
    public double getWorkSpeed() {
        return 1.0 + RANK_WORK * this.getRank();
    }

    /** Idempotent: removes the rank modifiers and puts them back for the current rank (also used after loading). */
    private void applyRank() {
        int rank = this.getRank();
        this.setRankModifier(EntityAttributes.GENERIC_SCALE, RANK_SIZE_ID,
                RANK_SIZE * rank, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        this.setRankModifier(EntityAttributes.GENERIC_MOVEMENT_SPEED, RANK_SPEED_ID,
                RANK_SPEED * rank, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        this.setRankModifier(EntityAttributes.GENERIC_ATTACK_DAMAGE, RANK_DAMAGE_ID,
                RANK_DAMAGE * rank, EntityAttributeModifier.Operation.ADD_VALUE);
        this.setRankModifier(EntityAttributes.GENERIC_MAX_HEALTH, RANK_HEALTH_ID,
                RANK_HEALTH * rank, EntityAttributeModifier.Operation.ADD_VALUE);
        if (!this.getWorld().isClient) {
            this.calculateDimensions(); // the hitbox follows the size attribute
        }
    }

    private void setRankModifier(RegistryEntry<EntityAttribute> attribute, Identifier id, double value,
                                 EntityAttributeModifier.Operation operation) {
        EntityAttributeInstance instance = this.getAttributeInstance(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (value != 0.0) {
            instance.addTemporaryModifier(new EntityAttributeModifier(id, value, operation));
        }
    }

    // =====================================================================
    // Sounds (placeholders: still the locust's guardian sounds)
    // =====================================================================

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_GUARDIAN_AMBIENT_LAND;
    }

    @Override
    public void playAmbientSound() {
        this.playSound(this.getAmbientSound(), 0.3F, 2F);
    }

    @Override
    protected void playHurtSound(DamageSource damageSource) {
        this.ambientSoundChance = -this.getMinAmbientSoundDelay();
        this.playSound(this.getHurtSound(damageSource), 0.6F, 2F);
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_GUARDIAN_AMBIENT_LAND;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_GUARDIAN_AMBIENT_LAND;
    }

    // =====================================================================
    // Variant / NBT
    // =====================================================================

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(DATA_ID_TYPE_VARIANT, 0);
        builder.add(CARRIED, ItemStack.EMPTY);
        builder.add(SURFACE, -1);
        builder.add(RANK, 0);
    }

    public AntVariant getVariant() {
        return AntVariant.byId(this.getTypeVariant() & 255);
    }

    @Override
    public int getTypeVariant() {
        return this.dataTracker.get(DATA_ID_TYPE_VARIANT);
    }

    public void setVariant(AntVariant variant) {
        this.dataTracker.set(DATA_ID_TYPE_VARIANT, variant.getId() & 255);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Variant", this.getTypeVariant());
        this.surfaceCrawl.writeNbt(nbt);
        if (this.colonyId != null && this.colonyPos != null) {
            nbt.putUuid("ColonyId", this.colonyId);
            nbt.putLong("ColonyPos", this.colonyPos.asLong());
        }
        if (!this.getCarried().isEmpty()) {
            nbt.put("Carried", this.getCarried().encode(this.getRegistryManager()));
        }
        nbt.putInt("Rank", this.getRank());
    }

    /**
     * Vanilla saves "NoGravity" as hasNoGravity(), which is true while clinging to a surface: without this, an ant
     * saved on a wall (logout, chunk unload) comes back with gravity permanently off and hovers once it lets go.
     */
    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        return this.surfaceCrawl.protectNoGravity(super.writeNbt(nbt), super.hasNoGravity());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.dataTracker.set(RANK, MathHelper.clamp(nbt.getInt("Rank"), 0, MAX_RANK));
        this.applyRank();
        this.dataTracker.set(DATA_ID_TYPE_VARIANT, nbt.getInt("Variant"));
        this.surfaceCrawl.readNbt(nbt);
        if (nbt.containsUuid("ColonyId") && nbt.contains("ColonyPos")) {
            this.colonyId = nbt.getUuid("ColonyId");
            this.colonyPos = BlockPos.fromLong(nbt.getLong("ColonyPos"));
        }
        this.setCarried(nbt.contains("Carried")
                ? ItemStack.fromNbt(this.getRegistryManager(), nbt.get("Carried")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY);
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                                 @Nullable EntityData entityData) {
        AntVariant variant;
        if (this.random.nextInt(100) == 0) {
            variant = AntVariant.GOLD;
        } else {
            RegistryKey<Biome> biome = world.getBiome(this.getBlockPos()).getKey().orElse(null);
            AntVariant biomeVariant = biome == null ? null : BIOME_VARIANTS.get(biome);
            if (biomeVariant != null && this.random.nextFloat() < 0.8F) {
                variant = biomeVariant;
            } else {
                variant = NORMAL_VARIANTS.get(this.random.nextInt(NORMAL_VARIANTS.size()));
            }
        }
        this.setVariant(variant);
        return super.initialize(world, difficulty, spawnReason, entityData);
    }

    // =====================================================================
    // Surface crawling (SurfaceClinger host)
    // =====================================================================

    @Override
    protected EntityNavigation createNavigation(World world) {
        return new SurfaceNavigation(this, world);
    }

    @Nullable
    @Override
    public Direction getSurface() {
        int id = this.dataTracker.get(SURFACE);
        return id < 0 ? null : Direction.byId(id);
    }

    @Override
    public void setSurface(@Nullable Direction surface) {
        this.dataTracker.set(SURFACE, surface == null ? -1 : surface.getId());
    }

    @Override
    public SurfaceCrawl<?> getSurfaceCrawl() {
        return this.surfaceCrawl;
    }

    /** On a surface SurfaceCrawl moves the ant itself: skipping vanilla travel() saves a whole extra collision move per tick. */
    @Override
    public void travel(Vec3d movementInput) {
        if (this.isOnSurface()) {
            return;
        }
        super.travel(movementInput);
    }

    /**
     * Vanilla scans for overlapping entities every tick (pushing + cramming). Ants pile up, so that scan is O(n^2);
     * running it every 4th tick (staggered per ant) keeps the spreading and the cramming rule at a quarter of the cost.
     */
    @Override
    protected void tickCramming() {
        if ((this.age + this.getId()) % 4 == 0) {
            super.tickCramming();
        }
    }

    /** No gravity while clinging; re-validated every tick, and NOT saved (see writeNbt). */
    @Override
    public boolean hasNoGravity() {
        return super.hasNoGravity() || this.isOnSurface();
    }

    // read by AntModel
    public float getWallLimbPos(float tickDelta) {
        return this.surfaceCrawl.getWallLimbPos(tickDelta);
    }

    public float getWallLimbSpeed(float tickDelta) {
        return this.surfaceCrawl.getWallLimbSpeed(tickDelta);
    }
    /** AnimalMateGoal without the 3 s total limit, which a wall or ceiling crawler cannot meet. */
    public class AntMateGoal extends Goal {
        private static final TargetPredicate VALID_MATE =
                TargetPredicate.createNonAttackable().setBaseMaxDistance(8.0).ignoreVisibility();
        private static final int GIVE_UP_TICKS = 600; // 30 s to get there
        private static final int CLOSE_TICKS = 20;    // 1 s next to each other, then breed

        private final AnimalEntity animal;
        private final double speed;
        @Nullable private AnimalEntity mate;
        private int ticks;
        private int closeTicks;

        public AntMateGoal(AnimalEntity animal, double speed) {
            this.animal = animal;
            this.speed = speed;
            this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override
        public boolean canStart() {
            if (!this.animal.isInLove()) {
                return false;
            }
            this.mate = this.findMate();
            return this.mate != null;
        }

        @Override
        public boolean shouldContinue() {
            return this.mate != null && this.mate.isAlive() && this.mate.isInLove() && this.ticks < GIVE_UP_TICKS;
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.closeTicks = 0;
        }

        @Override
        public void stop() {
            this.mate = null;
            this.ticks = 0;
            this.closeTicks = 0;
        }

        @Override
        public void tick() {
            this.animal.getLookControl().lookAt(this.mate, 10.0F, this.animal.getMaxLookPitchChange());
            this.animal.getNavigation().startMovingTo(this.mate, this.speed);
            this.ticks++;
            if (this.animal.squaredDistanceTo(this.mate) < 9.0 && ++this.closeTicks >= CLOSE_TICKS
                    && this.animal.getWorld() instanceof ServerWorld world) {
                this.animal.breed(world, this.mate);
            }
        }

        @Nullable
        private AnimalEntity findMate() {
            List<? extends AnimalEntity> list = this.animal.getWorld().getTargets(
                    AnimalEntity.class, VALID_MATE, this.animal, this.animal.getBoundingBox().expand(8.0));
            double best = Double.MAX_VALUE;
            AnimalEntity found = null;
            for (AnimalEntity candidate : list) {
                double dist = this.animal.squaredDistanceTo(candidate);
                if (this.animal.canBreedWith(candidate) && dist < best) {
                    found = candidate;
                    best = dist;
                }
            }
            return found;
        }
    }
}
