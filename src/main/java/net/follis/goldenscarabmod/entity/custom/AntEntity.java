package net.follis.goldenscarabmod.entity.custom;

import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.surface.SurfaceClinger;
import net.follis.goldenscarabmod.entity.surface.SurfaceCrawl;
import net.follis.goldenscarabmod.entity.surface.SurfaceMoveControl;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.follis.goldenscarabmod.entity.surface.SurfaceWanderGoal;
import net.follis.goldenscarabmod.util.IBugVariants;
import net.follis.goldenscarabmod.util.ModTags;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.AnimalMateGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.TemptGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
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
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.*;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class AntEntity extends AnimalEntity implements IBugVariants, SurfaceClinger {
    private static final TrackedData<Integer> DATA_ID_TYPE_VARIANT =
            DataTracker.registerData(AntEntity.class, TrackedDataHandlerRegistry.INTEGER);
    /** The face the ant clings to: the direction from the ant TOWARD its block. -1 = normal ground mode. */
    private static final TrackedData<Integer> SURFACE =
            DataTracker.registerData(AntEntity.class, TrackedDataHandlerRegistry.INTEGER);

    /** Wall / ceiling crawling: all the logic lives in the surface package. */
    private final SurfaceCrawl<AntEntity> surfaceCrawl;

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

        this.goalSelector.add(3, new AnimalMateGoal(this, 1.15D));
        this.goalSelector.add(4, new TemptGoal(this, 1.25D, this::foodSelector, false));
        this.goalSelector.add(5, new SurfaceWanderGoal<>(this, 1.0D));
        this.goalSelector.add(5, new WanderAroundFarGoal(this, 1.0D) {
            @Override
            public boolean canStart() {
                return !AntEntity.this.isOnSurface() && super.canStart();
            }
        });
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
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 1)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 20);
    }

    // =====================================================================
    // Attack + animations
    // =====================================================================

    /** Every melee attempt (MeleeAttackGoal and friends call this) plays the bite animation on the clients. */
    @Override
    public boolean tryAttack(Entity target) {
        if (!this.getWorld().isClient) {
            this.getWorld().sendEntityStatus(this, STATUS_ATTACK);
        }
        return super.tryAttack(target);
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

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.isOf(DamageTypes.CRAMMING))
            return false;
        return super.damage(source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        this.surfaceCrawl.tick();
        if (this.getWorld().isClient()) {
            this.idleAnimationState.startIfNotRunning(this.age);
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
        }
        return baby;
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
        builder.add(SURFACE, -1);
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
        this.dataTracker.set(DATA_ID_TYPE_VARIANT, nbt.getInt("Variant"));
        this.surfaceCrawl.readNbt(nbt);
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
}