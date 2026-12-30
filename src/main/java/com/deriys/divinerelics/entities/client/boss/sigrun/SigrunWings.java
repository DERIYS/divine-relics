package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Sickle;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import static com.deriys.divinerelics.entities.client.boss.sigrun.SigrunImpacts.*;
import static com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.*;
import static com.deriys.divinerelics.entities.client.boss.sigrun.SigrunShow.*;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;
import static com.deriys.divinerelics.miniboss.BossMove.isAt;
import static com.deriys.divinerelics.miniboss.BossMove.isBetween;

/** What one sees of the attacks with her wings and her scythe. The seconds are those of her demo. */
@OnlyIn(Dist.CLIENT)
final class SigrunWings {
    private final SigrunShow show;

    SigrunWings(SigrunShow show) {
        this.show = show;
    }

    /** @return whether this move belongs here */
    boolean show(BossMove move, int tick) {
        if (move == SigrunMoves.WING_COMBO) {
            this.combo(tick);
        } else if (move == SigrunMoves.WING_SPEAR) {
            this.spear(tick);
        } else if (move == SigrunMoves.LUNGE) {
            this.lunge(tick);
        } else if (move == SigrunMoves.SWOOP) {
            this.swoop(tick);
        } else if (move == SigrunMoves.SCYTHE) {
            this.scythe(tick);
        } else if (move == SigrunMoves.GUARD) {
            this.guard(tick);
        } else if (move == SigrunMoves.STAGGER) {
            this.stagger(tick);
        } else {
            return false;
        }
        return true;
    }

    /** A blow lands on somebody: sparks at their chest, and feathers fly on. Nothing of that if nobody is there. */
    private void strikes(double ahead, double strong, int feathers, double wide, double far, Glow glow) {
        Vec3 victim = this.show.victimAt(this.show.ahead(ahead, 0.0D, 1.2D));
        if (victim != null) {
            strike(victim, strong, glow);
            fan(victim, this.show.way(0.0D, 0.2D, 1.0D), wide, feathers, far, 0.42D, glow);
        }
    }

    // ---------------------------------------------------------------- wing blows

    private void combo(int tick) {
        if (isAt(tick, 0.30D)) {
            moult(this.show.of("right_wrist"), 4, 0.8D, 0.05D, Glow.GLORY);
        }
        if (isBetween(tick, 0.50D, 0.84D) && some() < 0.6D) {
            golden(this.show.of("right_wrist"), 1, 0.5D, 0.01D);
        }
        this.blow(tick, "right", 0.88D, 1.08D, 0.97D, -52.0D, 1.0D, Glow.GLORY);
        this.blow(tick, "left", 2.03D, 2.22D, 2.12D, 52.0D, 1.0D, Glow.GLORY);
        this.blow(tick, "right", 2.27D, 2.46D, 2.36D, 6.0D, 1.35D, Glow.BLAZE);
        if (isAt(tick, 1.01D)) {
            dust(this.show.groundBelow("right_toes"), 0.6D);
        } else if (isAt(tick, 2.12D)) {
            dust(this.show.groundBelow("left_toes"), 0.6D);
        } else if (isAt(tick, 2.36D)) {
            ring(this.show.here(), 0.8D, 3.6D, 9.0D, 0.10D, 0.6D, Glow.BLAZE);
            rubble(this.show.ahead(2.2D, 0.0D, 0.0D), 5, 0.15D, 0.2D, 0.12D);
            fan(this.show.ahead(2.0D, 0.0D, 1.2D), this.show.way(-1.0D, 0.0D, 0.5D), 40.0D, 7, 2.0D, 0.42D, Glow.BLAZE);
        }
    }

    /** The blades leave light behind, and a crescent flies on from the blow. */
    private void blow(int tick, String side, double from, double to, double hit, double tilt, double big, Glow glow) {
        if (isAt(tick, from)) {
            this.show.cut(side, span(from, to), glow == Glow.BLAZE ? FireColors.FIRE : FireColors.WIND);
            this.show.vortex(side + "_tip", span(from, to), 6.0D, 1.3D, 0.035D, 0.75D, glow);
        } else if (isAt(tick, hit)) {
            sickle(this.show.ahead(1.3D, 0.0D, 1.35D), this.show.way(0.0D, 0.0D, 1.0D), tilt, Sickle.of(0.9D, 2.1D * big, 2.6D * big, 0.42D * big), glow);
            gust(this.show.ahead(2.2D, 0.0D, 0.0D), 0.5D * big);
            moult(this.show.ahead(2.0D, 0.0D, 1.3D), (int) Math.round(5.0D * big), 0.6D, 0.16D, glow);
            this.strikes(2.5D, 0.8D, 4, 40.0D, 1.6D, glow);
        }
    }

    private void spear(int tick) {
        if (isBetween(tick, 0.40D, 0.88D)) {
            this.show.gathers("left_tip", GOLDEN, 1, 0.8D);
        }
        if (isAt(tick, 0.42D)) {
            grows(this.show.whileItLasts(this.show.on("left_tip")), 10.0D, 0.25D, 0.45D, 0.0D, 0.9D, Glow.GLORY);
        } else if (isAt(tick, 0.86D)) {
            this.show.cut("left", span(0.86D, 1.04D), FireColors.WIND);
        } else if (isAt(tick, 0.90D)) {
            bow(this.show.on("left_tip"), () -> this.show.way(0.0D, 0.0D, 1.0D), span(0.90D, 1.04D), 0.95D, 1.0D, Glow.GLORY);
        } else if (isAt(tick, 0.98D)) {
            Vec3 tip = this.show.of("left_tip");
            Vec3 ahead = this.show.way(0.0D, 0.0D, 1.0D);
            thrustGoesOn(tip, ahead);
            for (int i = 0; i < 4; i++) {
                windRing(tip.add(ahead.scale(0.3D + i * 0.95D)), ahead, 0.12D, 1.15D - 0.16D * i, 8.0D, i * 1.1D, AIR);
            }
            this.strikes(3.2D, 1.1D, 10, 55.0D, 2.3D, Glow.GLORY);
            Vec3 foot = this.show.groundBelow("right_toes");
            dust(foot, 1.0D);
            rubble(foot, 4, 0.14D, 0.18D, 0.12D);
            rift(foot, 1.2D, Glow.GLORY);
        }
    }

    /** The thrust goes on through the air, farther than her wing reaches. */
    private static void thrustGoesOn(Vec3 tip, Vec3 ahead) {
        RunicEffects.light(8.0D, 0.0D, (canvas, age, part) -> {
            double flown = 1.0D - Math.pow(1.0D - Math.min(1.0D, (age + 1.0D) / 3.0D), 2.0D);
            Vec3 end = tip.add(ahead.scale(4.6D * flown * Math.max(0.0D, part - 0.25D)));
            Vec3 head = tip.add(ahead.scale(0.4D + 4.6D * flown));
            ray(canvas, new Vec3[]{head, end.lerp(head, 0.66D), end.lerp(head, 0.33D), end}, 0.17D * (1.0D - part * 0.7D), along -> (1.0D - part) * (1.0D - along * 0.8D), Glow.GLORY, 0.1D);
        });
    }

    // ---------------------------------------------------------------- flying at somebody

    private void lunge(int tick) {
        if (isAt(tick, 0.24D)) {
            Vec3 ground = this.show.here();
            SigrunRunes.small(ground, this.show.way(0.0D, 0.0D, 1.0D), 1.09D, 26.0D, 1.0D, Glow.GLORY);
            gust(ground, 1.4D);
            rubble(ground, 6, 0.16D, 0.24D, 0.12D);
            windRing(ground.add(this.show.way(0.0D, 0.5D, -0.4D)), this.show.way(0.0D, 0.2D, 1.0D).normalize(), 0.4D, 2.4D, 9.0D, 0.0D, AIR);
            RunicEffects.sound(ground, SoundEvents.ENDER_DRAGON_FLAP, 1.0D, 1.3D);
        } else if (isAt(tick, 0.30D)) {
            this.show.wingTips(span(0.30D, 1.02D), 10.0D, 1.2D, Glow.GLORY);
        } else if (isAt(tick, 0.42D)) {
            this.show.bow("head", span(0.42D, 0.92D), 1.25D, 0.75D, Glow.GLORY);
        } else if (isAt(tick, 1.03D)) {
            this.show.cut("right", span(1.03D, 1.20D), FireColors.WIND);
            this.show.cut("left", span(1.03D, 1.20D), FireColors.WIND);
            for (String side : SIDES) { // both feet burn a line into the ground while they brake
                this.show.vortex(side + "_toes", span(1.03D, 1.26D), 10.0D, 3.0D, 0.0D, 0.9D, Glow.BLAZE);
            }
        } else if (isAt(tick, 1.13D)) {
            for (double tilt : new double[]{38.0D, -38.0D}) {
                sickle(this.show.ahead(1.6D, 0.0D, 1.45D), this.show.way(0.0D, 0.0D, 1.0D), tilt, Sickle.of(0.7D, 2.2D, 3.0D, 0.46D), Glow.GLORY);
            }
            windRing(this.show.ahead(2.0D, 0.0D, 1.3D), this.show.way(0.0D, 0.0D, 1.0D), 0.3D, 2.6D, 8.0D, 0.0D, AIR);
            this.strikes(2.0D, 1.2D, 12, 70.0D, 2.6D, Glow.GLORY);
        }
        if (isBetween(tick, 0.40D, 1.0D)) {
            this.skims(0.7D, -0.7D);
        }
        if (isBetween(tick, 1.02D, 1.24D)) {
            for (String side : SIDES) {
                dust(this.show.groundBelow(side + "_toes"), 0.35D);
                rubble(this.show.groundBelow(side + "_toes"), 1, 0.12D, 0.14D, 0.12D);
            }
        }
    }

    /** She flies so low that the ground under her wings is blown away. */
    private void skims(double right, double left) {
        for (double aside : new double[]{right, left}) {
            stones(SigrunRunes.below(this.show.ahead(0.0D, aside, 0.5D)), 2, 0.10D);
        }
        if (some() < 0.5D) {
            moult(this.show.of("chest"), 1, 0.7D, 0.08D, Glow.GLORY);
        }
    }

    private void swoop(int tick) {
        if (isAt(tick, 0.22D)) {
            this.show.liftOff(0.9D);
        } else if (isAt(tick, 0.40D)) {
            for (String side : SIDES) {
                this.show.vortex(side + "_tip", span(0.40D, 1.12D), 10.0D, 1.4D, 0.045D, 0.75D, Glow.GLORY);
            }
        } else if (isAt(tick, 0.58D)) {
            this.show.bow("head", span(0.58D, 0.98D), 1.1D, 0.7D, Glow.GLORY);
        } else if (isAt(tick, 0.65D)) {
            this.show.cut("right", span(0.65D, 0.92D), FireColors.WIND);
        } else if (isAt(tick, 0.78D)) {
            Vec3 victim = this.show.victimAt(this.show.ahead(0.9D, 0.0D, 1.2D));
            Vec3 place = victim == null ? this.show.ahead(0.9D, 0.0D, 1.15D) : victim;
            sickle(place.subtract(this.show.way(0.0D, 0.0D, 0.5D)), this.show.way(-0.25D, 0.0D, 1.0D), -14.0D, new Sickle(0.7D, 2.2D, 3.4D, 0.46D, 78.0D, 9.0D), Glow.GLORY);
            this.strikes(0.9D, 1.1D, 10, 60.0D, 2.6D, Glow.GLORY);
            rift(SigrunRunes.below(place), 1.1D, Glow.GLORY);
        } else if (isAt(tick, 1.50D)) {
            dust(this.show.groundBelow("right_toes"), 0.8D);
            SigrunRunes.small(this.show.here(), this.show.way(0.0D, 0.0D, 1.0D), 0.77D, 18.0D, 0.6D, Glow.GLORY);
        }
        if (isBetween(tick, 0.60D, 1.05D)) {
            this.skims(0.5D, -1.2D);
        }
    }

    // ---------------------------------------------------------------- the scythe

    private void scythe(int tick) {
        if (isAt(tick, 0.08D)) {
            this.scytheGrows();
            Vec3 hand = this.show.of("right_fingers");
            sparkBall(hand, 0.7D, 14, PALE, new Vec3(0.0D, 0.2D, 0.0D), 8.0D);
            moult(hand, 5, 0.7D, 0.05D, Glow.MOON);
            RunicEffects.sound(hand, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2D, 1.4D);
        } else if (isAt(tick, 0.24D)) {
            RunicEffects.light(50.0D, 0.0D, (canvas, age, part) -> {
                if (this.show.sigrun().getMove() == SigrunMoves.SCYTHE) {
                    glimmer(canvas, this.show.of("scythe_head"), 0.30D, 0.55D * Math.min(1.0D, (1.0D - part) * 6.0D), Glow.MOON);
                }
            });
        }
        this.stroke(tick, 0.86D, 1.10D);
        this.stroke(tick, 1.76D, 2.00D);
        this.stroke(tick, 2.30D, 2.60D);
        for (int i = 0; i < 2; i++) { // over her head, first from one side and then from the other
            if (isAt(tick, i == 0 ? 1.02D : 1.92D)) {
                sickle(this.show.ahead(1.7D, 0.0D, 1.3D), this.show.way(0.0D, 0.0D, 1.0D), i == 0 ? 84.0D : -64.0D, new Sickle(1.0D, 2.5D, 3.2D, 0.50D, 78.0D, 9.0D), Glow.MOON);
                Vec3 ground = SigrunRunes.below(this.show.ahead(2.7D, 0.0D, 0.5D));
                slam(ground, 0.7D, Glow.MOON);
                rift(ground, 1.6D, Glow.MOON);
                dust(this.show.groundBelow(SIDES[i] + "_toes"), 0.6D);
                this.strikes(2.5D, 0.8D, 4, 40.0D, 1.6D, Glow.MOON);
            }
        }
        if (isAt(tick, 2.42D)) { // and all the way round
            Vec3 middle = this.show.here().add(0.0D, 1.15D, 0.0D);
            sickle(middle, this.show.way(0.5D, 0.0D, 1.0D), 0.0D, new Sickle(1.9D, 4.4D, 0.2D, 0.62D, 176.0D, 10.0D), Glow.MOON);
            ring(this.show.here(), 1.2D, 4.2D, 10.0D, 0.12D, 0.7D, Glow.MOON);
            gust(this.show.here(), 1.0D);
            plumage(middle, 16, 3.2D, 0.12D, 0.42D, Glow.MOON, 0.0D);
        } else if (isAt(tick, 2.48D)) {
            this.strikes(2.35D, 1.0D, 4, 50.0D, 2.0D, Glow.MOON);
        } else if (isAt(tick, 2.78D)) {
            sparkBall(this.show.of("right_fingers"), 0.7D, 14, PALE, new Vec3(0.0D, 0.1D, 0.0D), 9.0D);
            moult(this.show.of("scythe_edge"), 9, 0.9D, 0.05D, 0.02D, 26.0D, 0.24D, 2.0D, Glow.MOON, 0.0D);
        }
    }

    /** Her scythe grows out of a line of light. */
    private void scytheGrows() {
        RunicEffects.light(9.0D, 0.0D, (canvas, age, part) -> {
            Vec3 foot = this.show.of("scythe_foot");
            Vec3 head = this.show.of("scythe_head");
            Vec3 middle = foot.lerp(head, 0.5D);
            double grown = Curves.smooth(age / 5.0D);
            Vec3[] points = new Vec3[5];
            for (int i = 0; i < points.length; i++) {
                points[i] = middle.add(head.subtract(foot).scale((i / 2.0D - 1.0D) * 0.5D * grown));
            }
            ray(canvas, points, 0.09D * (1.0D - part), 1.0D - part * part, Glow.MOON, 1.0D);
            glimmer(canvas, middle, 0.9D * (1.0D - part) + 0.2D, 0.8D * (1.0D - part), Glow.MOON);
        });
    }

    /** Point and edge leave a narrow, clean cut. */
    private void stroke(int tick, double from, double to) {
        if (isAt(tick, from)) {
            this.show.sheet("scythe_heel", "scythe_point", span(from, to), 4.6D);
            this.show.vortex("scythe_point", span(from, to) + 1.0D, 9.0D, 1.7D, 0.008D, 0.75D, Glow.MOON);
            this.show.vortex("scythe_edge", span(from, to), 6.0D, 1.0D, 0.004D, 0.75D, Glow.MOON);
            RunicEffects.sound(this.show.of("chest"), SoundEvents.PLAYER_ATTACK_SWEEP, 1.0D, 0.7D);
        }
    }

    // ---------------------------------------------------------------- her shield of wings

    private void guard(int tick) {
        if (isAt(tick, 0.27D)) {
            Vec3 place = this.show.ahead(0.8D, 0.0D, 1.4D);
            strike(place, 0.7D, Glow.GLORY);
            moult(place, 6, 0.8D, 0.12D, Glow.GLORY);
            windRing(place, this.show.way(0.0D, 0.0D, 1.0D), 0.4D, 1.8D, 8.0D, 0.0D, AIR);
            RunicEffects.sound(place, SoundEvents.ARMOR_EQUIP_NETHERITE, 1.2D, 0.8D);
        } else if (isAt(tick, 0.42D) || isAt(tick, 1.0D) || isAt(tick, 1.58D)) { // a sheen runs up over the closed blades
            RunicEffects.light(9.0D, 0.0D, (canvas, age, part) -> {
                Vec3[] points = new Vec3[9];
                for (int i = 0; i < points.length; i++) {
                    double aside = i / 8.0D * 2.0D - 1.0D;
                    points[i] = this.show.ahead(1.02D - 0.30D * aside * aside, aside * 0.62D, Mth.lerp(part, 0.3D, 3.0D) - 0.22D * aside * aside);
                }
                ray(canvas, points, 0.05D, Math.sin(part * Math.PI) * 0.9D, Glow.GLORY, 1.0D);
            });
        } else if (isAt(tick, 1.95D)) {
            grows(this.show.whileItLasts(() -> this.show.ahead(0.7D, 0.0D, 1.5D)), 7.0D, 0.5D, 0.9D, 0.0D, 0.9D, Glow.GLORY);
        } else if (isAt(tick, 2.30D)) {
            Vec3 chest = this.show.of("chest");
            Vec3 ground = this.show.here();
            gust(ground, 1.8D);
            SigrunRunes.sign(ground, this.show.way(0.0D, 0.0D, 1.0D), 1.54D, 34.0D, 1.0D, Glow.GLORY);
            rays(() -> chest, 7.0D, 4.2D, 17, 0.8D, Glow.GLORY, true);
            for (double aside : new double[]{-34.0D, 0.0D, 34.0D}) {
                sickle(chest, this.show.way(Math.sin(aside * Mth.DEG_TO_RAD), 0.0D, Math.cos(aside * Mth.DEG_TO_RAD)), 90.0D, new Sickle(0.8D, 1.9D, 3.2D, 0.40D, 78.0D, 9.0D), Glow.GLORY);
            }
            fan(chest, this.show.way(0.0D, 0.05D, 1.0D), 88.0D, 20, 3.6D, 0.55D, Glow.GLORY);
            windRing(chest, this.show.way(0.0D, 0.0D, 1.0D), 0.4D, 3.2D, 9.0D, 0.0D, AIR);
            ring(ground, 0.6D, 4.2D, 10.0D, 0.15D, 0.8D, Glow.GLORY);
            RunicEffects.shake(ground, 0.5D);
            RunicEffects.sound(chest, SoundEvents.ENDER_DRAGON_FLAP, 1.2D, 0.9D);
        }
    }

    /** Somebody has struck her closed wings. */
    void stopsBlow() {
        Vec3 place = this.show.ahead(1.05D, 0.35D * both(), 1.5D);
        sparkBall(place, 0.6D, 12, GOLDEN, this.show.way(0.0D, 0.1D, 0.2D), 8.0D);
        flare(place, 0.35D, PURE, 3.0D, 1.0D);
        for (int i = 0; i < 3; i++) {
            windRing(place, this.show.way(0.0D, 0.0D, 1.0D), 0.10D, 0.8D + 0.45D * i, 8.0D, i * 1.5D, AIR);
        }
    }

    // ---------------------------------------------------------------- the rest

    void dodge(int tick) {
        if (isAt(tick, 0.10D)) {
            Vec3 ground = this.show.here();
            gust(ground, 1.1D);
            SigrunRunes.small(ground, this.show.way(0.0D, 0.0D, 1.0D), 0.77D, 16.0D, 0.6D, Glow.GLORY);
            moult(this.show.of("body"), 6, 0.8D, 0.12D, Glow.GLORY);
            windRing(ground.add(0.0D, 1.0D, 0.0D), this.show.way(0.0D, 0.0D, 1.0D), 0.4D, 2.2D, 8.0D, 0.0D, AIR);
            this.show.wingTips(6.0D, 7.0D, 1.0D, Glow.GLORY);
        } else if (isAt(tick, 0.48D)) {
            dust(this.show.groundBelow("right_toes"), 0.5D);
        }
    }

    private void stagger(int tick) {
        if (tick == 0) {
            Vec3 chest = this.show.of("chest");
            strike(chest, 1.0D, Glow.GLORY);
            moult(chest, 9, 1.0D, 0.16D, Glow.GLORY);
            plumage(chest, 7, 1.6D, 0.35D, 0.42D, Glow.GLORY, 0.0D);
        } else if (isAt(tick, 0.48D)) {
            dust(this.show.groundBelow("right_shin"), 0.8D);
        }
    }
}
