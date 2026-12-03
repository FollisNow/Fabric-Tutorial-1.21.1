package net.follis.goldenscarabmod.entity.colony;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.entity.custom.AntColonyBlockEntity;
import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** Carries whatever the ant holds to its nest. Fetch and harvest both end up here. */
public class AntDeliverGoal extends AntWorkGoal {
    private static final int GIVE_UP_TICKS = 600;
    private static final double DELIVER_REACH_SQ = 3.3; // the nest block itself is solid: stop next to it

    @Nullable private AntColonyBlockEntity colony;
    private boolean finished;

    public AntDeliverGoal(AntEntity ant, double speed) {
        super(ant, speed);
    }

    @Override
    public boolean canStart() {
        if (!this.fit() || this.ant.getCarried().isEmpty() || this.ant.getWorkCooldown() > 0
                || this.ant.getRandom().nextInt(5) != 0) {
            return false;
        }
        AntColonyBlockEntity colony = this.ant.getColony();
        if (colony == null) {
            return false;
        }
        this.colony = colony;
        return true;
    }

    @Override
    public void start() {
        super.start();
        this.finished = false;
    }

    @Override
    public boolean shouldContinue() {
        return !this.finished && this.colony != null && !this.colony.isRemoved()
                && !this.ant.getCarried().isEmpty() && !this.ant.hasAngerTime();
    }

    @Override
    protected void work() {
        if (this.ticks > GIVE_UP_TICKS) {
            if (SurfaceNavigation.debug) {
                GoldenScarabMod.LOGGER.info("[deliver #{}] timeout: ant at {}, surface {}, nest {}", this.ant.getId(),
                        this.ant.getBlockPos().toShortString(), this.ant.getSurface(),
                        this.colony.getPos().toShortString());
            }
            this.ant.setWorkCooldown(200);
            this.finished = true;
            return;
        }
        if (this.distanceSqTo(Vec3d.ofCenter(this.colony.getPos())) <= DELIVER_REACH_SQ) {
            ItemStack left = this.colony.insert(this.ant.getCarried());
            if (!left.isEmpty()) {
                this.colony.dropNearNest(left); // the stack filled up while the ant was on its way
            }
            this.ant.setCarried(ItemStack.EMPTY);
            this.colony.tryFuel(this.ant);
            this.finished = true;
            return;
        }
        this.goTo(this.colony.getPos());
    }

    @Override
    public void stop() {
        super.stop();
        this.colony = null;
    }
}