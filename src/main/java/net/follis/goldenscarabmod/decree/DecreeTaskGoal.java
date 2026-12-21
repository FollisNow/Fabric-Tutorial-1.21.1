package net.follis.goldenscarabmod.decree;

import net.follis.goldenscarabmod.block.entity.custom.DecreeBlockEntity;
import net.follis.goldenscarabmod.decree.DecreeUtil.DecreeIndex;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * The servant's side of King's Decrees. When idle it scans the decrees within its task range, keeps the ones
 * that match its colour, its traits and are not suspended, and takes the first task, highest priority then
 * nearest first.
 */
public class DecreeTaskGoal extends Goal {
    private final GoldenServantEntity servant;
    private @Nullable ServantTask task;
    private int cooldown = 20;

    public DecreeTaskGoal(GoldenServantEntity servant) {
        this.servant = servant;
        setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        if (!(servant.getWorld() instanceof ServerWorld)) return false;
        if (--cooldown > 0) return false;
        cooldown = 20;
        task = findTask();
        return task != null;
    }

    private @Nullable ServantTask findTask() {
        Vec3d here = servant.getPos();
        List<DecreeBlockEntity> decrees = new ArrayList<>(DecreeIndex.near(servant.getWorld(), here, servant.getTaskRange()));
        decrees.sort(Comparator.<DecreeBlockEntity>comparingInt(d -> -d.priority())
                .thenComparingDouble(d -> Vec3d.ofCenter(d.getPos()).squaredDistanceTo(here)));
        for (DecreeBlockEntity d : decrees) {
            if (!d.isActiveFor(servant) || !d.type().allows(servant)
                    || DecreeIndex.isUnreachable(DecreeIndex.blockKey(servant.getWorld(), d.getPos()), servant)) continue;
            Optional<ServantTask> t = d.type().createTask(servant, d);
            if (t.isPresent()) return t.get();
        }
        return null;
    }

    @Override public void start() { if (task != null) task.start(); }
    @Override public boolean shouldContinue() { return task != null && !task.isDone(); }
    @Override public boolean shouldRunEveryTick() { return true; }
    @Override public void tick() { if (task != null) task.tick(); }

    @Override
    public void stop() {
        if (task != null) task.stop();
        task = null;
        cooldown = 10;
    }
}