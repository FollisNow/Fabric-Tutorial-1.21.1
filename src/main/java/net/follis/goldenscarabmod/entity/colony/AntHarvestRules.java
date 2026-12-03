package net.follis.goldenscarabmod.entity.colony;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MushroomPlantBlock;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    /** One possible result of a harvest: chance is rolled per attempt, then the count between min and max. */
    public record Drop(Item item, int min, int max, float chance, ItemStack proto) {
        public Drop(Item item, int min, int max, float chance) { this(item, min, max, chance, new ItemStack(item)); }
    }
// anyRoom / roll: roomFor.applyAsInt(drop.proto())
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
                       @Nullable Effect effect, int depleteTicks) {}

    private static final Condition ALWAYS = (world, pos, state) -> true;
    /** Removes the block without drops: the Output replaces them. Plays the break sound and particles itself. */
    private static final Effect BREAK = (world, pos, state, actor) -> world.breakBlock(pos, false, actor);
    private static final int DEPLETE = 20 * 60 * 5; // simulated harvests regrow in 5 minutes

    private static final Map<BlockState, Optional<Rule>> MATCH_CACHE = new ConcurrentHashMap<>();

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

    private static final List<Drop> LEAF_DROPS = List.of(
            new Drop(Items.APPLE, 1, 1, 0.05F), // tried first: 5%, and apples are food
            new Drop(Items.STICK, 1, 2, 1.0F)); // otherwise twigs, if the stick stack has room
    private static final List<Drop> RED_MUSHROOM_DROPS = List.of(new Drop(Items.RED_MUSHROOM, 1, 2, 1.0F));
    private static final List<Drop> BROWN_MUSHROOM_DROPS = List.of(new Drop(Items.BROWN_MUSHROOM, 1, 2, 1.0F));
    private static final Map<Block, List<Drop>> MUSHROOM_DROPS = new ConcurrentHashMap<>();

    private static final List<Rule> RULES = List.of(
            // leaves: apples (rare) or twigs
            new Rule(state -> state.isIn(BlockTags.LEAVES), ALWAYS, state -> LEAF_DROPS, null, DEPLETE),



            // huge mushroom caps: same logic as leaves
            new Rule(state -> state.isOf(Blocks.BROWN_MUSHROOM_BLOCK) || state.isOf(Blocks.RED_MUSHROOM_BLOCK), ALWAYS,
                    state -> state.isOf(Blocks.RED_MUSHROOM_BLOCK) ? RED_MUSHROOM_DROPS : BROWN_MUSHROOM_DROPS,
                    null, DEPLETE),

            // melon and pumpkin: taken for real, but only where the stem will grow the next one
            new Rule(state -> state.isOf(Blocks.MELON), hasAttachedStem(Blocks.ATTACHED_MELON_STEM),
                    always(Items.MELON_SLICE, 3, 4), BREAK, 0),
            new Rule(state -> state.isOf(Blocks.PUMPKIN), hasAttachedStem(Blocks.ATTACHED_PUMPKIN_STEM),
                    always(Items.PUMPKIN, 1, 1), BREAK, 0),

            // small mushrooms (vanilla, and any MushroomPlantBlock of yours): only while enough are left to regrow
            new Rule(state -> state.getBlock() instanceof MushroomPlantBlock, AntHarvestRules::enoughMushroomsLeft,
                    state -> MUSHROOM_DROPS.computeIfAbsent(state.getBlock(), b -> List.of(new Drop(b.asItem(), 1, 1, 1.0F))), BREAK, 0),

            // sugar cane: the top segment only, the rest keeps growing
            new Rule(state -> state.isOf(Blocks.SUGAR_CANE), AntHarvestRules::isTopOfCane,
                    always(Items.SUGAR_CANE, 1, 1), BREAK, 0)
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

    /** Could any of the rule's drops be stored right now? If not, the harvest would be pointless. */
    public static boolean anyRoom(Rule rule, BlockState state, ToIntFunction<ItemStack> roomFor) {
        for (Drop drop : rule.output().drops(state)) {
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

    private static Condition hasAttachedStem(Block stem) {
        return (world, pos, state) -> {
            for (Direction dir : Direction.Type.HORIZONTAL) {
                BlockPos n = pos.offset(dir);
                if (world.isChunkLoaded(n) && world.getBlockState(n).isOf(stem)) {
                    return true;
                }
            }
            return false;
        };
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