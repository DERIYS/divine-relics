package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import net.minecraft.client.multiplayer.ClientLevel;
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

/** What one sees when she comes, when her fury begins, and when she falls. The seconds are those of her demo. */
@OnlyIn(Dist.CLIENT)
final class SigrunScenes {
    private static final Tone VIOLET = new Tone(FireColors.WIND, 0xFFF2FF, 0xD1A3FF, 0x8552E0);
    /** The middle of the rift lies so high above the place where she waits behind it. */
    private static final double RIFT = 1.8D;
    /** From there it reaches so far up and down. */
    private static final double RIFT_HIGH = 1.7D;

    private final SigrunShow show;
    private final SigrunFarewell farewell;

    SigrunScenes(SigrunShow show) {
        this.show = show;
        this.farewell = new SigrunFarewell(show);
    }

    // ---------------------------------------------------------------- out of the sky

    void introduce(int tick) {
        Sigrun sigrun = this.show.sigrun();
        if (tick == 2) { // by now this player's game knows where the rift is
            this.riftOpens(sigrun);
        } else if (isAt(tick, 0.62D)) {
            Vec3 rift = sigrun.getAim(0).add(0.0D, RIFT, 0.0D);
            flare(rift, 3.2D, Glow.VIOLET.bright(), 6.0D, 1.0D);
            sparkBall(rift, 1.8D, 40, VIOLET, this.show.way(0.0D, -0.2D, 0.2D), 12.0D);
            rays(() -> rift, span(0.60D, 1.0D), 3.4D, 15, 0.9D, Glow.VIOLET, true);
            RunicEffects.shake(rift, 0.4D);
            RunicEffects.sound(rift, SoundEvents.TRIDENT_RIPTIDE_3, 1.4D, 0.9D);
        } else if (isAt(tick, 0.70D)) { // a golden lance
            this.show.bow("body", span(0.70D, 1.22D), 1.6D, 1.0D, Glow.GLORY);
            this.show.wingTips(span(0.70D, 1.22D), 10.0D, 1.6D, Glow.GLORY);
        } else if (isAt(tick, 1.22D)) {
            this.arrives(this.show.here());
        } else if (isAt(tick, 2.95D)) {
            this.wingRises("right_wrist");
        } else if (isAt(tick, 3.30D)) {
            this.wingRises("left_wrist");
        } else if (isAt(tick, 3.85D)) {
            rays(this.show.on("back"), span(3.85D, 5.0D), 3.4D, 17, 0.6D, Glow.GLORY, false);
        } else if (isAt(tick, 4.06D)) {
            this.criesOut();
        }
        if (isBetween(tick, 0.15D, 0.60D)) {
            gather(sigrun.getAim(0).add(0.0D, RIFT, 0.0D), VIOLET, 3, 1.8D);
        }
        if (isBetween(tick, 0.66D, 1.22D)) {
            moult(this.show.of("body"), 1, 0.4D, 0.05D, Glow.GLORY);
            Vec3 body = this.show.of("body");
            Vec3 way = this.show.going();
            RunicEffects.light(3.0D, 0.0D, (canvas, age, part) -> ray(canvas, new Vec3[]{body.subtract(way.scale(2.0D)), body.subtract(way), body}, 0.14D, 0.8D * (1.0D - part), Glow.GLORY, 1.0D));
        }
        if (isBetween(tick, 1.5D, 2.6D) && some() < 0.5D) {
            golden(this.show.of("body").add(both() * 0.9D, 0.0D, both() * 0.9D), 1, 0.3D, 0.025D);
        }
        if (isBetween(tick, 4.06D, 4.95D)) {
            stones(this.show.here().add(both() * 2.4D, 0.0D, both() * 2.4D), 3, 0.1D);
            golden(this.show.of("chest"), 2, 1.3D, 0.05D);
            if (some() < 0.5D) {
                moult(this.show.of(some() < 0.5D ? "right_wrist" : "left_wrist"), 1, 0.8D, 0.12D, Glow.GLORY);
            }
        }
    }

    /** A crack of violet light opens in the sky, crackles, and closes behind her. */
    private void riftOpens(Sigrun sigrun) {
        Vec3 rift = sigrun.getAim(0).add(0.0D, RIFT, 0.0D);
        double turned = some() * 50.0D;
        RunicEffects.light(30.0D, 0.0D, (canvas, age, part) -> {
            double seconds = (age + 2.0D) / 20.0D;
            double open = Curves.smooth((seconds - 0.05D) / 0.45D) * (1.0D - Curves.smooth((seconds - 1.0D) / 0.5D));
            double beat = Math.floor(canvas.now() / 2.0D);
            Vec3 aside = canvas.view.left; // it is as flat as a sheet, and everybody sees it from the front
            for (int line = 0; line < 3 && open > 0.02D; line++) { // both its lips, and the light between them
                Vec3[] points = new Vec3[17];
                for (int i = 0; i < points.length; i++) {
                    double along = i / 16.0D * 2.0D - 1.0D;
                    double wide = line == 2 ? 0.0D : (1.0D - along * along) * 0.55D * open * (line == 1 ? -1.0D : 1.0D);
                    points[i] = rift.add(aside.scale(wide + 0.10D * Math.sin(i * 2.7D + line * 2.0D + beat * 1.4D + turned))).add(0.0D, along * RIFT_HIGH * open, 0.0D);
                }
                ray(canvas, points, line == 2 ? 0.16D : 0.09D, 0.9D * open, Glow.VIOLET, 0.4D);
            }
            canvas.glow(rift, 1.1D * open, Glow.VIOLET.bright(), 0.35D * open);
            if (open > 0.3D && beat % 3.0D != 0.0D) { // a small bolt from one lip to the other
                double high = 1.1D * Math.sin(beat * 2.3D + turned);
                ray(canvas, zigzag(rift.add(aside.scale(-0.7D)).add(0.0D, high, 0.0D), rift.add(aside.scale(0.7D)).add(0.0D, -high * 0.8D, 0.0D), beat, 0.14D), 0.035D, 0.8D * open, Glow.VIOLET, 0.5D);
            }
        });
        RunicEffects.sound(rift, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2D, 0.7D);
    }

    private void arrives(Vec3 ground) {
        slam(ground, 2.0D, Glow.GLORY);
        ring(ground, 0.4D, 6.0D, 8.0D, 0.16D, 0.6D, Glow.GLORY);
        SigrunRunes.sign(ground, this.show.way(0.0D, 0.0D, 1.0D), 2.69D, 92.0D, 1.0D, Glow.GLORY);
        rift(ground, 3.1D, Glow.GLORY);
        column(ground, 7.0D, 12.0D, 0.45D, 1.8D, Glow.GLORY);
        pool(ground, 5.4D, 22.0D, 0.8D, Glow.GLORY);
        if (this.show.sigrun().level instanceof ClientLevel level) {
            FireWheelEffects.burn(level, ground, true);
            FireWheelEffects.blast(level, this.show.sigrun(), ground, 1.4D, 0.3D, Vec3.ZERO);
        }
        rubble(ground, 20, 0.24D, 0.42D, 0.2D);
        plumage(ground.add(0.0D, 0.6D, 0.0D), 22, 4.0D, 0.6D, 0.55D, Glow.GLORY, 0.0D);
        moult(ground.add(0.0D, 1.6D, 0.0D), 16, 2.4D, 0.05D, -0.012D, 50.0D, 0.24D, 2.0D, Glow.GLORY, 0.0D);
        ring(ground, 0.6D, 6.5D, 16.0D, 0.2D, 0.8D, Glow.GLORY);
        RunicEffects.shake(ground, 1.0D);
        RunicEffects.sound(ground, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.4D, 0.7D);
    }

    private void wingRises(String wrist) {
        moult(this.show.of(wrist), 8, 1.2D, 0.1D, Glow.GLORY);
        dust(this.show.groundBelow(wrist), 0.8D);
    }

    private void criesOut() {
        Vec3 mouth = this.show.of("head").add(this.show.way(0.0D, -0.25D, 0.1D));
        Vec3 way = this.show.way(0.0D, 0.6D, 0.8D);
        for (int i = 0; i < 5; i++) {
            windRing(mouth.add(this.show.way(0.0D, 0.2D * i, 0.25D * i)), way, 0.2D, 2.4D, 11.0D, i * 3.0D, AIR);
        }
        ring(this.show.here(), 0.6D, 7.0D, 18.0D, 0.14D, 0.6D, Glow.GLORY);
        plumage(this.show.of("chest"), 24, 4.4D, 0.4D, 0.5D, Glow.GLORY, 0.0D);
        dust(this.show.here(), 1.6D);
        RunicEffects.shake(mouth, 0.7D);
        RunicEffects.sound(mouth, SoundEvents.PHANTOM_SWOOP, 1.6D, 1.4D);
    }

    // ---------------------------------------------------------------- her fury

    /** The light glows through the closed blades like fire through a lantern. Then it breaks out, and for a moment wings of fire twice as large stand behind her own. */
    void fury(int tick) {
        if (isAt(tick, 0.44D)) {
            this.show.liftOff(1.1D);
        } else if (isAt(tick, 0.85D)) {
            grows(this::heart, 15.0D, 0.5D, 1.1D, 0.3D, 0.7D, Glow.BLAZE);
        } else if (isAt(tick, 0.95D)) {
            rays(this::heart, span(0.95D, 1.60D), 2.7D, 17, 0.85D, Glow.BLAZE, false);
        } else if (isAt(tick, 1.62D)) {
            this.breaksOut();
        }
        if (isBetween(tick, 0.85D, 1.58D)) {
            gather(this.show.of("chest"), Tone.FIRE, 4, 2.4D);
            golden(this.show.of("chest"), some() < 0.6D ? 2 : 0, 0.8D, 0.02D);
        }
        if (isBetween(tick, 1.0D, 1.6D)) { // what lies on the ground is lifted off it
            Vec3 place = this.show.here().add(around(some() * Mth.TWO_PI).scale(0.6D + 1.8D * some()));
            ember(place.add(0.0D, 0.05D, 0.0D), new Vec3(0.0D, 0.10D + 0.08D * some(), 0.0D), 12.0D + 8.0D * some(), 0.05D + 0.04D * some());
            if (some() < 0.4D) {
                rubble(place, 1, 0.14D, 0.34D, 0.02D);
            }
        }
        if (isBetween(tick, 1.6D, 3.0D)) {
            this.show.burns();
        }
    }

    private Vec3 heart() {
        return this.show.of("chest").add(this.show.way(0.0D, -0.1D, 0.5D));
    }

    private void breaksOut() {
        Vec3 chest = this.show.of("chest");
        Vec3 ground = this.show.here();
        glimmerOn(() -> chest, 3.2D, 9.0D, 1.0D, Glow.BLAZE);
        rays(() -> chest, 12.0D, 6.5D, 21, 1.0D, Glow.BLAZE, true);
        SigrunRunes.sign(ground, this.show.way(0.0D, 0.0D, 1.0D), 2.94D, 70.0D, 1.0D, Glow.BLAZE);
        rift(ground, 3.3D, Glow.BLAZE);
        pool(ground, 6.0D, 20.0D, 0.8D, Glow.BLAZE);
        if (this.show.sigrun().level instanceof ClientLevel level) {
            FireWheelEffects.blast(level, this.show.sigrun(), ground, 1.0D, 0.13D, Vec3.ZERO);
        }
        ring(ground, 0.6D, 6.2D, 14.0D, 0.2D, 1.0D, Glow.BLAZE);
        ring(ground, 0.4D, 4.2D, 12.0D, 0.12D, 0.8D, Glow.BLAZE);
        sparkBall(chest, 2.6D, 50, Tone.FIRE, new Vec3(0.0D, 0.1D, 0.0D), 14.0D);
        plumage(chest, 38, 5.0D, 0.25D, 0.62D, Glow.BLAZE, 0.0D);
        for (int i = 0; i < 3; i++) {
            windRing(chest.add(0.0D, 0.6D * i - 0.6D, 0.0D), UP, 0.6D, 4.6D, 11.0D, i * 2.0D, FIRE);
        }
        RunicEffects.shake(ground, 1.0D);
        RunicEffects.sound(chest, SoundEvents.GENERIC_EXPLODE, 1.2D, 0.7D);
        RunicEffects.sound(chest, SoundEvents.ENDER_DRAGON_GROWL, 0.8D, 1.5D);
        this.wingsOfFire();
    }

    /** Two wings of fire open behind her for a moment. */
    private void wingsOfFire() {
        Vec3 right = this.show.way(1.0D, 0.0D, 0.0D);
        Vec3 ahead = this.show.way(0.0D, 0.0D, 1.0D);
        RunicEffects.light(24.0D, 0.0D, (canvas, age, part) -> {
            double strong = Math.min(1.0D, age / 2.0D) * Math.pow(1.0D - part, 0.8D);
            double opened = Curves.smooth(age / 5.0D);
            Vec3 back = this.show.of("back").subtract(ahead.scale(0.15D));
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 11; i++) {
                    double along = i / 10.0D;
                    double angle = Mth.lerp(along, 78.0D, -46.0D) * Mth.DEG_TO_RAD + 0.10D * Math.sin(canvas.now() * 0.35D + i * 0.4D);
                    double length = Mth.lerp(along, 4.6D, 2.4D) * (0.35D + 0.65D * Curves.smooth(age / 6.0D));
                    Vec3 way = right.scale(side * Math.cos(angle)).add(0.0D, Math.sin(angle), 0.0D).subtract(ahead.scale(0.16D));
                    Vec3 root = back.add(right.scale(side * Mth.lerp(along, 1.35D, 0.35D) * opened)).add(0.0D, Mth.lerp(along, 1.1D, -0.1D) * opened, 0.0D);
                    quill(canvas, root, way, ahead, length, strong * (0.62D + 0.2D * Math.sin(canvas.now() * 0.8D + i * 1.9D)), Glow.BLAZE, false);
                }
            }
        });
    }

    // ---------------------------------------------------------------- her death

    void die(int tick) {
        this.farewell.show(tick);
    }
}
