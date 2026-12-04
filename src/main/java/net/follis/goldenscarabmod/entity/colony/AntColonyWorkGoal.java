package net.follis.goldenscarabmod.entity.colony;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.entity.custom.AntColonyBlockEntity;
import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * The ant's whole colony job in one goal: ask the colony for a task, do it (fetch / harvest / craft), then carry
 * whatever it holds to the nest. Also restarts straight into DELIVER for an ant that is already carrying something.
 */
public class AntColonyWorkGoal extends Goal {
    private static final int REPATH_INTERVAL = 10;
    private static final int GIVE_UP_TICKS = 1200;
    private static final int DELIVER_GIVE_UP_TICKS = 600;
    private static final int STUCK_WINDOW = 80;
    private static final double STUCK_MOVE_SQ = 1.0;
    private static final int WORK_TICKS = 60;
    private static final double PICKUP_REACH_SQ = 2.25;
    private static final double HARVEST_REACH_SQ = 2.25;
    private static final double NEST_REACH_SQ = 3.3; // craft + deliver: the nest block itself is solid

    private enum Phase { DELIVER, FETCH, HARVEST, CRAFT }

    private final AntEntity ant;
    private final double speed;

    @Nullable private AntColonyBlockEntity colony;
    @Nullable private AntTask task;          // null while delivering, and after the task was released
    private Phase phase = Phase.FETCH;
    private boolean finished;
    private boolean enclosed;
    private int ticks;
    private int noRoute;
    private int workTicks;
    private int lastCrackStage;
    /** 0 = nothing, otherwise the task's target is off limits that long when the task is released. */
    private int cooldownOnStop;
    private Vec3d lastSample = Vec3d.ZERO;
    private int lastSampleTick;

    public AntColonyWorkGoal(AntEntity ant, double speed) {
        this.ant = ant;
        this.speed = speed;
        this.setControls(EnumSet.of(Goal.Control.MOVE));
    }

    // =====================================================================
    // Lifecycle
    // =====================================================================

    @Override
    public boolean canStart() {
        if (!this.fit() || !this.ant.canWork()) {
            return false;
        }
        boolean carrying = !this.ant.getCarried().isEmpty();
        if (this.ant.getRandom().nextInt(carrying ? 5 : 10) != 0) {
            return false;
        }
        AntColonyBlockEntity colony = this.ant.getColony();
        if (colony == null) {
            return false;
        }
        if (carrying) { // reloaded from NBT, or interrupted: just bring it home
            this.colony = colony;
            this.task = null;
            this.phase = Phase.DELIVER;
            return true;
        }
        AntTask task = colony.assignTask(this.ant);
        if (task == null) {
            this.ant.setWorkCooldown(100); // nothing to do: look again in 5 s
            return false;
        }
        this.colony = colony;
        this.task = task;
        this.phase = phaseOf(task);
        return true;
    }

    private static Phase phaseOf(AntTask task) {
        if (task instanceof AntTask.Fetch) return Phase.FETCH;
        if (task instanceof AntTask.Harvest) return Phase.HARVEST;
        return Phase.CRAFT;
    }

    @Override
    public void start() {
        this.finished = false;
        this.enclosed = false;
        this.noRoute = 0;
        this.workTicks = 0;
        this.lastCrackStage = -1;
        this.cooldownOnStop = 0;
        this.resetProgress();
        if (this.task instanceof AntTask.Harvest harvest) {
            this.enclosed = AntHarvestRules.approachCell(this.world(), harvest.pos(), this.ant.getPos()) == null;
        }
    }

    @Override
    public boolean shouldContinue() {
        return !this.finished && this.colony != null && !this.colony.isRemoved() && !this.ant.hasAngerTime();
    }

    /** The move command is re-issued every REPATH_INTERVAL ticks and kept alive in between: needs every tick. */
    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        // Vanilla only calls shouldContinue() on even ticks; on odd ticks it ticks every shouldRunEveryTick() goal
        // blindly. A goal that finished on an even tick (task already released) must not work on the odd one.
        if (this.finished) {
            return;
        }
        this.work();
        this.ticks++;
    }

    @Override
    public void stop() {
        this.halt();
        this.releaseTask();
        this.colony = null;
    }

    private void resetProgress() {
        this.ticks = 0;
        this.lastSample = this.ant.getPos();
        this.lastSampleTick = 0;
    }

    // =====================================================================
    // Dispatch
    // =====================================================================

    private void work() {
        if (this.colony == null) {
            this.finished = true;
            return;
        }
        if (this.ticks > (this.phase == Phase.DELIVER ? DELIVER_GIVE_UP_TICKS : GIVE_UP_TICKS)) {
            this.fail("timeout", false);
            return;
        }
        if (this.workTicks == 0 && this.isStuck()) {
            this.fail("stuck", false);
            return;
        }
        switch (this.phase) {
            case DELIVER -> this.deliver();
            case FETCH -> {
                if (this.task instanceof AntTask.Fetch fetch) this.fetch(fetch.item()); else this.finished = true;
            }
            case HARVEST -> {
                if (this.task instanceof AntTask.Harvest harvest) this.harvest(harvest); else this.finished = true;
            }
            case CRAFT -> {
                if (this.task instanceof AntTask.Craft craft) this.craft(craft); else this.finished = true;
            }
        }
    }

    /** Task over (success, or nothing left to do): free the colony's claim, then deliver if the ant holds something. */
    private void completeTask() {
        this.releaseTask();
        if (!this.ant.getCarried().isEmpty()) {
            this.phase = Phase.DELIVER;
            this.workTicks = 0;
            this.resetProgress();
        } else {
            this.finished = true;
        }
    }

    private void releaseTask() {
        if (this.task == null) {
            return;
        }
        if (this.task instanceof AntTask.Harvest harvest) {
            this.world().setBlockBreakingInfo(this.ant.getId(), harvest.pos(), -1); // clear the cracks
        }
        if (this.colony != null) {
            this.colony.release(this.task, this.cooldownOnStop);
        }
        this.task = null;
        this.cooldownOnStop = 0;
    }

    private void fail(String reason) {
        this.fail(reason, true);
    }

    private void fail(String reason, boolean blameRegion) {
        if (SurfaceNavigation.debug) {
            GoldenScarabMod.LOGGER.info("[work #{}] FAILED ({}): {} | ant at {}, surface {}",
                    this.ant.getId(), reason, this.describe(), this.ant.getBlockPos().toShortString(),
                    this.ant.getSurface());
        }
        if (blameRegion && this.colony != null && this.task instanceof AntTask.Harvest harvest) {
            this.colony.report(harvest, false);
        }
        this.cooldownOnStop = AntColonyBlockEntity.FAIL_COOLDOWN;
        this.ant.setWorkCooldown(200);
        this.finished = true;
    }

    private String describe() {
        if (this.task instanceof AntTask.Fetch fetch) {
            return "fetch " + fetch.item().getStack().getItem() + " at " + fetch.item().getBlockPos().toShortString();
        }
        if (this.task instanceof AntTask.Harvest harvest) {
            return "harvest " + harvest.pos().toShortString();
        }
        if (this.task instanceof AntTask.Craft craft) {
            return "craft " + craft.recipe().id();
        }
        return "deliver";
    }

    /** Not moving at all for ~4 s: give up instead of burning the full timeout. Never samples mid-jump. */
    private boolean isStuck() {
        if (this.ticks - this.lastSampleTick < STUCK_WINDOW) {
            return false;
        }
        if (!this.ant.isOnGround() && !this.ant.isOnSurface()) {
            return false;
        }
        boolean stuck = this.ant.getPos().squaredDistanceTo(this.lastSample) < STUCK_MOVE_SQ;
        this.lastSample = this.ant.getPos();
        this.lastSampleTick = this.ticks;
        return stuck;
    }

    // =====================================================================
    // Phases
    // =====================================================================

    private void deliver() {
        Vec3d nest = Vec3d.ofCenter(this.colony.getPos());
        if (this.distanceSqTo(nest) <= NEST_REACH_SQ) {
            ItemStack left = this.colony.insert(this.ant.getCarried());
            if (!left.isEmpty()) {
                this.colony.dropNearNest(left); // the stack filled up while the ant was on its way
            }
            this.ant.setCarried(ItemStack.EMPTY);
            this.colony.tryFuel(this.ant);
            this.finished = true;
            return;
        }
        this.goTo(this.colony.getPos(), false);
    }

    private void fetch(ItemEntity item) {
        if (!item.isAlive()) { // somebody else got it: not our failure
            this.completeTask();
            return;
        }
        if (this.ant.squaredDistanceTo(item) <= PICKUP_REACH_SQ) {
            ItemStack source = item.getStack();
            int take = Math.min(Math.min(AntEntity.CARRY_CAPACITY, source.getCount()), this.colony.roomFor(source));
            if (take > 0) { // 0 = the stack filled up meanwhile: leave the item where it is
                this.ant.setCarried(source.copyWithCount(take));
                if (take >= source.getCount()) {
                    item.discard();
                } else {
                    item.setStack(source.copyWithCount(source.getCount() - take)); // new object: syncs to clients
                }
            }
            this.completeTask();
            return;
        }
        this.goTo(item);
    }

    private void harvest(AntTask.Harvest harvest) {
        ServerWorld world = this.world();
        BlockPos target = harvest.pos();
        BlockState state = world.getBlockState(target);
        AntHarvestRules.Rule rule = AntHarvestRules.match(state);
        if (rule == null) { // the block changed: drop the task quietly
            this.completeTask();
            return;
        }
        if (this.enclosed) {
            this.fail("no open cell next to the block", false);
            return;
        }

        Vec3d centre = Vec3d.ofCenter(target);
        if (this.workTicks == 0 && !this.inReach(target, centre)) {
            boolean planTick = this.ticks % REPATH_INTERVAL == 0;
            boolean ok = this.goTo(target, true);
            if (planTick) { // goTo reports true in between plans, so only a planning tick can say "no route"
                if (ok) {
                    this.noRoute = 0;
                } else if (++this.noRoute >= 2) {
                    this.fail("no route to the block");
                }
            }
            return;
        }
        if (this.workTicks == 0) {
            if (!rule.condition().test(world, target, state)) {
                this.fail("harvest condition no longer met", false);
                return;
            }
            this.halt();
        }

        this.ant.getLookControl().lookAt(centre.x, centre.y, centre.z);
        this.workTicks++;
        int stage = Math.min(9, this.workTicks * 10 / WORK_TICKS);
        if (stage != this.lastCrackStage) { // the packet goes to every nearby player: only send real changes
            this.lastCrackStage = stage;
            world.setBlockBreakingInfo(this.ant.getId(), target, stage);
        }

        BlockSoundGroup sounds = state.getSoundGroup();
        if (this.workTicks % 10 == 0) {
            world.playSound(null, target, sounds.getHitSound(), SoundCategory.BLOCKS,
                    sounds.getVolume() * 0.4F, sounds.getPitch() * 1.4F);
        }

        if (this.workTicks >= WORK_TICKS) {
            if (!rule.condition().test(world, target, state)) {
                this.fail("harvest condition no longer met");
                return;
            }
            ItemStack yield = AntHarvestRules.roll(rule, state, this.ant.getRandom(), this.colony::roomFor);
            if (rule.effect() != null) {
                if (yield == null) { // the storage filled up meanwhile: do not destroy a block for nothing
                    this.cooldownOnStop = 200;
                    this.completeTask();
                    return;
                }
                rule.effect().apply(world, target, state, this.ant);
            } else {
                world.playSound(null, target, sounds.getBreakSound(), SoundCategory.BLOCKS,
                        sounds.getVolume() * 0.6F, sounds.getPitch() * 1.4F);
            }
            if (yield != null) {
                this.ant.setCarried(yield);
            }
            this.cooldownOnStop = rule.depleteTicks();
            this.colony.report(harvest, true);
            this.completeTask();
        }
    }

    private boolean inReach(BlockPos target, Vec3d centre) {
        return this.distanceSqTo(centre) <= HARVEST_REACH_SQ
                || this.ant.getSurfaceCrawl().cell().getManhattanDistance(target) == 1;
    }

    private void craft(AntTask.Craft craft) {
        Vec3d nest = Vec3d.ofCenter(this.colony.getPos());
        if (this.workTicks == 0 && this.distanceSqTo(nest) > NEST_REACH_SQ) {
            this.goTo(this.colony.getPos(), false);
            return;
        }
        if (this.workTicks == 0) {
            this.halt();
        }
        this.ant.getLookControl().lookAt(nest.x, nest.y, nest.z);
        this.workTicks++;

        if (this.workTicks % 15 == 0) {
            BlockSoundGroup sounds = this.colony.getCachedState().getSoundGroup();
            this.world().playSound(null, this.colony.getPos(), sounds.getHitSound(), SoundCategory.BLOCKS,
                    sounds.getVolume() * 0.4F, sounds.getPitch() * 1.4F);
        }
        if (this.workTicks >= craft.recipe().workTicks()) {
            if (!this.colony.completeCraft(craft, this.ant)) {
                this.fail("craft no longer possible");
                return;
            }
            this.colony.tryFuel(this.ant);
            this.completeTask();
        }
    }

    // =====================================================================
    // Plumbing (was AntWorkGoal)
    // =====================================================================

    private boolean fit() {
        return !this.ant.getWorld().isClient && !this.ant.isBaby() && !this.ant.hasAngerTime();
    }

    private ServerWorld world() {
        return (ServerWorld) this.ant.getWorld();
    }

    private double distanceSqTo(Vec3d point) {
        return this.ant.getBoundingBox().getCenter().squaredDistanceTo(point);
    }

    private void goTo(Entity target) {
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            if (this.ticks % REPATH_INTERVAL == 0) {
                nav.startMovingTo(target, this.speed);
            } else {
                nav.keepEntityTargetAlive();
            }
        }
    }

    /** false = no way to get there (only reported on the ticks where the command is re-issued). */
    private boolean goTo(BlockPos target, boolean touch) {
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            if (this.ticks % REPATH_INTERVAL == 0) {
                return nav.startMovingToBlock(target, this.speed, touch);
            }
            nav.keepEntityTargetAlive();
        }
        return true;
    }

    private void halt() {
        if (this.ant.getNavigation() instanceof SurfaceNavigation nav) {
            nav.cancel();
        }
    }
}