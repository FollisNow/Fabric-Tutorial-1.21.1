package net.follis.goldenscarabmod.entity.colony;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.entity.custom.AntColonyBlockEntity;
import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.minecraft.block.BlockState;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** Asks the colony for a task (item to fetch, block to harvest, thing to craft), does it, and leaves the result. */
public class AntForageGoal extends AntWorkGoal {
    private static final int GIVE_UP_TICKS = 1200;
    private static final int STUCK_WINDOW = 80;        // ticks between position samples
    private static final double STUCK_MOVE_SQ = 1.0;   // must have moved a block in that window
    private static final int WORK_TICKS = 60;
    private static final double PICKUP_REACH_SQ = 2.25;
    private static final double HARVEST_REACH_SQ = 2.25;
    private static final double CRAFT_REACH_SQ = 3.3;  // like delivering: the nest block itself is solid

    @Nullable private AntColonyBlockEntity colony;
    @Nullable private AntTask task;
    private boolean enclosed;
    private int noRoute;
    private int workTicks;
    /** What the colony should remember when the task ends: 0 = nothing, otherwise the target is off limits that long. */
    private int cooldownOnStop;
    private boolean finished;
    private Vec3d lastSample = Vec3d.ZERO;
    private int lastSampleTick;

    public AntForageGoal(AntEntity ant, double speed) {
        super(ant, speed);
    }

    @Override
    public boolean canStart() {
        // cheap checks first, then one roll: an idle ant asks about every half second at most
        if (!this.fit() || this.ant.getWorkCooldown() > 0 || !this.ant.getCarried().isEmpty()
                || this.ant.getRandom().nextInt(10) != 0) {
            return false;
        }
        AntColonyBlockEntity colony = this.ant.getColony();
        if (colony == null) {
            return false;
        }
        AntTask task = colony.assignTask(this.ant);
        if (task == null) {
            this.ant.setWorkCooldown(100); // nothing to do: look again in 5 s
            return false;
        }
        this.colony = colony;
        this.task = task;
        return true;
    }

    @Override
    public void start() {
        super.start();
        this.workTicks = 0;
        this.noRoute = 0;
        this.cooldownOnStop = 0;
        this.finished = false;
        this.lastSample = this.ant.getPos();
        this.lastSampleTick = 0;
        this.enclosed = false;
        if (this.task instanceof AntTask.Harvest harvest) {
            this.enclosed = AntHarvestRules.approachCell(this.world(), harvest.pos(), this.ant.getPos()) == null;
        }
    }

    @Override
    public boolean shouldContinue() {
        return !this.finished && this.colony != null && !this.colony.isRemoved() && !this.ant.hasAngerTime();
    }

    @Override
    protected void work() {
        if (this.ticks > GIVE_UP_TICKS) {
            this.fail("timeout");
            return;
        }
        if (this.workTicks == 0 && this.isStuck()) {
            this.fail("stuck");
            return;
        }
        if (this.task instanceof AntTask.Fetch fetch) {
            this.fetch(fetch.item());
        } else if (this.task instanceof AntTask.Harvest harvest) {
            this.harvest(harvest);
        } else if (this.task instanceof AntTask.Craft craft) {
            this.craft(craft);
        }
    }

    /** Not moving at all for ~4 s: give up instead of burning the full timeout. Never samples mid-jump. */
    private boolean isStuck() {
        if (this.ticks - this.lastSampleTick < STUCK_WINDOW) {
            return false;
        }
        if (!this.ant.isOnGround() && !this.ant.isOnSurface()) {
            return false; // airborne: sample on the next landing
        }
        boolean stuck = this.ant.getPos().squaredDistanceTo(this.lastSample) < STUCK_MOVE_SQ;
        this.lastSample = this.ant.getPos();
        this.lastSampleTick = this.ticks;
        return stuck;
    }

    private void fail(String reason) {
        this.fail(reason, true);
    }

    private void fail(String reason, boolean blameRegion) {
        if (SurfaceNavigation.debug) {
            GoldenScarabMod.LOGGER.info("[forage #{}] FAILED ({}): {} | ant at {}, surface {}",
                    this.ant.getId(), reason, this.describeTask(), this.ant.getBlockPos().toShortString(),
                    this.ant.getSurface());
        }
        if (blameRegion && this.colony != null && this.task instanceof AntTask.Harvest harvest) {
            this.colony.report(harvest, false);
        }
        this.cooldownOnStop = AntColonyBlockEntity.FAIL_COOLDOWN;
        this.ant.setWorkCooldown(200);
        this.finished = true;
    }

    private String describeTask() {
        if (this.task instanceof AntTask.Fetch fetch) {
            return "fetch " + fetch.item().getStack().getItem() + " at " + fetch.item().getBlockPos().toShortString();
        }
        if (this.task instanceof AntTask.Harvest harvest) {
            return "harvest " + harvest.pos().toShortString();
        }
        if (this.task instanceof AntTask.Craft craft) {
            return "craft " + craft.recipe().id();
        }
        return "?";
    }

    // =====================================================================
    // Fetch
    // =====================================================================

    private void fetch(ItemEntity item) {
        if (!item.isAlive()) { // somebody else got it: not our failure
            this.finished = true;
            return;
        }
        if (this.ant.squaredDistanceTo(item) <= PICKUP_REACH_SQ) {
            ItemStack source = item.getStack();
            int take = Math.min(Math.min(AntEntity.CARRY_CAPACITY, source.getCount()), this.colony.roomFor(source));
            if (take <= 0) { // the stack filled up meanwhile: leave the item where it is
                this.finished = true;
                return;
            }
            this.ant.setCarried(source.copyWithCount(take));
            if (take >= source.getCount()) {
                item.discard();
            } else {
                item.setStack(source.copyWithCount(source.getCount() - take)); // a new stack object: syncs to clients
            }
            this.finished = true;
            return;
        }
        this.goTo(item);
    }

    // =====================================================================
    // Harvest
    // =====================================================================

    private void harvest(AntTask.Harvest harvest) {
        ServerWorld world = this.world();
        BlockPos target = harvest.pos();
        BlockState state = world.getBlockState(target);
        AntHarvestRules.Rule rule = AntHarvestRules.match(state); // block type only: cheap enough for every tick
        if (rule == null) { // the block changed: drop the task quietly
            this.finished = true;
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
            if (!rule.condition().test(world, target, state)) { // e.g. the other mushrooms were taken meanwhile
                this.fail("harvest condition no longer met", false);
                return;
            }
            this.halt(); // in place: stop walking and start working
        }

        this.ant.getLookControl().lookAt(centre.x, centre.y, centre.z);
        this.workTicks++;
        world.setBlockBreakingInfo(this.ant.getId(), target, Math.min(9, this.workTicks * 10 / WORK_TICKS));

        BlockSoundGroup sounds = state.getSoundGroup();
        if (this.workTicks % 10 == 0) { // a tap every half second while the cracks grow
            world.playSound(null, target, sounds.getHitSound(), SoundCategory.BLOCKS,
                    sounds.getVolume() * 0.4F, sounds.getPitch() * 1.4F);
        }

        if (this.workTicks >= WORK_TICKS) {
            // other ants may have worked the same cluster while we did: re-check right before taking anything
            if (!rule.condition().test(world, target, state)) {
                this.fail("harvest condition no longer met");
                return;
            }
            ItemStack yield = AntHarvestRules.roll(rule, state, this.ant.getRandom(), this.colony::roomFor);
            if (rule.effect() != null) {
                if (yield == null) { // the storage filled up meanwhile: do not destroy a block for nothing
                    this.finished = true;
                    return;
                }
                rule.effect().apply(world, target, state, this.ant); // breaks the block: plays its own sound and particles
            } else {
                world.playSound(null, target, sounds.getBreakSound(), SoundCategory.BLOCKS,
                        sounds.getVolume() * 0.6F, sounds.getPitch() * 1.4F);
            }
            if (yield != null) {
                this.ant.setCarried(yield); // null = the leaf had nothing for us this time
            }
            this.cooldownOnStop = rule.depleteTicks();
            this.finished = true;
            this.colony.report(harvest, true);
        }
    }

    /** Standing in a cell next to the block counts as in reach even when the ant's centre is off to one side. */
    private boolean inReach(BlockPos target, Vec3d centre) {
        return this.distanceSqTo(centre) <= HARVEST_REACH_SQ
                || this.ant.getSurfaceCrawl().cell().getManhattanDistance(target) == 1;
    }

    // =====================================================================
    // Craft
    // =====================================================================

    private void craft(AntTask.Craft craft) {
        Vec3d nest = Vec3d.ofCenter(this.colony.getPos());
        if (this.workTicks == 0 && this.distanceSqTo(nest) > CRAFT_REACH_SQ) {
            this.goTo(this.colony.getPos());
            return;
        }
        if (this.workTicks == 0) {
            this.halt();
        }
        this.ant.getLookControl().lookAt(nest.x, nest.y, nest.z);
        this.workTicks++;

        if (this.workTicks % 15 == 0) { // tapping on the stump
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
            this.finished = true;
        }
    }

    @Override
    public void stop() {
        super.stop();
        if (this.task instanceof AntTask.Harvest harvest) {
            this.world().setBlockBreakingInfo(this.ant.getId(), harvest.pos(), -1); // clear the cracks
        }
        if (this.colony != null && this.task != null) {
            this.colony.release(this.task, this.cooldownOnStop);
        }
        this.task = null;
        this.colony = null;
    }
}