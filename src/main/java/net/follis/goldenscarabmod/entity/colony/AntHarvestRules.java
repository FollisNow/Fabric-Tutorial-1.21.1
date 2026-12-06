package net.follis.goldenscarabmod.entity.colony;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MushroomPlantBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.block.enums.Thickness;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** What ants can harvest, what it gives, and what it does to the world. Add a Rule here for every new target. */
public final class AntHarvestRules {
    /** Extra requirement, checked when the task is handed out, when work starts and when it ends. */
    @FunctionalInterface
    public interface Condition {
        boolean test(World world, BlockPos pos, BlockState state);
    }

    /**
     * One possible result of a harvest: chance is rolled per attempt, then the count between min and max.
     * proto is a ready-made stack used only to ask "how much room is there" without allocating.
     */
    public record Drop(Item item, int min, int max, float chance, ItemStack proto) {
        public Drop(Item item, int min, int max, float chance) {
            this(item, min, max, chance, new ItemStack(item));
        }
    }

    /**
     * What a block can give, in the order it is tried: the first drop that comes up AND has room in the colony
     * wins. If none does, the harvest produces nothing.
     */
    @FunctionalInterface
    public interface Output {
        List<Drop> drops(BlockState state);
    }

    /** What happens to the world when the work is done (the block is broken, ...). */
    @FunctionalInterface
    public interface Effect {
        void apply(ServerWorld world, BlockPos pos, BlockState state, Entity actor);
    }

    /**
     * matches:     which blocks (cheap: block type only).
     * condition:   see Condition.
     * output:      see Output.
     * effect:      null = SIMULATED: the block stays and is off limits for depleteTicks (leaves logic).
     *              Otherwise it is applied for real, and depleteTicks should be 0.
     */
    public record Rule(Predicate<BlockState> matches, Condition condition, Output output,
                       @Nullable Effect effect, int depleteTicks, int minTier, boolean clearable) {
        public Rule(Predicate<BlockState> matches, Condition condition, Output output,
                    @Nullable Effect effect, int depleteTicks) {
            this(matches, condition, output, effect, depleteTicks, 0, true);
        }

        public Rule(Predicate<BlockState> matches, Condition condition, Output output,
                    @Nullable Effect effect, int depleteTicks, int minTier) {
            this(matches, condition, output, effect, depleteTicks, minTier, true);
        }
    }

    private static final Condition ALWAYS = (world, pos, state) -> true;
    /** Removes the block without drops: the Output replaces them. Plays the break sound and particles itself. */
    public static final Effect BREAK = (world, pos, state, actor) -> world.breakBlock(pos, false, actor);
    /** Turns the block into plain dirt, with the break particles and sound of the old block. */
    private static final Effect TO_DIRT = (world, pos, state, actor) -> {
        world.setBlockState(pos, Blocks.DIRT.getDefaultState(), Block.NOTIFY_ALL);
        world.syncWorldEvent(2001, pos, Block.getRawIdFromState(state));
    };
    private static final int DEPLETE = 20 * 60 * 5; // simulated harvests regrow in 5 minutes

    private static final Map<BlockState, Optional<Rule>> MATCH_CACHE = new ConcurrentHashMap<>();
    /** A typical tree's leaves, and a giant mushroom's cap blocks. Real clearing inside the colony needs 2 of them elsewhere. */
    public static final int LEAVES_PER_TREE = 60;
    public static final int CAP_BLOCKS_PER_MUSHROOM = 50;
    public static final int CLEAR_RESERVE_COUNT = 2;

    /** How many blocks of this kind must exist OUTSIDE the colony's area before the ants may really break one inside it. */
    public static int clearReserve(BlockState state) {
        if (state.isIn(BlockTags.LEAVES)) {
            return CLEAR_RESERVE_COUNT * LEAVES_PER_TREE;
        }
        if (state.isOf(Blocks.BROWN_MUSHROOM_BLOCK) || state.isOf(Blocks.RED_MUSHROOM_BLOCK)) {
            return CLEAR_RESERVE_COUNT * CAP_BLOCKS_PER_MUSHROOM;
        }
        return 1;
    }
    /** Block type only: a hash lookup after the first time a state is seen. Does not check the condition. */
    @Nullable
    public static Rule match(BlockState state) {
        return MATCH_CACHE.computeIfAbsent(state, AntHarvestRules::computeMatch).orElse(null);
    }

    private static Optional<Rule> computeMatch(BlockState state) {
        for (Rule rule : RULES) {
            if (rule.matches().test(state)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    /** Tags can change on /reload, so the cache must be dropped then. */
    public static void clearCache() {
        MATCH_CACHE.clear();
    }

    // same box vanilla uses to decide whether a mushroom may spread: keeping some behind lets the patch regrow
    private static final int MUSHROOM_RADIUS = 4;
    private static final int MUSHROOM_HEIGHT = 1;
    private static final int MUSHROOMS_TO_KEEP = 2;

    // ---- drops
    private static final Map<Block, List<Drop>> LEAF_DROP_CACHE = new ConcurrentHashMap<>();

    /** Apple (rare), the leaves themselves (compost for the nest), otherwise twigs. */
    private static List<Drop> leafDrops(BlockState state) {
        return LEAF_DROP_CACHE.computeIfAbsent(state.getBlock(), b -> {
            List<Drop> drops = new java.util.ArrayList<>();
            drops.add(new Drop(Items.APPLE, 1, 1, 0.05F));
            if (b.asItem() != Items.AIR) {
                drops.add(new Drop(b.asItem(), 1, 1, 0.4F));
            }
            drops.add(new Drop(Items.STICK, 1, 2, 1.0F));
            return List.copyOf(drops);
        });
    }
    private static final List<Drop> RED_MUSHROOM_DROPS = List.of(new Drop(Items.RED_MUSHROOM, 1, 2, 1.0F));
    private static final List<Drop> BROWN_MUSHROOM_DROPS = List.of(new Drop(Items.BROWN_MUSHROOM, 1, 2, 1.0F));
    private static final List<Drop> LOG_DROPS = List.of(new Drop(Items.STICK, 4, 4, 1.0F));
    /** Grass, ferns, moss carpet: mostly wheat seeds. */
    private static final List<Drop> GRASS_SEEDS = List.of(
            new Drop(Items.BEETROOT_SEEDS, 1, 1, 0.15F),
            new Drop(Items.WHEAT_SEEDS, 1, 2, 1.0F));
    /** Soil: a wider mix, the rare ones tried first. */
    private static final List<Drop> SOIL_SEEDS = List.of(
            new Drop(Items.PUMPKIN_SEEDS, 1, 1, 0.08F),
            new Drop(Items.MELON_SEEDS, 1, 1, 0.08F),
            new Drop(Items.BEETROOT_SEEDS, 1, 1, 0.20F),
            new Drop(Items.WHEAT_SEEDS, 1, 2, 1.0F));

    private static final List<Drop> SOIL_MUSHROOMS = List.of(
            new Drop(Items.BROWN_MUSHROOM, 1, 1, 0.08F),
            new Drop(Items.RED_MUSHROOM, 1, 1, 0.08F));

    private static final Map<Block, List<Drop>> MUSHROOM_DROPS = new ConcurrentHashMap<>();
    private static final Map<Block, List<Drop>> SELF_DROPS = new ConcurrentHashMap<>();

    /** The block's own item, one of it: flowers, pink petals, dripleaves. Cached per block type. */
    private static List<Drop> selfDrop(BlockState state) {
        return SELF_DROPS.computeIfAbsent(state.getBlock(), b -> List.of(new Drop(b.asItem(), 1, 1, 1.0F)));
    }

    // ---- block groups
    /** Ground cover that gives seeds. Add more blocks here. */
    private static final Set<Block> GROUND_COVER = Set.of(
            Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN, Blocks.MOSS_CARPET);
    /** Plants that give themselves. Flowers come from the tags (see isFlower). */
    private static final Set<Block> SELF_PLANTS = Set.of(
            Blocks.PINK_PETALS, Blocks.SMALL_DRIPLEAF, Blocks.BIG_DRIPLEAF);
    /** Soil that turns into dirt. */
    private static final Set<Block> SOIL = Set.of(
            Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.MYCELIUM, Blocks.DIRT_PATH, Blocks.MOSS_BLOCK);

    /** Two-block plants are matched by their lower half only: one target, not two. */
    private static boolean isLowerHalfOrSingle(BlockState state) {
        return !state.contains(Properties.DOUBLE_BLOCK_HALF)
                || state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER;
    }

    private static boolean isFlower(BlockState state) {
        return state.isIn(BlockTags.SMALL_FLOWERS) || state.isIn(BlockTags.TALL_FLOWERS);
    }

    private static final List<Rule> RULES = List.of(
            // leaves: apples (rare) or twigs
            new Rule(state -> state.isIn(BlockTags.LEAVES), AntHarvestRules::isOuterLeaf,
                    AntHarvestRules::leafDrops, null, DEPLETE),

            // huge mushroom caps: same logic as leaves
            new Rule(state -> state.isOf(Blocks.BROWN_MUSHROOM_BLOCK) || state.isOf(Blocks.RED_MUSHROOM_BLOCK),
                    AntHarvestRules::isOuterMushroomBlock,
                    state -> state.isOf(Blocks.RED_MUSHROOM_BLOCK) ? RED_MUSHROOM_DROPS : BROWN_MUSHROOM_DROPS,
                    null, DEPLETE),

            // melon and pumpkin: wild or planted. A stem next to it just grows the next one.
            new Rule(state -> state.isOf(Blocks.MELON), ALWAYS,
                    always(Items.MELON_SLICE, 3, 4), BREAK, 0),
            new Rule(state -> state.isOf(Blocks.PUMPKIN), ALWAYS,
                    always(Items.PUMPKIN, 1, 1), BREAK, 0),

            // small mushrooms (vanilla, and any MushroomPlantBlock of yours): only while enough are left to regrow
            new Rule(state -> state.getBlock() instanceof MushroomPlantBlock, AntHarvestRules::enoughMushroomsLeft,
                    state -> MUSHROOM_DROPS.computeIfAbsent(state.getBlock(),
                            b -> List.of(new Drop(b.asItem(), 1, 1, 1.0F))),
                    BREAK, 0),

            // sugar cane: the top segment only, the rest keeps growing
            new Rule(state -> state.isOf(Blocks.SUGAR_CANE), AntHarvestRules::isTopOfCane,
                    always(Items.SUGAR_CANE, 1, 1), BREAK, 0),

            // grass, ferns, moss carpet: the plant is destroyed, seeds come out
            new Rule(state -> GROUND_COVER.contains(state.getBlock()) && isLowerHalfOrSingle(state), ALWAYS,
                    state -> GRASS_SEEDS, BREAK, 0),

            // flowers, pink petals, dripleaves: the plant is destroyed, the plant itself comes out
            new Rule(state -> (isFlower(state) || SELF_PLANTS.contains(state.getBlock())) && isLowerHalfOrSingle(state),
                    ALWAYS, AntHarvestRules::selfDrop, BREAK, 0),

            // soil: seeds come out and the block becomes dirt (vanilla grass spreads back onto it)
            new Rule(state -> SOIL.contains(state.getBlock()), ALWAYS,
                    state -> SOIL_SEEDS, TO_DIRT, 0),

            // mycelium soil: mushrooms come out and the block becomes dirt (vanilla mycelium spreads back onto it)
            new Rule(state -> state.isOf(Blocks.MYCELIUM), ALWAYS,
                    state -> SOIL_MUSHROOMS, TO_DIRT, 0),

            // cactus: the top segment only, the rest keeps growing (tier 3)
            new Rule(state -> state.isOf(Blocks.CACTUS), AntHarvestRules::isTopOfCactus,
                    always(Items.CACTUS, 1, 1), BREAK, 0, 3),

            // pointed dripstone: the tip only, and only while another segment stays behind it (tier 3)
            new Rule(state -> state.isOf(Blocks.POINTED_DRIPSTONE), AntHarvestRules::isDripstoneTip,
                    always(Items.POINTED_DRIPSTONE, 1, 1), BREAK, 0, 3),

            // logs: a simulated harvest, 4 sticks. Never really broken, not even near the nest: the tree stays up.
            new Rule(state -> state.isIn(BlockTags.LOGS), ALWAYS, state -> LOG_DROPS, null, DEPLETE, 0, false)

    );

    private AntHarvestRules() {}

    /** The rule that applies at pos RIGHT NOW (block type and condition), or null. */
    @Nullable
    public static Rule find(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        Rule rule = match(state);
        if (rule == null || !rule.condition().test(world, pos, state)) {
            return null;
        }
        if (rule.effect() != null && !world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            return null; // ants do not break blocks when mobs may not
        }
        return rule;
    }

    /**
     * Would this harvest give something right now? If the rule has a guaranteed drop, THAT one must have room:
     * otherwise a chance-only roll could come up empty after the ant already walked there and worked the block.
     */
    public static boolean anyRoom(Rule rule, BlockState state, ToIntFunction<ItemStack> roomFor) {
        List<Drop> drops = rule.output().drops(state);
        boolean hasGuaranteed = false;
        for (Drop drop : drops) {
            if (drop.chance() >= 1.0F) {
                hasGuaranteed = true;
                if (roomFor.applyAsInt(drop.proto()) > 0) {
                    return true;
                }
            }
        }
        if (hasGuaranteed) {
            return false;
        }
        for (Drop drop : drops) {
            if (roomFor.applyAsInt(drop.proto()) > 0) {
                return true;
            }
        }
        return false;
    }

    /** The first drop that comes up and has room, with its count capped to the room. null = nothing this time. */
    @Nullable
    public static ItemStack roll(Rule rule, BlockState state, Random random, ToIntFunction<ItemStack> roomFor) {
        for (Drop drop : rule.output().drops(state)) {
            if (drop.chance() < 1.0F && random.nextFloat() >= drop.chance()) {
                continue;
            }
            int room = roomFor.applyAsInt(drop.proto());
            if (room <= 0) {
                continue;
            }
            int count = drop.min() + random.nextInt(drop.max() - drop.min() + 1);
            return new ItemStack(drop.item(), Math.min(count, room));
        }
        return null;
    }

    private static Output always(Item item, int min, int max) {
        List<Drop> drops = List.of(new Drop(item, min, max, 1.0F));
        return state -> drops;
    }

    private static boolean enoughMushroomsLeft(World world, BlockPos pos, BlockState state) {
        if (!isAreaLoaded(world, pos, MUSHROOM_RADIUS)) {
            return false;
        }
        int others = 0;
        for (BlockPos p : BlockPos.iterate(
                pos.add(-MUSHROOM_RADIUS, -MUSHROOM_HEIGHT, -MUSHROOM_RADIUS),
                pos.add(MUSHROOM_RADIUS, MUSHROOM_HEIGHT, MUSHROOM_RADIUS))) {
            if (!p.equals(pos) && world.getBlockState(p).isOf(state.getBlock()) && ++others >= MUSHROOMS_TO_KEEP) {
                return true;
            }
        }
        return false;
    }

    private static boolean isTopOfCane(World world, BlockPos pos, BlockState state) {
        return world.getBlockState(pos.down()).isOf(Blocks.SUGAR_CANE)
                && !world.getBlockState(pos.up()).isOf(Blocks.SUGAR_CANE);
    }
    private static boolean isTopOfCactus(World world, BlockPos pos, BlockState state) {
        return world.getBlockState(pos.down()).isOf(Blocks.CACTUS)
                && !world.getBlockState(pos.up()).isOf(Blocks.CACTUS);
    }
    // =====================================================================
    // Outer first: nothing is left hanging in the air
    // =====================================================================

    /**
     * A leaf may only be taken when no neighbouring leaf is farther from the logs than it is (the "distance"
     * property vanilla keeps on every leaf). The outer leaves go first, and no leaf is ever cut off from its tree.
     */
    private static boolean isOuterLeaf(World world, BlockPos pos, BlockState state) {
        if (!state.contains(Properties.DISTANCE_1_7)) {
            return true; // leaves without the property: no way to tell
        }
        int distance = state.get(Properties.DISTANCE_1_7);
        for (Direction dir : Direction.values()) {
            BlockPos n = pos.offset(dir);
            if (!world.isChunkLoaded(n)) {
                return false; // do not judge across an unloaded border
            }
            BlockState other = world.getBlockState(n);
            if (other.isIn(BlockTags.LEAVES) && other.contains(Properties.DISTANCE_1_7)
                    && other.get(Properties.DISTANCE_1_7) > distance) {
                return false; // this leaf still holds another one up
            }
        }
        return true;
    }

    private static boolean isMushroomPart(BlockState state) {
        return state.isOf(Blocks.BROWN_MUSHROOM_BLOCK) || state.isOf(Blocks.RED_MUSHROOM_BLOCK)
                || state.isOf(Blocks.MUSHROOM_STEM);
    }

    /**
     * A cap block may only be taken when none of the cap blocks next to it is farther from the stem than it is
     * (distance counted through mushroom blocks). Loose pieces and mushrooms too big to judge are free.
     */
    private static boolean isOuterMushroomBlock(World world, BlockPos pos, BlockState state) {
        int mine = MushroomDistances.get(world, pos);
        if (mine < 0) {
            return true;
        }
        for (Direction dir : Direction.values()) {
            BlockPos n = pos.offset(dir);
            if (isMushroomPart(world.getBlockState(n)) && MushroomDistances.get(world, n) > mine) {
                return false;
            }
        }
        return true;
    }

    /**
     * Distance to the nearest stem for every block of the mushroom around a position, computed on demand (one flood
     * fill per mushroom). The results are kept for the current game tick only, so one scan of a section does a single
     * flood fill per mushroom, and nothing stale survives a harvest.
     */
    private static final class MushroomDistances {
        private static final int CLUSTER_MAX = 600;
        private static final int LOOSE = -1;    // not connected to any stem
        private static final int UNKNOWN = -2;  // too big, or runs into an unloaded chunk
        private static final Map<BlockPos, Integer> DIST = new HashMap<>();
        private static RegistryKey<World> cachedWorld;
        private static long cachedTime = Long.MIN_VALUE;

        static int get(World world, BlockPos pos) {
            if (world.getRegistryKey() != cachedWorld || world.getTime() != cachedTime) {
                DIST.clear();
                cachedWorld = world.getRegistryKey();
                cachedTime = world.getTime();
            }
            Integer known = DIST.get(pos);
            if (known == null) {
                compute(world, pos);
                known = DIST.getOrDefault(pos, UNKNOWN);
            }
            return known;
        }

        private static void compute(World world, BlockPos start) {
            Set<BlockPos> cluster = new HashSet<>();
            ArrayDeque<BlockPos> todo = new ArrayDeque<>();
            cluster.add(start);
            todo.add(start);
            while (!todo.isEmpty()) {
                BlockPos p = todo.poll();
                for (Direction dir : Direction.values()) {
                    BlockPos n = p.offset(dir);
                    if (cluster.contains(n)) {
                        continue;
                    }
                    if (!world.isChunkLoaded(n)) {
                        markAll(cluster, UNKNOWN);
                        return;
                    }
                    if (!isMushroomPart(world.getBlockState(n))) {
                        continue;
                    }
                    if (cluster.size() >= CLUSTER_MAX) {
                        markAll(cluster, UNKNOWN);
                        return;
                    }
                    cluster.add(n);
                    todo.add(n);
                }
            }
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            for (BlockPos p : cluster) {
                if (world.getBlockState(p).isOf(Blocks.MUSHROOM_STEM)) {
                    DIST.put(p, 0);
                    queue.add(p);
                }
            }
            if (queue.isEmpty()) {
                markAll(cluster, LOOSE);
                return;
            }
            while (!queue.isEmpty()) {
                BlockPos p = queue.poll();
                int d = DIST.get(p);
                for (Direction dir : Direction.values()) {
                    BlockPos n = p.offset(dir);
                    if (cluster.contains(n) && !DIST.containsKey(n)) {
                        DIST.put(n, d + 1);
                        queue.add(n);
                    }
                }
            }
            markAll(cluster, LOOSE); // whatever the stems could not reach
        }

        private static void markAll(Set<BlockPos> cluster, int value) {
            for (BlockPos p : cluster) {
                DIST.putIfAbsent(p, value);
            }
        }
    }
    /** Only a real tip (not a merged one), and only with another dripstone segment behind it: the rest stays. */
    private static boolean isDripstoneTip(World world, BlockPos pos, BlockState state) {
        if (state.get(Properties.THICKNESS) != Thickness.TIP) {
            return false;
        }
        Direction behind = state.get(Properties.VERTICAL_DIRECTION).getOpposite();
        return world.getBlockState(pos.offset(behind)).isOf(Blocks.POINTED_DRIPSTONE);
    }
    /** Every chunk of the box is loaded (getBlockState outside loaded chunks would force-load them). */
    private static boolean isAreaLoaded(World world, BlockPos pos, int radius) {
        for (int cx = (pos.getX() - radius) >> 4; cx <= (pos.getX() + radius) >> 4; cx++) {
            for (int cz = (pos.getZ() - radius) >> 4; cz <= (pos.getZ() + radius) >> 4; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The open cell next to target that is closest to from (where the ant stands to work), or null if enclosed. */
    @Nullable
    public static BlockPos approachCell(World world, BlockPos target, Vec3d from) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (Direction dir : Direction.values()) {
            BlockPos n = target.offset(dir);
            if (!world.isChunkLoaded(n) || !world.getBlockState(n).getCollisionShape(world, n).isEmpty()) {
                continue;
            }
            double dist = Vec3d.ofCenter(n).squaredDistanceTo(from);
            if (dist < bestDist) {
                bestDist = dist;
                best = n;
            }
        }
        return best;
    }
}