package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.dreki.DrekiBody.Place;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** DK-2: head and tail are where one sees them. The places to compare with were measured in the viewer of the models. */
class DrekiBodyTest {
    private static void isAt(double ahead, double right, double up, Place place, String movement, double tick) {
        Vec3 at = DrekiBody.at(place, movement, tick);
        assertEquals(ahead, at.z, 0.02D, place + " ahead, " + movement + " at " + tick);
        assertEquals(right, at.x, 0.02D, place + " to its right, " + movement + " at " + tick);
        assertEquals(up, at.y, 0.02D, place + " up, " + movement + " at " + tick);
    }

    @Test
    void placesAreWhereTheViewerShowsThem() {
        isAt(3.05D, 0.33D, 0.47D, Place.MOUTH, "idle", 0);
        isAt(-2.79D, -1.01D, 0.97D, Place.MOUTH, "tail_sweep", 12);
        isAt(3.12D, 1.91D, 0.56D, Place.MOUTH, "snap", 12);
        isAt(3.30D, 0.0D, 1.16D, Place.MOUTH, "grab", 24);
        isAt(1.90D, 0.0D, 3.76D, Place.MOUTH, "discharge", 9);
    }

    @Test
    void theTailPassesInFrontFromItsLeftToItsRight() {
        Vec3 before = DrekiBody.at(Place.TAIL_END, "tail_sweep", 11);
        Vec3 ahead = DrekiBody.at(Place.TAIL_END, "tail_sweep", 13);
        Vec3 after = DrekiBody.at(Place.TAIL_END, "tail_sweep", 15);
        assertTrue(before.x < -2.0D, "before the blow it is at " + before);
        assertTrue(ahead.z > 3.0D && Math.abs(ahead.x) < 1.2D, "at the blow it is at " + ahead);
        assertTrue(after.x > 3.0D, "after the blow it is at " + after);
    }

    @Test
    void everyMoveHasItsPlaces() {
        for (BossMove move : DrekiMoves.ALL) {
            assertDoesNotThrow(() -> DrekiBody.at(Place.THROAT, move.getName(), 5), move.getName());
        }
        for (String name : new String[]{"idle", "walk", "run"}) {
            assertDoesNotThrow(() -> DrekiBody.at(Place.THROAT, name, 5), name);
        }
    }

    @Test
    void whatRepeatsBeginsAgainAndTheRestStopsAtItsEnd() {
        assertEquals(0.0D, DrekiBody.at(Place.MOUTH, "walk", 3).distanceTo(DrekiBody.at(Place.MOUTH, "walk", 3 + 66)), 1.0E-6D);
        assertEquals(0.0D, DrekiBody.at(Place.MOUTH, "death", 72).distanceTo(DrekiBody.at(Place.MOUTH, "death", 500)), 1.0E-6D);
    }
}
