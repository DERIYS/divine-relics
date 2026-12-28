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
            tag.putDouble("Top", start.y + 2.3D + 1.1D * random.nextDouble());
            tag.putDouble("HurryUp", 0.94D + 0.14D * random.nextDouble());
            tag.putDouble("HurryDown", 0.94D + 0.12D * random.nextDouble());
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
    void leavesAtOnceHangsAtTheTopAndFallsFasterAndFaster() {
        everyThrow((bounce, i) -> {
            assertEquals(0, bounce.hold(), "It should not wait where it hit");
            assertTrue(speed(bounce, 0.0D) > 0.5D && speed(bounce, 0.25D) > 0.5D, "Throw " + i + " should come off quickly, but starts with " + speed(bounce, 0.0D));
            double hangs = 0.0D;
            for (double age = 0.0D; age < bounce.duration() - 0.25D; age += 0.25D) {
                hangs += speed(bounce, age) < 0.2D ? 0.25D : 0.0D;
            }
            double last = speed(bounce, bounce.duration() - 0.25D);
            assertTrue(hangs > 8.0D, "Throw " + i + " should hang at the top for a while, but does so for " + hangs + " ticks");
            assertTrue(last > 0.6D && last < 1.4D, "Throw " + i + " should fall faster and faster, but not so fast that nobody sees it: " + last);
            assertTrue(bounce.duration() > 21.0D && bounce.duration() < 34.0D, "Throw " + i + " takes " + bounce.duration() + " ticks");
        });
    }

    @Test
    void spinsUntilItFalls() {
        everyThrow((bounce, i) -> {
            float turned = bounce.pose(bounce.duration() - 0.001D).angle() - bounce.pose(0.0D).angle();
            assertTrue(Math.abs(turned) > 360.0F, "Throw " + i + " should turn more than once, but turns by " + turned + " degrees");
            double top = bounce.duration() - 1.0D;
            while (bounce.heavy(top - 0.5D).y > bounce.heavy(top).y) {
                top -= 0.5D;
            }
            for (double age = 0.0D; age < top; age++) {
                double turn = Math.abs(bounce.pose(age + 1.0D).angle() - bounce.pose(age).angle());
                assertTrue(turn > 10.0D && turn < 70.0D, "Throw " + i + " should spin all the time until it falls, but turns by " + turn + " degrees in tick " + age);
            }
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

    @Test
    void turnsWithoutJerksAndFallsHeadFirst() {
        everyThrow((bounce, i) -> {
            Vec3 before = handle(bounce.pose(0.0D));
            double lastStep = -1.0D;
            for (double age = FRAME; age < bounce.duration() + bounce.quiver() + 2; age += FRAME) {
                WeaponPose pose = bounce.pose(age);
                double step = handle(pose).distanceTo(before);
                assertTrue(step < 1.0D, "Throw " + i + ": the end of the handle jumps by " + step + " blocks after " + age + " ticks");
                assertTrue(lastStep < 0.0D || age > bounce.duration() || Math.abs(step - lastStep) < 0.25D, "Throw " + i + " jerks after " + age + " ticks: " + lastStep + ", " + step);
                assertTrue(!bounce.isFalling(age) || handle(pose).y > pose.position().y + 0.9D, "Throw " + i + " should fall head first");
                lastStep = step;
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
