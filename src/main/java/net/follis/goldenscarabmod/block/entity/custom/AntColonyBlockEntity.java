package net.follis.goldenscarabmod.block.entity.custom;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.follis.goldenscarabmod.block.custom.AntColonyBlock;
import net.follis.goldenscarabmod.block.custom.AntColonyType;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.colony.AntHarvestRules;
import net.follis.goldenscarabmod.entity.colony.AntRecipes;
import net.follis.goldenscarabmod.entity.colony.AntRecipes.AntRecipe;
import net.follis.goldenscarabmod.entity.colony.AntTask;
import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.follis.goldenscarabmod.util.ModTags;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;

public class AntColonyBlockEntity extends BlockEntity {
    public static final int STORAGE_SIZE = 27;
    /** A failed task keeps its target off limits for this long (1 minute). */
    public static final int FAIL_COOLDOWN = 1200;

    /** Ants farther than this from the nest are not counted as part of the population. */
    private static final int POPULATION_RADIUS = 48;
    /** Strays closer than this to the nest may join. */
    private static final int ADOPT_RADIUS = 32;
    /** Ticks between colony checks (count, adopt, brood, promote, respawn). */
    private static final int CHECK_INTERVAL = 200;

    // ---- population thresholds: 5, 10, 20, 40, 80, 160, 320
    private static final int INITIAL_THRESHOLD = 5;
    private static final int MAX_THRESHOLD = 320;
    /** Free ants the nest produces per minute while below its threshold (covers hazard losses). */
    private static final int RESPAWNS_PER_MINUTE = 3;
    /** Rounded up to a multiple of CHECK_INTERVAL in practice, since respawns only happen during checks. */
    private static final int RESPAWN_INTERVAL = 1200 / RESPAWNS_PER_MINUTE;

    // ---- brood: stored food becomes new ants, up to the next threshold
    private static final int BROOD_INTERVAL = 600;   // ticks between egg batches (30 s)
    private static final int BROOD_FOOD_COST = 4;    // food items eaten per new ant
    private static final int BABY_AGE_TICKS = 3000;  // 2.5 min as a baby

    private static final int MAX_TIER = 3;
    /** Intelligence needed per tier. Intelligence = base value of the colony + 1 per ant alive in it. */
    private static final int INTELLIGENCE_PER_TIER = 25;

    // ---- colony radius: grows linearly with the ant count, from RADIUS_MIN at RADIUS_MIN_ANTS to RADIUS_MAX at
    // RADIUS_MAX_ANTS, and stays at those values outside that range.
    public static final double RADIUS_MIN = 5.0;
    public static final double RADIUS_MAX = 20.0;
    private static final int RADIUS_MIN_ANTS = 5;
    private static final int RADIUS_MAX_ANTS = 80;

    // ---- task board
    private static final int HARVEST_TIER = 1;
    private static final int FORAGE_RADIUS = 20;
    private static final int HARVEST_RADIUS = 64;
    private static final int HARVEST_HEIGHT = 32;
    private static final int SWEEP_INTERVAL = 2;          // ticks between sweep steps
    private static final int MAX_HARVEST_SPOTS = 128;
    /** No single kind of harvest (a rule) may take more than this many of the spots: the nearest ones win. */
    private static final int MAX_SPOTS_PER_RULE = 16;
    private static final int MAX_SECTION_VISITS = 32;     // sections looked at per step; most cost a palette check at most
    private static final int SECTION_RESCAN_TICKS = 600;  // a section that was really scanned is left alone for 30 s
    private static final int ITEM_SCAN_INTERVAL = 40;
    private static final int CLAIM_TICKS = 600;          // a claim whose ant died frees itself
    private static final int CRAFT_CLAIM_TICKS = 600;
    private static final int MAX_WORKERS = 16;
    private static final int BOOST_TICKS = 20 * 90;      // sugar: Speed II for 90 s
    /** After an ask that found nothing, every other ask is answered "nothing" for this long without scanning. */
    private static final int NO_TASK_BACKOFF = 10;

    /**
     * Nest priority: spots are grouped in rings this many blocks wide around the nest, and a ring is only worked
     * once every nearer ring has nothing left to give. Inside a ring the ant takes what is closest to it.
     */
    private static final int PRIORITY_RING = 8;
    private static final double RING_WEIGHT = 1.0E6; // bigger than any in-ring score

    private static final int REGION_BLOCK_TICKS = 20 * 60 * 5;   // a given-up region is skipped for 5 minutes

    /** How harvesting has gone in one region (transient). */
    private static final class Region {
        int ok;
        int fail;
        long blockedUntil;
    }

    private final Map<Long, Region> regions = new HashMap<>();

    // ---- saved
    @Nullable
    private UUID colonyId;
    /** The colony's own starting value, rolled once from its type. -1 = not rolled yet. See getIntelligence(). */
    private int baseIntelligence = -1;
    private int threshold = INITIAL_THRESHOLD;
    /** Ants counted at the last check. Saved, so the colony does not drop a tier for 10 s after every world load. */
    private int population;
    private final DefaultedList<ItemStack> storage = DefaultedList.ofSize(STORAGE_SIZE, ItemStack.EMPTY);

    // ---- derived, not saved. The cooldowns start non-zero on purpose: right after a world load the entities of the
    // surrounding chunks may not be registered yet, and an immediate count would see an empty colony.
    private int checkCooldown = CHECK_INTERVAL;
    private int respawnCooldown = RESPAWN_INTERVAL;
    private int broodCooldown = BROOD_INTERVAL;

    /** Spreads colonies over the tick, computed once instead of every tick. */
    private final int tickOffset;

    // ---- task board (transient: claims are rebuilt as ants ask for work)
    /** owner == null: nobody is working on it, but it is off limits until "until" (failed or depleted). */
    private record Claim(@Nullable UUID owner, long until) {}

    private final Map<UUID, Claim> itemClaims = new HashMap<>();
    private final Map<Long, Claim> blockClaims = new HashMap<>();
    private final List<AntTask.Craft> activeCrafts = new ArrayList<>();
    private List<ItemEntity> itemCache = List.of();
    private long itemCacheTime = -ITEM_SCAN_INTERVAL;
    /** A set, not a list: contains() and remove() run in the scan loop. Insertion order is kept. */
    private final Set<BlockPos> harvestSpots = new LinkedHashSet<>();
    /** How many of the spots belong to each rule (see MAX_SPOTS_PER_RULE). */
    private final Map<AntHarvestRules.Rule, Integer> spotsPerRule = new IdentityHashMap<>();
    /** Negative cache for assignTask. */
    private long noTaskUntil;

    // ---- debug counters shown by describe()
    private int debugAsks;
    private int debugAssigned;
    private int debugDone;
    private int debugFailed;

    public AntColonyBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANT_COLONY_BE, pos, state);
        this.tickOffset = Math.floorMod(pos.hashCode(), 20);
    }

    // =====================================================================
    // Public API for ants and the rest of the mod
    // =====================================================================

    public AntColonyType getColonyType() {
        return this.getCachedState().getBlock() instanceof AntColonyBlock block
                ? block.getColonyType() : AntColonyType.STUMP;
    }

    @Nullable
    public UUID getColonyId() { return this.colonyId; }

    /** The colony's starting value (rolled from its type when it was created). */
    public int getBaseIntelligence() { return Math.max(this.baseIntelligence, 0); }

    /**
     * Base value + 1 per ant alive in the colony. Ants are counted at every colony check (every 10 s), so it
     * follows births and deaths with that delay.
     */
    public int getIntelligence() { return this.getBaseIntelligence() + this.population; }

    /** 0..3: what the colony may do. Population scales speed instead (see getPopulation). */
    public int getTier() { return Math.min(MAX_TIER, this.getIntelligence() / INTELLIGENCE_PER_TIER); }

    /**
     * The area the colony counts as its own, in blocks around the nest: 5 at 5 ants, 20 at 80 ants, linear in
     * between (0.2 blocks per ant). Follows the ant count of the last colony check.
     */
    public double getColonyRadius() {
        double t = (this.population - RADIUS_MIN_ANTS) / (double) (RADIUS_MAX_ANTS - RADIUS_MIN_ANTS);
        return RADIUS_MIN + MathHelper.clamp(t, 0.0, 1.0) * (RADIUS_MAX - RADIUS_MIN);
    }

    public int getPopulation() { return this.population; }

    /** The floor: below this the nest respawns ants by itself. Never goes back down. */
    public int getThreshold() { return this.threshold; }

    /** Reaching this many ants promotes the colony: it becomes the new floor. */
    public int getNextThreshold() { return Math.min(MAX_THRESHOLD, this.threshold * 2); }

    /** Ants working at once: the colony grows into it. */
    public int getMaxWorkers() {
        return Math.min(MAX_WORKERS, 1 + this.population / 4);
    }

    public DefaultedList<ItemStack> getStorage() { return this.storage; }

    private record SectionRef(int cx, int sy, int cz) {}

    private List<SectionRef> sweep = List.of(); // every section of the harvest volume, nearest first
    private long[] sweepScanned = new long[0];  // game time of each section's last real scan
    private int sweepIndex;

    private int findSlot(ItemStack stack) {
        for (int i = 0; i < this.storage.size(); i++) {
            ItemStack slot = this.storage.get(i);
            if (!slot.isEmpty() && ItemStack.areItemsAndComponentsEqual(slot, stack)) {
                return i;
            }
        }
        return -1;
    }

    private int findEmptySlot() {
        for (int i = 0; i < this.storage.size(); i++) {
            if (this.storage.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /** How many of this item still fit: the room left in its one stack, or a whole stack if it has none yet. */
    public int roomFor(ItemStack stack) {
        int slot = this.findSlot(stack);
        if (slot >= 0) {
            ItemStack existing = this.storage.get(slot);
            return existing.getMaxCount() - existing.getCount();
        }
        return this.findEmptySlot() >= 0 ? stack.getMaxCount() : 0;
    }

    public boolean canStore(ItemStack stack) {
        return this.roomFor(stack) > 0;
    }

    /** Puts a stack into the colony storage. Returns what did not fit (empty if everything did). */
    public ItemStack insert(ItemStack stack) {
        ItemStack remaining = stack.copy();
        int slot = this.findSlot(remaining);
        if (slot >= 0) {
            ItemStack existing = this.storage.get(slot);
            int moved = Math.min(existing.getMaxCount() - existing.getCount(), remaining.getCount());
            if (moved > 0) {
                existing.increment(moved);
                remaining.decrement(moved);
            }
        } else {
            int empty = this.findEmptySlot();
            if (empty >= 0) {
                this.storage.set(empty, remaining.split(Math.min(remaining.getMaxCount(), remaining.getCount())));
            }
        }
        this.markDirty();
        return remaining;
    }

    /** What does not fit is left on the ground by the nest. The fetch tasks skip it while its stack is full. */
    public void dropNearNest(ItemStack stack) {
        if (this.world != null && !stack.isEmpty()) {
            Block.dropStack(this.world, this.pos.up(), stack);
        }
    }

    /** Total count of the stored items matching the filter. */
    public int count(Predicate<ItemStack> filter) {
        int total = 0;
        for (ItemStack stack : this.storage) {
            if (!stack.isEmpty() && filter.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public int countFood() {
        return this.count(stack -> stack.isIn(ModTags.Items.ANT_FOOD));
    }

    public boolean wants(ItemStack stack) {
        return !stack.isEmpty() && stack.isIn(ModTags.Items.ANT_FORAGEABLE);
    }

    /**
     * How an ant finds its colony. Never call world.getBlockEntity on an unloaded chunk: it force-loads it, and a
     * far-away ant would keep the nest's chunk loaded. null = colony gone or not loaded: the ant acts wild.
     */
    @Nullable
    public static AntColonyBlockEntity find(World world, @Nullable BlockPos pos, @Nullable UUID id) {
        if (pos == null || id == null || !world.isChunkLoaded(pos)) {
            return null;
        }
        return world.getBlockEntity(pos) instanceof AntColonyBlockEntity colony && id.equals(colony.colonyId)
                ? colony : null;
    }

    public Text describe() {
        int stacks = (int) this.storage.stream().filter(s -> !s.isEmpty()).count();
        return Text.literal(this.getColonyType().asString() + " colony").formatted(Formatting.GOLD)
                .append(Text.literal(
                        "\nIntelligence " + this.getIntelligence() + " = base " + this.getBaseIntelligence()
                                + " + " + this.population + " ants (tier " + this.getTier() + ")"
                                + "\nAnts " + this.population + " | radius " + String.format("%.1f", this.getColonyRadius())
                                + " | floor " + this.threshold
                                + " | next " + this.getNextThreshold()
                                + "\nWorkers " + this.activeWorkers() + "/" + this.getMaxWorkers()
                                + " | harvest spots " + this.harvestSpots.size()
                                + "\nStorage " + stacks + "/" + STORAGE_SIZE + " stacks"
                                + "\nFood " + this.countFood() + " items = " + this.countFood() / BROOD_FOOD_COST + " ants"
                                + "\nHarvested " + this.debugDone + " | failed " + this.debugFailed
                                + "\nAsks " + this.debugAsks + " | tasks " + this.debugAssigned
                ).formatted(Formatting.GRAY));
    }

    // =====================================================================
    // Task board
    // =====================================================================

    /** The colony's task board: an item first, then something to craft, then (from tier 1) a block. */
    @Nullable
    public AntTask assignTask(AntEntity ant) {
        if (!(this.world instanceof ServerWorld serverWorld)) {
            return null;
        }
        this.debugAsks++;
        long now = serverWorld.getTime();
        if (now < this.noTaskUntil) {
            return null; // somebody just looked and found nothing
        }
        this.itemClaims.values().removeIf(claim -> claim.until() <= now);
        this.blockClaims.values().removeIf(claim -> claim.until() <= now);
        this.activeCrafts.removeIf(craft -> craft.expiresAt() <= now); // its ant died or left: nothing was reserved
        if (this.activeWorkers() >= this.getMaxWorkers()) {
            return null;
        }

        ItemEntity item = this.findItem(serverWorld, ant);
        if (item != null) {
            this.itemClaims.put(item.getUuid(), new Claim(ant.getUuid(), now + CLAIM_TICKS));
            this.debugAssigned++;
            return new AntTask.Fetch(item);
        }
        AntTask.Craft craft = this.findCraft(ant, now);
        if (craft != null) {
            this.activeCrafts.add(craft);
            this.debugAssigned++;
            return craft;
        }
        if (this.getTier() >= HARVEST_TIER) {
            AntTask.Harvest harvest = this.findHarvest(serverWorld, ant);
            if (harvest != null) {
                this.blockClaims.put(harvest.pos().asLong(), new Claim(ant.getUuid(), now + CLAIM_TICKS));
                this.debugAssigned++;
                return harvest;
            }
        }
        this.noTaskUntil = now + NO_TASK_BACKOFF;
        return null;
    }

    /** An ant is done with a task. cooldownTicks > 0 keeps the target off limits (failed, or a depleted block). */
    public void release(AntTask task, int cooldownTicks) {

        long until = (this.world == null ? 0 : this.world.getTime()) + cooldownTicks;
        if (task instanceof AntTask.Fetch fetch) {
            setClaim(this.itemClaims, fetch.item().getUuid(), cooldownTicks, until);
        } else if (task instanceof AntTask.Harvest harvest) {
            setClaim(this.blockClaims, harvest.pos().asLong(), cooldownTicks, until);
        } else if (task instanceof AntTask.Craft craft) {
            this.activeCrafts.remove(craft);
        }
    }

    private static <K> void setClaim(Map<K, Claim> map, K key, int cooldownTicks, long until) {
        if (cooldownTicks > 0) {
            map.put(key, new Claim(null, until));
        } else {
            map.remove(key);
        }
    }

    private int activeWorkers() {
        int count = this.activeCrafts.size();
        for (Claim claim : this.itemClaims.values()) {
            if (claim.owner() != null) {
                count++;
            }
        }
        for (Claim claim : this.blockClaims.values()) {
            if (claim.owner() != null) {
                count++;
            }
        }
        return count;
    }

    /** One world scan every 2 s shared by every ant, instead of one per ant. */
    @Nullable
    private ItemEntity findItem(ServerWorld world, AntEntity ant) {
        long now = world.getTime();
        if (now - this.itemCacheTime >= ITEM_SCAN_INTERVAL) {
            this.itemCache = world.getEntitiesByClass(ItemEntity.class, new Box(this.pos).expand(FORAGE_RADIUS),
                    item -> item.isAlive() && this.wants(item.getStack()));
            this.itemCacheTime = now;
        }
        ItemEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (ItemEntity item : this.itemCache) {
            if (!item.isAlive() || this.itemClaims.containsKey(item.getUuid()) || !this.canStore(item.getStack())) {
                continue;
            }
            double dist = ant.squaredDistanceTo(item);
            if (dist < bestDist) {
                bestDist = dist;
                best = item;
            }
        }
        return best;
    }

    /**
     * Picks the next block to harvest. The nest decides first: the ring (PRIORITY_RING blocks wide) closest to the
     * nest that still has a free spot is always worked before any farther one. The ant only breaks ties inside a ring.
     * An unproven region is worked by one ant at a time: when that is the only thing keeping a nearer ring from being
     * used, the ant waits instead of walking out to a farther ring.
     */
    @Nullable
    private AntTask.Harvest findHarvest(ServerWorld world, AntEntity ant) {
        long now = world.getTime();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        int nearestBusyRing = Integer.MAX_VALUE;
        LongSet busy = null; // regions with a worker in them, built once per ask and only if needed
        for (BlockPos spot : this.harvestSpots) {
            if (this.blockClaims.containsKey(spot.asLong()) || !world.isChunkLoaded(spot)) {
                continue;
            }
            long key = regionKey(spot.asLong());
            Region region = this.regions.get(key);
            if (region != null && region.blockedUntil > now) {
                continue;
            }
            int ring = (int) (Math.sqrt(spot.getSquaredDistance(this.pos)) / PRIORITY_RING);
            if (region == null || region.ok == 0) {
                if (busy == null) {
                    busy = this.busyRegions();
                }
                if (busy.contains(key)) {
                    nearestBusyRing = Math.min(nearestBusyRing, ring);
                    continue; // an unproven region gets one worker at a time; the first success opens it to everyone
                }
            }
            BlockState state = world.getBlockState(spot);
            AntHarvestRules.Rule rule = AntHarvestRules.match(state);
            if (rule == null || !AntHarvestRules.anyRoom(rule, state, this::roomFor)) {
                continue; // nothing this block gives would fit in the storage right now
            }
            // inside a ring: nearest to the ant; height is penalised (low branches are easier to reach than the canopy)
            double local = spot.getSquaredDistanceFromCenter(ant.getX(), ant.getY(), ant.getZ())
                    + 9.0 * Math.max(0.0, spot.getY() - ant.getY() - 2.0);
            if (region != null) {
                local *= 1.0 + region.fail; // failing regions are avoided; successes do not pull ants outward
            }
            double score = ring * RING_WEIGHT + local;
            if (score < bestScore) {
                bestScore = score;
                best = spot;
            }
        }
        if (best == null) {
            return null;
        }
        if ((int) (bestScore / RING_WEIGHT) > nearestBusyRing) {
            return null; // a nearer ring is only waiting for its first worker to prove the region: wait for it
        }
        AntHarvestRules.Rule rule = AntHarvestRules.find(world, best);
        if (rule == null) {
            this.harvestSpots.remove(best);
            return null;
        }
        return new AntTask.Harvest(best, rule);
    }

    @Nullable
    private AntTask.Craft findCraft(AntEntity ant, long now) {
        for (AntRecipe recipe : AntRecipes.ALL) {
            if (this.getTier() >= recipe.minTier() && this.canCraft(recipe, ant)) {
                return new AntTask.Craft(recipe, now + CRAFT_CLAIM_TICKS);
            }
        }
        return null;
    }

    private boolean canCraft(AntRecipe recipe, AntEntity ant) {
        for (AntRecipe.Input input : recipe.inputs()) {
            if (this.count(stack -> stack.isOf(input.item())) < input.count()) {
                return false;
            }
        }
        // nothing is reserved until the work is done, so two jobs may not run on the same materials at once
        for (AntTask.Craft active : this.activeCrafts) {
            if (active.recipe().sharesInputsWith(recipe)) {
                return false;
            }
        }
        if (recipe.wearSlot() != null) {
            return ant.getEquippedStack(recipe.wearSlot()).isEmpty();
        }
        ItemStack output = recipe.output();
        return this.canStore(output)
                && (recipe.stockCap() == 0 || this.count(stack -> stack.isOf(output.getItem())) < recipe.stockCap());
    }

    /** The ant finished the work at the nest. Re-checks everything: the storage may have changed meanwhile. */
    public boolean completeCraft(AntTask.Craft craft, AntEntity ant) {
        AntRecipe recipe = craft.recipe();
        for (AntRecipe.Input input : recipe.inputs()) {
            if (this.count(stack -> stack.isOf(input.item())) < input.count()) {
                return false;
            }
        }
        ItemStack output = recipe.output().copy();
        if (recipe.wearSlot() != null) {
            if (!ant.getEquippedStack(recipe.wearSlot()).isEmpty()) {
                return false;
            }
        } else if (!this.canStore(output)) {
            return false;
        }

        for (AntRecipe.Input input : recipe.inputs()) {
            this.consume(stack -> stack.isOf(input.item()), input.count());
        }
        if (recipe.wearSlot() != null) {
            ant.equipStack(recipe.wearSlot(), output);
        } else {
            ItemStack rest = this.insert(output);
            if (!rest.isEmpty() && this.world != null) {
                this.dropNearNest(rest);
            }
        }
        return true;
    }

    /** At the nest, a worker without a boost eats one sugar: faster for its next trips. */
    public void tryFuel(AntEntity ant) {
        if (ant.hasStatusEffect(StatusEffects.SPEED) || this.count(stack -> stack.isOf(Items.SUGAR)) <= 0) {
            return;
        }
        this.consume(stack -> stack.isOf(Items.SUGAR), 1);
        // no particles: a dozen working ants would be a cloud of swirls
        ant.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, BOOST_TICKS, 1, false, false, true));
    }

    // =====================================================================
    // Server tick
    // =====================================================================

    public static void tick(World world, BlockPos pos, BlockState state, AntColonyBlockEntity colony) {
        if (world instanceof ServerWorld serverWorld) {
            colony.serverTick(serverWorld);
        }
    }

    private void serverTick(ServerWorld world) {
        if (this.colonyId == null) {
            this.initialize(world);
        }
        if (this.getTier() >= HARVEST_TIER) {
            // spread colonies over the tick instead of letting every one of them scan on the same tick
            long time = world.getTime() + this.tickOffset;
            if (time % SWEEP_INTERVAL == 0) {
                this.sweepStep(world);
            }
            if (time % 20 == 0) {
                this.validateSpots(world);
            }
        }
        if (--this.checkCooldown > 0) {
            return;
        }
        this.checkCooldown = CHECK_INTERVAL;
        this.respawnCooldown = Math.max(0, this.respawnCooldown - CHECK_INTERVAL);
        this.broodCooldown = Math.max(0, this.broodCooldown - CHECK_INTERVAL);

        // An ant in an unloaded chunk is not dead, just uncounted: a partial count would trigger false respawns.
        if (!this.isAreaLoaded(world)) {
            return;
        }

        AntColonyType type = this.getColonyType();
        List<AntEntity> ants = world.getEntitiesByType(ModEntities.ANT,
                new Box(this.pos).expand(POPULATION_RADIUS), Entity::isAlive);

        // 1) count our own
        int members = 0;
        int adults = 0;
        for (AntEntity ant : ants) {
            if (ant.belongsTo(this.colonyId, this.pos)) {
                members++;
                if (!ant.isBaby()) {
                    adults++;
                }
            }
        }

        // 2) strays of our type nearby subscribe, nearest first, until the next threshold is reached
        int ceiling = this.getNextThreshold();
        if (members < ceiling) {
            Vec3d centre = Vec3d.ofCenter(this.pos);
            double maxDistSq = (double) ADOPT_RADIUS * ADOPT_RADIUS;
            List<AntEntity> strays = ants.stream()
                    .filter(ant -> ant.isStray() && type.accepts(ant.getVariant())
                            && ant.squaredDistanceTo(centre) <= maxDistSq)
                    .sorted(Comparator.comparingDouble(ant -> ant.squaredDistanceTo(centre)))
                    .toList();
            for (AntEntity stray : strays) {
                if (members >= ceiling) {
                    break;
                }
                stray.joinColony(this.colonyId, this.pos);
                members++;
                if (!stray.isBaby()) {
                    adults++;
                }
            }
        }
        this.setPopulation(members);

        // 3) brood: stored food becomes new ants, up to the next threshold
        if (this.broodCooldown <= 0 && adults >= 2 && this.population < ceiling) {
            int batch = Math.min(1 + this.population / 8, ceiling - this.population);
            batch = Math.min(batch, this.countFood() / BROOD_FOOD_COST);
            int born = 0;
            while (born < batch && this.spawnAnt(world, type, true)) {
                born++;
            }
            if (born > 0) {
                this.takeFood(born * BROOD_FOOD_COST);
                this.setPopulation(this.population + born);
                this.broodCooldown = BROOD_INTERVAL;
            }
        }

        // 4) promotion: reaching the next threshold (by breeding or adoption) makes it the new floor
        if (this.threshold < MAX_THRESHOLD && this.population >= this.getNextThreshold()) {
            this.threshold = this.getNextThreshold();
            this.markDirty();
        }

        // 5) below the floor the nest replaces losses for free, at a fixed rate
        if (this.population < this.threshold && this.respawnCooldown <= 0 && this.spawnAnt(world, type, false)) {
            this.setPopulation(this.population + 1);
            this.respawnCooldown = RESPAWN_INTERVAL;
        }
    }

    private void setPopulation(int value) {
        if (value != this.population) {
            this.population = value;
            this.markDirty(); // saved: intelligence (and with it the tier) depends on it
        }
    }

    /** 16 x 8 x 16: a whole cluster is one region. Takes a packed BlockPos (BlockPos.asLong). */
    private static long regionKey(long packedPos) {
        return BlockPos.asLong(BlockPos.unpackLongX(packedPos) >> 4, BlockPos.unpackLongY(packedPos) >> 3,
                BlockPos.unpackLongZ(packedPos) >> 4);
    }

    /** Every region that has an ant working in it right now. */
    private LongSet busyRegions() {
        LongSet busy = new LongOpenHashSet();
        for (Map.Entry<Long, Claim> entry : this.blockClaims.entrySet()) {
            if (entry.getValue().owner() != null) {
                busy.add(regionKey(entry.getKey()));
            }
        }
        return busy;
    }

    private boolean isRegionBlocked(BlockPos p, long now) {
        Region region = this.regions.get(regionKey(p.asLong()));
        return region != null && region.blockedUntil > now;
    }

    /** A harvest ended for good or for bad: remember it for the whole region, not just the block. */
    public void report(AntTask.Harvest harvest, boolean success) {
        if (this.world == null) {
            return;
        }
        long now = this.world.getTime();
        Region region = this.regions.computeIfAbsent(regionKey(harvest.pos().asLong()), key -> new Region());
        if (success) {
            region.ok++;
            region.fail = 0;
            region.blockedUntil = 0;
            this.debugDone++;
        } else {
            this.debugFailed++;
            int patience = region.ok == 0 ? 4 : 8; // a region that has worked before gets more patience
            if (++region.fail >= patience) {
                region.blockedUntil = now + REGION_BLOCK_TICKS;
                region.fail = 0; // a fresh start when the block expires: a few more tries, then blocked again
            }
        }
    }

    /** True when every chunk of the population area is loaded. */
    private boolean isAreaLoaded(ServerWorld world) {
        int minX = (this.pos.getX() - POPULATION_RADIUS) >> 4;
        int maxX = (this.pos.getX() + POPULATION_RADIUS) >> 4;
        int minZ = (this.pos.getZ() - POPULATION_RADIUS) >> 4;
        int maxZ = (this.pos.getZ() + POPULATION_RADIUS) >> 4;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void buildSweep(ServerWorld world) {
        int minCx = (this.pos.getX() - HARVEST_RADIUS) >> 4;
        int maxCx = (this.pos.getX() + HARVEST_RADIUS) >> 4;
        int minCz = (this.pos.getZ() - HARVEST_RADIUS) >> 4;
        int maxCz = (this.pos.getZ() + HARVEST_RADIUS) >> 4;
        int minSy = Math.max(world.getBottomSectionCoord(), (this.pos.getY() - HARVEST_HEIGHT) >> 4);
        int maxSy = Math.min(world.getTopSectionCoord() - 1, (this.pos.getY() + HARVEST_HEIGHT) >> 4);

        List<SectionRef> list = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int sy = minSy; sy <= maxSy; sy++) {
                for (int cz = minCz; cz <= maxCz; cz++) {
                    list.add(new SectionRef(cx, sy, cz));
                }
            }
        }
        Vec3d nest = Vec3d.ofCenter(this.pos);
        list.sort(Comparator.comparingDouble(ref ->
                nest.squaredDistanceTo(ref.cx() * 16 + 8, ref.sy() * 16 + 8, ref.cz() * 16 + 8)));
        this.sweep = list;
        this.sweepScanned = new long[list.size()];
        Arrays.fill(this.sweepScanned, Long.MIN_VALUE / 2); // "never scanned", without overflowing in a subtraction
    }

    /**
     * One step of the sweep: walks the sections nearest-first and really scans at most one. When the spot list is
     * full it goes back to the nearest sections, so rich areas never get past the near field.
     */
    private void sweepStep(ServerWorld world) {
        if (this.sweep.isEmpty()) {
            this.buildSweep(world);
        }
        long now = world.getTime();
        for (int visits = 0; visits < MAX_SECTION_VISITS; visits++) {
            if (this.harvestSpots.size() >= MAX_HARVEST_SPOTS || this.sweepIndex >= this.sweep.size()) {
                this.sweepIndex = 0;
                return;
            }
            int index = this.sweepIndex++;
            if (now - this.sweepScanned[index] < SECTION_RESCAN_TICKS) {
                continue;
            }
            if (this.scanSection(world, this.sweep.get(index), index, now)) {
                return; // a real scan used this step's budget
            }
        }
    }

    /** true = the section had something to look at and was scanned; false = unloaded, or its palette says nothing here. */
    private boolean scanSection(ServerWorld world, SectionRef ref, int index, long now) {
        WorldChunk chunk = world.getChunkManager().getWorldChunk(ref.cx(), ref.cz()); // null = not loaded: never force it
        if (chunk == null) {
            return false;
        }
        int sectionIndex = chunk.sectionCoordToIndex(ref.sy());
        if (sectionIndex < 0 || sectionIndex >= chunk.getSectionArray().length) {
            return false;
        }
        ChunkSection section = chunk.getSection(sectionIndex);
        // The palette lists the kinds of blocks in the section: no candidates means nothing to read at all.
        // (As far as I know a palette can keep entries for blocks that are gone: a wasted scan, never a missed one.)
        if (section.isEmpty() || !section.hasAny(state -> AntHarvestRules.match(state) != null)) {
            return false;
        }
        this.sweepScanned[index] = now;

        int baseX = ref.cx() << 4;
        int baseY = ref.sy() << 4;
        int baseZ = ref.cz() << 4;
        // clip the section to the harvest volume
        int minX = Math.max(0, this.pos.getX() - HARVEST_RADIUS - baseX);
        int maxX = Math.min(15, this.pos.getX() + HARVEST_RADIUS - baseX);
        int minY = Math.max(0, this.pos.getY() - HARVEST_HEIGHT - baseY);
        int maxY = Math.min(15, this.pos.getY() + HARVEST_HEIGHT - baseY);
        int minZ = Math.max(0, this.pos.getZ() - HARVEST_RADIUS - baseZ);
        int maxZ = Math.min(15, this.pos.getZ() + HARVEST_RADIUS - baseZ);

        Vec3d nest = Vec3d.ofCenter(this.pos);
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    AntHarvestRules.Rule rule = AntHarvestRules.match(section.getBlockState(x, y, z));
                    if (rule == null || this.spotsPerRule.getOrDefault(rule, 0) >= MAX_SPOTS_PER_RULE) {
                        continue; // the common case: one cached lookup
                    }
                    cursor.set(baseX + x, baseY + y, baseZ + z);
                    if (this.blockClaims.containsKey(cursor.asLong())
                            || this.isRegionBlocked(cursor, now)
                            || AntHarvestRules.find(world, cursor) == null
                            || AntHarvestRules.approachCell(world, cursor, nest) == null) {
                        continue;
                    }
                    // add() on a set ignores duplicates, so no contains() needed
                    if (this.harvestSpots.add(cursor.toImmutable())) {
                        this.spotsPerRule.merge(rule, 1, Integer::sum);
                        if (this.harvestSpots.size() >= MAX_HARVEST_SPOTS) {
                            return true;
                        }
                    }
                }
            }
        }
        return true;
    }

    /**
     * Drops spots that vanished (decay, broken), unloaded, or got claimed or depleted, and recounts the spots per
     * rule. Cheap: at most MAX_HARVEST_SPOTS lookups, once a second.
     */
    private void validateSpots(ServerWorld world) {
        long now = world.getTime();
        this.spotsPerRule.clear();
        Iterator<BlockPos> it = this.harvestSpots.iterator();
        while (it.hasNext()) {
            BlockPos p = it.next();
            AntHarvestRules.Rule rule = world.isChunkLoaded(p) ? AntHarvestRules.match(world.getBlockState(p)) : null;
            if (rule == null || this.blockClaims.containsKey(p.asLong()) || this.isRegionBlocked(p, now)) {
                it.remove();
                continue;
            }
            this.spotsPerRule.merge(rule, 1, Integer::sum);
        }
    }

    /** Lazy init (first server tick) so placement, world generation and structure templates all behave the same. */
    private void initialize(ServerWorld world) {
        this.colonyId = UUID.randomUUID();
        if (this.baseIntelligence < 0) {
            this.baseIntelligence = this.getColonyType().rollIntelligence(world.random);
        }
        this.markDirty();
    }

    private boolean spawnAnt(ServerWorld world, AntColonyType type, boolean baby) {
        AntEntity ant = ModEntities.ANT.create(world);
        if (ant == null) {
            return false;
        }
        for (int attempt = 0; attempt < 4; attempt++) {
            double x = this.pos.getX() + 0.5 + (world.random.nextDouble() - 0.5) * 2.0;
            double z = this.pos.getZ() + 0.5 + (world.random.nextDouble() - 0.5) * 2.0;
            ant.refreshPositionAndAngles(x, this.pos.getY() + 1.0, z, world.random.nextFloat() * 360.0F, 0.0F);
            if (world.isSpaceEmpty(ant)) {
                ant.setVariant(type.getAntVariant());
                if (baby) {
                    ant.setBreedingAge(-BABY_AGE_TICKS);
                }
                ant.joinColony(this.colonyId, this.pos);
                return world.spawnEntity(ant);
            }
        }
        return false;
    }

    private void consume(Predicate<ItemStack> filter, int amount) {
        for (int i = 0; i < this.storage.size() && amount > 0; i++) {
            ItemStack stack = this.storage.get(i);
            if (!stack.isEmpty() && filter.test(stack)) {
                int used = Math.min(amount, stack.getCount());
                stack.decrement(used);
                amount -= used;
            }
        }
        this.markDirty();
    }

    private void takeFood(int amount) {
        this.consume(stack -> stack.isIn(ModTags.Items.ANT_FOOD), amount);
    }

    // =====================================================================
    // NBT
    // =====================================================================

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup);
        if (this.colonyId != null) {
            nbt.putUuid("ColonyId", this.colonyId);
        }
        nbt.putInt("Intelligence", this.baseIntelligence); // key kept: it used to be the whole intelligence, now the base
        nbt.putInt("Population", this.population);
        nbt.putInt("Threshold", this.threshold);
        Inventories.writeNbt(nbt, this.storage, lookup);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        this.colonyId = nbt.containsUuid("ColonyId") ? nbt.getUuid("ColonyId") : null;
        this.baseIntelligence = nbt.contains("Intelligence") ? nbt.getInt("Intelligence") : -1;
        this.population = Math.max(0, nbt.getInt("Population"));
        this.threshold = nbt.contains("Threshold")
                ? MathHelper.clamp(nbt.getInt("Threshold"), INITIAL_THRESHOLD, MAX_THRESHOLD) : INITIAL_THRESHOLD;
        this.storage.clear(); // Inventories.readNbt does not clear slots missing from the tag
        Inventories.readNbt(nbt, this.storage, lookup);
    }
}