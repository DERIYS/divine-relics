package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

import static com.deriys.divinerelics.entities.client.gauntlet.Bifrost.hue;
import static com.deriys.divinerelics.entities.client.gauntlet.Bifrost.pale;

/**
 * All the light around one wearer in one picture.
 *
 * @param own     whether one looks through their eyes: then only what they leave behind is to be seen
 * @param wearsIt whether the gauntlet is in one of their hands, and not something else
 * @param left    whether it is on the left arm
 */
@OnlyIn(Dist.CLIENT)
record WearerLight(BladesFire.View view, BifrostBrush brush, Wearer wearer, boolean own, boolean wearsIt, boolean left, boolean slim, boolean onGround) {
    /** The colours of the pictures that trail behind somebody who runs. */
    private static final double[] TRAIL = {0.12D, 0.55D, 0.95D};
    private static final double TRAIL_LAGS = 0.72D;
    /** So much of a body is in front of its edges of light. */
    private static final double BEHIND = 0.35D;
    private static final double[] EYES_LAG = {0.0D, 0.8D, 1.6D, 2.4D, 3.2D};
    private static final double WAIST = 1.05D;
    private static final double CHEST = 1.15D;
    private static final double TALL = 1.8D;
    /** An old picture is of no use. */
    private static final double OLD = 1.0D;
    /** The blow carries what it hits so far along. */
    private static final double CARRIED = 0.16D;

    void draw() {
        double now = this.view.now;
        Wearer.Between figure = this.own ? null : this.wearer.at(now);
        if (figure != null && now - figure.before().time() > OLD) {
            figure = null; // they are not in the picture
        }
        List<LightFigures.Ghost> ghosts = new ArrayList<>();
        this.wearer.dodges().forEach(dodge -> this.staysBehind(ghosts, dodge, now - dodge.time()));
        double shines = this.wearer.shines(now);
        if (figure != null) {
            this.edges(ghosts, figure, shines * this.near(figure.feet()), now);
        }
        LightFigures.draw(this.view, ghosts);
        for (Dodge dodge : this.wearer.dodges()) {
            this.dodge(dodge, now - dodge.time());
        }
        if (figure != null) {
            this.gauntlet(figure, now);
            Joint[] heads = new Joint[EYES_LAG.length];
            for (int i = 0; i < heads.length; i++) {
                heads[i] = this.wearer.at(now - EYES_LAG[i]).head();
            }
            BifrostEffects.eyes(this.brush, heads, shines);
        }
    }

    /** A figure of light right in front of the eyes, or around them, would block the sight. */
    private double near(Vec3 feet) {
        Vec3 closest = new Vec3(feet.x, Mth.clamp(this.view.eye.y, feet.y, feet.y + TALL), feet.z);
        return Curves.smooth((closest.distanceTo(this.view.eye) - 0.95D) / 0.35D);
    }

    /** Edges like light in glass, which stream after whoever moves. */
    private void edges(List<LightFigures.Ghost> ghosts, Wearer.Between figure, double shines, double now) {
        Vec3 feet = figure.feet();
        for (int i = TRAIL.length; i >= 1; i--) {
            Wearer.Between before = this.wearer.at(now - i * TRAIL_LAGS);
            double strong = 0.52D * shines * (1.0D - 0.24D * i) * Curves.smooth((before.feet().distanceTo(feet) - 0.02D) / 0.14D);
            if (strong > 0.1D) {
                ghosts.add(new LightFigures.Ghost(before.figure(), before.feet(), Vec3.ZERO, Vec3.ZERO, pale(hue(TRAIL[i - 1]), 0.08D), strong, 0.10D * i, BEHIND * i));
            }
        }
        double wide = 0.026D + 0.010D * Bifrost.drifting(now * 0.06D);
        Figure body = figure.figure();
        ghosts.add(LightFigures.Ghost.edge(body, feet, this.view.left.scale(wide).add(this.view.up.scale(0.012D)), hue(1.0D), 0.72D * shines, BEHIND));
        ghosts.add(LightFigures.Ghost.edge(body, feet, this.view.left.scale(-wide).add(this.view.up.scale(-0.004D)), hue(0.05D), 0.72D * shines, BEHIND));
        ghosts.add(LightFigures.Ghost.edge(body, feet, this.view.up.scale(0.026D), hue(0.45D), 0.60D * shines, BEHIND));
    }

    // ---------------------------------------------------------------- a dodge

    /** The picture that is hit instead of the wearer, and crumbles away. */
    private void staysBehind(List<LightFigures.Ghost> ghosts, Dodge dodge, double ticks) {
        if (ticks < 0.0D || ticks > 15.0D) {
            return;
        }
        Vec3 way = dodge.to().subtract(dodge.from()).multiply(1.0D, 0.0D, 1.0D).normalize();
        double gone = Curves.smooth((ticks - 1.2D) / 11.0D);
        double strong = (1.0D - 0.35D * Curves.smooth(ticks / 12.0D)) * this.near(dodge.from());
        Vec3 struck = dodge.blow().scale(CARRIED * Curves.smooth(ticks / 6.0D));
        Vec3 aside = way.scale(0.03D + 0.012D * ticks);
        ghosts.add(new LightFigures.Ghost(dodge.figure(), dodge.from(), Vec3.ZERO, struck, pale(Bifrost.MAIN, 0.40D), 0.84D * strong, gone, 0.0D));
        ghosts.add(new LightFigures.Ghost(dodge.figure(), dodge.from(), aside.scale(-1.0D), struck, hue(0.02D), 0.62D * strong, gone, 0.2D));
        ghosts.add(new LightFigures.Ghost(dodge.figure(), dodge.from(), aside, struck, hue(0.98D), 0.62D * strong, gone, 0.2D));
    }

    private void dodge(Dodge dodge, double ticks) {
        if (ticks < 0.0D) {
            return;
        }
        Vec3 chest = dodge.from().add(0.0D, CHEST, 0.0D);
        BifrostEffects.bridge(this.brush, dodge.from(), dodge.to(), ticks);
        BifrostEffects.flecks(this.brush, chest, ticks - 1.0D, dodge.seed(), 30, 1.15D, dodge.blow().scale(0.028D), dodge.from().y);
        this.brush.canvas().glow(chest, 1.0D, Bifrost.MAIN, 0.45D * Math.exp(-ticks / 3.0D));
        this.brush.canvas().shine(dodge.from(), Dodge.LIGHTS, dodge.ground(), Bifrost.MAIN, 0.5D * Math.exp(-ticks / 4.0D));
    }

    // ---------------------------------------------------------------- switched on, burning, over, ready again

    private void gauntlet(Wearer.Between figure, double now) {
        Vec3 feet = figure.feet();
        Vec3 middle = feet.add(0.0D, WAIST, 0.0D);
        double floor = this.onGround ? feet.y : feet.y - 2.0D;
        double lit = this.wearer.isProtected() ? this.wearer.sinceLit(now) : -1.0D;
        if (lit >= 0.0D && lit < Dodge.LASTS) {
            BifrostEffects.rings(this.brush, middle, 0.25D, 1.55D, lit / 9.0D, 1.0D);
            ClientLevel level = Minecraft.getInstance().level;
            double shine = 0.55D * Math.exp(-lit / 5.0D);
            if (level != null && shine > 0.02D) {
                this.brush.canvas().shine(feet, 1.3D + 0.12D * lit, FireWheelEffects.heights(level, feet, 1.3D + 0.12D * lit), Bifrost.MAIN, shine);
            }
        }
        if (!this.wearsIt) {
            return;
        }
        Joint arm = figure.arm(this.left);
        Vec3 stone = arm.stone(this.left, this.slim);
        double drawn = this.wearer.hand() == null ? -1.0D : this.wearer.sinceClick(now);
        if (drawn >= 0.0D && drawn < GauntletMove.LENGTH) {
            BifrostEffects.drawn(this.brush, tick -> this.wearer.at(now - drawn + tick).arm(this.left).fist(this.left, this.slim), drawn, 0.56D, BifrostEffects.STAYS);
        }
        if (lit >= 0.0D && lit < Dodge.LASTS) {
            Vec3 fist = arm.fist(this.left, this.slim);
            BifrostEffects.flash(this.brush, stone, lit, 1.0D);
            BifrostEffects.runsUp(this.brush, fist, arm.shoulder(this.left, this.slim), feet.add(0.0D, 1.12D, 0.0D), lit);
            BifrostEffects.flecks(this.brush, fist, lit, 11.0D, 26, 1.0D, Vec3.ZERO, floor);
        }
        if (this.wearer.isProtected()) {
            BifrostEffects.smoulders(this.brush, stone, now, 1.0D, floor);
        }
        endsAndReturns(this.brush, this.wearer, stone, now, 1.0D, floor);
    }

    private static void endsAndReturns(BifrostBrush brush, Wearer wearer, Vec3 stone, double now, double big, double floor) {
        double end = wearer.sinceEnd(now);
        BifrostEffects.inward(brush, stone, (end + 7.0D) / 10.0D, big);
        if (end >= 0.0D && end < Dodge.LASTS) {
            BifrostEffects.flash(brush, stone, end, 0.5D * big);
            BifrostEffects.flecks(brush, stone, end, 91.0D, 16, 0.8D * big, Vec3.ZERO, floor);
        }
        double ready = wearer.sinceReady(now);
        if (ready >= 0.0D && ready < Dodge.LASTS) {
            BifrostEffects.glint(brush, stone, ready, big);
            BifrostEffects.flecks(brush, stone, ready, 17.0D, 8, 0.6D * big, Vec3.ZERO, floor);
        }
    }

    /**
     * The light on the own arm in front of the own eyes.
     *
     * @param isSwitchedOn whether it is the arm that has switched the gauntlet on
     */
    static void inOwnView(BifrostBrush brush, Wearer wearer, OwnGauntlet arm, boolean isSwitchedOn, double now) {
        double nowhere = -1.0E3D; // there is no ground in front of the eyes
        Vec3 stone = arm.stone();
        double drawn = wearer.sinceClick(now);
        if (isSwitchedOn && drawn >= 0.0D && drawn < GauntletMove.LENGTH) {
            OwnGauntlet usual = OwnGauntlet.usual(0.0F, 0.0F, arm.left(), arm.slim());
            BifrostEffects.drawn(brush, tick -> usual.switchedOn(tick).fist(), drawn, 0.24D, 4.0D);
        }
        double lit = wearer.sinceLit(now);
        if (isSwitchedOn && wearer.isProtected() && lit >= 0.0D && lit < Dodge.LASTS) {
            BifrostEffects.flash(brush, stone, lit, 0.42D);
            BifrostEffects.rings(brush, arm.fist(), 0.08D, 0.62D, lit / 7.0D, 0.85D);
            BifrostEffects.flecks(brush, stone, lit, 31.0D, 18, 0.42D, Vec3.ZERO, nowhere);
        }
        if (wearer.isProtected()) {
            BifrostEffects.smoulders(brush, stone, now, 0.6D, nowhere);
        }
        Dodge dodge = wearer.lastDodge();
        if (dodge != null) {
            BifrostEffects.flecks(brush, stone, now - dodge.time(), 7.0D, 10, 0.35D, Vec3.ZERO, nowhere);
        }
        endsAndReturns(brush, wearer, stone, now, 0.45D, nowhere);
    }
}
