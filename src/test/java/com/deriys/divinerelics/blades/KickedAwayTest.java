package com.deriys.divinerelics.blades;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.function.IntFunction;

/** Whoever was kicked away with the second blade does not come sliding back on the screen of the one who has kicked them (promise BC-22). */
class KickedAwayTest {
    private static final Vec3 FROM = new Vec3(5.0D, 0.0D, 2.4D);
    private static final Vec3 PUSH = new Vec3(0.0D, 0.36D, 0.6D);

    /** How far they have got at the end, if the server has them there after so many ticks; fails if they ever come back by more than a little. */
    private static double shown(IntFunction<Vec3> server, int longest) {
        KickedAway kick = new KickedAway(FROM, PUSH);
        double farthest = 0.0D;
        for (int tick = 1; tick <= longest; tick++) {
            double way = kick.next().z - FROM.z;
            assertTrue(way >= farthest - 1.0E-6D, "came back from " + farthest + " to " + way);
            farthest = way;
            Vec3 told = server.apply(tick);
            if (kick.isOver(told)) {
                return told.z - FROM.z - way;
            }
        }
        throw new AssertionError("still not where the server has them after " + longest + " ticks");
    }

    /** The other player's own game is as many ticks behind as this: at first the server still has them on their way here, over ten blocks, and it says where they are only every other tick. */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6, 8, 10, 13, 16})
    void doesNotSlideBack(int late) {
        double jump = shown(tick -> {
            int there = (tick - late) / 2 * 2;
            return there > 0 ? FROM.add(BladesTargets.flown(PUSH, there)) : FROM.add(0.0D, 0.0D, 8.0D * (1.0D - Motions.dragged(there, -12, -1)));
        }, 40);
        assertTrue(jump > -0.35D, "was put back by " + -jump + " blocks");
    }

    /** A wall has stopped them halfway, or they run towards the other player: then the server is right after a moment. */
    @Test
    void believesTheServerWhenTheyHaveStopped() {
        double jump = shown(tick -> FROM.add(0.0D, 0.0D, Math.min(1.0D, Math.max(0, tick - 5) * 0.4D)), 16);
        assertEquals(1.0D - BladesTargets.flown(PUSH, KickedAway.FLIES).z, jump, 0.01D);
    }

    /** The kick never came. */
    @Test
    void givesUpAfterAWhile() {
        shown(tick -> FROM, KickedAway.FLIES + KickedAway.WAITS);
    }
}
