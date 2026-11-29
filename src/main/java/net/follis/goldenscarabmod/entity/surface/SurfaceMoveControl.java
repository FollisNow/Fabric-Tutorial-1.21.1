package net.follis.goldenscarabmod.entity.surface;

import net.minecraft.entity.ai.control.MoveControl;
import net.minecraft.entity.mob.MobEntity;

public class SurfaceMoveControl extends MoveControl {
    private final MobEntity mob;
    private final SurfaceClinger clinger;
    private double crawlX, crawlY, crawlZ, crawlSpeed;
    private int lastCommandAge = -100;

    public <T extends MobEntity & SurfaceClinger> SurfaceMoveControl(T mob) {
        super(mob);
        this.mob = mob;
        this.clinger = mob;
    }

    @Override
    public void moveTo(double x, double y, double z, double speed) {
        super.moveTo(x, y, z, speed);
        this.crawlX = x;
        this.crawlY = y;
        this.crawlZ = z;
        this.crawlSpeed = speed;
        this.lastCommandAge = this.mob.age;
    }

    /** Was moveTo called this tick (or last)? Goals and navigation re-issue it every tick while they want to move. */
    public boolean isCommanded() {
        return this.mob.age - this.lastCommandAge <= 1;
    }

    public double getCrawlX() { return this.crawlX; }
    public double getCrawlY() { return this.crawlY; }
    public double getCrawlZ() { return this.crawlZ; }
    public double getCrawlSpeed() { return this.crawlSpeed; }

    @Override
    public void tick() {
        if (this.clinger.isOnSurface()) {
            this.state = MoveControl.State.WAIT; // SurfaceCrawl.crawl() moves the entity instead
            this.entity.setForwardSpeed(0.0F);
            return;
        }
        super.tick();
    }
}