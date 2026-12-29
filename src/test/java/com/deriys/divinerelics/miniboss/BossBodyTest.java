package com.deriys.divinerelics.miniboss;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GB-4: where the weapon of a boss is on the server. */
class BossBodyTest {
    private enum Place implements BossBody.Place {
        HEAD;

        @Override
        public String bone() {
            return "head";
        }

        @Override
        public Vec3 rest() {
            return BossBody.Place.onModel(0.0D, 50.0D, 0.0D);
        }
    }

    /** Whoever is drawn smaller than in the files does not reach as far either. */
    @Test
    void itIsAsLargeAsItIsDrawn() {
        BossBody<Place> whole = new BossBody<>("sigrun", List.of(Place.values()));
        BossBody<Place> drawn = new BossBody<>("sigrun", List.of(Place.values()), 0.8D);
        for (double tick = 0.0D; tick < 30.0D; tick += 3.5D) {
            Vec3 at = whole.at(Place.HEAD, "lunge", tick);
            assertEquals(0.0D, drawn.at(Place.HEAD, "lunge", tick).distanceTo(at.scale(0.8D)), 1.0E-9D);
        }
        assertTrue(whole.at(Place.HEAD, "idle", 0.0D).y > 2.5D);
    }
}
