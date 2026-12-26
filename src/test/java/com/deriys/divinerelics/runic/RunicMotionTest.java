package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.blades.Motion;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The runic attacks move as in the demo that the user approved. The file with the numbers was written by the demo itself, see
 * blockbench/remodel/runic_attacks/export_runes.js.
 */
class RunicMotionTest {
    private static final double CLOSE = 0.035D;
    /** Edges turn a little differently if the weapon next to them is a hair's breadth away. */
    private static final double CLOSE_EDGE = 0.12D;
    private static final String[] NAMES = {"hip", "neck", "hand", "grip", "weapon", "edge", "own hand", "own weapon", "own edge", "left hand", "left grip", "left blade", "left edge", "left own hand",
            "left own blade", "left own edge"};
    private static final double MOST_TURN = 20.5D;
    private static final double MOST_LEAN = 16.5D;

    @Test
    void movesLikeTheDemo() throws IOException {
        List<String> wrong = new ArrayList<>();
        Set<RunicAttack> seen = EnumSet.noneOf(RunicAttack.class);
        int compared = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(RunicMotionTest.class.getResourceAsStream("/runic/moves.txt")), StandardCharsets.UTF_8))) {
            for (String text; (text = reader.readLine()) != null; ) {
                String[] line = text.split(" ");
                RunicAttack attack = RunicAttack.valueOf(line[0]);
                seen.add(attack);
                double tick = Double.parseDouble(line[1]);
                List<Vec3> found = places(attack, tick);
                boolean chains = attack.weapon == RunicAttack.Weapon.BLADES_OF_CHAOS;
                for (int i = 0; i < NAMES.length; i++) {
                    if (!chains && (i >= 10 && i <= 12 || i > 13)) {
                        continue; // there is nothing in the left hand
                    }
                    Vec3 wanted = new Vec3(Double.parseDouble(line[2 + 3 * i]), Double.parseDouble(line[3 + 3 * i]), Double.parseDouble(line[4 + 3 * i]));
                    double off = wanted.distanceTo(found.get(i));
                    compared++;
                    if (off > (NAMES[i].endsWith("edge") ? CLOSE_EDGE : CLOSE)) {
                        wrong.add(String.format("%s at %.1f: %s is off by %.3f", attack, tick, NAMES[i], off));
                    }
                }
            }
        }
        assertEquals(EnumSet.allOf(RunicAttack.class), seen);
        assertTrue(compared > 5000, "compared only " + compared);
        assertTrue(wrong.isEmpty(), wrong.size() + " of " + compared + " differ:\n" + String.join("\n", wrong.subList(0, Math.min(40, wrong.size()))));
    }

    private static List<Vec3> places(RunicAttack attack, double tick) {
        Motion motion = attack.motion();
        Motion.Body body = motion.body(tick);
        List<Vec3> places = new ArrayList<>(List.of(body.hip(), body.neck()));
        Motion.Hand right = motion.hand(true, tick, body.shoulder(true), motion.stuckAt(true), 0.0D);
        Motion.OwnHand own = motion.ownHand(true, tick);
        places.addAll(List.of(right.fist, right.grip, right.blade, right.edge, own.fist(), own.blade(), own.edge()));
        Motion.Hand left = motion.hand(false, tick, body.shoulder(false), motion.stuckAt(false), 0.0D);
        Motion.OwnHand ownLeft = motion.ownHand(false, tick);
        Vec3 fist = body.shoulder(false).add(motion.leftArm(tick, body.shoulder(false), right).scale(Motion.HAND));
        places.addAll(List.of(fist, left.grip, left.blade, left.edge, ownLeft.fist(), ownLeft.blade(), ownLeft.edge()));
        return places;
    }

    /** The user wants the weapons to carry the power, not the body: no jumps, and it only turns and leans a little. */
    @Test
    void theBodyStaysCalm() {
        for (RunicAttack attack : RunicAttack.values()) {
            for (double tick = 0.0D; tick <= attack.duration; tick += 0.5D) {
                Motion.Body body = attack.motion().body(tick);
                Vec3 front = body.chest().apply(0.0D, 0.0D, 1.0D);
                Vec3 up = body.chest().apply(0.0D, 1.0D, 0.0D);
                double turned = Math.toDegrees(Math.atan2(front.x, front.z));
                double leaning = Math.toDegrees(Math.atan2(Math.hypot(up.x, up.z), up.y));
                assertEquals(0.0D, attack.motion().up(tick), attack + " jumps");
                assertTrue(Math.abs(turned) <= MOST_TURN, attack + " turns the body by " + turned + " degrees at " + tick);
                assertTrue(leaning <= MOST_LEAN, attack + " leans by " + leaning + " degrees at " + tick);
            }
        }
    }

    @Test
    void takesAsLongAsItsMovement() {
        for (RunicAttack attack : RunicAttack.values()) {
            assertEquals(attack.motion().duration(), attack.duration, attack.toString());
            assertTrue(attack.free < attack.duration, attack + " holds the player to the end");
        }
    }

    /** Whoever attacks again and again walks as far as in the demo, and not farther. */
    @Test
    void takesThePlayerOnlyALittleAhead() {
        for (RunicAttack attack : RunicAttack.values()) {
            double way = attack.ahead(0.0D, attack.duration);
            assertTrue(way >= -0.11D && way < 0.5D, attack + " takes the player " + way + " blocks ahead");
        }
    }
}
