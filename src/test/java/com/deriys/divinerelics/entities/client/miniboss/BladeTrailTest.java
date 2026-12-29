package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.entities.client.render.WatchedPlaces;
import com.deriys.divinerelics.entities.client.render.WatchedPlaces.Seen;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The sheet of light behind a blade goes through the places where the blade was drawn. A fast one is drawn only a few times on its way round. */
class BladeTrailTest {
    private static final double RADIUS = 3.0D;

    /** The tip of an axe that turns 60 degrees a tick, seen twice in a tick. */
    private static Seen seen(int picture) {
        double angle = Math.toRadians(30.0D * picture);
        return new Seen(picture * 0.5D, new Vec3(Math.sin(angle) * RADIUS, 1.0D, Math.cos(angle) * RADIUS));
    }

    private static double farthestFromCircle(Seen older, Seen newer) {
        double farthest = 0.0D;
        for (double tick = 0.5D; tick <= 1.0D; tick += 0.05D) {
            farthest = Math.max(farthest, Math.abs(WatchedPlaces.curve(older, seen(1), seen(2), newer, tick).horizontalDistance() - RADIUS));
        }
        return farthest;
    }

    @Test
    void aFastBladeLeavesARoundTrail() {
        double corners = RADIUS - seen(1).place().lerp(seen(2).place(), 0.5D).horizontalDistance();
        assertEquals(0.10D, corners, 0.01D, "a straight line would not leave corners, so this tests nothing");
        assertEquals(0.0D, farthestFromCircle(seen(0), seen(3)), 0.02D, "in the middle of its way");
        assertEquals(0.0D, farthestFromCircle(seen(0), null), 0.05D, "right behind the blade");
        assertEquals(0.0D, farthestFromCircle(null, seen(3)), 0.05D, "where it begins");
    }

    @Test
    void itGoesThroughEveryPlaceTheBladeWasSeenAt() {
        assertEquals(0.0D, WatchedPlaces.curve(seen(0), seen(1), seen(2), seen(3), 0.5D).distanceTo(seen(1).place()), 1.0E-9D);
        assertEquals(0.0D, WatchedPlaces.curve(seen(0), seen(1), seen(2), null, 1.0D).distanceTo(seen(2).place()), 1.0E-9D);
    }

    @Test
    void withOnlyTwoPlacesItIsAStraightLine() {
        assertEquals(0.0D, WatchedPlaces.curve(null, seen(1), seen(2), null, 0.75D).distanceTo(seen(1).place().lerp(seen(2).place(), 0.5D)), 1.0E-9D);
    }
}
