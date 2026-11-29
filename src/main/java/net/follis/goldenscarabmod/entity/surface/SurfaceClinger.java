package net.follis.goldenscarabmod.entity.surface;

import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * Implemented by every mob that can crawl on walls and ceilings.
 *
 * The entity only supplies what has to live in the entity class itself: the tracked data that stores the surface
 * (DataTracker.registerData is bound to the entity class) and the SurfaceCrawl instance. All the logic is in
 * SurfaceCrawl; see its javadoc for the checklist of overrides a host needs.
 */
public interface SurfaceClinger {
    /** The face being clung to, as the direction from the entity TOWARD its block. null = normal ground mode. */
    @Nullable
    Direction getSurface();

    void setSurface(@Nullable Direction surface);

    SurfaceCrawl<?> getSurfaceCrawl();

    default boolean isOnSurface() {
        return this.getSurface() != null;
    }
}