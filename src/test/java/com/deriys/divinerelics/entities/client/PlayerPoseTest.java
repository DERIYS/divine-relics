package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.blades.Feet;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Motions;
import com.deriys.divinerelics.blades.Timing;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The legs of a player in all attacks of the blades and in all runic attacks. They once stuck out of the back of somebody who crouched and leaned. */
class PlayerPoseTest {
    private static final double PART = 0.25D;
    /** A pixel of the model: less than that can not be seen between a leg and the body it hangs from. */
    private static final double PIXEL = Motion.PIXEL;
    /** How high a foot is lifted at most in a step. */
    private static final double STEP = 0.046D;
    /** A turn of a quarter of a degree counts as none, see {@link Turn#between}. */
    private static final double EXACTLY = 4.0E-3D;

    /** How a player goes on while they attack: how far to the side and ahead, and how many degrees they turn, in every tick. */
    private enum Way {
        STANDS(0.0D, 0.0D, 0.0D), WALKS(0.0D, 0.2D, 0.0D), GOES_ASIDE(0.12D, 0.0D, 0.0D), TURNS(0.0D, 0.0D, 9.0D);

        private final double aside;
        private final double ahead;
        private final double turn;

        Way(double aside, double ahead, double turn) {
            this.aside = aside;
            this.ahead = ahead;
            this.turn = turn;
        }
    }

    private interface Moment {
        void look(Motion motion, double tick, Motion.Body body, Feet feet, String when);
    }

    private static PlayerModel<LivingEntity> model() {
        return new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
    }

    /** What the game does before we pose the model. */
    private static void asInTheGame(PlayerModel<?> model, double swing) {
        PlayerPose.restore(model);
        for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
            leg.y = 12.0F;
            leg.z = 0.1F;
            leg.setRotation((float) (leg == model.rightLeg ? swing : -swing), 0.0F, 0.0F);
        }
        model.body.setRotation(0.0F, 0.0F, 0.0F);
    }

    private static Map<String, Motion> motions() {
        Map<String, Motion> all = new LinkedHashMap<>();
        for (RunicAttack attack : RunicAttack.values()) {
            all.put(attack.toString(), attack.motion());
        }
        for (int cut = 1; cut <= Timing.CUTS; cut++) {
            all.put("cut " + cut, Motions.cuts(cut));
        }
        all.put("miss", Motions.miss());
        for (double far : new double[]{3.0D, 8.0D, 13.0D}) {
            all.put("pull " + far, Motions.pull(far, 0.0D));
            all.put("flight " + far, Motions.fly(far, 0.0D));
        }
        all.put("pull let go", Motions.pull(9.0D, 13.0D));
        all.put("flight let go", Motions.fly(9.0D, 15.0D));
        all.put("wheel", Motions.wheel(24, false));
        all.put("wheel at a target", Motions.wheel(24, true));
        all.put("wheel stopped", Motions.wheelStopped(6));
        return all;
    }

    private static void everyMoment(Moment moment) {
        motions().forEach((name, motion) -> {
            for (Way way : Way.values()) {
                Feet feet = new Feet();
                feet.stand(0.0D, 0.0D, 0.0D);
                for (double tick = 0.0D; tick <= motion.duration(); tick += PART) {
                    feet.follow(way.aside * tick, way.ahead * tick, way.turn * tick, motion.stance(tick), PART);
                    moment.look(motion, tick, motion.body(tick, motion.dropAt(tick, feet.sink()), 0.0D), feet, name + " at " + tick + ", the player " + way);
                }
            }
        });
    }

    private static Vec3 sole(ModelPart leg) {
        return PlayerPose.place(leg).add(PlayerPose.turn(leg).apply(0.0D, -Feet.LEG * leg.yScale, 0.0D));
    }

    /** At every moment, also while the attack begins or ends and when it has let go of the player, whose legs then belong to the game. */
    @Test
    void legsHangFromTheBody() {
        PlayerModel<LivingEntity> model = model();
        everyMoment((motion, tick, body, feet, when) -> {
            for (double share = 0.0D; share <= 1.0D; share += 0.25D) {
                for (double ours = 0.0D; ours <= 1.0D; ours += 0.5D) {
                    Motion.Body shown = body.upright((1.0D - ours) * (1.0D - motion.air(tick)));
                    asInTheGame(model, 1.4D * Math.sin(tick));
                    PlayerPose.towards(model.body, shown.neck(), shown.chest(), share);
                    PlayerPose.legs(model, shown, feet, motion, tick, false, share, share * ours);
                    Vec3 hips = PlayerPose.place(model.body).subtract(PlayerPose.turn(model.body).apply(0.0D, 12.0D * PIXEL, 0.0D));
                    for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
                        String what = when + ", " + share + " of the body and " + ours + " of its legs are ours: ";
                        Vec3 off = PlayerPose.place(leg).subtract(hips.add((leg == model.rightLeg ? -1.98D : 1.98D) * PIXEL, 0.0D, 0.0D));
                        assertEquals(0.0D, off.y, share == 1.0D ? 1.0E-3D : PIXEL, what + "the leg does not begin at the hips");
                        assertTrue(share < 1.0D || off.length() < 1.0E-3D, what + "the leg is " + off + " beside the hips");
                        assertTrue(leg.yScale > 0.3F && leg.yScale < 1.05F, what + "the leg has " + leg.yScale + " of its length");
                        assertTrue(motion.air(tick) > 0.0D || sole(leg).y > -PIXEL, what + "the foot is " + -sole(leg).y + " deep in the ground");
                    }
                }
            }
        });
    }

    @Test
    void feetStayWhereTheyStand() {
        PlayerModel<LivingEntity> model = model();
        everyMoment((motion, tick, body, feet, when) -> {
            if (motion.air(tick) > 0.0D) {
                return;
            }
            for (boolean leftHanded : new boolean[]{false, true}) {
                asInTheGame(model, 0.0D);
                PlayerPose.legs(model, body, feet, motion, tick, leftHanded, 1.0D, 1.0D);
                for (boolean right : new boolean[]{true, false}) {
                    ModelPart leg = right != leftHanded ? model.rightLeg : model.leftLeg;
                    Vec3 way = sole(leg).subtract(PlayerPose.place(leg));
                    Vec3 wanted = (right ? feet.right : feet.left).turn().apply(0.0D, -Feet.LEG, 0.0D);
                    assertEquals(leftHanded ? -wanted.x : wanted.x, way.x, EXACTLY, when + ": the foot slides aside");
                    assertEquals(wanted.z, way.z, EXACTLY, when + ": the foot slides");
                    assertTrue(sole(leg).y > -EXACTLY && sole(leg).y < STEP + Math.max(0.0D, body.hip().y + wanted.y) + EXACTLY, when + ": the foot is " + sole(leg).y + " above the ground");
                }
            }
        });
    }

    /** Whoever hits again while the attack before still holds them down comes up little by little, and their feet do not sink into the ground meanwhile. */
    @Test
    void feetStayOnTheGroundBetweenTwoAttacks() {
        PlayerModel<LivingEntity> model = model();
        Motion next = Motions.cuts(1);
        for (RunicAttack attack : RunicAttack.values()) {
            Feet feet = new Feet();
            feet.stand(0.0D, 0.0D, 0.0D);
            Motion.Body before = attack.motion().body(attack.free + 2.0D, attack.motion().crouch(attack.free + 2.0D), 0.0D);
            for (double tick = 0.0D; tick <= 4.0D; tick += PART) {
                feet.follow(0.0D, 0.0D, 0.0D, next.stance(tick), PART);
                asInTheGame(model, 0.0D);
                PlayerPose.legs(model, before.towards(next.body(tick, next.dropAt(tick, feet.sink()), 0.0D), tick / 4.0D), feet, next, tick, false, 1.0D, 1.0D);
                assertTrue(sole(model.rightLeg).y > -EXACTLY && sole(model.leftLeg).y > -EXACTLY, attack + ": a foot is in the ground " + tick + " ticks later");
            }
        }
    }

    /** Whoever walks off does so on straight legs. */
    @Test
    void comesUpOutOfTheCrouch() {
        PlayerModel<LivingEntity> model = model();
        Motion slam = RunicAttack.METEORIC_SLAM.motion();
        double tick = RunicAttack.METEORIC_SLAM.free + 8.0D;
        Feet feet = new Feet();
        feet.stand(0.0D, 0.0D, 0.0D);
        Motion.Body deep = slam.body(tick, slam.dropAt(tick, feet.sink()), 0.0D);
        assertTrue(deep.hip().y < Feet.LEG - 3.0D * PIXEL, "the attack still holds the body down here");
        asInTheGame(model, 0.8D);
        PlayerPose.legs(model, deep.upright(1.0D), feet, slam, tick, false, 1.0D, 0.0D);
        assertEquals(Feet.LEG, deep.upright(1.0D).hip().y, 1.0E-6D);
        assertEquals(1.0D, model.rightLeg.yScale, 2.0E-3D);
        assertEquals(0.8D, model.rightLeg.xRot, 1.0E-4D, "the legs do not walk as in the game");
    }

    /** Somebody who taps a key would bob up and down otherwise. */
    @Test
    void comesUpOnlyOnce() {
        assertEquals(0.0F, PlayerPose.walks(0.0F, false, true, false), "the attack still holds them");
        assertEquals(0.0F, PlayerPose.walks(0.0F, true, false, false), "whoever stands still stays as they are");
        float walks = 0.0F;
        for (int tick = 0; tick < 4; tick++) {
            float next = PlayerPose.walks(walks, true, true, false);
            assertTrue(next > walks, "whoever walks off comes up");
            assertEquals(next, PlayerPose.walks(next, true, false, false), "whoever stops goes down again");
            walks = next;
        }
        assertEquals(1.0F, walks);
        assertTrue(PlayerPose.walks(1.0F, false, true, false) < 1.0F, "the next attack does not hold them");
    }

    @Test
    void ridersKeepSitting() {
        for (boolean isFree : new boolean[]{true, false}) {
            assertEquals(1.0F, PlayerPose.walks(0.0F, isFree, false, true));
        }
    }

    /** The game puts the legs of somebody who sneaks farther back. Below an upright body of ours they would hang in the air behind it. */
    @Test
    void sneakingLegsStayBelowTheHips() {
        PlayerModel<LivingEntity> model = model();
        asInTheGame(model, 0.0D);
        model.rightLeg.setPos(-1.9F, 12.2F, 4.0F);
        double sole = sole(model.rightLeg).y;
        Feet feet = new Feet();
        feet.stand(0.0D, 0.0D, 0.0D);
        Motion.Body body = new Motion.Body(new Vec3(0.0D, Feet.LEG, 0.05D), Turn.NONE, Turn.NONE, 0.0D);
        PlayerPose.legs(model, body, feet, Motions.calm(), 0.0D, false, 1.0D, 0.0D);
        assertEquals(-1.98D * PIXEL, PlayerPose.place(model.rightLeg).x, 1.0E-4D);
        assertEquals(0.05D, PlayerPose.place(model.rightLeg).z, 1.0E-4D);
        assertEquals(sole, sole(model.rightLeg).y, 1.0E-4D, "the feet still belong to the game");
    }

    /** All players share one model. */
    @Test
    void theNextPlayerHasLegsOfFullLength() {
        PlayerModel<LivingEntity> model = model();
        asInTheGame(model, 0.0D);
        Feet feet = new Feet();
        feet.stand(0.0D, 0.0D, 0.0D);
        PlayerPose.legs(model, new Motion.Body(new Vec3(0.0D, Feet.LEG - 0.2D, 0.0D), Turn.NONE, Turn.NONE, 0.0D), feet, Motions.calm(), 0.0D, false, 1.0D, 1.0D);
        PlayerPose.dress(model);
        assertTrue(model.rightLeg.yScale < 0.8F && model.rightPants.yScale == model.rightLeg.yScale, "the second layer of the skin does not follow");
        PlayerPose.restore(model);
        for (ModelPart part : new ModelPart[]{model.rightLeg, model.leftLeg, model.rightPants, model.leftPants}) {
            assertEquals(1.0F, part.yScale);
        }
    }
}
