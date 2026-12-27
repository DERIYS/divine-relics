package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.blades.Feet;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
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
    /** In degrees per tick. */
    private static final double MOST_TWIST = 50.0D;
    private static final double MOST_SWING_BACK = 50.0D;
    private static final double PART = 0.1D;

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

    /** The upper end of a leg once stuck out of the back of a player who crouched and leaned. */
    @Test
    void legsStayBelowTheBodyAndFeetOnTheGround() {
        for (RunicAttack attack : RunicAttack.values()) {
            Motion motion = attack.motion();
            Feet feet = new Feet();
            feet.stand(0.0D, 0.0D, 0.0D);
            ModelPart part = new ModelPart(List.of(), Map.of());
            for (double tick = 0.0D; tick <= motion.duration(); tick += PART) {
                feet.follow(0.0D, 0.0D, 0.0D, motion.stance(tick), PART);
                double sink = feet.sink() + motion.crouch(tick);
                double hips = motion.body(tick, sink, 0.0D).hip().y;
                for (Feet.Foot foot : new Feet.Foot[]{feet.right, feet.left}) {
                    double raised = feet.raise(foot, sink);
                    PlayerPose.leg(part, new Vec3(0.0D, hips, 0.0D), Feet.leg(foot.turn(), raised), 1.0D, 1.0D);
                    Vec3 top = PlayerPose.place(part);
                    Vec3 sole = top.add(PlayerPose.turn(part).apply(0.0D, -Feet.LEG * part.yScale, 0.0D));
                    Vec3 whole = foot.turn().apply(0.0D, -Feet.LEG, 0.0D);
                    String when = attack + " at " + tick;
                    assertEquals(hips, top.y, 1.0E-3D, when + ": the leg does not begin at the hips");
                    assertEquals(hips + whole.y + raised, sole.y, 1.0E-3D, when + ": the foot is not on the ground");
                    assertEquals(whole.x, sole.x, 1.0E-3D, when + ": the foot slides aside");
                    assertEquals(whole.z, sole.z, 1.0E-3D, when + ": the foot slides");
                }
            }
        }
    }

    /** All players share one model. */
    @Test
    void theNextPlayerHasLegsOfFullLength() {
        PlayerModel<LivingEntity> model = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
        PlayerPose.leg(model.rightLeg, Vec3.ZERO, Feet.leg(Turn.NONE, 0.2D), 1.0D, 1.0D);
        PlayerPose.leg(model.leftLeg, Vec3.ZERO, Feet.leg(Turn.NONE, 0.2D), 1.0D, 1.0D);
        PlayerPose.dress(model);
        assertTrue(model.rightLeg.yScale < 0.8F && model.rightPants.yScale == model.rightLeg.yScale, "the second layer of the skin does not follow");
        PlayerPose.restore(model);
        for (ModelPart part : new ModelPart[]{model.rightLeg, model.leftLeg, model.rightPants, model.leftPants}) {
            assertEquals(1.0F, part.yScale);
        }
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

    /** An arm that points somewhere can still turn around itself, and that must not happen all at once. From outside and through the player's own eyes. */
    @Test
    void armsDoNotTwist() {
        for (RunicAttack attack : RunicAttack.values()) {
            for (boolean right : new boolean[]{true, false}) {
                Turn[] last = new Turn[2];
                for (double tick = 0.0D; tick <= attack.duration; tick += PART) {
                    Vec3 seen = arm(attack, right, tick);
                    Vec3 fist = attack.motion().ownHand(right, tick).fist();
                    Vec3 own = fist.subtract(PlayerPose.ownShoulder(right, fist.y)).normalize();
                    own = new Vec3(own.x, own.y, -own.z);
                    Turn[] now = {PlayerPose.arm(seen, PlayerPose.AHEAD), PlayerPose.arm(own, PlayerPose.AHEAD_IN_VIEW)};
                    for (int i = 0; i < 2; i++) {
                        double twist = last[i] == null ? 0.0D : Math.abs(twist(last[i], now[i], i == 0 ? seen : own)) / PART;
                        assertTrue(twist < MOST_TWIST, String.format("%s twists the %s arm by %.0f degrees per tick at %.1f, seen from %s", attack, right ? "right" : "left", twist, tick, i == 0 ? "outside" : "inside"));
                    }
                    last = now;
                }
            }
        }
    }

    /** The game puts the legs of somebody who sneaks farther back. Below an upright body of ours they would hang in the air behind it. */
    @Test
    void legsStayBelowTheHips() {
        ModelPart leg = new ModelPart(List.of(), Map.of());
        leg.setPos(-1.9F, 12.2F, 4.0F);
        Vec3 hip = new Vec3(-0.12D, 0.7D, 0.05D);
        PlayerPose.leg(leg, hip, Feet.leg(Turn.NONE, 0.0D), 1.0D, 0.0D);
        assertEquals(hip.x, PlayerPose.place(leg).x, 1.0E-4D);
        assertEquals(hip.z, PlayerPose.place(leg).z, 1.0E-4D);
        assertEquals(12.2F, leg.y, 1.0E-4F, "the feet still belong to the game");
    }

    /** When the player is free again, the weapon goes back into the hand calmly. */
    @Test
    void weaponsDoNotFlipOnTheWayBack() {
        for (RunicAttack attack : RunicAttack.values()) {
            for (boolean right : new boolean[]{true, false}) {
                Vec3 last = null;
                for (double tick = attack.free; tick <= attack.duration; tick += PART) {
                    Vec3 way = hand(attack, right, tick).blade;
                    double swing = last == null ? 0.0D : Math.toDegrees(Math.acos(Math.min(1.0D, way.dot(last)))) / PART;
                    assertTrue(swing < MOST_SWING_BACK, String.format("%s swings the %s weapon by %.0f degrees per tick at %.1f", attack, right ? "right" : "left", swing, tick));
                    last = way;
                }
            }
        }
    }

    private static Motion.Hand hand(RunicAttack attack, boolean right, double tick) {
        Motion motion = attack.motion();
        return motion.hand(right, tick, motion.body(tick).shoulder(right), motion.stuckAt(right), 0.0D);
    }

    private static Vec3 arm(RunicAttack attack, boolean right, double tick) {
        return right || attack.weapon == RunicAttack.Weapon.BLADES_OF_CHAOS ? hand(attack, right, tick).arm
                : attack.motion().leftArm(tick, attack.motion().body(tick).shoulder(false), hand(attack, true, tick));
    }

    /** How far something has turned around an axis from one moment to the next, in degrees. */
    private static double twist(Turn before, Turn after, Vec3 axis) {
        Turn turn = after.times(new Turn(before.a(), before.d(), before.g(), before.b(), before.e(), before.h(), before.c(), before.f(), before.i()));
        Vec3 around = new Vec3(turn.h() - turn.f(), turn.c() - turn.g(), turn.d() - turn.b()).scale(0.5D);
        double angle = Math.toDegrees(Math.atan2(around.length(), (turn.a() + turn.e() + turn.i() - 1.0D) / 2.0D));
        return around.length() < 1.0E-9D ? 0.0D : angle * around.normalize().dot(axis);
    }
}
