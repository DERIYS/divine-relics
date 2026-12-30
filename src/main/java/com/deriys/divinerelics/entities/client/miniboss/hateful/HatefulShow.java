package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.entities.client.particle.FrostParticle;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.entities.client.runic.Shapes.Tone;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.deriys.divinerelics.miniboss.hateful.HatefulMoves;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashSet;
import java.util.Set;

import static com.deriys.divinerelics.entities.client.runic.Shapes.FIRE;
import static com.deriys.divinerelics.entities.client.runic.Shapes.HOT;
import static com.deriys.divinerelics.entities.client.runic.Shapes.UP;
import static com.deriys.divinerelics.entities.client.runic.Shapes.around;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.crown;
import static com.deriys.divinerelics.entities.client.runic.Shapes.ember;
import static com.deriys.divinerelics.entities.client.runic.Shapes.flare;
import static com.deriys.divinerelics.entities.client.runic.Shapes.gather;
import static com.deriys.divinerelics.entities.client.runic.Shapes.lights;
import static com.deriys.divinerelics.entities.client.runic.Shapes.many;
import static com.deriys.divinerelics.entities.client.runic.Shapes.puffs;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;
import static com.deriys.divinerelics.entities.client.runic.Shapes.sparkBall;
import static com.deriys.divinerelics.miniboss.BossMove.isAt;
import static com.deriys.divinerelics.miniboss.BossMove.isBetween;

/** What one sees of the Hateful besides her body: burning axes, embers, violet eyes, and what her blows do to the ground. The moments are those of her demo, in seconds. */
@OnlyIn(Dist.CLIENT)
class HatefulShow extends BossShow<Hateful> {
    private static final String[] SIDES = {"right", "left"};
    /** Where she burns. It is twice as often her chest. */
    private static final String[] BURNING = {"chest", "chest", "body", "right_arm", "left_arm"};
    private static final String[] CHARRED = {"right_arm", "left_forearm", "chest", "head", "right_forearm"};
    private static final String[] CRUMBLING = {"head", "chest", "waist", "left_leg", "right_leg", "left_arm"};
    private static final ResourceLocation CHARCOAL = new ResourceLocation("block/coal_block");
    private static final int VIOLET = 0xD1A3FF;
    private static final int DEEP_VIOLET = 0x8552E0;
    /** Her stones are small, few and soon gone, or they would cover her. */
    private static final double STONES_LAST = 8.0D;
    private static final int EYES_LAST = 20;
    /** So long after a blow it is shown on whoever has just been hurt. */
    private static final int STRUCK = 3;
    private static final double STRUCK_REACH = 5.0D;

    private static final String[] TOES = {"right_toes", "left_toes"};
    /** A foot that comes down past this height, in blocks, steps on the ground. */
    private static final double STEPS = 0.08D;

    private final double[] toes = new double[TOES.length];
    private double eyesUntil = Double.NEGATIVE_INFINITY;
    private final Set<Integer> struck = new HashSet<>();

    HatefulShow(Hateful boss) {
        super(boss);
        for (String side : SIDES) {
            double x = side.equals("right") ? 1.0D : -1.0D;
            this.watch(side + "_fire", side + "_axe", 7.5D * x, 12.5D, -14.0D);
            this.watch(side + "_inner", side + "_axe", 7.5D * x, 17.0D, -11.5D);
            this.watch(side + "_edge", side + "_axe", 7.5D * x, 9.6D, -14.0D);
            this.watch(side + "_eye", "head", 1.75D * x, 51.4D, -3.4D);
            this.watch(side + "_arm", side + "_arm_turn", 7.5D * x, 39.0D, 0.5D);
            this.watch(side + "_forearm", side + "_forearm", 7.5D * x, 29.5D, 0.5D);
            this.watch(side + "_wrist", side + "_forearm", 7.5D * x, 20.0D, 0.5D);
            this.watch(side + "_leg", side + "_leg", 2.5D * x, 24.0D, 0.0D);
            this.watch(side + "_toes", side + "_toes", 2.5D * x, 0.5D, -3.0D);
        }
        this.watch("face", "head", 0.0D, 51.4D, -7.4D);
        this.watch("mouth", "head", 0.0D, 46.0D, -3.5D);
        this.watch("head", "head", 0.0D, 47.0D, 0.0D);
        this.watch("chest", "chest", 0.0D, 34.0D, 0.0D);
        this.watch("breast", "chest", 0.0D, 38.0D, -4.0D);
        this.watch("body", "body", 0.0D, 25.0D, 0.0D);
        this.watch("waist", "waist", 0.0D, 31.0D, -1.5D);
    }

    // ---------------------------------------------------------------- always

    @Override
    protected void always() {
        if (!this.isSeen()) {
            return;
        }
        double now = BladesFire.now();
        if (now >= this.eyesUntil) {
            this.eyesUntil = now + EYES_LAST;
            RunicEffects.light(EYES_LAST, 0.0D, (canvas, age, part) -> this.eyes(canvas));
        }
        BossMove move = this.boss.getMove();
        for (int i = 0; i < TOES.length; i++) {
            double height = this.isDrawn() ? this.at(TOES[i]).y - this.boss.getY() : 0.0D;
            if (move == null && this.toes[i] > STEPS && height <= STEPS) {
                this.stepSounds(this.below(TOES[i]));
            }
            this.toes[i] = height;
        }
        double seconds = this.seconds(0.0F);
        double eyes = HatefulGlow.eyes(move, seconds) * this.fury(move);
        if (some() < 0.45D * eyes) {
            Vec3 eye = this.at(some() < 0.5D ? "right_eye" : "left_eye");
            RunicEffects.dash(eye.add(both() * 0.03D, 0.02D, both() * 0.03D), new Vec3(both() * 0.006D, 0.022D + 0.018D * some(), both() * 0.006D), some() < 0.4D ? DEEP_VIOLET : VIOLET,
                    7.0D + 6.0D * some(), 0.0D, 0.86D, 0.0D, 1.5D, 0.012D);
        }
        double embers = this.embers(move, seconds);
        if (some() < 0.35D * embers) {
            this.rises(this.at("left_wrist").lerp(this.at("left_forearm"), some()), 0.03D);
        }
        if (some() < 0.2D * embers) {
            this.rises(this.at("waist").add(both() * 0.1D, 0.0D, both() * 0.1D), 0.03D);
        }
    }

    private boolean isSeen() {
        return !this.boss.isInvisible() && (this.boss.isIntroduced() || this.boss.getMove() != null) && RunicEffects.isNear(this.boss.position());
    }

    private double seconds(float partialTick) {
        return this.boss.getMoveTick(partialTick) / 20.0D;
    }

    private double fury(BossMove move) {
        return this.boss.getRoars() > 0 ? 1.7D : move == HatefulMoves.ROAR || move == HatefulMoves.DASH ? 1.3D : 1.0D;
    }

    /** How many embers rise from her. */
    private double embers(BossMove move, double seconds) {
        if (move != null && move.getName().equals(BossMove.INTRO)) {
            return seconds < 1.3D ? 0.0D : 1.0D;
        }
        return move != null && move.getName().equals(BossMove.DEATH) ? 0.0D : move == HatefulMoves.DASH ? 2.0D : this.fury(move);
    }

    /** The violet light in her eyes. It cannot be seen from behind. */
    private void eyes(Canvas canvas) {
        BossMove move = this.boss.getMove();
        double strong = this.boss.isRemoved() || !this.isSeen() ? 0.0D : HatefulGlow.eyes(move, this.seconds(canvas.partialTick)) * this.fury(move);
        if (strong < 0.02D) {
            return;
        }
        Vec3 ahead = this.at("face").subtract(this.at("right_eye").lerp(this.at("left_eye"), 0.5D)).normalize();
        for (String side : SIDES) {
            Vec3 eye = this.at(side + "_eye");
            if (canvas.view.eye.subtract(eye).normalize().dot(ahead) > 0.1D) {
                canvas.glow(eye.add(ahead.scale(0.03D)), 0.15D * Math.pow(strong, 0.3D) * (1.0D + 0.12D * Math.sin(canvas.now() * 1.7D + (side.equals("right") ? 1.75D : -1.75D))), VIOLET,
                        0.32D * Math.min(1.0D, strong * 4.0D) * Math.pow(strong, 0.25D));
            }
        }
    }

    // ---------------------------------------------------------------- the moves

    @Override
    protected void show(BossMove move, int tick) {
        if (!this.isSeen()) {
            return;
        }
        if (move == HatefulMoves.FLURRY) {
            this.cuts(tick, 0.55D, 4.0D, 4.2D, "right");
            this.cuts(tick, 1.17D, 4.4D, 4.2D, "right");
            this.cuts(tick, 2.0D, 4.0D, 4.2D, SIDES);
            this.steps(tick, 0.65D, "left", 0.35D);
            this.steps(tick, 1.25D, "right", 0.4D);
            this.steps(tick, 2.10D, "left", 0.6D);
        } else if (move == HatefulMoves.CLEAVE) {
            this.cuts(tick, 0.57D, 3.4D, 4.2D, "left");
            this.cuts(tick, 1.12D, 4.0D, 4.2D, "right");
            this.steps(tick, 0.65D, "left", 0.4D);
            this.steps(tick, 1.20D, "right", 0.5D);
        } else if (move == HatefulMoves.SLAM) {
            this.slam(tick);
        } else if (move == HatefulMoves.SPIN) {
            this.spin(tick);
        } else if (move == HatefulMoves.WAVE) {
            this.burns(tick, 0.24D, 0.80D, 0.9D);
            this.cuts(tick, 0.75D, 4.0D, 6.0D, SIDES);
            if (isAt(tick, 0.85D)) { // where the axes sweep through the ground
                this.hitGround(this.ground(2.1D, -0.3D), 0.7D, 1.0D);
            }
        } else if (move == HatefulMoves.ROAR) {
            this.roar(tick);
        } else if (move == HatefulMoves.DASH) {
            this.dash(tick);
        } else if (move.getName().equals(BossMove.INTRO)) {
            this.introduce(tick);
        } else if (move.getName().equals(BossMove.STAGGER)) {
            this.stagger(tick);
        } else if (move.getName().equals(BossMove.DEATH)) {
            this.die(tick);
        }
        this.struck(move, tick);
    }

    private void slam(int tick) {
        this.burns(tick, 0.32D, 1.09D, 0.75D);
        if (isBetween(tick, 0.4D, 1.0D)) {
            gather(this.at("right_fire"), Tone.FIRE, Mth.ceil(2.0D * (tick - 8) / 12.0D), 0.9D);
        }
        this.cuts(tick, 1.0D, 2.6D, 4.2D, SIDES);
        if (isAt(tick, 1.10D)) {
            this.hitGround(this.ground(2.25D, 0.0D), 1.3D, 1.0D);
        }
        if (isBetween(tick, 1.25D, 1.95D) && some() < 0.5D) {
            this.smoke(this.at("chest").add(0.0D, 0.35D, 0.0D), 1, false);
        }
    }

    private void spin(int tick) {
        this.burns(tick, 0.30D, 0.82D, 0.75D);
        this.cuts(tick, 0.79D, 6.0D, 6.0D, SIDES);
        if (isAt(tick, 0.90D)) {
            ring(this.ground(0.0D, 0.0D), 0.9D, 3.1D, 9.0D, 0.16D, 0.8D);
            lights(this.boss.position(), 3.2D, FIRE, 8.0D, 0.6D);
        }
        if (isBetween(tick, 0.80D, 1.05D)) {
            for (int i = 0; i < many(4.0D); i++) {
                Vec3 out = around(some() * Mth.TWO_PI);
                ember(this.boss.position().add(out.scale(1.5D)).add(0.0D, 0.7D + 0.8D * some(), 0.0D), out.scale(0.09D).add(0.0D, 0.05D, 0.0D), 8.0D + 8.0D * some(), 0.05D + 0.04D * some());
            }
        }
        this.steps(tick, 1.10D, "left", 0.7D);
    }

    private void roar(int tick) {
        if (isAt(tick, 0.44D)) {
            FireWheelEffects.burn(this.level(), this.ground(0.1D, 0.0D), true);
        }
        if (isAt(tick, 0.56D)) {
            Vec3 way = this.boss.forward().scale(0.6D).add(0.0D, 0.8D, 0.0D);
            for (int i = 0; i < 3; i++) {
                Shapes.windRing(this.at("mouth").add(way.scale(0.3D * i)), way, 0.15D, 1.35D, 9.0D, i * 2.0D, FIRE);
            }
            RunicEffects.shake(this.boss.position(), 0.45D);
        }
        if (isBetween(tick, 0.42D, 1.5D)) {
            for (String side : SIDES) {
                if (some() < 0.8D) {
                    this.rises(this.at(side + "_toes").add(both() * 0.5D, 0.05D, both() * 0.5D), 0.05D);
                }
            }
        }
        if (isBetween(tick, 1.3D, 1.8D)) {
            gather(this.at("chest"), Tone.FIRE, Mth.ceil(4.0D * (0.4D + 0.6D * (tick - 26) / 10.0D)), 1.6D);
        }
        if (isAt(tick, 1.83D)) {
            Vec3 chest = this.at("chest");
            Vec3 ground = this.ground(0.0D, 0.0D);
            BladesFire.burst(chest, 1.3D); // small enough to see her in it
            flare(chest, 1.3D, FIRE, 3.0D, 0.9D);
            lights(ground, 2.6D, FIRE, 7.0D, 0.8D);
            ring(ground, 0.5D, 2.7D, 8.0D, 0.14D, 1.0D);
            ring(ground, 0.4D, this.boss.getBurst(), 9.0D, 0.10D, 0.7D); // as far as it hurts
            crown(ground.add(0.0D, 0.1D, 0.0D), Tone.FIRE, 18, 1.8D, 0.6D, 0.4D, 0.034D, 0.7D, 9.0D);
            this.dust(ground, 1.0D);
            RunicEffects.shake(ground, 0.8D);
        }
        if (isAt(tick, 1.95D)) {
            this.smoke(this.ground(0.0D, 0.0D).add(0.0D, 0.6D, 0.0D), 8, true);
        }
    }

    private void dash(int tick) {
        if (isAt(tick, 0.10D)) {
            this.dust(this.ground(0.0D, 0.0D), 1.2D);
            rubble(this.ground(0.0D, 0.0D), 5, 0.2D, 0.2D, 0.12D);
        }
        if (isBetween(tick, 0.11D, 0.56D)) {
            Vec3 body = this.at("body");
            this.smoke(this.below("body").add(0.0D, 0.15D, 0.0D), 2, true);
            puffs(this.below("body"), 2, 0.06D);
            for (int i = 0; i < many(4.0D); i++) {
                ember(body.add(both() * 0.6D, -0.3D + both() * 0.4D, both() * 0.5D), new Vec3(both() * 0.03D, 0.02D + 0.05D * some(), both() * 0.03D), 14.0D + 16.0D * some(), 0.05D + 0.05D * some());
            }
        }
        if (isAt(tick, 0.57D)) {
            this.dust(this.ground(0.2D, 0.0D), 1.0D);
        }
    }

    private void introduce(int tick) {
        Vec3 ground = this.ground(0.15D, 0.0D);
        if (tick == 0) {
            HatefulCrust.open(this.level(), this.ground(0.3D, 0.0D));
            lights(ground, 4.0D, FIRE, 55.0D, 0.5D);
            lights(ground, 3.5D, FIRE, 14.0D, 0.8D);
            crown(ground.add(0.0D, 0.05D, 0.0D), Tone.FIRE, 14, 0.9D, 0.5D, 0.5D, 0.03D, 0.5D, 8.0D);
        } else if (isAt(tick, 0.14D)) {
            rubble(ground, 7, 0.24D, 0.2D, 0.08D);
            this.dust(ground, 0.8D);
        } else if (isAt(tick, 0.40D)) {
            rubble(ground, 9, 0.28D, 0.26D, 0.11D);
            this.dust(ground, 1.0D);
            RunicEffects.shake(ground, 0.35D);
        } else if (isAt(tick, 0.71D) || isAt(tick, 0.79D)) { // one axe after the other bites into the edge
            this.hitGround(this.below(isAt(tick, 0.71D) ? "right_edge" : "left_edge"), 0.5D, 0.7D);
        } else if (isAt(tick, 1.16D)) { // heaves herself out
            rubble(ground, 12, 0.3D, 0.34D, 0.15D);
            this.dust(ground, 1.6D);
            RunicEffects.shake(ground, 0.8D);
        } else if (isAt(tick, 1.35D)) {
            this.dust(this.ground(-0.2D, -0.2D), 0.7D);
        } else if (isAt(tick, 1.64D)) {
            this.dust(this.ground(0.4D, 0.0D), 0.5D);
        } else if (isAt(tick, 1.98D)) {
            flare(this.at("right_eye"), 0.5D, VIOLET, 5.0D, 0.9D);
            flare(this.at("left_eye"), 0.5D, VIOLET, 5.0D, 0.9D);
        }
        if (tick < 20) {
            this.rises(ground.add(both() * 2.2D, 0.05D, both() * 2.2D), 0.04D);
        }
        if (isBetween(tick, 0.12D, 1.45D)) {
            if (some() < 0.8D) {
                this.smoke(this.ground(0.2D + both() * 0.6D, both() * 0.7D).add(0.0D, 0.1D, 0.0D), 1, false);
            }
            this.rises(ground.add(both() * 0.9D, 0.1D, both() * 0.8D), 0.06D);
        }
        if (isBetween(tick, 0.35D, 1.75D)) { // earth and embers run off her
            for (int i = 0; i < many(2.0D); i++) {
                Vec3 place = this.at(BURNING[Shapes.random().nextInt(BURNING.length)]).add(both() * 0.45D, 0.1D + 0.3D * some(), both() * 0.35D);
                BladesFire.spark(BladesFire.now(), place, new Vec3(both() * 0.02D, -0.02D, both() * 0.02D), 12.0D + 8.0D * some(), 0.035D, 0.05D + 0.07D * some());
                Shapes.stones(place, 1, 0.02D);
            }
        }
    }

    private void stagger(int tick) {
        if (tick == 0) {
            Vec3 breast = this.at("breast");
            flare(breast, 0.7D, HOT, 5.0D, 0.8D);
            sparkBall(breast, 0.8D, 14, Tone.FIRE, UP, 8.0D);
            RunicEffects.shake(breast, 0.45D);
        }
        if (isAt(tick, 0.28D)) {
            this.dust(this.below("right_edge"), 0.35D);
        }
        if (isBetween(tick, 0.4D, 1.3D) && some() < 0.4D) {
            this.smoke(this.at("head").add(0.0D, 0.1D, 0.0D), 1, false);
        }
    }

    private void die(int tick) {
        if (tick == 0) {
            sparkBall(this.at("breast"), 0.9D, 16, Tone.FIRE, UP, 8.0D);
            flare(this.at("breast"), 0.8D, HOT, 5.0D, 0.8D);
        } else if (tick == 3) {
            this.boss.hurtTime = 0; // the red of the last blow would hide how the fire goes out
        }
        if (isBetween(tick, 0.1D, 0.7D)) {
            this.smoke(this.at(some() < 0.5D ? "left_forearm" : "chest"), 1, false);
        }
        if (isBetween(tick, 0.30D, 1.2D)) {
            for (String place : CHARRED) {
                if (some() < 0.22D) {
                    this.flake(this.at(place).add(both() * 0.15D, -0.1D + both() * 0.25D, both() * 0.15D), 0.004D + 0.01D * some());
                }
            }
        }
        if (isAt(tick, 1.24D)) { // on the ground: she breaks
            Vec3 ground = this.below("chest");
            this.dust(ground, 1.3D);
            pieces(ground, 8, 0.16D, 0.2D, 0.12D, CHARCOAL);
            crown(ground.add(0.0D, 0.05D, 0.0D), Tone.FIRE, 12, 1.0D, 0.5D, 0.4D, 0.03D, 0.4D, 7.0D);
            FireWheelEffects.burn(this.level(), ground, true);
            RunicEffects.shake(ground, 0.5D);
        }
        if (isBetween(tick, 1.3D, 1.85D)) {
            for (String place : CRUMBLING) {
                Vec3 ground = this.below(place).add(both() * 0.35D, 0.15D, both() * 0.35D);
                if (some() < 0.55D) {
                    this.rises(ground, 0.04D);
                }
                if (some() < 0.4D) {
                    this.flake(ground, 0.03D + 0.04D * some());
                }
            }
        }
    }

    // ---------------------------------------------------------------- strokes

    private ClientLevel level() {
        return (ClientLevel) this.boss.level;
    }

    /** A place on the ground, so many blocks ahead of her and to her right. */
    private Vec3 ground(double ahead, double right) {
        return Wielder.onGround(this.boss.level, this.boss.place(ahead, right, 0.0D));
    }

    /** The bright sheets behind the axes, once from this moment on. */
    private void cuts(int tick, double from, double lasts, double life, String... sides) {
        if (isAt(tick, from)) {
            for (String side : sides) {
                this.trail(side + "_inner", side + "_edge", lasts, life, FireColors.FIRE);
            }
        }
    }

    private void steps(int tick, double when, String side, double strong) {
        if (isAt(tick, when)) {
            this.dust(this.below(side + "_toes"), strong);
        }
    }

    /** The heads of her axes stand in flames while she gathers her strength. */
    private void burns(int tick, double from, double until, double height) {
        if (isAt(tick, from)) {
            double life = (until - from) * 20.0D;
            int move = this.boss.getMoveStart();
            for (String side : SIDES) {
                int shift = Shapes.random().nextInt(100);
                RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
                    if (!this.boss.isRemoved() && this.boss.getMoveStart() == move) { // not when she dies meanwhile
                        double strong = Curves.smooth(age / 4.0D) * Curves.smooth((1.0D - part) * 5.0D);
                        double high = height * (0.85D + 0.3D * FireColors.noise(canvas.now() * 0.7D, shift)) * (0.3D + 0.7D * strong);
                        canvas.flame(this.at(side + "_fire").subtract(0.0D, height * 0.25D, 0.0D), 0.5D * (0.5D + 0.5D * strong), high, 0.95D * strong, shift);
                    }
                });
            }
        }
        if (isBetween(tick, from, until)) {
            for (String side : SIDES) {
                if (some() < 0.7D) {
                    this.rises(this.at(side + "_fire"), 0.04D);
                }
            }
        }
    }

    /** An ember that rises from there. */
    private void rises(Vec3 place, double up) {
        ember(place, new Vec3(both() * 0.02D, up * (1.0D + some()), both() * 0.02D), 9.0D + 9.0D * some(), 0.03D + 0.035D * some());
    }

    /** A piece of her that comes off, glows for a moment and drifts away. */
    private void flake(Vec3 place, double up) {
        BladesFire.spark(BladesFire.now(), place, new Vec3(both() * 0.02D, up, both() * 0.02D), 12.0D + 12.0D * some(), 0.003D, 0.025D + 0.035D * some());
    }

    private void smoke(Vec3 place, int count, boolean thick) {
        for (int i = 0; i < count; i++) {
            FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), place.add(both() * 0.35D, 0.3D * some(), both() * 0.35D), new Vec3(both() * 0.03D, 0.04D + 0.04D * some(), both() * 0.03D), (thick ? 1.9F : 1.1F));
        }
    }

    private void dust(Vec3 place, double strong) {
        puffs(place, (int) Math.round(9.0D * strong), 0.15D * Math.sqrt(strong));
        Shapes.stones(place, (int) Math.round(7.0D * strong), 0.07D * Math.sqrt(strong));
    }

    /**
     * An axe hits the ground: light, a crown of sparks, small stones, dust, and the picture trembles.
     *
     * @param strong 1 for a hammer
     */
    private void hitGround(Vec3 ground, double strong, double shake) {
        RunicEffects.shake(ground, strong * shake);
        flare(ground.add(0.0D, 0.25D, 0.0D), 0.65D * strong, HOT, 2.5D, 1.0D);
        flare(ground.add(0.0D, 0.4D, 0.0D), 1.8D * strong, FIRE, 3.5D, 0.85D);
        lights(ground, 3.0D * strong, FIRE, 6.0D, 0.7D);
        crown(ground.add(0.0D, 0.05D, 0.0D), Tone.FIRE, (int) Math.round(24.0D * strong), 2.0D * strong, 0.75D, 0.3D, 0.036D, 0.8D * strong, 8.0D);
        rubble(ground, (int) Math.round(9.0D * strong), 0.2D, 0.36D, 0.15D);
        this.dust(ground, strong);
    }

    /** Little stones out of the ground there. */
    static void rubble(Vec3 place, int count, double size, double up, double out) {
        pieces(place, count, size, up, out, Shapes.earthAt(place));
    }

    private static void pieces(Vec3 place, int count, double size, double up, double out, ResourceLocation block) {
        for (int i = 0; i < Math.max(1, many(count * 0.5D)); i++) {
            Vec3 way = around(some() * Mth.TWO_PI);
            Vec3 speed = way.scale(out * (0.4D + some())).add(0.0D, up * 0.55D * (0.6D + 0.6D * some()), 0.0D);
            Vec3 start = place.add(way.scale(0.6D * some())).add(0.0D, 0.05D, 0.0D);
            double seed = some();
            double large = size * 0.5D * (0.5D + 0.9D * some());
            RunicEffects.solid(STONES_LAST, some() * 1.2D, (canvas, age, part) -> {
                double high = Math.max(place.y + large * 0.3D, start.y + speed.y * age - 0.0275D * age * age);
                Shapes.lump(canvas, new Vec3(start.x + speed.x * age, high, start.z + speed.z * age), large * (part > 0.85D ? (1.0D - part) / 0.15D : 1.0D), age, seed, block);
            });
        }
    }

    /** A clear ring that runs outwards over the ground. */
    private static void ring(Vec3 middle, double from, double to, double life, double width, double strong) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double radius = Mth.lerp(1.0D - Math.pow(1.0D - part, 1.8D), from, to);
            Vec3[] points = new Vec3[45]; // a little more than once around, because a ribbon fades at both ends
            for (int i = 0; i < points.length; i++) {
                points[i] = canvas.ground(middle.add(around(i / 40.0D * Mth.TWO_PI).scale(radius)), middle.y).add(0.0D, 0.05D, 0.0D);
            }
            double shown = strong * Math.pow(1.0D - part, 0.8D);
            canvas.ribbon(points, width, FIRE, 0.45D * shown, false);
            canvas.ribbon(points, width * 0.35D, HOT, shown, false);
        });
    }

    /** Sparks on whoever a blow has just hurt. The client is told that somebody was hurt, not by what, so it looks around right after the blow. */
    private void struck(BossMove move, int tick) {
        if (move.hitsAt(tick)) {
            this.struck.clear();
        }
        boolean lately = false;
        for (int ago = 0; ago <= STRUCK; ago++) {
            lately |= move.hitsAt(tick - ago);
        }
        if (!lately || move == HatefulMoves.WAVE) {
            return;
        }
        for (LivingEntity victim : this.boss.level.getEntitiesOfClass(LivingEntity.class, this.boss.getBoundingBox().inflate(STRUCK_REACH), victim -> victim != this.boss)) {
            if (victim.hurtTime >= victim.hurtDuration - 2 && victim.hurtTime > 0 && victim != Minecraft.getInstance().getCameraEntity() && this.struck.add(victim.getId())) {
                Vec3 way = victim.position().subtract(this.boss.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
                Vec3 place = Shapes.middle(victim).subtract(way.scale(victim.getBbWidth() * 0.5D)).add(0.0D, 0.25D, 0.0D);
                flare(place, 0.6D, HOT, 4.0D, 0.8D);
                sparkBall(place, 0.7D, 12, Tone.FIRE, way, 7.0D);
            }
        }
    }
}
