package com.deriys.divinerelics.bounce;

import com.deriys.divinerelics.recall.ReturnPath;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.function.ObjIntConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bounce of Mjölnir, without a world: many throws at a wall or at the ground, with the widest range of the dice. */
class HammerBounceTest {
    private static final int THROWS = 400;
    private static final double FRAME = 1.0D / 3.0D; // 60 pictures a second

    private static void everyThrow(ObjIntConsumer<HammerBounce> check) {
        RandomSource random = RandomSource.create(20261227L);
        for (int i = 0; i < THROWS; i++) {
            boolean wall = i % 2 == 0;
            float thrown = Mth.wrapDegrees(i * 37.0F);
            Vec3 start = new Vec3(i, wall ? 1.0D + 2.0D * random.nextDouble() : 0.0D, -i);
            double way = (wall ? -1.0D : 1.0D) * (0.8D + 2.9D * random.nextDouble());
            CompoundTag tag = new CompoundTag();
            ReturnPath.put(tag, "Start", start);
            tag.putFloat("StartYaw", thrown);
            tag.putFloat("StartAngle", wall ? 80.0F + 20.0F * random.nextFloat() : 20.0F + 65.0F * random.nextFloat());
            ReturnPath.put(tag, "End", new Vec3(start.x + Math.sin(thrown * Mth.DEG_TO_RAD) * way, HammerBounce.STANDING, start.z + Math.cos(thrown * Mth.DEG_TO_RAD) * way));
            tag.putFloat("Yaw", WeaponPose.whole(thrown - 32.0F + 64.0F * random.nextFloat()));
            tag.putFloat("Tilt", WeaponPose.whole(4.0F + 12.0F * random.nextFloat()));
            tag.putDouble("Top", start.y + 1.9D + 0.8D * random.nextDouble());
            Tumble.Tempo.roll(random).save(tag);
            tag.putDouble("Lean", -15.0D + 30.0D * random.nextDouble());
            check.accept(HammerBounce.load(tag), i);
        }
    }

    private static Vec3 handle(WeaponPose pose) {
        return pose.point(0.0D, 1.1D);
    }

    private static double speed(HammerBounce bounce, double age) {
        return bounce.heavy(age + 0.25D).distanceTo(bounce.heavy(age)) / 0.25D;
    }

    @Test
    void leavesAtOnceAndAlmostStopsAtTheTop() {
        everyThrow((bounce, i) -> {
            assertEquals(0, bounce.hold(), "It should not wait where it hit");
            assertTrue(speed(bounce, 0.0D) > 0.35D && speed(bounce, 0.25D) > 0.35D, "Throw " + i + " should come off quickly, but starts with " + speed(bounce, 0.0D));
            double slowest = Double.MAX_VALUE;
            for (double age = 0.0D; age < bounce.duration() - 0.25D; age += 0.25D) {
                slowest = Math.min(slowest, speed(bounce, age));
            }
            // Out of a hole it goes farther to the side than the axe ever does, so it never gets quite as slow.
            assertTrue(slowest < 0.2D, "Throw " + i + " should almost stand still at the top, but its slowest moment is " + slowest);
            assertTrue(bounce.duration() > 12.0D && bounce.duration() < 24.0D, "Throw " + i + " takes " + bounce.duration() + " ticks");
        });
    }

    /** The user likes how the axe does it: with the same height and the same luck, the hammer has to be in the air for as long, and move as fast in every moment. */
    @Test
    void isAsFastAsTheLeviathanAxe() {
        RandomSource random = RandomSource.create(20261228L);
        everyThrow((bounce, i) -> {
            CompoundTag tag = bounce.save();
            float thrown = tag.getFloat("StartYaw");
            AxeBounce.Dice luck = AxeBounce.Dice.roll(random, thrown);
            AxeBounce.Dice dice = new AxeBounce.Dice(luck.yaw(), luck.back(), luck.rise(), Tumble.Tempo.load(tag), luck.tilt(), luck.forward(), luck.lean(), luck.twist());
            WeaponPose start = new WeaponPose(Vec3.ZERO, thrown, 0.0F, AxeBounce.EDGE_FIRST, 0.0F);
            start = new WeaponPose(bounce.heavy(0.0D).subtract(AxeBounce.heavy(start)), thrown, 0.0F, AxeBounce.EDGE_FIRST, 0.0F);
            Vec3 end = bounce.heavy(bounce.duration()).subtract(AxeBounce.heavy(new AxeBounce(start, Vec3.ZERO, tag.getDouble("Top"), dice).still()));
            AxeBounce axe = new AxeBounce(start, end, tag.getDouble("Top"), dice);
            assertEquals(axe.duration(), bounce.duration(), 1.0E-6D, "Throw " + i + " should be in the air for as long as the axe");
            for (double age = 0.0D; age <= bounce.duration(); age += 0.5D) {
                assertTrue(axe.heavy(age).distanceTo(bounce.heavy(age)) < 1.0E-5D, "Throw " + i + " should be where the axe is after " + age + " ticks, but is at " + bounce.heavy(age) + ", not " + axe.heavy(age));
            }
            // Both end upright, so each can only turn as fast as the axe on average, 34 degrees per tick, give or take half a turn.
            double turned = Math.abs(bounce.pose(bounce.duration() - 1.0E-6D).angle() - bounce.pose(0.0D).angle());
            assertEquals(34.0D * bounce.duration(), turned, 180.5D, "Throw " + i + " should turn as fast as the axe");
        });
    }

    @Test
    void fallsAtOnceRightUnderACeiling() {
        everyThrow((bounce, i) -> {
            CompoundTag tag = bounce.save();
            tag.putFloat("StartAngle", 130.0F);
            double high = ReturnPath.get(tag, "Start").y + 3.0D;
            ReturnPath.put(tag, "Start", ReturnPath.get(tag, "Start").add(0.0D, 3.0D, 0.0D));
            tag.putDouble("Top", high - 0.5D); // no room at all
            HammerBounce low = HammerBounce.load(tag);
            for (double age = 0.5D; age < low.duration() - 0.25D; age += 0.25D) {
                assertTrue(speed(low, age) > 0.2D, "Throw " + i + " should not hang under the ceiling, but its speed is " + speed(low, age) + " after " + age + " ticks");
                assertTrue(low.heavy(age).y <= low.heavy(0.0D).y, "Throw " + i + " should not go into the ceiling");
            }
            assertTrue(handle(low.still()).distanceTo(handle(low.pose(low.duration() - 0.001D))) < 0.01D, "It should not jump when it lands, throw " + i);
        });
    }

    /** In a gap one block high it hits so low that it has to end up higher than it was. */
    @Test
    void alsoWorksRightAboveTheGroundAndUnderACeiling() {
        everyThrow((bounce, i) -> {
            CompoundTag tag = bounce.save();
            Vec3 start = ReturnPath.get(tag, "Start");
            ReturnPath.put(tag, "Start", new Vec3(start.x, 0.0D, start.z));
            tag.putFloat("StartAngle", 90.0F);
            tag.putDouble("Top", 0.0D);
            HammerBounce low = HammerBounce.load(tag);
            assertTrue(low.duration() > 0.0D && low.duration() < 24.0D, "Throw " + i + " takes " + low.duration() + " ticks");
            for (double age = 0.0D; age < low.duration() + 2.0D; age++) {
                assertTrue(handle(low.pose(age)).distanceTo(start) < 8.0D, "Throw " + i + " should stay close, but after " + age + " ticks the handle is at " + handle(low.pose(age)));
            }
        });
    }

    @Test
    void tumblesAllTheTimeWithoutJerks() {
        everyThrow((bounce, i) -> {
            Vec3 before = handle(bounce.pose(0.0D));
            double lastStep = -1.0D;
            float lastAngle = bounce.pose(0.0D).angle();
            for (double age = FRAME; age < bounce.duration() + bounce.quiver() + 2; age += FRAME) {
                WeaponPose pose = bounce.pose(age);
                double step = handle(pose).distanceTo(before);
                assertTrue(step < 1.3D, "Throw " + i + ": the end of the handle jumps by " + step + " blocks after " + age + " ticks");
                if (lastStep >= 0.0D && age < bounce.duration()) {
                    assertTrue(Math.abs(step - lastStep) < 0.25D, "Throw " + i + " jerks after " + age + " ticks: " + lastStep + ", " + step);
                    assertTrue(Math.abs(pose.angle() - lastAngle) > 5.0D * FRAME, "Throw " + i + " should keep turning, but hardly does after " + age + " ticks");
                }
                // Right after a low hit the handle may hang down. Later nothing but the head gets close to the ground.
                assertTrue(age < 4.0D || handle(pose).y > -0.05D, "Throw " + i + ": the end of the handle is in the ground after " + age + " of " + bounce.duration() + " ticks");
                lastStep = step;
                lastAngle = pose.angle();
                before = handle(pose);
            }
        });
    }

    @Test
    void standsOnItsHeadWithoutAJumpAtTheEnd() {
        everyThrow((bounce, i) -> {
            WeaponPose still = bounce.still();
            assertTrue(handle(still).y > 1.0D && still.point(0.0D, -0.05D).y < 0.0D, "The ridge of the head should be in the ground and the handle above it, throw " + i);
            assertTrue(still.position().y > 0.0D && still.position().y < 0.06D, "The game takes it for buried or for falling otherwise, throw " + i);
            assertTrue(handle(still).distanceTo(handle(bounce.pose(bounce.duration() - 0.001D))) < 0.01D, "It should not jump when it lands, throw " + i);
            assertTrue(handle(still).distanceTo(handle(bounce.pose(bounce.duration() + bounce.quiver() - 0.001D))) < 0.02D, "It should not jump when it stops quivering, throw " + i);
        });
    }

    @Test
    void everyPlayerSeesTheSameBounce() {
        everyThrow((bounce, i) -> {
            HammerBounce same = HammerBounce.load(bounce.save());
            for (double age = 0.0D; age < bounce.duration() + 2.0D; age++) {
                assertTrue(handle(same.pose(age)).distanceTo(handle(bounce.pose(age))) < 1.0E-6D, "Throw " + i + " looks different on another screen after " + age + " ticks");
            }
        });
    }

    @Test
    void theGameCanTellHowItStands() {
        everyThrow((bounce, i) -> {
            // Minecraft sends directions as a whole number of 256ths of a turn.
            float yaw = bounce.still().yaw();
            float pitch = bounce.still().angle() - 90.0F;
            assertEquals(yaw, (byte) Mth.floor(yaw * 256.0F / 360.0F) * 360 / 256.0F, "Throw " + i + " would twitch");
            assertEquals(pitch, (byte) Mth.floor(pitch * 256.0F / 360.0F) * 360 / 256.0F, "Throw " + i + " would twitch");
        });
    }
}
