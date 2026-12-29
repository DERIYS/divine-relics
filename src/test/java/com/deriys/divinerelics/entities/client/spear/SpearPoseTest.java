package com.deriys.divinerelics.entities.client.spear;

import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.SharedConstants;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The thrust and the blow on the ground of the Draupnir Spear, as they are really drawn: a player's model, posed by the game first and then by us (promises DS-12 and DS-13). */
class SpearPoseTest {
    private static final double PIXEL = Motion.PIXEL;
    private static final double PART = 0.1D;
    private static final double TIP = 1.3477D;
    private static final double NOTHING = 1.0E-3D;
    private static final double CLOSE = 0.08D;
    /** The cosine of about ten degrees. */
    private static final double HANGS = 0.985D;
    /** In blocks a tick, as fast as the game's own swing takes the tip along. */
    private static final double FASTEST = 6.4D;
    private static final double SMALL_PART = 0.04D;
    private static final Map<HumanoidArm, ItemTransform> IN_HAND = Map.of(HumanoidArm.RIGHT, SpearInHandTest.inHand("draupnir_spear", HumanoidArm.RIGHT),
            HumanoidArm.LEFT, SpearInHandTest.inHand("draupnir_spear", HumanoidArm.LEFT));

    /** What a player is doing meanwhile. */
    private enum Doing {
        STANDS, WALKS, SNEAKS, RIDES
    }

    /** A player at one moment. */
    private record Moment(PlayerModel<LivingEntity> model, WeaponGrip spear) {
        private Vec3 at(double alongTheShaft) {
            return this.spear.place().add(this.spear.way().scale(alongTheShaft));
        }
    }

    @BeforeAll
    static void startMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // ---------------------------------------------------------------- the game's part

    private static PlayerModel<LivingEntity> model() {
        return new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
    }

    /** How the game poses somebody with something in the main hand, without its swing. */
    private static PlayerModel<LivingEntity> asInTheGame(Doing doing, HumanoidArm mainArm) {
        PlayerModel<LivingEntity> model = model();
        float walk = doing == Doing.WALKS ? 0.6F : 0.0F;
        boolean sneaks = doing == Doing.SNEAKS;
        model.head.setPos(0.0F, sneaks ? 4.2F : 0.0F, 0.0F);
        model.body.setPos(0.0F, sneaks ? 3.2F : 0.0F, 0.0F);
        model.body.xRot = sneaks ? 0.5F : 0.0F;
        for (ModelPart arm : new ModelPart[]{model.rightArm, model.leftArm}) {
            float side = arm == model.rightArm ? -1.0F : 1.0F;
            boolean holds = arm == (mainArm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm);
            float swings = side * walk - (doing == Doing.RIDES ? (float) Math.PI / 5.0F : 0.0F);
            arm.setPos(side * 5.0F, sneaks ? 5.2F : 2.0F, 0.0F);
            arm.setRotation((holds ? swings * 0.5F - (float) Math.PI / 10.0F : swings) + (sneaks ? 0.4F : 0.0F), 0.0F, -side * 0.1F);
        }
        for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
            float side = leg == model.rightLeg ? -1.0F : 1.0F;
            leg.setPos(side * 1.9F, sneaks ? 12.2F : 12.0F, sneaks ? 4.0F : 0.1F);
            leg.setRotation(doing == Doing.RIDES ? -1.4137167F : -side * walk * 1.4F, doing == Doing.RIDES ? -side * (float) Math.PI / 10.0F : 0.0F, 0.0F);
        }
        return model;
    }

    private static double ground(Doing doing) {
        return doing == Doing.SNEAKS ? PlayerPose.SNEAKING_OFFSET : 0.0D;
    }

    // ---------------------------------------------------------------- our part

    private static SpearPose pose(Doing doing, HumanoidArm arm, Turn aim) {
        return new SpearPose(arm, false, IN_HAND.get(arm), aim, OptionalDouble.of(ground(doing)));
    }

    private static Moment moment(Doing doing, HumanoidArm arm, double lookDown, SpearMove move, double time) {
        return moment(doing, arm, Turn.x(lookDown), move, time);
    }

    private static Moment moment(Doing doing, HumanoidArm arm, Turn aim, SpearMove move, double time) {
        PlayerModel<LivingEntity> model = asInTheGame(doing, arm);
        SpearHold hold = pose(doing, arm, aim).add(model, SpearHold.AS_THE_GAME, move, time, 1.0D);
        return new Moment(model, hold.of(SpearPose.gameGrip(model, arm, IN_HAND.get(arm))));
    }

    private static Moment moment(Doing doing, SpearMove move, double time) {
        return moment(doing, HumanoidArm.RIGHT, 0.0D, move, time);
    }

    private static WeaponGrip restInOwnView() {
        return restInOwnView(0.0D);
    }

    private static WeaponGrip restInOwnView(double lowered) {
        PoseStack hand = new PoseStack();
        hand.translate(0.56D, -0.52D - lowered, -0.72D);
        return WeaponGrip.ofGame(hand, new ItemTransform(new Vector3f(-12.5F, 90.0F, 0.0F), new Vector3f(5.0F / 16.0F, -4.0F / 16.0F, 0.0F), new Vector3f(1.0F, 1.0F, 1.0F)), false, SpearPose.GRIP);
    }

    private static WeaponGrip inOwnView(SpearMove move, double time) {
        return SpearPose.inOwnView(restInOwnView(), restInOwnView(), move, time, 1.0D, 0.0D, false);
    }

    private static List<SpearMove> moves() {
        return List.of(SpearMove.THRUST, SpearMove.GROUND_STRIKE);
    }

    private static ModelPart[] parts(PlayerModel<?> model) {
        return new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
    }

    private static double difference(WeaponGrip a, WeaponGrip b) {
        return Math.max(a.place().distanceTo(b.place()), a.place().add(a.way().scale(TIP)).distanceTo(b.place().add(b.way().scale(TIP))));
    }

    // ---------------------------------------------------------------- tests

    /** The demo itself wrote down where the middle of the spear is, where its tip points and to which side its cloth hangs, from outside and in the own view: blockbench/remodel/spear_hits/export_moments.js. */
    @Test
    void movesLikeTheDemo() throws IOException {
        List<String> wrong = new ArrayList<>();
        int compared = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(SpearPoseTest.class.getResourceAsStream("/spear/moments.txt")), StandardCharsets.UTF_8))) {
            for (String text; (text = reader.readLine()) != null; compared++) {
                String[] line = text.split(" ");
                SpearMove move = line[0].equals("THRUST") ? SpearMove.THRUST : SpearMove.GROUND_STRIKE;
                boolean looksDown = line[1].equals("down") && move == SpearMove.THRUST;
                double time = Double.parseDouble(line[2]);
                Vec3[] wanted = new Vec3[6];
                for (int i = 0; i < wanted.length; i++) {
                    wanted[i] = new Vec3(Double.parseDouble(line[3 + 3 * i]), Double.parseDouble(line[4 + 3 * i]), Double.parseDouble(line[5 + 3 * i]));
                }
                Doing doing = line[1].equals("sneaks") ? Doing.SNEAKS : Doing.STANDS;
                WeaponGrip outside = moment(doing, HumanoidArm.RIGHT, looksDown ? 40.0D * 0.85D : 0.0D, move, time).spear();
                double off = difference(outside, new WeaponGrip(wanted[0].add(0.0D, ground(doing), 0.0D), wanted[1], outside.edge(), 1.0D));
                WeaponGrip own = inOwnView(move, time);
                double offInOwnView = difference(own, new WeaponGrip(wanted[2], wanted[3], own.edge(), 1.0D));
                if (outside.edge().dot(wanted[4]) < HANGS || own.edge().dot(wanted[5]) < HANGS) {
                    wrong.add(String.format("%s %s at %.1f: the cloth hangs to %s, in the own view to %s", line[0], line[1], time, outside.edge(), own.edge()));
                }
                if (off > CLOSE || offInOwnView > CLOSE) {
                    wrong.add(String.format("%s %s at %.1f: %.3f, in the own view %.3f", line[0], line[1], time, off, offInOwnView));
                }
            }
        }
        assertEquals(66, compared);
        assertTrue(wrong.isEmpty(), "Blocks beside the demo:\n" + String.join("\n", wrong));
    }

    @Test
    void beginsAndEndsInTheGamesPose() {
        for (SpearMove move : moves()) {
            for (Doing doing : Doing.values()) {
                for (HumanoidArm arm : HumanoidArm.values()) {
                    for (double time : new double[]{0.0D, move.length}) {
                        PlayerModel<LivingEntity> game = asInTheGame(doing, arm);
                        Moment ours = moment(doing, arm, 30.0D, move, time);
                        for (int i = 0; i < parts(game).length; i++) {
                            ModelPart a = parts(game)[i];
                            ModelPart b = parts(ours.model)[i];
                            assertEquals(0.0D, PlayerPose.place(a).distanceTo(PlayerPose.place(b)), NOTHING, doing + ": part " + i + " is somewhere else at " + time);
                            assertEquals(0.0D, new Vec3(a.xRot - b.xRot, a.yRot - b.yRot, a.zRot - b.zRot).length(), NOTHING, doing + ": part " + i + " is turned at " + time);
                        }
                        assertEquals(0.0D, difference(SpearPose.gameGrip(game, arm, IN_HAND.get(arm)), ours.spear), NOTHING, doing + ": the spear is somewhere else at " + time);
                    }
                }
            }
            assertEquals(0.0D, difference(restInOwnView(), inOwnView(move, 0.0D)), NOTHING);
            assertEquals(0.0D, difference(restInOwnView(), inOwnView(move, move.length)), NOTHING);
        }
    }

    /** Whoever walks, sneaks or rides goes on doing so. */
    @Test
    void theLegsBelongToTheGame() {
        for (SpearMove move : moves()) {
            for (Doing doing : Doing.values()) {
                PlayerModel<LivingEntity> game = asInTheGame(doing, HumanoidArm.RIGHT);
                Vec3 hips = PlayerPose.place(game.body).subtract(PlayerPose.turn(game.body).apply(0.0D, 12.0D * PIXEL, 0.0D));
                for (double time = 0.0D; time <= move.length; time += PART) {
                    PlayerModel<LivingEntity> ours = moment(doing, move, time).model;
                    assertEquals(game.rightLeg.xRot, ours.rightLeg.xRot);
                    assertEquals(game.leftLeg.y, ours.leftLeg.y);
                    Vec3 now = PlayerPose.place(ours.body).subtract(PlayerPose.turn(ours.body).apply(0.0D, 12.0D * PIXEL, 0.0D));
                    assertEquals(0.0D, hips.distanceTo(now), NOTHING, "The body leaves the legs behind");
                }
            }
        }
    }

    /** Straight at the crosshair, wherever that is, and at the latest when the game's own swing would have struck, too. */
    @ParameterizedTest
    @ValueSource(doubles = {0.0D, 40.0D, -50.0D})
    void thrustsWhereThePlayerLooks(double down) {
        double most = -9.0D;
        double when = 0.0D;
        for (double time = 0.0D; time <= SpearMove.SWING; time += PART) {
            double ahead = moment(Doing.STANDS, HumanoidArm.RIGHT, down, SpearMove.THRUST, time).at(TIP).dot(Turn.direction(0.0D, -down));
            if (ahead > most) {
                most = ahead;
                when = time;
            }
        }
        Moment furthest = moment(Doing.STANDS, HumanoidArm.RIGHT, down, SpearMove.THRUST, when);
        double drawnBack = moment(Doing.STANDS, HumanoidArm.RIGHT, down, SpearMove.THRUST, 2.0D).at(TIP).dot(Turn.direction(0.0D, -down));
        assertTrue(most - drawnBack > 0.8D, "the tip only goes " + (most - drawnBack) + " blocks ahead");
        assertTrue(when > 0.3D * SpearMove.SWING && when < 0.5D * SpearMove.SWING, "it is furthest after " + when / SpearMove.SWING + " of the swing");
        double beside = Math.toDegrees(Math.acos(furthest.spear.way().dot(Turn.direction(0.0D, -down))));
        assertTrue(beside < 10.0D, "it points " + beside + " degrees beside the look");
    }

    @Test
    void thrustsAtTheCrosshairInTheOwnView() {
        WeaponGrip furthest = inOwnView(SpearMove.THRUST, 4.6D);
        Vec3 tip = furthest.place().add(furthest.way().scale(TIP));
        assertTrue(tip.z < -2.4D, "the tip is only " + -tip.z + " blocks ahead");
        assertTrue(Math.hypot(tip.x, tip.y) / -tip.z < 0.12D, "the tip is beside the crosshair: " + tip);
        Vec3 drawnBack = inOwnView(SpearMove.THRUST, 1.9D).place();
        assertTrue(drawnBack.z > restInOwnView().place().z + 0.2D, "it is not drawn back before");
    }

    @Test
    void theLowerEndLandsOnTheGround() {
        for (Doing doing : Doing.values()) {
            for (HumanoidArm arm : HumanoidArm.values()) {
                double lifted = moment(doing, arm, 0.0D, SpearMove.GROUND_STRIKE, 1.7D).at(-SpearPose.LOWER_END).y - ground(doing);
                assertTrue(lifted > 0.25D, doing + ": before the blow it is only " + lifted + " above the ground");
                for (double time = SpearMove.LANDS; time <= 7.0D; time += PART) {
                    Moment standing = moment(doing, arm, 0.0D, SpearMove.GROUND_STRIKE, time);
                    Vec3 end = standing.at(-SpearPose.LOWER_END);
                    assertEquals(ground(doing), end.y, 0.06D, doing + ": the lower end is not on the ground at " + time);
                    assertRingUnder(end, player(arm, 0.0F, 0.0F), 0.05D, doing + " at " + time);
                    assertTrue(standing.spear.way().y > 0.98D, doing + ": it does not stand upright");
                }
            }
        }
    }

    /** Somebody at the origin, whose head and body are turned to these angles. */
    private static Player player(HumanoidArm mainArm, float head, float body) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getMainArm()).thenReturn(mainArm);
        Mockito.when(player.position()).thenReturn(Vec3.ZERO);
        Mockito.when(player.getYHeadRot()).thenReturn(head);
        player.yBodyRot = body;
        return player;
    }

    private static void assertRingUnder(Vec3 lowerEnd, Player player, double most, String when) {
        double beside = lowerEnd.multiply(1.0D, 0.0D, 1.0D).distanceTo(SpearStrike.landing(player));
        assertTrue(beside < most, when + ": the ring starts " + beside + " blocks beside the spear");
    }

    /** The game draws a rider turned like the mount, which goes where they look. Their own body stays up to 50 degrees behind and is not what anybody sees. */
    @Test
    void theRingIsUnderTheSpearOfARider() {
        for (HumanoidArm arm : HumanoidArm.values()) {
            Vec3 end = moment(Doing.RIDES, arm, 0.0D, SpearMove.GROUND_STRIKE, SpearMove.LANDS).at(-SpearPose.LOWER_END);
            for (float look : new float[]{-130.0F, 0.0F, 70.0F}) {
                for (float behind : new float[]{-50.0F, 50.0F}) {
                    assertRingUnder(StuckSpear.bodyToWorld(end, Vec3.ZERO, look), player(arm, look, look + behind), 0.05D, "looks to " + look);
                }
            }
        }
    }

    /** Whoever goes sideways has the head turned a little against the body. The arm points where the head looks, only the shoulder stays behind. */
    @Test
    void theRingIsUnderTheSpearWhenTheHeadIsTurned() {
        for (HumanoidArm arm : HumanoidArm.values()) {
            for (float look : new float[]{-20.0F, 20.0F}) {
                Vec3 end = moment(Doing.STANDS, arm, Turn.y(-look), SpearMove.GROUND_STRIKE, SpearMove.LANDS).at(-SpearPose.LOWER_END);
                assertRingUnder(end, player(arm, look, 0.0F), 0.16D, "looks to " + look);
            }
        }
    }

    /** The spear stays at the side where it is held: it used to come to the middle of the picture for the blow. */
    @Test
    void theBlowNeverGoesSideways() {
        double beside = restInOwnView().place().x;
        for (double time = 0.0D; time <= SpearMove.GROUND_STRIKE.length; time += PART) {
            WeaponGrip own = inOwnView(SpearMove.GROUND_STRIKE, time);
            assertEquals(beside, own.place().x, 0.02D, "the spear moves aside in the own view at " + time);
            assertEquals(0.0D, own.way().x, 0.02D, "it leans aside in the own view at " + time);
            for (HumanoidArm arm : HumanoidArm.values()) {
                for (Doing doing : Doing.values()) {
                    double held = SpearPose.gameGrip(asInTheGame(doing, arm), arm, IN_HAND.get(arm)).place().x;
                    assertEquals(held, moment(doing, arm, 0.0D, SpearMove.GROUND_STRIKE, time).spear().place().x, 0.04D, doing + ": the spear moves aside at " + time);
                }
            }
        }
    }

    /** The game's own swing, tick by tick, as in LivingEntity. */
    private static final class Swing {
        private boolean isOn;
        private int time;
        private float now;
        private float before;

        private void click() {
            if (!this.isOn || this.time >= 3 || this.time < 0) {
                this.time = -1;
                this.isOn = true;
            }
        }

        private void tick() {
            if (this.isOn && ++this.time >= 6) {
                this.time = 0;
                this.isOn = false;
            }
            this.before = this.now;
            this.now = this.time / 6.0F;
        }

        private double at(double partialTick) {
            float far = this.now - this.before;
            return this.before + (far < 0.0F ? far + 1.0F : far) * partialTick;
        }

        private boolean begins() {
            return this.isOn && this.time == 0;
        }
    }

    /** Hits and one blow on the ground at tick 0 in quick succession, from outside and in the own view. */
    private static void expectNoJumps(Doing doing, Integer... hits) {
        Swing swing = new Swing();
        SpearStrike strike = null;
        OwnSpear spear = new OwnSpear();
        double lowInGame = 0.0D;
        Moment last = null;
        WeaponGrip lastOwn = null;
        for (int tick = -8; tick < 26; tick++) {
            boolean isHit = List.of(hits).contains(tick);
            double lowBefore = lowInGame;
            if (isHit) {
                swing.click();
            }
            if (tick == 0) {
                strike = new SpearStrike();
                lowBefore = lowInGame = 1.0D; // the game drops it at once
            }
            swing.tick();
            boolean isTired = false;
            for (int hit : hits) {
                isTired |= tick >= hit && tick < hit + 6;
            }
            lowInGame += Math.max(-0.4D, Math.min(0.4D, (isTired ? 1.0D : 0.0D) - lowInGame));
            if (strike != null) {
                strike.tick(swing.begins());
            }
            for (double partialTick = 0.0D; partialTick < 1.0D; partialTick += SMALL_PART) {
                List<SpearStrike.Part> parts = SpearStrike.partsOf(strike, swing.at(partialTick), (float) partialTick);
                PlayerModel<LivingEntity> model = asInTheGame(doing, HumanoidArm.RIGHT);
                SpearHold hold = SpearHold.AS_THE_GAME;
                spear.follow(tick + partialTick, lowBefore + (lowInGame - lowBefore) * partialTick, true, strike != null && strike.isOnItsWay() || swing.isOn && swing.at(partialTick) < 0.5D);
                double lowered = OwnSpear.LOWERED * spear.low();
                WeaponGrip rest = restInOwnView(lowered);
                WeaponGrip own = rest;
                for (SpearStrike.Part part : parts) {
                    hold = pose(doing, HumanoidArm.RIGHT, Turn.NONE).add(model, hold, part.move(), part.time(), part.weight());
                    own = SpearPose.inOwnView(rest, own, part.move(), part.time(), part.weight(), lowered, false);
                }
                Moment now = new Moment(model, hold.of(SpearPose.gameGrip(model, HumanoidArm.RIGHT, IN_HAND.get(HumanoidArm.RIGHT))));
                String when = doing + ", hits at " + List.of(hits) + ", " + (tick + partialTick) + " ticks after the blow began";
                if (last != null) {
                    assertTrue(now.at(TIP).distanceTo(last.at(TIP)) < FASTEST * SMALL_PART, when + ": the tip jumps by " + now.at(TIP).distanceTo(last.at(TIP)));
                    assertTrue(now.at(-SpearPose.LOWER_END).distanceTo(last.at(-SpearPose.LOWER_END)) < FASTEST * SMALL_PART, when + ": the lower end jumps");
                    assertTrue(difference(own, lastOwn) < FASTEST * SMALL_PART, when + ": it jumps by " + difference(own, lastOwn) + " in the own view");
                }
                last = now;
                lastOwn = own;
            }
        }
    }

    @Test
    void nothingJumpsBetweenAHitAndABlow() {
        for (Doing doing : Doing.values()) {
            for (int hit = -7; hit < 15; hit++) {
                expectNoJumps(doing, hit);
            }
        }
    }

    /** Hit, blow, hit again, faster than a swing takes: the game ends the first swing in a hurry while the second one begins. */
    @Test
    void nothingJumpsBetweenQuickHits() {
        for (int first = -5; first < 6; first++) {
            for (int next = 3; next < 7; next++) {
                expectNoJumps(Doing.STANDS, first, first + next, first + 2 * next);
            }
        }
    }

    @Test
    void theShaftNeverGoesThroughThePlayer() {
        for (SpearMove move : moves()) {
            for (Doing doing : new Doing[]{Doing.STANDS, Doing.WALKS, Doing.SNEAKS}) {
                for (double down : move == SpearMove.THRUST ? new double[]{0.0D, 45.0D, -45.0D} : new double[]{0.0D}) {
                    for (double time = 0.0D; time <= move.length; time += PART) {
                        Moment now = moment(doing, HumanoidArm.RIGHT, down, move, time);
                        for (double along = -SpearPose.LOWER_END; along <= TIP; along += 0.05D) {
                            Vec3 inBody = PlayerPose.turn(now.model.body).reversed().apply(now.at(along).subtract(PlayerPose.place(now.model.body))).scale(1.0D / PIXEL);
                            Vec3 inHead = PlayerPose.turn(now.model.head).reversed().apply(now.at(along).subtract(PlayerPose.place(now.model.head))).scale(1.0D / PIXEL);
                            assertTrue(Math.abs(inBody.x) > 3.8D || Math.abs(inBody.z) > 1.8D || inBody.y > 0.0D || inBody.y < -12.0D, doing + ": the shaft goes through the body at " + time);
                            assertTrue(Math.abs(inHead.x) > 3.8D || Math.abs(inHead.z) > 3.8D || inHead.y > 8.0D || inHead.y < 0.0D, doing + ": the shaft goes through the head at " + time);
                        }
                    }
                }
            }
        }
    }

    @Test
    void leftHandersDoTheSameWithTheOtherHand() {
        for (SpearMove move : moves()) {
            for (Doing doing : new Doing[]{Doing.STANDS, Doing.SNEAKS, Doing.RIDES}) {
                for (double time = 0.0D; time <= move.length; time += PART) {
                    Moment right = moment(doing, HumanoidArm.RIGHT, 20.0D, move, time);
                    Moment left = moment(doing, HumanoidArm.LEFT, 20.0D, move, time);
                    for (double along : new double[]{-SpearPose.LOWER_END, 0.0D, TIP}) {
                        Vec3 a = right.at(along);
                        assertEquals(0.0D, new Vec3(-a.x, a.y, a.z).distanceTo(left.at(along)), 0.01D, doing + " at " + time);
                    }
                }
            }
        }
    }
}
