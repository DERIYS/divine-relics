package com.deriys.divinerelics.bounce;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.function.ObjIntConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bounce of the Leviathan Axe, without a world: many throws at somebody who stands on level ground. */
class AxeBounceTest {
    private static final int THROWS = 400;
    private static final double FRAME = 1.0D / 3.0D; // 60 pictures a second
    private static final double[] HANDLE = {0.356D, 1.75D};
    private static final double[] BLADE_CORNER = {-0.208D, -0.029D};

    private static void everyThrow(ObjIntConsumer<AxeBounce> check) {
        RandomSource random = RandomSource.create(20261225L);
        for (int i = 0; i < THROWS; i++) {
            float thrown = Mth.wrapDegrees(i * 37.0F);
            WeaponPose start = new WeaponPose(new Vec3(i, 1.2D + 0.6D * random.nextDouble(), -i), thrown, 0.0F, AxeBounce.EDGE_FIRST - 360.0F * (i % 5), 0.0F);
            AxeBounce.Dice dice = AxeBounce.Dice.roll(random, thrown);
            Vec3 heavy = AxeBounce.heavy(start);
            double away = dice.yaw() * Mth.DEG_TO_RAD;
            Vec3 end = new Vec3(heavy.x - Math.sin(away) * dice.back(), AxeBounce.sticking(dice.tilt()), heavy.z - Math.cos(away) * dice.back());
            check.accept(new AxeBounce(start, end, heavy.y + dice.rise(), dice), i);
        }
    }

    private static Vec3 handle(WeaponPose pose) {
        return pose.point(HANDLE[0], HANDLE[1]);
    }

    @Test
    void slowsDownOnTheWayUpAndFallsFasterThanItRose() {
        everyThrow((path, i) -> {
            double top = Double.NEGATIVE_INFINITY;
            double fastest = 0.0D;
            double slowest = Double.MAX_VALUE;
            for (double age = 0.0D; age < path.duration() - 0.5D; age += 0.5D) {
                double speed = path.heavy(age + 0.5D).distanceTo(path.heavy(age)) / 0.5D;
                top = Math.max(top, path.heavy(age).y);
                slowest = Math.min(slowest, speed);
                fastest = Math.max(fastest, speed);
            }
            double first = path.heavy(0.5D).distanceTo(path.heavy(0.0D)) / 0.5D;
            double last = path.heavy(path.duration()).distanceTo(path.heavy(path.duration() - 0.5D)) / 0.5D;
            assertTrue(top > path.heavy(0.0D).y + 1.3D, "Throw " + i + " should bounce up, but only gets to " + top);
            assertTrue(first > 0.3D && slowest < 0.15D && slowest < first / 3.0D, "Throw " + i + " should come off quickly and almost stop, speeds " + first + ", " + slowest);
            assertTrue(last > 1.4D * first && last > 0.7D, "Throw " + i + " should fall faster than it rose, speeds " + first + ", " + last);
            assertTrue(path.duration() > 12.0D && path.duration() < 24.0D, "Throw " + i + " takes " + path.duration() + " ticks");
        });
    }

    @Test
    void tumblesAllTheTimeWithoutJerks() {
        everyThrow((path, i) -> {
            Vec3 before = handle(path.pose(0.0D));
            double lastStep = -1.0D;
            for (double age = FRAME; age < path.duration() + AxeBounce.QUIVER + 3; age += FRAME) {
                Vec3 now = handle(path.pose(age));
                double step = now.distanceTo(before);
                assertTrue(step < 1.3D, "Throw " + i + ": the end of the handle jumps by " + step + " blocks after " + age + " ticks");
                if (lastStep >= 0.0D && age < path.duration()) {
                    assertTrue(Math.abs(step - lastStep) < 0.25D, "Throw " + i + " jerks after " + age + " ticks: " + lastStep + ", " + step);
                    assertTrue(step > 0.02D, "Throw " + i + " should keep turning, but stands still after " + age + " ticks");
                }
                lastStep = step;
                before = now;
            }
        });
    }

    @Test
    void landsOnItsHeadWithTheEdgeInTheGround() {
        everyThrow((path, i) -> {
            WeaponPose still = path.still();
            assertEquals(-0.2D, still.point(BLADE_CORNER[0], BLADE_CORNER[1]).y, 0.001D, "The corner of the blade should be in the ground, throw " + i);
            assertTrue(handle(still).y > 1.3D, "The handle should stick up, throw " + i + ", but ends at " + handle(still).y);
            assertTrue(still.position().y < -0.03D && still.position().y > -0.15D, "The game only leaves it there if it is a little in the ground, throw " + i);
            // Until the last moment nothing but the head gets close to the ground. (Right after a low hit the handle hangs down.)
            for (double age = 4.0D; age < path.duration() - 0.5D; age += FRAME) {
                double low = handle(path.pose(age)).y;
                assertTrue(low > -0.05D, "Throw " + i + ": the end of the handle is in the ground after " + age + " of " + path.duration() + " ticks: " + low);
            }
            assertTrue(still.position().distanceTo(path.pose(path.duration() - 0.001D).position()) < 0.01D, "It should not jump when it lands, throw " + i);
        });
    }

    @Test
    void isDifferentEveryTime() {
        int[] sides = new int[2];
        int[] spins = new int[2];
        double[] lowHigh = {99.0D, 0.0D};
        everyThrow((path, i) -> {
            sides[Mth.wrapDegrees(path.dice().yaw() - i * 37.0F) > 0.0F ? 0 : 1]++;
            spins[path.dice().forward() ? 0 : 1]++;
            lowHigh[0] = Math.min(lowHigh[0], path.duration());
            lowHigh[1] = Math.max(lowHigh[1], path.duration());
        });
        assertTrue(sides[0] > THROWS / 3 && sides[1] > THROWS / 3, "It should go to both sides, but goes " + sides[0] + " and " + sides[1] + " times");
        assertTrue(spins[0] > THROWS / 5 && spins[1] > THROWS / 2, "It should turn both ways, but does so " + spins[0] + " and " + spins[1] + " times");
        assertTrue(lowHigh[1] > lowHigh[0] + 4.0D, "Some should be higher than others, but they all take " + lowHigh[0] + " to " + lowHigh[1] + " ticks");
    }

    @Test
    void everyPlayerSeesTheSameBounce() {
        everyThrow((path, i) -> {
            AxeBounce same = AxeBounce.load(path.save(), null);
            // On this screen the axe was somewhere else, and turned in another way, when it hit.
            WeaponPose elsewhere = new WeaponPose(path.pose(0.0D).position().add(0.4D, -0.1D, 0.3D), path.pose(0.0D).yaw() + 3.0F, 0.0F, 77.0F, 0.0F);
            AxeBounce other = AxeBounce.load(path.save(), elsewhere);
            for (double age = 0.0D; age < path.duration() + 2.0D; age++) {
                assertTrue(handle(same.pose(age)).distanceTo(handle(path.pose(age))) < 1.0E-6D, "Throw " + i + " looks different on another screen after " + age + " ticks");
            }
            assertTrue(handle(other.pose(0.0D)).distanceTo(handle(elsewhere)) < 1.0E-6D, "It should begin where it is on that screen, throw " + i);
            assertTrue(handle(other.still()).distanceTo(handle(path.still())) < 1.0E-6D, "It should end in the same place on every screen, throw " + i);
        });
    }

    @Test
    void theGameCanTellHowItStandsInTheGround() {
        everyThrow((path, i) -> {
            // Minecraft sends directions as a whole number of 256ths of a turn.
            float yaw = path.still().yaw();
            float pitch = path.still().angle() - 90.0F;
            assertEquals(yaw, (byte) Mth.floor(yaw * 256.0F / 360.0F) * 360 / 256.0F, "Throw " + i + " would twitch");
            assertEquals(pitch, (byte) Mth.floor(pitch * 256.0F / 360.0F) * 360 / 256.0F, "Throw " + i + " would twitch");
        });
    }

    @Test
    void withoutTwistItLooksTheSame() {
        everyThrow((path, i) -> {
            for (double age = 0.0D; age < path.duration(); age++) {
                WeaponPose pose = path.pose(age);
                WeaponPose plain = pose.untwisted();
                assertTrue(Math.abs(plain.twist()) <= 90.0F);
                assertTrue(handle(plain).distanceTo(handle(pose)) < 1.0E-5D && plain.point(-0.2D, 0.3D).distanceTo(pose.point(-0.2D, 0.3D)) < 1.0E-5D, "Throw " + i + " after " + age + " ticks");
            }
        });
    }
}
