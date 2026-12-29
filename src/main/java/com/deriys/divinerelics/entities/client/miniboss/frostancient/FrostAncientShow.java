package com.deriys.divinerelics.entities.client.miniboss.frostancient;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.frostancient.FrostBeam;
import com.deriys.divinerelics.miniboss.frostancient.IcyGround;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

import static com.deriys.divinerelics.entities.client.miniboss.frostancient.FrostEffects.*;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** What one sees of the Frost Ancient besides his body: cold out of his core, and the snow and stones he loses when he moves. */
@OnlyIn(Dist.CLIENT)
class FrostAncientShow extends BossShow<FrostAncient> {
    private static final List<String> SIDES = List.of("right", "left");
    /** Everything of him that rolls together when he rises and falls apart when he dies. */
    private static final List<String> STONES = List.of("right_leg", "left_leg", "right_shin", "left_shin", "right_foot", "left_foot", "right_slab", "left_slab", "left_ice",
            "right_shoulder", "back_stone", "plate_right_low", "plate_left_up", "hood", "right_forearm", "left_forearm");

    /** A piece of snow: the second at which it breaks up, how wide and deep it is and how high its middle is, in units of the model. */
    private record Snow(double breaks, double wide, double deep, double middle) {
    }

    /** The snow that lies on him as long as he sleeps, on the bones snow_1 to snow_12. */
    private static final Snow[] SNOW_ON_HIM = {new Snow(2.02D, 22, 15, -13), new Snow(2.08D, 24, 15, -20), new Snow(2.1D, 28, 14, -27), new Snow(2.0D, 14, 18, -34),
            new Snow(1.96D, 16, 17, -41.5D), new Snow(1.99D, 15, 17, -49), new Snow(1.96D, 15, 17, -56.5D), new Snow(2.04D, 23, 17, -63.5D),
            new Snow(2.06D, 26, 18, -69.5D), new Snow(1.95D, 29, 12, -77.5D), new Snow(1.97D, 31, 16, -87.5D), new Snow(1.99D, 27, 15, -97)};
    /** The wide band of frost around the beam. */
    private static final double BEAM_WIDTH = 0.46D;
    /** A foot is on the ground when it is so low, and in the air when it is so high. */
    private static final double DOWN = 0.05D;
    private static final double LIFTED = 0.12D;
    /** So many lumps of earth jump up where the shock of his arm runs through the ground. */
    private static final int SHOCK_LUMPS = 9;
    /** The ice on his left shoulder has slipped when it is so far from its place. */
    private static final double SLIPPED = 0.055D;
    /** In these ticks after he is stunned one hears his core beat: every second beat falls on a swell of its light, see {@link FrostGlow}. */
    private static final double BEATS_FROM = 5.5D;
    private static final double BEATS_UNTIL = 120.0D;

    private final FrostGlow glow;
    private final boolean[] lifted = new boolean[2];
    private boolean slipped;
    private int stoneStruck;
    private int coreStruck;
    /** When the beam began that is being drawn. */
    private int drawnBeam = -1;

    FrostAncientShow(FrostAncient boss) {
        super(boss);
        this.glow = new FrostGlow(boss);
        this.stoneStruck = boss.getStoneStruck();
        this.coreStruck = boss.getCoreStruck();
        this.watch("core", "core", 0.0D, 50.0D, -8.0D);
        this.watch("chest", "chest", 0.0D, 50.0D, -8.0D);
        this.watch("ahead", "chest", 0.0D, 50.0D, -40.0D);
        this.watch("right_fist", "right_forearm", 26.7D, 7.0D, 0.0D);
        this.watch("left_fist", "left_forearm", -27.1D, 10.5D, 0.0D);
        this.watch("club", "left_forearm", -27.0D, 30.0D, 0.0D);
        this.watch("club_end", "left_forearm", -27.0D, 11.0D, 0.0D);
        this.watch("hood_front", "hood", 0.0D, 63.0D, -8.0D);
        this.watch("hump_top", "hump", 0.0D, 74.0D, 12.0D);
        this.watch("crack", "hump", 2.0D, 66.0D, 13.0D);
        this.watch("right_sole", "right_foot", 8.5D, 0.0D, -3.0D);
        this.watch("left_sole", "left_foot", -8.5D, 0.0D, -3.0D);
        this.watch("ice", "left_ice", -24.0D, 58.0D, -3.0D);
        this.watch("place_of_ice", "left_shoulder", -24.0D, 58.0D, -3.0D);
        double[][] middles = { // of the stones, in the same order
                {8.5D, 25, 1}, {-8.5D, 25, 1}, {8.5D, 11, 1}, {-8.5D, 11, 1}, {8.5D, 3, 0}, {-8.5D, 3, 0}, {27, 30, 1}, {-27, 30, 1}, {-24, 58, -3},
                {17, 58, 1}, {2, 48, 11}, {10, 43, -6}, {-12, 56, -7}, {0, 62, -6}, {25, 25, 0}, {-25, 25, 0}};
        for (int i = 0; i < STONES.size(); i++) {
            this.watch(STONES.get(i) + "_stone", STONES.get(i), middles[i][0], middles[i][1], middles[i][2]);
        }
        for (int i = 0; i < SNOW_ON_HIM.length; i++) {
            this.watch("snow_" + (i + 1), "snow_" + (i + 1), 0.0D, SNOW_ON_HIM[i].middle, 0.0D);
        }
    }

    double glow() {
        return Math.min(1.0D, this.glow.now());
    }

    // ---------------------------------------------------------------- places and times

    /** Which way his chest points. */
    private Vec3 facing() {
        Vec3 way = this.at("ahead").subtract(this.at("chest"));
        return way.lengthSqr() < 1.0E-4D ? this.boss.forward() : way.normalize();
    }

    private double floor() {
        return this.boss.getY();
    }

    private static boolean at(int tick, double seconds) {
        return tick == BossMove.ticks(seconds);
    }

    private static boolean between(int tick, double from, double to) {
        return tick >= BossMove.ticks(from) && tick <= BossMove.ticks(to);
    }

    /** Cold gathers in his core between two moments, more and more. */
    private void gathers(int tick, double from, double to, int count, double far) {
        if (between(tick, from, to)) {
            double part = (tick / 20.0D - from) / (to - from);
            gather(this.at("core"), Tone.FROST, Mth.ceil(count * (0.4D + 0.6D * part)), far);
        }
    }

    private void crumbsFrom(String place, int count, double strong) {
        crumbs(this.at(place), this.floor(), count, strong);
    }

    private void steam(int count, double speed) {
        puffs(this.at("core"), count, speed);
    }

    // ---------------------------------------------------------------- whatever he does

    @Override
    protected void always() {
        if (this.boss.getCoreStruck() != this.coreStruck) {
            this.coreStruck = this.boss.getCoreStruck();
            Vec3 core = this.at("core");
            strike(core, 1.0D);
            pieces(core, this.floor(), 4, 0.17D, 0.2D, 0.16D, 0.2D, Canvas.ICE);
            RunicEffects.sound(core, SoundEvents.GLASS_BREAK, 0.8D, 0.8D);
        }
        if (this.boss.getStoneStruck() != this.stoneStruck) {
            this.stoneStruck = this.boss.getStoneStruck();
            this.chips();
        }
        if (this.boss.getMove() == null) {
            this.step(0, this.at("right_sole"));
            this.step(1, this.at("left_sole"));
            this.slip();
        }
    }

    /** While he is stunned, his open core beats. */
    @Override
    protected String loop() {
        double tick = this.boss.getMoveTick(0.0F);
        return this.boss.isDoing(BossMove.STAGGER) ? tick >= BEATS_FROM && tick < BEATS_UNTIL ? "core_loop" : null : super.loop();
    }

    /** A blow met stone: nothing but a few splinters and dust, on the side of whoever is closest. */
    private void chips() {
        Player player = this.boss.level.getNearestPlayer(this.boss, 32.0D);
        Vec3 way = player == null ? this.boss.forward() : player.position().subtract(this.boss.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        Vec3 place = this.boss.position().add(way.scale(1.15D)).add(0.0D, 1.5D + 0.8D * some(), 0.0D);
        pieces(place, this.floor(), 4, 0.11D, 0.14D, 0.1D, 0.3D, SLATE);
        puffs(place, 2, 0.05D);
    }

    /** One of his feet comes down, in time with the animation. */
    private void step(int side, Vec3 sole) {
        double high = sole.y - this.floor();
        if (high > LIFTED) {
            this.lifted[side] = true;
        } else if (this.lifted[side] && high < DOWN) {
            this.lifted[side] = false;
            Vec3 ground = new Vec3(sole.x, this.floor() + 0.02D, sole.z);
            puffs(ground, 6, 0.12D);
            lumps(ground, 3, 0.13D, 0.14D, 0.07D, 0.5D, earthAt(ground));
            RunicEffects.shake(ground, 0.16D);
            if (!this.stepSounds(ground)) {
                RunicEffects.sound(ground, SoundEvents.RAVAGER_STEP, 0.7D, 0.5D);
                RunicEffects.sound(ground, SoundEvents.DEEPSLATE_STEP, 0.8D, 0.5D);
            }
        }
    }

    /** While he stands, the ice on his left shoulder slips now and then and settles, and some snow runs off. */
    private void slip() {
        boolean out = this.at("ice").distanceTo(this.at("place_of_ice")) > SLIPPED;
        if (out && !this.slipped) {
            this.crumbsFrom("ice", 6, 1.0D);
            sparkBall(this.at("ice"), 0.25D, 4, Tone.FROST, new Vec3(0.0D, -0.2D, 0.0D), 5.0D);
        }
        this.slipped = out;
    }

    // ---------------------------------------------------------------- his moves

    @Override
    protected void show(BossMove move, int tick) {
        if (move == FrostAncientMoves.CORE_BURST) {
            this.coreBurst(tick);
        } else if (move == FrostAncientMoves.BEAM) {
            this.beam(tick);
        } else if (move == FrostAncientMoves.ICE_MISSILES) {
            this.iceMissiles(tick);
        } else if (move == FrostAncientMoves.ARM_SMASH) {
            this.armSmash(tick);
        } else if (move == FrostAncientMoves.STAGGER) {
            this.stagger(tick);
        } else if (move == FrostAncientMoves.INTRO) {
            this.rise(tick);
        } else if (move.getName().equals(BossMove.DEATH)) {
            this.die(tick);
        }
    }

    private void coreBurst(int tick) {
        this.gathers(tick, 0.12D, 0.5D, 4, 1.5D);
        if (at(tick, 0.74D)) {
            SIDES.forEach(side -> slam(this.below(side + "_fist"), 0.7D));
        } else if (at(tick, 0.81D)) {
            Vec3 middle = this.boss.place(FrostAncient.BURST_AHEAD, 0.0D, 0.0D);
            coldBurst(middle, 0.9D, 1.5D, IcyGround.OF_BURST, 9, 1.5D);
            lights(middle, 6.0D, COLD, 9.0D, 0.5D);
        } else if (at(tick, 1.0D)) {
            this.crumbsFrom("hood_front", 6, 1.2D);
        } else if (at(tick, 1.2D)) {
            this.steam(4, 0.08D);
        }
    }

    private void armSmash(int tick) {
        if (at(tick, 0.55D)) {
            this.trail("club", "club_end", 3.0D, 3.0D, FireColors.FROST);
        } else if (at(tick, 0.67D)) {
            Vec3 ground = this.below("left_fist");
            slam(ground, 1.25D);
            lumps(ground, 6, 0.22D, 0.3D, 0.12D, 0.6D, SLATE);
            ring(ground, 0.4D, FrostAncient.SHOCK_RADIUS, 6.0D, 0.3D); // the shock runs through the ground, as far as it hurts
            for (int i = 0; i < SHOCK_LUMPS; i++) {
                Vec3 there = ground.add(around((i + some() * 0.6D) / SHOCK_LUMPS * Mth.TWO_PI).scale(FrostAncient.SHOCK_RADIUS * (0.4D + 0.55D * some())));
                lumps(there, 1, 0.16D, 0.24D, 0.06D, 0.3D, earthAt(there));
                puffs(there, 1, 0.11D);
            }
        } else if (at(tick, 0.72D)) {
            thud(this.below("right_fist"), 0.7D);
        } else if (at(tick, 0.95D)) {
            Vec3 core = this.at("core"); // the blow before could be blocked, what comes now cannot
            this.boss.level.addParticle(DRParticles.THOR_WARNING.get(), true, core.x, core.y, core.z, 0.0D, 0.0D, 0.0D);
        } else if (at(tick, 1.53D)) {
            Vec3 middle = this.boss.place(FrostAncient.SMASH_BURST_AHEAD, 0.0D, 0.0D);
            coldBurst(middle, 0.8D, 1.3D, IcyGround.OF_SMASH, 7, 1.3D);
            lights(middle, 5.0D, COLD, 9.0D, 0.5D);
        } else if (at(tick, 1.72D)) {
            this.crumbsFrom("hood_front", 6, 1.2D);
        } else if (at(tick, 1.95D)) {
            this.steam(4, 0.08D);
        }
        this.gathers(tick, 0.95D, 1.5D, 4, 1.6D);
    }

    private void iceMissiles(int tick) {
        if (at(tick, 0.17D)) {
            warn(this.at("core"), this.facing());
        }
        this.gathers(tick, 0.2D, 0.68D, 4, 1.4D);
        for (int shot = 0; shot < 2; shot++) {
            if (tick == FrostAncientMoves.ICE_MISSILES.getHit(shot)) {
                flare(this.at("core"), 1.7D, COLD, 3.0D, 0.9D);
                sparkBall(this.at("core"), 0.8D, 8, Tone.FROST, this.facing(), 6.0D);
                RunicEffects.shake(this.at("core"), 0.2D);
                RunicEffects.sound(this.at("core"), SoundEvents.SNOWBALL_THROW, 1.5D, 0.4D);
            }
        }
        if (at(tick, 1.4D)) {
            this.steam(4, 0.08D);
        }
    }

    // ---------------------------------------------------------------- the beam

    private void beam(int tick) {
        this.gathers(tick, 0.3D, 0.76D, 3, 1.7D);
        this.gathers(tick, 1.05D, 1.8D, 3, 1.3D);
        if (at(tick, 0.73D)) {
            warn(this.at("core"), this.facing());
        } else if (at(tick, 0.8D)) {
            flare(this.at("core"), 2.2D, COLD, 5.0D, 0.9D);
            sparkBall(this.at("core"), 1.5D, 18, Tone.FROST, this.facing(), 9.0D);
            RunicEffects.shake(this.at("core"), 0.4D);
            SIDES.forEach(side -> this.crumbsFrom(side + "_fist", 4, 1.0D));
        } else if (tick == FrostBeam.BEGINS) {
            flare(this.at("core"), 2.4D, COLD, 4.0D, 0.9D);
            RunicEffects.shake(this.at("core"), 0.5D);
        } else if (at(tick, 2.84D)) {
            this.steam(5, 0.09D);
        } else if (at(tick, 2.95D)) {
            this.crumbsFrom("hood_front", 5, 1.1D);
        }
        if (tick >= FrostBeam.BEGINS && tick <= FrostBeam.ENDS) {
            if (this.drawnBeam != this.boss.getMoveStart()) { // also for somebody who only sees him now
                this.drawnBeam = this.boss.getMoveStart();
                this.drawBeam();
            }
            this.beamMeets(tick);
        }
    }

    /** Drawn after him because it comes out of his chest. It ends at once when something throws him out of it. */
    private void drawBeam() {
        double seed = this.boss.getId() % 50;
        RunicEffects.light(FrostBeam.ENDS - FrostBeam.BEGINS + 3.0D, 0.0D, (canvas, age, part) -> {
            double tick = this.boss.getMoveTick(canvas.partialTick);
            if (this.boss.getMove() != FrostAncientMoves.BEAM || tick > FrostBeam.ENDS + 0.5D || this.boss.isRemoved()) {
                return;
            }
            // Not where his chest was drawn last: he may be outside the picture, and his beam in it.
            float yaw = Mth.rotLerp(canvas.partialTick, this.boss.yBodyRotO, this.boss.yBodyRot);
            Vec3 from = FrostBeam.from(this.boss.getPosition(canvas.partialTick), yaw, tick);
            Vec3 to = from.lerp(FrostBeam.end(this.boss.level, this.boss, from, FrostBeam.way(yaw, tick, this.boss.getBeamTilt())), Curves.smooth(age / 3.0D));
            Vec3 middle = from.lerp(to, 0.5D);
            // It must not fill the picture of whoever stands in it.
            double near = canvas.view.eye.distanceTo(nearest(from, to, canvas.view.eye));
            double power = Mth.lerp(Curves.smooth((near - 0.3D) / 0.9D), 0.35D, 1.0D);
            canvas.band(new Vec3[]{from, middle, to}, along -> BEAM_WIDTH, along -> power, seed, FireColors.FROST, 14.0D);
            frostBeam(canvas, from, to, false);
            frostBeamLight(canvas, from, to, false);
        });
    }

    /** The point of a line that is closest to a place. */
    private static Vec3 nearest(Vec3 from, Vec3 to, Vec3 place) {
        Vec3 way = to.subtract(from);
        return from.add(way.scale(Mth.clamp(place.subtract(from).dot(way) / Math.max(1.0E-6D, way.lengthSqr()), 0.0D, 1.0D)));
    }

    /** What it does where it ends, and to whoever is in it. */
    private void beamMeets(int tick) {
        Vec3 from = FrostBeam.from(this.boss.position(), this.boss.yBodyRot, tick);
        Vec3 way = FrostBeam.way(this.boss.yBodyRot, tick, this.boss.getBeamTilt());
        Vec3 to = FrostBeam.end(this.boss.level, this.boss, from, way);
        Vec3 ground = onGround(to);
        boolean low = to.y - ground.y < 0.4D;
        dash(to, new Vec3(both() * 0.16D, 0.12D + 0.14D * some(), both() * 0.16D), Tone.FROST.color(tick), 8.0D, 0.02D, 1.5D);
        if (tick % 2 == 0) {
            shard(to, new Vec3(both() * 0.14D, 0.14D + 0.14D * some(), both() * 0.14D));
            mist(to, new Vec3(both() * 0.1D, 0.03D, both() * 0.1D), 0.35D);
            if (low) {
                puffs(ground, 2, 0.13D);
            }
            AABB room = new AABB(from, to).inflate(1.0D);
            for (LivingEntity met : this.boss.level.getEntitiesOfClass(LivingEntity.class, room, met -> met != this.boss && met.getBoundingBox().inflate(0.2D).clip(from, to).isPresent())) {
                Vec3 place = met.getBoundingBox().inflate(0.2D).clip(from, to).orElse(to);
                sparkBall(place, 0.6D, 9, Tone.FROST, way.scale(-1.0D), 6.0D);
                shard(place, any(0.12D));
            }
        }
        if (FrostBeam.laysIceAt(tick)) {
            freezeGround(to, IcyGround.OF_BEAM);
        }
        if (tick % 5 == 0) {
            RunicEffects.sound(from, SoundEvents.POWDER_SNOW_PLACE, 1.4D, 1.3D);
            RunicEffects.sound(to, SoundEvents.GLASS_BREAK, 0.35D, 1.5D);
        }
    }

    // ---------------------------------------------------------------- staggered, born, dead

    private void stagger(int tick) {
        if (tick == 0) {
            strike(this.at("core"), 1.1D);
            pieces(this.at("core"), this.floor(), 6, 0.2D, 0.2D, 0.16D, 0.3D, Canvas.ICE);
            RunicEffects.shake(this.at("core"), 0.4D);
        } else if (at(tick, 0.36D)) {
            SIDES.forEach(side -> thud(this.below(side + "_fist"), 1.0D));
            RunicEffects.shake(this.boss.position(), 0.5D);
            this.crumbsFrom("hood_front", 8, 1.3D);
        } else if (at(tick, 5.75D)) {
            this.crumbsFrom("hood_front", 5, 1.0D);
        }
        for (double trickles : new double[]{1.1D, 1.9D, 2.6D, 3.5D, 4.3D, 5.1D}) {
            if (at(tick, trickles)) {
                pieces(this.at("core"), this.floor(), 2, 0.12D, 0.04D, 0.04D, 0.5D, Canvas.ICE);
                sparkBall(this.at("core"), 0.6D, 5, Tone.FROST, new Vec3(0.0D, -0.2D, 0.0D), 7.0D);
            }
        }
        if (between(tick, 0.5D, 5.5D) && tick % 3 == 0 && some() < 0.5D) {
            this.steam(1, 0.10D);
        }
    }

    /** A snowed-in heap is struck, lies still, lifts from the middle, loses its snow, and its core bursts open. */
    private void rise(int tick) {
        double floor = this.floor();
        if (tick == 0) {
            strike(this.at("crack"), 0.55D);
            this.crumbsFrom("crack", 7, 1.2D);
        }
        if (at(tick, 0.35D) || at(tick, 0.7D) || at(tick, 1.15D)) {
            this.crumbsFrom("hump_top", 3, 0.8D);
        }
        if (at(tick, 1.66D)) {
            RunicEffects.shake(this.boss.position(), 0.3D);
            for (int i = 0; i < 3; i++) {
                this.crumbsFrom("chest", 6, 1.3D);
            }
        }
        this.snowBreaks(tick);
        if (at(tick, 1.95D)) {
            SIDES.forEach(side -> thud(this.below(side + "_fist"), 0.7D));
            this.crumbsFrom("hump_top", 12, 1.4D);
        }
        if (between(tick, 1.7D, 2.7D)) { // the stones drag their snow along
            for (int i = 0; i < 9; i++) {
                Vec3 stone = this.at(STONES.get(i) + "_stone");
                if (stone.y - floor < 0.9D && some() < 0.22D) {
                    puffs(new Vec3(stone.x, floor, stone.z), 1, 0.09D);
                }
            }
        }
        double[] inPlace = {2.05D, 2.12D, 2.2D, 2.26D, 2.3D, 2.38D, 2.62D, 2.74D, 3.02D};
        for (int i = 0; i < inPlace.length; i++) {
            if (at(tick, inPlace[i])) {
                Vec3 stone = this.at(STONES.get(i) + "_stone");
                sparkBall(stone, 0.35D, 5, Tone.FROST, new Vec3(0.0D, 0.2D, 0.0D), 6.0D);
                crumbs(stone, floor, 2, 1.0D);
                RunicEffects.sound(stone, SoundEvents.DEEPSLATE_PLACE, 0.9D, 0.5D);
            }
        }
        if (at(tick, 2.36D)) {
            this.crumbsFrom("right_shoulder_stone", 5, 1.2D);
        }
        this.gathers(tick, 2.45D, 2.86D, 3, 1.6D);
        if (tick == FrostAncientMoves.CORE_OPENS) {
            Vec3 core = this.at("core");
            Vec3 ground = this.boss.place(FrostAncient.RISING_AHEAD, 0.0D, 0.0D);
            flare(core, 2.6D, COLD, 4.0D, 0.9D);
            sparkBall(core, 1.7D, 20, Tone.FROST, this.facing(), 9.0D);
            RunicEffects.shake(core, 0.7D);
            freezeGround(ground, IcyGround.OF_RISING);
            ring(ground, 0.6D, 6.0D, 14.0D, 0.2D);
            shout(core.add(this.facing().scale(0.5D)), this.facing(), 1.3D);
            this.crumbsFrom("hood_front", 15, 1.2D);
            RunicEffects.sound(core, SoundEvents.GLASS_BREAK, 1.2D, 0.5D);
        }
    }

    /** The snow on him runs off while it slides, lands and breaks into lumps. */
    private void snowBreaks(int tick) {
        for (int i = 0; i < SNOW_ON_HIM.length; i++) {
            Snow snow = SNOW_ON_HIM[i];
            Vec3 place = this.at("snow_" + (i + 1));
            double wide = Math.max(snow.wide, snow.deep) / 32.0D;
            if (at(tick, snow.breaks - 0.05D)) { // a moment before it is gone, or one could not see where it was
                Vec3 low = new Vec3(place.x, Math.max(place.y, this.floor() + 0.15D), place.z);
                pieces(low, this.floor(), (int) Math.round(3.0D * snow.wide * snow.deep / 130.0D) + 3, 0.30D, 0.13D, 0.10D, wide, SNOW);
                puffs(low, 3, 0.16D);
            } else if (between(tick, 1.68D, snow.breaks - 0.1D) && some() < 0.6D) {
                pieces(place, this.floor(), 1, 0.12D, 0.05D, 0.05D, wide, SNOW);
            }
        }
    }

    /** He falls over backwards, his light goes out, and his stones let go. */
    private void die(int tick) {
        if (tick == 0) {
            strike(this.at("core"), 1.0D);
        } else if (at(tick, 0.52D)) {
            Vec3 ground = this.below("back_stone_stone");
            dust(ground, 2.4D);
            lumps(ground, 9, 0.26D, 0.30D, 0.16D, 0.8D, SNOW);
            lumps(ground, 5, 0.22D, 0.30D, 0.12D, 0.6D, earthAt(ground));
            RunicEffects.shake(ground, 0.9D);
            RunicEffects.sound(ground, SoundEvents.GENERIC_EXPLODE, 0.7D, 0.6D);
        } else if (at(tick, 1.05D)) {
            SIDES.forEach(side -> thud(this.below(side + "_fist"), 1.1D));
            RunicEffects.shake(this.boss.position(), 0.35D);
        } else if (at(tick, 1.28D)) {
            flare(this.at("core"), 1.6D, COLD, 6.0D, 0.7D);
            sparkBall(this.at("core"), 0.9D, 9, Tone.FROST, new Vec3(0.0D, 0.6D, 0.0D), 10.0D);
        } else if (at(tick, 1.6D)) {
            this.steam(6, 0.10D);
        }
        double[] letsGo = {2.16D, 2.26D, -1.0D, -1.0D, 2.1D, 2.2D, -1.0D, -1.0D, 1.6D, -1.0D, -1.0D, 1.78D, 1.94D, 2.0D, 2.0D, 2.1D};
        for (int i = 0; i < letsGo.length; i++) {
            if (at(tick, letsGo[i])) {
                Vec3 ground = this.below(STONES.get(i) + "_stone");
                puffs(ground, 4, 0.13D);
                lumps(ground, 2, 0.14D, 0.12D, 0.08D, 0.5D, SNOW);
                RunicEffects.sound(ground, SoundEvents.DEEPSLATE_HIT, 0.8D, 0.5D);
            }
        }
        if (between(tick, 2.5D, 4.6D)) { // his stones dissolve
            for (int i = 0; i < 3; i++) {
                this.flakes(STONES.get(random().nextInt(STONES.size())) + "_stone", 1, 0.4D, Tone.FROST, Canvas.ICE);
            }
        }
        if (between(tick, 1.4D, 3.0D) && tick % 2 == 0 && some() < 0.35D) {
            flake(this.at("core").add(any(0.45D)), new Vec3(both() * 0.01D, 0.03D, both() * 0.01D));
        }
    }
}
