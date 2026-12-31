package com.deriys.divinerelics.miniboss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What the game on a player's computer knows about the movement of a boss (promise MB-13). */
class ScreenOfABossTest {
    private static int tickOf(MoveClock clock) {
        return (int) clock.getTick(0.0F);
    }

    /** Somebody who already sees the boss counts from the moment at which they hear of the move, whatever the clock of the world says. */
    @ParameterizedTest
    @ValueSource(ints = {-8, 0, 8, 400})
    void aMoveBeginsWhenOneHearsOfIt(int byClock) {
        MoveClock clock = new MoveClock();
        clock.tick();
        clock.hear(0, byClock);
        assertEquals(0, tickOf(clock));
        clock.tick();
        assertEquals(0, tickOf(clock));
        clock.tick();
        clock.tick();
        assertEquals(2, tickOf(clock));
        clock.hear(17, byClock); // it goes on from another of its ticks
        clock.tick();
        assertEquals(17, tickOf(clock));
    }

    /** The game has stood still for half a second and does ten ticks before the next picture: most of the move comes after that picture, faster until it has caught up, and without a jump. */
    @Test
    void nothingPassesUnseen() {
        MoveClock clock = new MoveClock();
        MoveClock.countPicture();
        clock.tick();
        clock.hear(0, 0);
        MoveClock.countPicture();
        for (int i = 0; i < 10; i++) {
            clock.tick();
        }
        assertEquals(2, tickOf(clock));
        int ticks = 9;
        while (tickOf(clock) < ticks) {
            MoveClock.countPicture();
            double soon = clock.getTick(1.0F);
            clock.tick();
            assertEquals(soon, clock.getTick(0.0F), "it jumps between two ticks");
            ticks++;
            assertTrue(tickOf(clock) <= ticks, "it is ahead: " + tickOf(clock) + " after " + ticks + " ticks");
        }
        assertEquals(16, ticks);
        MoveClock.countPicture();
        clock.tick();
        assertEquals(17, tickOf(clock));
    }

    /** The game draws nothing at all, as on a server: the move goes on all the same. */
    @Test
    void goesOnWithoutPictures() {
        MoveClock clock = new MoveClock();
        MoveClock.countPicture();
        clock.tick();
        clock.hear(0, 0);
        for (int i = 0; i < 41; i++) {
            clock.tick();
        }
        assertEquals(40, tickOf(clock));
    }

    /** Somebody who only comes to see it now is shown the rest of the move. */
    @Test
    void whoComesLaterSeesTheRest() {
        MoveClock clock = new MoveClock();
        clock.hear(0, 30);
        clock.tick();
        assertEquals(30, tickOf(clock));
        clock.tick();
        assertEquals(31, tickOf(clock));
    }

    /** The server needs twice as long as usual for every tick: the boss is only given back to it when it has brought it all the way. */
    @Test
    void waitsForASlowServer() {
        ServerLag lag = new ServerLag();
        lag.begin();
        Vec3 here = new Vec3(8.0D, 0.0D, 0.0D);
        int waited = 0;
        double told = 3.0D;
        while (lag.isComing(here, new Vec3(told, 0.0D, 0.0D))) {
            waited++;
            told = waited % 6 == 0 ? Math.min(8.0D, told + 2.0D) : told; // it says so every third of its own ticks
        }
        assertTrue(told > 7.4D, "believed the server when it was only at " + told);
    }

    /** A wall has stopped the boss there, but not here: then the server is right after a moment. */
    @Test
    void believesAServerThatStandsStill() {
        ServerLag lag = new ServerLag();
        lag.begin();
        int waited = 0;
        while (lag.isComing(new Vec3(8.0D, 0.0D, 0.0D), new Vec3(3.0D, 0.0D, 0.0D))) {
            waited++;
        }
        assertTrue(waited <= 8, "waited for " + waited + " ticks");
    }
}
