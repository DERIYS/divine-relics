package com.deriys.divinerelics.blades;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The movements in the mod are the ones of the demo that the user chose. The two files with the numbers were written by the demo itself, see
 * blockbench/remodel/blades_of_chaos/export_moves.js.
 */
class MotionTest {
    private static final double CLOSE = 0.035D;
    /** Edges turn a little differently if the blade next to them is a hair's breadth away. */
    private static final double CLOSE_EDGE = 0.12D;
    private static final double SAME_TIME = 0.001D;

    private static List<String[]> read(String name) throws IOException {
        List<String[]> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(MotionTest.class.getResourceAsStream("/blades/" + name)), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null; ) {
                lines.add(line.split(" "));
            }
        }
        return lines;
    }

    @Test
    void movesLikeTheDemo() throws IOException {
        List<String> wrong = new ArrayList<>();
        int compared = 0;
        String[] names = {"hip", "neck", "hand", "grip", "blade", "edge", "chain", "own hand", "own blade", "own edge", "hand", "grip", "blade", "edge", "chain", "own hand", "own blade", "own edge"};
        for (String[] line : read("moves.txt")) {
            int start = line.length - 1 - 3 * names.length; // the name is one, two or three words long
            String name = String.join(" ", Arrays.copyOf(line, start));
            double tick = Double.parseDouble(line[start]);
            Motion motion = motion(name.split(" "));
            Motion.Body body = motion.body(tick);
            List<Vec3> found = new ArrayList<>(List.of(body.hip(), body.neck()));
            for (boolean right : new boolean[]{true, false}) {
                Motion.Hand hand = motion.hand(right, tick, body.shoulder(right), motion.expected(tick), 0.0D);
                Motion.OwnHand own = motion.ownHand(right, tick);
                found.addAll(List.of(hand.fist, hand.grip, hand.blade, hand.edge, hand.link(11), own.fist(), own.blade(), own.edge()));
            }
            for (int i = 0; i < names.length; i++) {
                Vec3 wanted = new Vec3(Double.parseDouble(line[start + 1 + 3 * i]), Double.parseDouble(line[start + 2 + 3 * i]), Double.parseDouble(line[start + 3 + 3 * i]));
                double off = wanted.distanceTo(found.get(i));
                compared++;
                if (off > (names[i].endsWith("edge") ? CLOSE_EDGE : CLOSE)) {
                    wrong.add(String.format("%s at %.1f: %s %s is off by %.3f", name, tick, i < 10 ? "right" : "left", names[i], off));
                }
            }
        }
        assertTrue(compared > 3000, "compared only " + compared);
        assertTrue(wrong.isEmpty(), wrong.size() + " of " + compared + " differ:\n" + String.join("\n", wrong.subList(0, Math.min(40, wrong.size()))));
    }

    private static Motion motion(String[] name) {
        double first = name.length > 1 ? Double.parseDouble(name[1]) : 0.0D;
        double second = name.length > 2 && !name[2].equals("near") ? Double.parseDouble(name[2]) : 0.0D;
        return switch (name[0]) {
            case "cuts" -> Motions.cuts((int) first);
            case "pull" -> Motions.pull(first, second);
            case "fly" -> Motions.fly(first, second);
            case "spin" -> Motions.spin();
            case "strike" -> Motions.wheel((int) first, name.length > 2);
            case "stopped" -> Motions.wheelStopped((int) first);
            case "miss" -> Motions.miss();
            default -> throw new IllegalArgumentException(name[0]);
        };
    }

    @Test
    void takesAsLongAsInTheDemo() throws IOException {
        for (String[] line : read("times.txt")) {
            double first = Double.parseDouble(line[1]);
            String name = String.join(" ", line);
            switch (line[0]) {
                case "pull", "fly" -> {
                    boolean fly = line[0].equals("fly");
                    if (line.length == 5) {
                        assertEquals(Double.parseDouble(line[2]), Timing.sticks(fly, first), SAME_TIME, name);
                        assertEquals(Double.parseDouble(line[3]), Timing.tooLateToLetGo(fly, first) + 1.2D, SAME_TIME, name);
                        assertEquals(Double.parseDouble(line[4]), Timing.hookDuration(fly, first, 0.0D), SAME_TIME, name);
                    } else {
                        assertEquals(Double.parseDouble(line[3]), Timing.hookDuration(fly, first, Double.parseDouble(line[2])), 0.1D, name);
                    }
                }
                case "strike" -> {
                    assertEquals(Math.round(Double.parseDouble(line[2])), Timing.strikes((int) first), name);
                    assertEquals(Double.parseDouble(line[3]), Timing.strikeDuration(first), SAME_TIME, name);
                }
                case "stopped" -> assertEquals(Double.parseDouble(line[2]), Timing.stopDuration(first), 0.2D, name);
                default -> throw new IllegalArgumentException(name);
            }
        }
    }

    /** What the drawing and the server count on: an attack ends in the ready position, so that the next one can follow without a jump. */
    @Test
    void endsInTheReadyPosition() {
        Motion calm = Motions.calm();
        List<Motion> all = List.of(Motions.cuts(1), Motions.cuts(2), Motions.cuts(3), Motions.cuts(4), Motions.cuts(5), Motions.miss(), Motions.pull(3.0D, 0.0D), Motions.pull(13.0D, 0.0D), Motions.pull(9.0D, 13.0D),
                Motions.fly(4.0D, 0.0D), Motions.fly(14.0D, 0.0D), Motions.fly(9.0D, 15.0D), Motions.wheel(10, false), Motions.wheel(33, true), Motions.wheelStopped(6));
        for (Motion motion : all) {
            for (boolean right : new boolean[]{true, false}) {
                assertTrue(calm.arm(right, 0.0D).distanceTo(motion.arm(right, 0.0D)) < 0.03D, "the arm at the beginning");
                assertTrue(calm.arm(right, 0.0D).distanceTo(motion.arm(right, motion.duration())) < 0.06D, "the arm at the end");
                assertTrue(calm.ownHand(right, 0.0D).fist().distanceTo(motion.ownHand(right, motion.duration()).fist()) < 0.03D, "the own hand at the end");
            }
        }
    }

    /** "Remove the jumping of the player": the hips never come higher than on straight legs, and one foot always touches the ground. Only the flight may hop. */
    @Test
    void onlyTheFlightHops() {
        List<Motion> all = new ArrayList<>(List.of(Motions.calm(), Motions.miss()));
        for (int cut = 1; cut <= Timing.CUTS; cut++) {
            all.add(Motions.cuts(cut));
        }
        for (double far = 2.4D; far < 14.6D; far += 1.7D) {
            all.addAll(List.of(Motions.pull(far, 0.0D), Motions.pull(far, 13.0D)));
            Motion flight = Motions.fly(far, 0.0D);
            double highest = 0.0D;
            for (double tick = 0.0D; tick < flight.duration(); tick++) {
                highest = Math.max(highest, flight.up(tick));
            }
            assertTrue(highest > 0.2D && highest < 0.95D, "the flight over " + far + " blocks is " + highest + " high");
        }
        for (int letGo = 1; letGo < Timing.LONGEST_SPIN; letGo += 4) {
            all.addAll(letGo < Timing.SHORTEST_SPIN ? List.of(Motions.wheelStopped(letGo)) : List.of(Motions.wheel(letGo, false), Motions.wheel(letGo, true)));
        }
        for (Motion motion : all) {
            Feet feet = new Feet();
            feet.stand(0.0D, 0.0D, 0.0D);
            for (double tick = 0.0D; tick <= motion.duration(); tick += Curves.STEP) {
                feet.follow(0.0D, motion.ahead(tick), 0.0D, motion.stance(tick), Curves.STEP);
                double sink = feet.sink();
                assertEquals(0.0D, motion.up(tick), 1.0E-6D, "height at " + tick);
                double hips = motion.body(tick, motion.dropAt(tick, sink), 0.0D).hip().y;
                assertTrue(hips <= Feet.LEG + 1.0E-6D, "the hips are " + (hips - Feet.LEG) + " too high at " + tick);
                double lowest = Double.POSITIVE_INFINITY;
                for (boolean right : new boolean[]{true, false}) {
                    Feet.Foot foot = right ? feet.right : feet.left;
                    lowest = Math.min(lowest, hips + feet.raise(foot, sink) + foot.turn().apply(0.0D, -Feet.LEG, 0.0D).y);
                }
                assertTrue(lowest < 0.045D, "both feet are in the air, " + lowest + " high, at " + tick);
            }
        }
    }

    /** "Not animate the player model a lot", "vanilla-friendly": the body turns and leans only a little, and the legs move no further than in a walk. The blades carry the blow. */
    @Test
    void theBodyStaysCalm() {
        List<Motion> all = new ArrayList<>(List.of(Motions.calm(), Motions.miss(), Motions.wheelStopped(5), Motions.wheel(24, false), Motions.wheel(24, true), Motions.wheel(60, false)));
        for (int cut = 1; cut <= Timing.CUTS; cut++) {
            all.add(Motions.cuts(cut));
        }
        for (double far = 2.4D; far < 14.6D; far += 1.7D) {
            all.addAll(List.of(Motions.pull(far, 0.0D), Motions.pull(far, 13.0D), Motions.fly(far, 0.0D), Motions.fly(far, 13.0D)));
        }
        for (Motion motion : all) {
            Feet feet = new Feet();
            feet.stand(0.0D, 0.0D, 0.0D);
            for (double tick = 0.0D; tick <= motion.duration(); tick += Curves.STEP) {
                feet.follow(0.0D, motion.ahead(tick), 0.0D, motion.stance(tick), Curves.STEP);
                Turn chest = motion.body(tick, motion.dropAt(tick, feet.sink()), 0.0D).chest();
                Vec3 front = chest.apply(0.0D, 0.0D, 1.0D);
                double turned = Math.abs(Math.toDegrees(Math.atan2(front.x, front.z)));
                double leaning = Math.toDegrees(Math.acos(Math.min(1.0D, chest.apply(0.0D, 1.0D, 0.0D).y)));
                assertTrue(turned < 24.0D, "the body is turned by " + turned + " degrees at " + tick);
                assertTrue(leaning < 18.0D, "the body leans by " + leaning + " degrees at " + tick);
                assertTrue(Math.max(Math.abs(feet.right.ahead), Math.abs(feet.left.ahead)) < 28.5D, "the legs are too far apart at " + tick);
                assertTrue(motion.up(tick) > 0.0D || feet.sink() < 0.1D, "the hips come down by " + feet.sink() + " at " + tick);
            }
        }
    }
}
