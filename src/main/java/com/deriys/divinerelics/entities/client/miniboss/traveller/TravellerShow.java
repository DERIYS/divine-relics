package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.traveller.PlantedSword;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.miniboss.traveller.SwordLight.BRIGHT;
import static com.deriys.divinerelics.entities.client.miniboss.traveller.SwordLight.CYAN;
import static com.deriys.divinerelics.entities.client.miniboss.traveller.SwordLight.SEIDR;
import static com.deriys.divinerelics.entities.client.runic.Shapes.any;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.many;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/** What one sees of the Traveller besides his body: when which of his effects happens, as in the demo his owner has approved. */
@OnlyIn(Dist.CLIENT)
class TravellerShow extends BossShow<Traveller> {
    /** What his armour looks like when it flies off in pieces. */
    private static final ResourceLocation PLATE = new ResourceLocation("block/oxidized_copper");
    private static final ResourceLocation SHRED = new ResourceLocation("block/black_concrete");
    /** Whoever was hurt less than so many ticks ago is not shown as struck again. */
    private static final int STRUCK_AGAIN = 8;
    /** How old everybody was when they were shown as struck, by whichever of his kind. */
    private static final Map<LivingEntity, Integer> STRUCK_AT = new WeakHashMap<>();
    /** The point of his sword never comes farther than this in a tick. If it seems to, he has only just come into sight. */
    private static final double FASTEST = 5.0D;

    /** Where the point of his sword was a tick ago, and how far it has come since. */
    private Vec3 lastTip = Vec3.ZERO;
    private Vec3 tipWay = Vec3.ZERO;
    private final boolean[] footLifted = new boolean[2];

    TravellerShow(Traveller boss) {
        super(boss);
        // The sword lies along z in his right hand, its point 46 units ahead of the fist.
        this.watch("tip", "sword", 12.5D, 29.0D, -46.0D);
        this.watch("blade", "sword", 12.5D, 29.0D, -26.0D);
        this.watch("guard", "sword", 12.5D, 29.0D, -8.0D);
        this.watch("pommel", "sword", 12.5D, 29.0D, 8.0D);
        this.watch("right_foot", "right_foot", 4.5D, 0.0D, 0.0D);
        this.watch("left_foot", "left_foot", -4.5D, 0.0D, 0.0D);
        this.watch("right_knee", "right_knee", 4.5D, 18.5D, 0.0D);
        this.watch("right_shin", "right_shin", 4.5D, 12.0D, 0.0D);
        this.watch("left_shin", "left_shin", -4.5D, 12.0D, 0.0D);
        this.watch("left_hand", "left_hand", -12.5D, 29.0D, 0.0D);
        this.watch("right_forearm", "right_forearm", 12.5D, 40.0D, 0.0D);
        this.watch("left_forearm", "left_forearm", -12.5D, 40.0D, 0.0D);
        this.watch("left_shoulder", "left_shoulder", -14.0D, 51.0D, -3.0D);
        this.watch("hips", "body", 0.0D, 36.0D, 0.0D);
        this.watch("chest", "chest", 0.0D, 48.0D, -6.0D);
        this.watch("collar", "chest", 0.0D, 54.0D, -7.0D);
        this.watch("head", "head", 0.0D, 63.0D, -3.0D);
        this.watch("plume", "head", 0.0D, 72.0D, 3.0D);
    }

    // ---------------------------------------------------------------- when

    @Override
    protected void always() {
        Vec3 tip = this.at("tip");
        this.tipWay = tip.distanceTo(this.lastTip) < FASTEST ? tip.subtract(this.lastTip) : Vec3.ZERO;
        this.lastTip = tip;
        this.footfall(0, "right_foot");
        this.footfall(1, "left_foot");
    }

    /** While he walks there is dust whenever a foot comes down. In his attacks the moments are known. */
    private void footfall(int foot, String name) {
        double height = this.at(name).y - this.boss.getY();
        if (height > 0.07D) {
            this.footLifted[foot] = true;
        } else if (height < 0.03D && this.footLifted[foot]) {
            this.footLifted[foot] = false;
            if (this.boss.getMove() == null && this.isNear()) {
                this.dust(this.below(name), 0.28D);
            }
        }
    }

    private boolean isNear() {
        return RunicEffects.isNear(this.boss.position());
    }

    @Override
    protected void show(BossMove move, int tick) {
        if (!this.isNear()) {
            return;
        }
        if (move == TravellerMoves.SWEEP) {
            this.sweep(tick);
        } else if (move == TravellerMoves.SPIN) {
            this.spin(tick);
        } else if (move == TravellerMoves.SLAM) {
            this.slam(tick);
        } else if (move == TravellerMoves.CHARGE) {
            this.charge(tick);
        } else if (move == TravellerMoves.PLANTED) {
            this.planted(tick);
        } else if (move == TravellerMoves.STAGGER) {
            this.stagger(tick);
        } else if (move == TravellerMoves.DEATH) {
            this.death(tick);
        } else {
            this.intro(tick);
        }
    }

    private void sweep(int tick) {
        if (tick >= 20 && tick <= 25 && some() < 0.6D) {
            Shapes.gather(this.at("blade"), SEIDR, 1, 0.7D);
        }
        if (tick >= 28 && tick <= 32) {
            this.scratch(1, 0.03D);
        }
        if (tick >= 29 && tick <= 33) {
            this.showStruck(this.boss.position(), 5.0D);
        }
        switch (tick) {
            case 9 -> this.dust(this.below("left_foot"), 0.5D);
            case 27 -> this.trail("blade", "tip", 6.0D, 5.0D, SwordLight.PALETTE);
            case 28 -> this.dust(this.below("right_foot"), 0.5D);
            case 30 -> Shapes.lights(this.below("tip"), 1.8D, CYAN, 6.0D, 0.45D);
            case 37 -> this.dust(this.below("left_foot"), 0.4D);
            default -> {
            }
        }
    }

    private void spin(int tick) {
        if (tick >= 18 && tick <= 22) { // the point runs over the ground
            for (int i = 0; i < 4; i++) {
                if (some() < 0.7D) {
                    spark(this.below("tip").subtract(this.tipWay.multiply(0.5D * (i % 2), 0.0D, 0.5D * (i % 2))).add(0.0D, 0.03D, 0.0D),
                            new Vec3(0.05D * both(), 0.05D + 0.08D * some(), 0.05D * both()), SwordLight.scratchColor(i), 5.0D + 5.0D * some(), 0.018D, 0.86D, 1.5D, 0.014D);
                }
            }
        }
        if (tick >= 22 && tick <= 30) {
            this.scratch(1, 0.04D);
            if (some() < 0.6D) {
                Shapes.stones(this.below("left_foot"), 2, 0.09D);
            }
        }
        if (tick >= 25 && tick <= 30) {
            this.showStruck(this.boss.position(), 5.0D);
        }
        switch (tick) {
            case 18 -> this.groove(4.5D, 12.0D);
            case 22 -> {
                this.trail("blade", "tip", 8.0D, 5.0D, SwordLight.PALETTE);
                this.dust(this.below("left_foot"), 0.5D);
            }
            case 30 -> this.dust(this.below("right_foot"), 0.6D);
            case 46 -> this.dust(this.below("right_foot"), 0.25D);
            default -> {
            }
        }
    }

    private void slam(int tick) {
        if (tick >= 27 && tick <= 32) {
            this.showStruck(this.below("tip"), 3.0D);
        }
        switch (tick) {
            case 21 -> this.dust(this.below("right_foot"), 0.7D);
            case 25 -> {
                this.dust(this.below("left_foot"), 0.7D);
                this.trail("blade", "tip", 3.0D, 5.0D, SwordLight.PALETTE);
            }
            case 28 -> {
                Vec3 middle = this.below("tip");
                this.intoTheGround(middle, 1.05D, true, 5, 1.1D);
                this.ring(middle, new PlantedSword.Ring(0, 0.3D, 2.3D, 9, 1.8D), 0.10D, 0.7D, 0.0D);
                for (String part : List.of("guard", "blade")) { // the ground splits below the whole blade
                    Vec3 place = this.below(part);
                    this.rubble(place, 2, 0.13D, 0.24D, 0.09D);
                    this.dust(place, 0.35D);
                }
            }
            case 54 -> this.rubble(this.below("tip"), 2, 0.10D, 0.14D, 0.05D);
            case 56 -> this.dust(this.below("right_foot"), 0.35D);
            case 78 -> this.dust(this.below("right_foot"), 0.4D);
            default -> {
            }
        }
    }

    private void charge(int tick) {
        if (tick >= 9 && tick <= 15) {
            Shapes.gather(this.at("tip"), SEIDR, 1, 0.6D);
        }
        if (tick >= 15 && tick <= 34) {
            this.showStruck(this.below("tip"), 3.0D);
        }
        if (tick >= 16 && tick <= 32 && !this.boss.horizontalCollision) { // a wall has stopped him
            this.scratch(2, 0.05D);
            this.plough(tick);
        }
        switch (tick) {
            case 6 -> this.dust(this.below("left_foot"), 0.4D);
            case 16 -> { // he shoots off
                Vec3 foot = this.below("right_foot");
                Shapes.flare(foot.add(0.0D, 0.35D, 0.0D), 1.3D, CYAN, 4.0D, 0.8D);
                Shapes.lights(foot, 2.4D, CYAN, 6.0D, 0.55D);
                Shapes.crown(foot.add(0.0D, 0.05D, 0.0D), SEIDR, 18, 1.5D, 0.6D, 0.25D, 0.03D, 0.6D, 8.0D);
                this.dust(foot, 1.7D);
                this.rubble(foot, 6, 0.14D, 0.26D, 0.12D);
                RunicEffects.shake(foot, 0.6D);
            }
            case 17 -> RunicEffects.light(6.0D, 0.0D, (canvas, age, part) -> SwordLight.wings(canvas, canvas.ground(this.at("tip"), this.boss.getY()), this.ahead(), age, part));
            case 18 -> this.trail("blade", "tip", 6.0D, 4.0D, SwordLight.PALETTE);
            case 22 -> Shapes.windRing(this.at("tip"), this.ahead(), 0.15D, 1.1D, 7.0D, 0.0D, CYAN);
            case 29 -> {
                this.dust(this.below("left_foot"), 1.0D);
                this.rubble(this.below("left_foot"), 3, 0.13D, 0.18D, 0.08D);
            }
            case 64 -> this.dust(this.below("right_foot"), 0.35D);
            case 82 -> this.dust(this.below("right_foot"), 0.4D);
            default -> {
            }
        }
    }

    private void planted(int tick) {
        if (tick >= 23 && tick <= 48 && some() < 0.4D) { // light seeps out of the ground
            spark(this.below("tip").add(0.25D * both(), 0.05D, 0.25D * both()), new Vec3(0.01D * both(), 0.03D + 0.03D * some(), 0.01D * both()), CYAN, 8.0D + 6.0D * some(), 0.0D, 0.86D, 1.5D, 0.013D);
        }
        if (tick >= PlantedSword.BURST.start() && tick <= PlantedSword.BURST.start() + PlantedSword.BURST.lasts() + 2) {
            this.showStruck(this.boss.position(), PlantedSword.BURST.far() + 2.0D);
        }
        Vec3 sword = this.boss.place(PlantedSword.AHEAD, 0.0D, 0.0D);
        for (PlantedSword.Ring ring : PlantedSword.CREEPING) {
            if (tick == ring.start()) {
                double seed = 90.0D * some();
                this.whileItLasts(ring.lasts(), 0.0D, (canvas, age, part) -> SwordLight.jaggedRing(canvas, sword, ring.radius(age), seed, 1.0D - part * part));
            }
        }
        if (tick == PlantedSword.CREEPING.get(0).start()) {
            this.intoTheGround(sword, 0.55D, false, 3, 1.0D);
            Shapes.flare(this.at("blade"), 0.8D, CYAN, 4.0D, 0.7D);
        } else if (tick == PlantedSword.BURST.start()) {
            this.intoTheGround(sword, 1.0D, true, 5, 1.2D);
            this.ring(sword, PlantedSword.BURST, 0.18D, 1.0D, 0.0D);
            this.ring(sword, new PlantedSword.Ring(0, 0.3D, 4.2D, 10, 1.8D), 0.09D, 0.6D, 2.0D);
        } else if (tick == 70) { // out again
            this.rubble(this.below("tip"), 3, 0.12D, 0.2D, 0.06D);
            Shapes.sparkBall(this.below("tip"), 0.45D, 6, SEIDR, new Vec3(0.0D, 0.6D, 0.0D), 6.0D);
        } else if (tick == 90) {
            this.dust(this.below("right_foot"), 0.45D);
        }
    }

    private void stagger(int tick) {
        if (tick >= 9 && tick <= 11) {
            this.scratch(2, 0.05D);
        }
        if (tick >= 12 && tick <= 40 && some() < 0.10D) {
            this.flakes("left_shoulder", 1, 0.2D);
        }
        switch (tick) {
            case 0 -> {
                if (this.boss.getBroken() < 2) {
                    this.breaksOff("left_shoulder", 5);
                    this.breaksOff("left_forearm", 3);
                } else {
                    this.breaksOff("collar", 6);
                    this.breaksOff("plume", 1);
                }
            }
            case 11 -> {
                Shapes.sparkBall(this.below("tip"), 0.5D, 8, SEIDR, new Vec3(0.0D, 0.7D, 0.0D), 7.0D);
                this.dust(this.below("tip"), 0.45D);
                this.dust(this.below("right_knee"), 0.7D);
                RunicEffects.shake(this.boss.position(), 0.35D);
            }
            case 52 -> this.rubble(this.below("tip"), 2, 0.10D, 0.15D, 0.05D);
            case 69 -> this.dust(this.below("right_foot"), 0.45D);
            default -> {
            }
        }
    }

    private void intro(int tick) {
        if (tick >= 1 && tick <= 33 && some() < 0.35D) { // his hand strokes along the blade
            spark(this.at("left_hand"), new Vec3(0.012D * both(), 0.015D + 0.015D * some(), 0.012D * both()), CYAN, 7.0D + 5.0D * some(), 0.0D, 0.86D, 1.5D, 0.011D);
        }
        if (tick >= 50 && tick <= 66 || tick >= 92 && tick <= 102) {
            this.scratch(1, 0.03D);
        }
        if (tick >= 70 && tick <= 85) { // light runs up along the edges
            Vec3 place = this.at("guard").lerp(this.at("tip"), (tick - 70) / 15.0D);
            Shapes.flare(place, 0.34D, CYAN, 4.0D, 0.55D);
            if (some() < 0.6D) {
                spark(place, new Vec3(0.02D * both(), 0.03D + 0.03D * some(), 0.02D * both()), CYAN, 6.0D + 5.0D * some(), 0.0D, 0.86D, 1.5D, 0.014D);
            }
        }
        switch (tick) {
            case 60, 125 -> this.dust(this.below("right_foot"), 0.45D);
            case 68, 131 -> this.dust(this.below("left_foot"), 0.35D);
            case 70 -> this.dust(this.below("tip"), 0.3D);
            case 103 -> { // the point comes off the ground
                this.rubble(this.below("tip"), 4, 0.12D, 0.24D, 0.08D);
                Shapes.sparkBall(this.at("tip"), 0.6D, 9, SEIDR, new Vec3(0.0D, 0.6D, 0.0D), 7.0D);
            }
            case 134 -> { // the sword falls on his shoulder, his knees give
                this.dust(this.below("right_foot"), 0.4D);
                this.dust(this.below("left_foot"), 0.4D);
            }
            default -> {
            }
        }
    }

    private void death(int tick) {
        if (tick >= 1 && tick <= 15) {
            this.flakes("head", 2, 0.28D);
        }
        if (tick >= 3 && tick <= 25) {
            this.flakes("chest", 2, 0.42D);
        }
        if (tick >= 8 && tick <= 32) {
            this.flakes("hips", 1, 0.35D);
            if (some() < 0.5D) {
                this.flakes(some() < 0.5D ? "left_forearm" : "right_forearm", 1, 0.25D);
            }
        }
        if (tick >= 20 && tick <= 38) {
            this.flakes(some() < 0.5D ? "right_shin" : "left_shin", 1, 0.3D);
        }
        if (tick >= 33) { // the light of the sword goes out last
            Vec3 place = this.at("pommel").lerp(this.at("tip"), some());
            spark(place, new Vec3(0.012D * both(), 0.02D + 0.03D * some(), 0.012D * both()), SEIDR.color(1 + (some() < 0.4D ? 1 : 0)), 10.0D + 10.0D * some(), -0.0005D, 0.86D, 1.5D, 0.014D);
        }
        if (tick == 0) {
            this.struck(this.at("chest"), 1.0D);
            Shapes.sparkBall(this.at("head"), 0.8D, 14, SEIDR, new Vec3(0.0D, 0.6D, 0.0D), 10.0D);
        } else if (tick == 25) { // it has fallen
            this.dust(this.below("blade"), 0.6D);
            Shapes.sparkBall(this.below("blade").add(0.0D, 0.1D, 0.0D), 0.7D, 9, SEIDR, new Vec3(0.0D, 0.6D, 0.0D), 7.0D);
            RunicEffects.shake(this.boss.position(), 0.25D);
        }
    }

    // ---------------------------------------------------------------- what

    /** Which way he is facing in the picture that is being drawn. */
    private Vec3 ahead() {
        return Vec3.directionFromRotation(0.0F, this.boss.yBodyRot);
    }

    /** Light that goes with him: when he falls out of the movement it belongs to, it is gone. */
    private void whileItLasts(double life, double late, RunicEffects.Look look) {
        int start = this.boss.getMoveStart();
        RunicEffects.light(life, late, (canvas, age, part) -> {
            if (this.boss.getMoveStart() == start && this.boss.isAlive()) {
                look.draw(canvas, age, part);
            }
        });
    }

    private void ring(Vec3 middle, PlantedSword.Ring ring, double width, double strong, double late) {
        this.whileItLasts(ring.lasts(), late, (canvas, age, part) -> SwordLight.ring(canvas, middle, ring.radius(age), width, strong * Math.pow(1.0D - part, 0.8D)));
    }

    /** The line that the point scratches into the ground: it is drawn while the point touches it, glows on and is gone. */
    private void groove(double touches, double gone) {
        List<Vec3> way = new ArrayList<>();
        this.whileItLasts(gone, 0.0D, (canvas, age, part) -> {
            Vec3 tip = canvas.ground(this.at("tip"), this.boss.getY()).add(0.0D, 0.035D, 0.0D);
            if (age <= touches && (way.isEmpty() || way.get(way.size() - 1).distanceToSqr(tip) > 0.0025D)) {
                way.add(tip);
            }
            if (way.size() > 1) {
                SwordLight.groove(canvas, way.toArray(new Vec3[0]), 0.9D * (1.0D - Curves.smooth((age - touches) / (gone - touches))));
            }
        });
    }

    private static void spark(Vec3 place, Vec3 speed, int color, double life, double gravity, double drag, double length, double width) {
        if (many(1.0D) > 0) {
            RunicEffects.dash(place, speed, color, life, 0.0D, drag, gravity, length, width);
        }
    }

    /**
     * Sparks that the point of his sword throws off where it scratches over the ground or cuts through the air.
     *
     * @param count twice so many in a tick
     * @param up    how high they fly
     */
    private void scratch(int count, double up) {
        for (int i = 0; i < 2 * count; i++) {
            if (some() < 0.8D) {
                Vec3 tip = this.at("tip").subtract(this.tipWay.scale(0.5D * (i % 2)));
                Vec3 place = new Vec3(tip.x + 0.05D * both(), Math.max(tip.y, this.boss.getY() + 0.04D), tip.z + 0.05D * both());
                Vec3 speed = this.tipWay.scale(0.2D * some()).multiply(1.0D, 0.0D, 1.0D).add(0.03D * both(), up * (0.4D + some()), 0.03D * both());
                spark(place, speed, SEIDR.color(i), 5.0D + 5.0D * some(), 0.018D, 0.86D, 1.5D, 0.016D);
            }
        }
    }

    /** What the charge throws up: spray and dust on both sides of the blade, and dust behind him. */
    private void plough(int tick) {
        Vec3 ahead = this.ahead();
        Vec3 right = new Vec3(-ahead.z, 0.0D, ahead.x);
        Vec3 behind = this.below("hips").subtract(ahead.scale(0.5D));
        Shapes.stones(behind, 2, 0.09D);
        if (some() < 0.8D) {
            Shapes.mist(behind.add(right.scale(0.35D * both())).add(0.0D, 0.16D, 0.0D), new Vec3(0.05D * both(), 0.03D, 0.05D * both()).subtract(ahead.scale(0.03D)), 0.32D + 0.16D * some());
        }
        double part = (tick - 19) / 9.0D;
        if (part < 0.0D || part > 1.0D) {
            return;
        }
        double strong = Curves.smooth(part * 5.0D + 0.4D) * (1.0D - 0.7D * part);
        Vec3 blade = this.below("blade");
        Vec3 tip = this.below("tip");
        for (int side = -1; side <= 1; side += 2) {
            Vec3 out = right.scale(side);
            for (int i = 0; i < many(8.0D * strong); i++) {
                Vec3 place = blade.lerp(tip, some()).add(out.scale(0.12D)).add(0.0D, 0.05D, 0.0D);
                Vec3 speed = out.scale(0.10D + 0.17D * some()).add(ahead.scale(0.10D * some())).add(0.0D, 0.10D + 0.17D * some(), 0.0D);
                spark(place, speed, some() < 0.6D ? BRIGHT : CYAN, 7.0D + 7.0D * some(), 0.022D, 0.86D, 1.3D, 0.022D + 0.02D * some());
            }
            for (int i = 0; i < 2; i++) {
                if (some() < 0.9D * strong) {
                    Shapes.mist(blade.add(out.scale(0.25D)).add(ahead.scale(0.5D * some() - 0.1D)).add(0.0D, 0.18D, 0.0D),
                            out.scale(0.10D + 0.08D * some()).add(ahead.scale(0.04D)).add(0.0D, 0.055D + 0.05D * some(), 0.0D), 0.42D + 0.26D * some());
                }
            }
        }
    }

    /** Dust that rolls away from a place on the ground. */
    private void dust(Vec3 place, double much) {
        Shapes.stones(place, (int) Math.round(11.0D * much), 0.14D * Math.sqrt(much));
        Shapes.puffs(place, (int) Math.round(9.0D * much), 0.15D * Math.sqrt(much));
    }

    /** Lumps of whatever the ground is made of. */
    private void rubble(Vec3 place, int count, double size, double up, double out) {
        Shapes.lumps(place, count, size, up, out, 0.4D, Shapes.earthAt(place));
    }

    /** The sword goes into the ground: light, a crown of sparks, stones, dust, and the picture shakes. */
    private void intoTheGround(Vec3 place, double strong, boolean crown, int stones, double dust) {
        double root = Math.sqrt(strong);
        RunicEffects.shake(place, strong);
        RunicEffects.light(2.6D, 0.0D, (canvas, age, part) -> SwordLight.star(canvas, place.add(0.0D, 0.25D, 0.0D), 0.65D * strong, part));
        Shapes.flare(place.add(0.0D, 0.4D, 0.0D), 1.8D * strong, CYAN, 3.5D, 0.85D);
        Shapes.lights(place, 3.0D * strong, CYAN, 6.0D, 0.7D);
        if (crown) {
            Shapes.crown(place.add(0.0D, 0.05D, 0.0D), SEIDR, (int) Math.round(24.0D * strong), 2.0D * strong, 0.75D, 0.3D, 0.036D, 0.8D * strong, 8.0D);
        }
        this.rubble(place, stones, 0.24D * root, 0.33D * root, 0.13D * root);
        this.rubble(place, (int) Math.round(5.0D * strong), 0.11D, 0.34D, 0.14D);
        this.dust(place, strong * dust);
    }

    /** A blow on a body: short and bright. */
    private void struck(Vec3 place, double strong) {
        RunicEffects.light(2.6D, 0.0D, (canvas, age, part) -> SwordLight.star(canvas, place, 0.42D * strong, part));
        Shapes.flare(place, 0.8D * strong, CYAN, 5.0D, 0.8D);
        Shapes.sparkBall(place, 0.9D * strong, (int) Math.round(16.0D * strong), SEIDR, new Vec3(0.0D, 0.4D, 0.0D), 8.0D);
        RunicEffects.shake(place, 0.5D * strong);
    }

    /** Whoever has just been hurt where he strikes was hurt by him. The server does not tell the clients whom he has struck. */
    private void showStruck(Vec3 middle, double far) {
        for (LivingEntity victim : this.boss.level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(far, 3.0D, far), other -> other != this.boss)) {
            boolean justHurt = victim.hurtTime > 0 && victim.hurtTime >= victim.hurtDuration - 1;
            if (justHurt && victim.tickCount - STRUCK_AT.getOrDefault(victim, -STRUCK_AGAIN) >= STRUCK_AGAIN) {
                STRUCK_AT.put(victim, victim.tickCount);
                this.struck(Shapes.middle(victim), 0.8D);
            }
        }
    }

    /** A plate of his armour flies off with a flash. */
    private void breaksOff(String place, int pieces) {
        this.struck(this.at(place), 0.9D);
        Vec3 from = this.at(place);
        for (int i = 0; i < pieces; i++) {
            Vec3 way = Shapes.around(some() * 2.0D * Math.PI).scale(0.05D + 0.09D * some()).add(0.0D, 0.10D + 0.12D * some(), 0.0D);
            double size = 0.14D + 0.12D * some();
            double seed = some();
            double ground = this.boss.getY();
            double lands = (way.y + Math.sqrt(way.y * way.y + 0.11D * Math.max(0.0D, from.y - ground))) / 0.055D;
            RunicEffects.solid(lands + 26.0D, 0.0D, (canvas, age, part) -> { // it lies there for a moment
                double flown = Math.min(age, lands);
                double height = Math.max(ground + 0.05D, from.y + way.y * flown - 0.0275D * flown * flown);
                Shapes.lump(canvas, new Vec3(from.x + way.x * flown, height, from.z + way.z * flown), size * Math.min(1.0D, (1.0D - part) * 6.0D), flown, seed, PLATE);
            });
        }
    }

    /** Cyan and dark flakes that come off a part of him. */
    private void flakes(String part, int count, double wide) {
        for (int i = 0; i < many(count); i++) {
            Vec3 place = this.at(part).add(any(wide)).add(0.0D, -0.15D, 0.0D);
            if (some() < 0.5D) {
                spark(place, new Vec3(0.025D * both(), 0.02D + 0.04D * some(), 0.025D * both()), SEIDR.color(1 + (some() < 0.4D ? 1 : 0)), 12.0D + 12.0D * some(), -0.0006D, 0.96D, 0.8D, 0.016D);
            } else {
                Vec3 speed = this.ahead().scale(0.018D * both()).add(0.012D + 0.018D * some(), 0.008D + 0.022D * some(), 0.0D);
                double size = 0.035D + 0.05D * some();
                double seed = some();
                RunicEffects.solid(16.0D + 16.0D * some(), 0.0D, (canvas, age, over) -> // a dark shred that drifts away, turns and shrinks
                        Shapes.lump(canvas, place.add(speed.scale(age * (1.0D - 0.35D * over))), size * (1.0D - over * over), age * 0.35D, seed, SHRED));
            }
        }
    }
}
