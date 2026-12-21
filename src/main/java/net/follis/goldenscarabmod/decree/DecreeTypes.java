package net.follis.goldenscarabmod.decree;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.follis.goldenscarabmod.block.entity.custom.DecreeBlockEntity;
import net.follis.goldenscarabmod.decree.DecreeUtil.DecreeIndex;
import net.follis.goldenscarabmod.decree.DecreeUtil.DecreeReach;
import net.follis.goldenscarabmod.decree.DecreeUtil.DecreeStorage;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantTrait;
import net.minecraft.block.*;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * Every King's Decree: the list below and one nested class per decree (Guard, Pickup, Breaker, Harvest, Fill, Empty).
 * To add one: write a nested class that extends DecreeType, add a constant for it below, then add its model,
 * texture and lang entries. ModBlocks creates a plate block and an item for each type in this list and
 * ModBlockEntities covers all of those blocks with one block entity type. Each decree keeps its own private
 * Task, which is what a servant runs.
 */
public final class DecreeTypes {
    private static final List<DecreeType> TYPES = new ArrayList<>();

    public static final DecreeType GUARD = add(new GuardDecree());
    public static final DecreeType PICKUP = add(new PickupDecree());
    public static final DecreeType BREAKER = add(new BreakerDecree());
    public static final DecreeType HARVEST = add(new HarvestDecree());
    public static final DecreeType FILL = add(new FillDecree());
    public static final DecreeType EMPTY = add(new EmptyDecree());

    private static DecreeType add(DecreeType type) { TYPES.add(type); return type; }
    /** Every decree, in the order they are registered. */
    public static List<DecreeType> all() { return List.copyOf(TYPES); }

    /**
     * Guard: attacks hostile mobs (and, if switched on, passive animals) that enter the area. Needs FIGHTER (melee) and/or RANGED (arrows).
     * An IMMOVABLE servant with this decree is a turret: it only engages what comes within its reach.
     */
    public static class GuardDecree extends DecreeType {
        private static final double RANGED_RANGE = 15.0;
        private static final double MELEE_REACH_SQ = 4.5;

        public GuardDecree() {
            super("guard", EnumSet.noneOf(ServantTrait.class), EnumSet.of(ServantTrait.FIGHTER, ServantTrait.RANGED));
        }

        @Override public List<String> options() { return List.of("hostile", "passive"); }
        @Override public int defaultOptions() { return 0b01; }   // hostile mobs only

        @Override
        public Optional<ServantTask> createTask(GoldenServantEntity servant, DecreeBlockEntity decree) {
            boolean hostile = decree.option(0), passive = decree.option(1);
            List<LivingEntity> found = servant.getWorld().getEntitiesByClass(LivingEntity.class, decree.area(),
                    e -> e.isAlive() && ((hostile && e instanceof Monster) || (passive && e instanceof AnimalEntity)));
            LivingEntity best = null;
            double bestDist = Double.MAX_VALUE;
            for (LivingEntity e : found) {
                double d = servant.squaredDistanceTo(e);
                if (d < bestDist && canEngage(servant, e, d)) { best = e; bestDist = d; }
            }
            return best == null ? Optional.empty() : Optional.of(new Task(servant, decree, best));
        }

        private static boolean canEngage(GoldenServantEntity s, LivingEntity target, double distSq) {
            if (s.canMove()) return true;
            return (s.hasTrait(ServantTrait.RANGED) && distSq <= RANGED_RANGE * RANGED_RANGE)
                    || (s.hasTrait(ServantTrait.FIGHTER) && DecreeReach.within(s, target.getBoundingBox()));
        }

        private static final class Task extends ServantTask {
            private final LivingEntity target;
            private int age, attackCooldown, repath, idle;
            private boolean done;

            Task(GoldenServantEntity servant, DecreeBlockEntity decree, LivingEntity target) {
                super(servant, decree);
                this.target = target;
            }

            @Override public boolean isDone() { return done; }

            @Override
            public void tick() {
                // over, or the mob left the decree's area for good
                if (++age > 1200 || !target.isAlive() || !decree.area().expand(8).intersects(target.getBoundingBox())) {
                    done = true;
                    return;
                }
                servant.getLookControl().lookAt(target, 30F, 30F);
                if (attackCooldown > 0) attackCooldown--;
                double d2 = servant.squaredDistanceTo(target);

                if (servant.hasTrait(ServantTrait.FIGHTER) && inReach(target.getBoundingBox())) {
                    servant.stopMoving();
                    if (attackCooldown <= 0) {
                        servant.swingHand(Hand.MAIN_HAND);
                        servant.tryAttack(target);
                        attackCooldown = 20;
                    }
                    return;
                }
                if (servant.hasTrait(ServantTrait.RANGED) && d2 <= RANGED_RANGE * RANGED_RANGE
                        && servant.getVisibilityCache().canSee(target)) {
                    servant.stopMoving();
                    if (attackCooldown <= 0) {
                        servant.swingHand(Hand.MAIN_HAND);
                        servant.shootArrow(target);
                        attackCooldown = 30;
                    }
                    return;
                }
                if (!servant.canMove()) {
                    if (++idle > 100) done = true;   // nothing in reach for a while
                    return;
                }
                if (--repath <= 0) {
                    servant.travelTo(target.getPos(), 1.1);
                    repath = 10;
                }
            }
        }
    }

    /**
     * Pickup: collects dropped items in the area (only what the filter lets through) and carries them into the
     * container the decree is stuck to. Needs a servant that can carry (arms with carry, or HAULER) and move.
     */
    public static class PickupDecree extends DecreeType {
        private static final double PICKUP_REACH_SQ = 2.25;
        private static final double DELIVER_REACH_SQ = 6.25;

        public PickupDecree() {
            super("pickup", EnumSet.noneOf(ServantTrait.class), EnumSet.noneOf(ServantTrait.class),
                    EnumSet.of(ServantTrait.IMMOVABLE));
        }

        @Override
        public Optional<ServantTask> createTask(GoldenServantEntity servant, DecreeBlockEntity decree) {
            if (servant.getCarryCapacity() <= 0 || decree.storage() == null) return Optional.empty();
            if (!servant.getCarried().isEmpty()) return Optional.of(new Task(servant, decree, null));   // drop off first
            ItemEntity item = findItem(servant, decree);
            return item == null ? Optional.empty() : Optional.of(new Task(servant, decree, item));
        }

        /** The nearest free item the servant could add to what it already holds, or null (also null once it is full). */
        private static @Nullable ItemEntity findItem(GoldenServantEntity servant, DecreeBlockEntity decree) {
            ItemStack carried = servant.getCarried();
            if (!carried.isEmpty() && carried.getCount() >= Math.min(servant.getCarryCapacity(), carried.getMaxCount())) return null;
            List<ItemEntity> items = servant.getWorld().getEntitiesByClass(ItemEntity.class, decree.area(), e ->
                    e.isAlive() && !e.getStack().isEmpty()
                            && decree.matchesItem(e.getStack())
                            && (carried.isEmpty() || ItemStack.areItemsAndComponentsEqual(carried, e.getStack()))
                            && !DecreeIndex.claimedByOther(e.getUuid(), servant)
                            && !DecreeIndex.isUnreachable(e.getUuid(), servant));
            ItemEntity best = null;
            double bestDist = Double.MAX_VALUE;
            for (ItemEntity e : items) {
                double d = servant.squaredDistanceTo(e);
                if (d < bestDist) { best = e; bestDist = d; }
            }
            return best;
        }

        private enum Phase { COLLECT, DELIVER, DONE }

        private static final class Task extends ServantTask {
            private Phase phase;
            private @Nullable ItemEntity target;
            private int age;

            Task(GoldenServantEntity servant, DecreeBlockEntity decree, @Nullable ItemEntity first) {
                super(servant, decree);
                this.target = first;
                this.phase = first == null ? Phase.DELIVER : Phase.COLLECT;
            }

            @Override public boolean isDone() { return phase == Phase.DONE; }

            @Override
            public void stop() {
                if (target != null) DecreeIndex.release(target.getUuid(), servant);
                super.stop();
            }

            @Override
            public void tick() {
                if (++age > 1200) { phase = Phase.DONE; return; }
                if (phase == Phase.COLLECT) collect();
                else if (phase == Phase.DELIVER) deliver();
            }

            private void collect() {
                if (target == null || !target.isAlive()) {
                    target = findItem(servant, decree);
                    if (target == null) {   // nothing more to take (or full): drop off what we have
                        phase = servant.getCarried().isEmpty() ? Phase.DONE : Phase.DELIVER;
                        return;
                    }
                }
                if (!DecreeIndex.claim(target.getUuid(), servant)) { target = null; return; }
                switch (approach(target.getUuid(), target.getPos(), target.getBoundingBox())) {
                    case ARRIVED -> pickUp();
                    case FAILED -> {   // cannot get to it: leave it alone for a while and look for another
                        DecreeIndex.markUnreachable(target.getUuid(), servant);
                        DecreeIndex.release(target.getUuid(), servant);
                        target = null;
                    }
                    default -> {}
                }
            }

            private void pickUp() {
                ItemStack stack = target.getStack();
                ItemStack carried = servant.getCarried();
                int limit = Math.min(servant.getCarryCapacity(), stack.getMaxCount());
                int moved = Math.min(limit - carried.getCount(), stack.getCount());
                if (moved > 0) {
                    servant.swingHand(Hand.MAIN_HAND);
                    if (carried.isEmpty()) servant.setCarried(stack.copyWithCount(moved));
                    else carried.increment(moved);
                    stack.decrement(moved);
                    if (stack.isEmpty()) target.discard();
                    servant.playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.3F, 1.0F);
                }
                DecreeIndex.release(target.getUuid(), servant);
                target = null;
            }

            private void deliver() {
                Approach approach = approach(DecreeIndex.blockKey(world, decree.getPos()), decree.targetPoint(), new Box(decree.supportPos()));
                if (approach == Approach.FAILED) {   // cannot get to the container: this servant skips this decree for a while
                    DecreeIndex.markUnreachable(DecreeIndex.blockKey(world, decree.getPos()), servant);
                    phase = Phase.DONE;
                    return;
                }
                if (approach == Approach.ARRIVED && useContainer(decree.supportPos(), this::insertCarried)) phase = Phase.DONE;
            }

            private void insertCarried() {
                Storage<ItemVariant> storage = decree.storage();
                ItemStack carried = servant.getCarried();
                if (storage != null && !carried.isEmpty()) {
                    try (Transaction tx = Transaction.openOuter()) {
                        long inserted = storage.insert(ItemVariant.of(carried), carried.getCount(), tx);
                        if (inserted > 0) {
                            tx.commit();
                            carried.decrement((int) inserted);
                        }
                    }
                }
                if (carried.isEmpty()) servant.setCarried(ItemStack.EMPTY);
                else decree.suspend(world, 200);   // container full: try again later
            }
        }
    }

    /**
     * Breaker: breaks the blocks in the area that the filter lets through. For safety it does nothing while the filter
     * is empty; use the block list to say "everything except...". The plate and the block it is stuck to are never
     * touched, nor are blocks with a block entity (chests...), liquids or unbreakable blocks. Needs BREAKER.
     */
    public static class BreakerDecree extends DecreeType {
        private static final double REACH_SQ = 16.0;
        private static final int TICKS_PER_HARDNESS = 25, MIN_TICKS = 10;

        public BreakerDecree() {
            super("breaker", EnumSet.of(ServantTrait.BREAKER), EnumSet.noneOf(ServantTrait.class));
        }

        @Override
        public Optional<ServantTask> createTask(GoldenServantEntity servant, DecreeBlockEntity decree) {
            if (!decree.hasFilter()) return Optional.empty();
            BlockPos pos = findBlock(servant, decree);
            return pos == null ? Optional.empty() : Optional.of(new Task(servant, decree, pos));
        }

        private static @Nullable BlockPos findBlock(GoldenServantEntity servant, DecreeBlockEntity decree) {
            World world = servant.getWorld();
            Box a = decree.area();
            BlockPos best = null;
            double bestDist = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.iterate(BlockPos.ofFloored(a.minX, a.minY, a.minZ), BlockPos.ofFloored(a.maxX, a.maxY, a.maxZ))) {
                if (p.equals(decree.getPos()) || p.equals(decree.supportPos()) || !world.isChunkLoaded(p)) continue;
                BlockState s = world.getBlockState(p);
                if (s.isAir() || !s.getFluidState().isEmpty() || s.getHardness(world, p) < 0) continue;
                if (!decree.matchesBlock(s.getBlock()) || world.getBlockEntity(p) != null) continue;
                Object key = DecreeIndex.blockKey(world, p);
                if (DecreeIndex.claimedByOther(key, servant) || DecreeIndex.isUnreachable(key, servant)) continue;
                double d = servant.squaredDistanceTo(Vec3d.ofCenter(p));
                if (!servant.canMove() && !DecreeReach.within(servant, new Box(p))) continue;   // an IMMOVABLE servant only breaks what it can reach
                if (d < bestDist) { best = p.toImmutable(); bestDist = d; }
            }
            return best;
        }

        private static final class Task extends ServantTask {
            private BlockPos pos;
            private int progress, needed;
            private boolean done;

            Task(GoldenServantEntity servant, DecreeBlockEntity decree, BlockPos pos) {
                super(servant, decree);
                this.pos = pos;
            }

            @Override public boolean isDone() { return done; }

            @Override
            public void tick() {
                BlockState state = world.getBlockState(pos);
                if (state.isAir() || !decree.matchesBlock(state.getBlock())) { next(); return; }
                if (!DecreeIndex.claim(DecreeIndex.blockKey(world, pos), servant)) { next(); return; }

                Vec3d center = Vec3d.ofCenter(pos);
                Approach approach = approach(DecreeIndex.blockKey(world, pos), center, new Box(pos));
                if (approach != Approach.ARRIVED) {
                    progress = 0;
                    if (approach == Approach.FAILED) {   // cannot get to it: ignore this block for a while
                        DecreeIndex.markUnreachable(DecreeIndex.blockKey(world, pos), servant);
                        next();
                    }
                    return;
                }
                servant.getLookControl().lookAt(center.x, center.y, center.z);
                if (progress == 0) needed = Math.max(MIN_TICKS, (int) (state.getHardness(world, pos) * TICKS_PER_HARDNESS));
                if (progress % 6 == 0) {
                    servant.swingHand(Hand.MAIN_HAND);
                    world.playSound(null, pos, state.getSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.5F, 0.8F);
                }
                progress++;
                world.setBlockBreakingInfo(servant.getId(), pos, Math.min(9, progress * 10 / needed));
                if (progress >= needed) {
                    world.setBlockBreakingInfo(servant.getId(), pos, -1);
                    world.breakBlock(pos, true, servant);
                    next();
                }
            }

            /** Done with this block: release it and go for the next one, or finish. */
            private void next() {
                world.setBlockBreakingInfo(servant.getId(), pos, -1);
                DecreeIndex.release(DecreeIndex.blockKey(world, pos), servant);
                progress = 0;
                BlockPos nextPos = decree.hasFilter() ? findBlock(servant, decree) : null;
                if (nextPos == null) done = true;
                else pos = nextPos;
            }

            @Override
            public void stop() {
                world.setBlockBreakingInfo(servant.getId(), pos, -1);
                DecreeIndex.release(DecreeIndex.blockKey(world, pos), servant);
                super.stop();
            }
        }
    }

    /**
     * Harvest: picks ripe crops (wheat, carrots, potatoes, beetroot, nether wart...) and melons and pumpkins in the area.
     * With the "replant" option on, one seed from the drops goes back in the ground, so the crop restarts by itself.
     * The drops fall on the ground: put a Pickup decree on a chest nearby to collect them. The filter limits which crops
     * are harvested (by the seed item of the crop, or the melon / pumpkin block).
     */
    public static class HarvestDecree extends DecreeType {
        private static final double REACH_SQ = 6.25;
        private static final int WORK_TICKS = 10;

        public HarvestDecree() {
            super("harvest", EnumSet.noneOf(ServantTrait.class), EnumSet.noneOf(ServantTrait.class));
        }

        @Override public List<String> options() { return List.of("replant"); }
        @Override public int defaultOptions() { return 0b1; }

        @Override
        public Optional<ServantTask> createTask(GoldenServantEntity servant, DecreeBlockEntity decree) {
            BlockPos pos = findCrop(servant, decree);
            return pos == null ? Optional.empty() : Optional.of(new Task(servant, decree, pos));
        }

        private static boolean isRipe(BlockState s) {
            if (s.getBlock() instanceof CropBlock crop) return crop.isMature(s);
            if (s.isOf(Blocks.NETHER_WART)) return s.get(NetherWartBlock.AGE) >= 3;
            return s.isOf(Blocks.MELON) || s.isOf(Blocks.PUMPKIN);
        }

        private static boolean replantable(BlockState s) { return s.getBlock() instanceof CropBlock || s.isOf(Blocks.NETHER_WART); }

        private static @Nullable BlockPos findCrop(GoldenServantEntity servant, DecreeBlockEntity decree) {
            World world = servant.getWorld();
            Box a = decree.area();
            BlockPos best = null;
            double bestDist = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.iterate(BlockPos.ofFloored(a.minX, a.minY, a.minZ), BlockPos.ofFloored(a.maxX, a.maxY, a.maxZ))) {
                if (!world.isChunkLoaded(p)) continue;
                BlockState s = world.getBlockState(p);
                if (!isRipe(s) || !decree.matchesItem(s.getBlock().getPickStack(world, p, s))) continue;
                Object key = DecreeIndex.blockKey(world, p);
                if (DecreeIndex.claimedByOther(key, servant) || DecreeIndex.isUnreachable(key, servant)) continue;
                double d = servant.squaredDistanceTo(Vec3d.ofCenter(p));
                if (!servant.canMove() && !DecreeReach.within(servant, new Box(p))) continue;
                if (d < bestDist) { best = p.toImmutable(); bestDist = d; }
            }
            return best;
        }

        private static final class Task extends ServantTask {
            private BlockPos pos;
            private int work;
            private boolean done;

            Task(GoldenServantEntity servant, DecreeBlockEntity decree, BlockPos pos) {
                super(servant, decree);
                this.pos = pos;
            }

            @Override public boolean isDone() { return done; }

            @Override
            public void tick() {
                BlockState state = world.getBlockState(pos);
                if (!isRipe(state)) { next(); return; }
                if (!DecreeIndex.claim(DecreeIndex.blockKey(world, pos), servant)) { next(); return; }

                Vec3d center = Vec3d.ofCenter(pos);
                Approach approach = approach(DecreeIndex.blockKey(world, pos), center, new Box(pos));
                if (approach != Approach.ARRIVED) {
                    work = 0;
                    if (approach == Approach.FAILED) {   // cannot get to it: ignore this crop for a while
                        DecreeIndex.markUnreachable(DecreeIndex.blockKey(world, pos), servant);
                        next();
                    }
                    return;
                }
                servant.getLookControl().lookAt(center.x, center.y, center.z);
                if (work == 0) servant.swingHand(Hand.MAIN_HAND);
                if (++work >= WORK_TICKS) {
                    servant.swingHand(Hand.MAIN_HAND);
                    harvest(state);
                    next();
                }
            }

            private void harvest(BlockState state) {
                if (!(world instanceof ServerWorld sw)) return;
                if (!decree.option(0) || !replantable(state)) {
                    sw.breakBlock(pos, true, servant);
                    return;
                }
                List<ItemStack> drops = Block.getDroppedStacks(state, sw, pos, null, servant, ItemStack.EMPTY);
                ItemStack seed = state.getBlock().getPickStack(sw, pos, state);
                boolean replanted = false;
                for (ItemStack drop : drops) {
                    if (!replanted && !drop.isEmpty() && drop.isOf(seed.getItem())) { drop.decrement(1); replanted = true; }
                }
                BlockState after = Blocks.AIR.getDefaultState();
                if (replanted) {
                    after = state.getBlock() instanceof CropBlock crop ? crop.withAge(0) : state.with(NetherWartBlock.AGE, 0);
                }
                sw.setBlockState(pos, after, Block.NOTIFY_ALL);
                sw.syncWorldEvent(2001, pos, Block.getRawIdFromState(state));   // break particles and sound
                for (ItemStack drop : drops) if (!drop.isEmpty()) Block.dropStack(sw, pos, drop);
            }

            private void next() {
                DecreeIndex.release(DecreeIndex.blockKey(world, pos), servant);
                work = 0;
                BlockPos nextPos = findCrop(servant, decree);
                if (nextPos == null) done = true;
                else pos = nextPos;
            }

            @Override
            public void stop() {
                DecreeIndex.release(DecreeIndex.blockKey(world, pos), servant);
                super.stop();
            }
        }
    }

    /**
     * Fill: marks the container it is stuck to as a destination. It creates no task of its own: Empty decrees look for
     * Fill decrees whose filter accepts an item and whose container has room, and carry the item there. When several
     * Fill decrees accept it, the highest priority wins, then the one nearest to the source.
     */
    public static class FillDecree extends DecreeType {
        public FillDecree() {
            super("fill", EnumSet.noneOf(ServantTrait.class), EnumSet.noneOf(ServantTrait.class));
        }

        @Override
        public Optional<ServantTask> createTask(GoldenServantEntity servant, DecreeBlockEntity decree) {
            return Optional.empty();
        }

        /** Does this Fill decree want the stack, and is there room for at least part of it? */
        public static boolean accepts(DecreeBlockEntity fill, ItemStack stack) {
            if (!fill.matchesItem(stack)) return false;
            Storage<ItemVariant> storage = fill.storage();
            return storage != null && DecreeStorage.canInsert(storage, stack);
        }
    }

    /**
     * Empty: takes items the filter lets through out of the container it is stuck to and carries them to a Fill decree
     * that accepts them. If no Fill decree wants what a servant holds, it puts the items back. With a Pickup decree on the
     * same chest this makes a chain: ground -> chest -> other chest.
     */
    public static class EmptyDecree extends DecreeType {
        private static final double REACH_SQ = 6.25;

        public EmptyDecree() {
            super("empty", EnumSet.noneOf(ServantTrait.class), EnumSet.noneOf(ServantTrait.class),
                    EnumSet.of(ServantTrait.IMMOVABLE));
        }

        @Override
        public Optional<ServantTask> createTask(GoldenServantEntity servant, DecreeBlockEntity decree) {
            if (servant.getCarryCapacity() <= 0) return Optional.empty();
            Storage<ItemVariant> own = decree.storage();
            if (own == null) return Optional.empty();

            ItemStack carried = servant.getCarried();
            if (!carried.isEmpty()) {   // already holding something: deliver it, or put it back
                DecreeBlockEntity sink = findSink(servant, decree, carried);
                if (sink != null) return Optional.of(new Task(servant, decree, null, sink, Phase.DELIVER));
                return DecreeStorage.canInsert(own, carried)
                        ? Optional.of(new Task(servant, decree, null, null, Phase.RETURN)) : Optional.empty();
            }
            for (StorageView<ItemVariant> view : own) {
                if (view.isResourceBlank()) continue;
                ItemVariant variant = view.getResource();
                ItemStack sample = variant.toStack();
                if (!decree.matchesItem(sample)) continue;
                DecreeBlockEntity sink = findSink(servant, decree, sample);
                if (sink != null) return Optional.of(new Task(servant, decree, variant, sink, Phase.TAKE));
            }
            return Optional.empty();
        }

        /** The Fill decree that should get this stack: highest priority, then nearest to the source. */
        static @Nullable DecreeBlockEntity findSink(GoldenServantEntity servant, DecreeBlockEntity source, ItemStack stack) {
            Vec3d from = Vec3d.ofCenter(source.getPos());
            List<DecreeBlockEntity> sinks = new ArrayList<>();
            for (DecreeBlockEntity d : DecreeIndex.near(servant.getWorld(), servant.getPos(), servant.getTaskRange())) {
                if (d != source && d.type() == FILL && d.isActiveFor(servant)
                        && !DecreeIndex.isUnreachable(DecreeIndex.blockKey(servant.getWorld(), d.getPos()), servant)
                        && FillDecree.accepts(d, stack)) sinks.add(d);
            }
            sinks.sort(Comparator.<DecreeBlockEntity>comparingInt(d -> -d.priority())
                    .thenComparingDouble(d -> Vec3d.ofCenter(d.getPos()).squaredDistanceTo(from)));
            return sinks.isEmpty() ? null : sinks.get(0);
        }

        private enum Phase { TAKE, DELIVER, RETURN, DONE }

        private static final class Task extends ServantTask {
            private Phase phase;
            private final @Nullable ItemVariant variant;
            private @Nullable DecreeBlockEntity sink;
            private Phase pendingPhase = Phase.DONE;   // where to go once the lid is closed again
            private int age;

            Task(GoldenServantEntity servant, DecreeBlockEntity decree, @Nullable ItemVariant variant,
                 @Nullable DecreeBlockEntity sink, Phase phase) {
                super(servant, decree);
                this.variant = variant;
                this.sink = sink;
                this.phase = phase;
            }

            @Override public boolean isDone() { return phase == Phase.DONE; }

            @Override
            public void tick() {
                if (++age > 1800) { phase = Phase.DONE; return; }
                switch (phase) {
                    case TAKE -> {
                        if (!reached(decree)) return;
                        if (useContainer(decree.supportPos(), this::take)) phase = pendingPhase;
                    }
                    case DELIVER -> {
                        ItemStack carried = servant.getCarried();
                        if (sink == null || sink.isRemoved() || !FillDecree.accepts(sink, carried)) {
                            sink = findSink(servant, decree, carried);
                            if (sink == null) { phase = Phase.RETURN; return; }
                        }
                        if (!reached(sink)) return;
                        if (useContainer(sink.supportPos(), this::insertIntoSink)) finishWith(servant.getCarried());
                    }
                    case RETURN -> {
                        if (!reached(decree)) return;
                        if (useContainer(decree.supportPos(), this::insertIntoOwn)) {
                            finishWith(servant.getCarried());
                            decree.suspend(world, 200);   // nobody wanted it: do not loop
                        }
                    }
                    default -> {}
                }
            }

            private void insertIntoSink() {
                Storage<ItemVariant> st = sink == null ? null : sink.storage();
                if (st != null) DecreeStorage.insert(st, servant.getCarried());
            }

            private void insertIntoOwn() {
                Storage<ItemVariant> st = decree.storage();
                if (st != null) DecreeStorage.insert(st, servant.getCarried());
            }

            private void finishWith(ItemStack carried) {
                if (carried.isEmpty()) servant.setCarried(ItemStack.EMPTY);
                else decree.suspend(world, 100);
                phase = Phase.DONE;
            }

            private void take() {
                Storage<ItemVariant> st = decree.storage();
                if (st == null || variant == null) { pendingPhase = Phase.DONE; return; }
                long want = Math.min(servant.getCarryCapacity(), variant.getItem().getMaxCount());
                long got;
                try (Transaction tx = Transaction.openOuter()) {
                    got = st.extract(variant, want, tx);
                    if (got > 0) tx.commit();
                }
                if (got <= 0) { decree.suspend(world, 100); pendingPhase = Phase.DONE; return; }
                servant.setCarried(variant.toStack((int) got));
                pendingPhase = Phase.DELIVER;
            }

            /**
             * True once the servant is at the container. One it cannot get to is ignored for a while: a sink is replaced
             * by another one (or the items go back), and the decree's own container ends the task.
             */
            private boolean reached(DecreeBlockEntity container) {
                Object key = DecreeIndex.blockKey(world, container.getPos());
                Approach approach = approach(key, container.targetPoint(), new Box(container.supportPos()));
                if (approach == Approach.FAILED) {
                    DecreeIndex.markUnreachable(key, servant);
                    if (container == sink) sink = null;
                    else phase = Phase.DONE;
                }
                return approach == Approach.ARRIVED;
            }
        }
    }

    private DecreeTypes() {}
}