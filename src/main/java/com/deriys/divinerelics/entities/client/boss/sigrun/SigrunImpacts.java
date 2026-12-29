package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.particle.GroundCracks;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** What her blows do where they land: a flash, sparks, dust, pieces of the ground, fine cracks. */
@OnlyIn(Dist.CLIENT)
final class SigrunImpacts {
    /** Gold sparks, those of her fury, and those of her ice. */
    static final Tone GOLDEN = Tone.WIND;
    static final Tone PALE = new Tone(FireColors.WIND, 0xFFFFEB, 0xFCF09E, 0xD6AD47);

    private SigrunImpacts() {
    }

    private static Tone toneOf(Glow glow) {
        return glow == Glow.BLAZE ? Tone.FIRE : glow == Glow.RIME ? Tone.FROST : glow == Glow.MOON ? PALE : GOLDEN;
    }

    /** The first moment of a hit: a bright point that is gone at once. */
    private static void flash(Vec3 place, double size) {
        RunicEffects.light(2.6D, 0.0D, (canvas, age, part) -> {
            double now = size * (0.6D + 0.5D * part) * (1.0D - 0.5D * part);
            canvas.spot(place, now * 0.34D, 0xFFF2B3, 1.0D - part * 0.5D);
            canvas.spot(place, now * 0.18D, PURE, 1.0D);
        });
    }

    /** A blow on a body: short and bright. */
    static void strike(Vec3 place, double strong, Glow glow) {
        Tone tone = toneOf(glow);
        flash(place, 0.42D * strong);
        flare(place, 0.8D * strong, tone.color(1), 5.0D, 0.8D);
        sparkBall(place, 0.9D * strong, (int) Math.round(16.0D * strong), tone, new Vec3(0.0D, 0.4D, 0.0D), 8.0D);
        RunicEffects.shake(place, 0.3D * strong);
        RunicEffects.sound(place, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8D * strong, 0.8D);
    }

    /** Dust that rolls away over the ground. */
    static void dust(Vec3 ground, double strong) {
        stones(ground, (int) Math.round(11.0D * strong), 0.14D * Math.sqrt(strong));
        puffs(ground, (int) Math.round(9.0D * strong), 0.15D * Math.sqrt(strong));
    }

    static void rubble(Vec3 ground, int count, double size, double up, double out) {
        lumps(ground, count, size, up, out, 0.6D, earthAt(ground));
    }

    /** Air that is pressed away over the ground. */
    static void gust(Vec3 ground, double strong) {
        dust(ground, strong);
        ring(ground, 0.4D, 2.2D * strong, 9.0D, 0.08D, 0.35D, Glow.GLORY);
    }

    /** A clear ring that runs outwards over the ground. */
    static void ring(Vec3 ground, double from, double to, double life, double wide, double strong, Glow glow) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double radius = Mth.lerp(1.0D - Math.pow(1.0D - part, 1.8D), from, to);
            double strength = strong * Math.pow(1.0D - part, 0.8D);
            Vec3[] points = new Vec3[45]; // a little more than all the way round: its ends are faint
            for (int i = 0; i < points.length; i++) {
                points[i] = canvas.ground(ground.add(around(i / 41.0D * Mth.TWO_PI).scale(radius)), ground.y).add(0.0D, 0.06D, 0.0D);
            }
            canvas.ribbon(points, wide * 1.7D, glow.bright(), 0.55D * strength, false);
            canvas.ribbon(points, wide * 0.5D, glow.white(), strength, false);
        });
    }

    /** A heavy blow into the ground. */
    static void slam(Vec3 ground, double strong, Glow glow) {
        Tone tone = toneOf(glow);
        double root = Math.sqrt(strong);
        flash(ground.add(0.0D, 0.25D, 0.0D), 0.65D * strong);
        flare(ground.add(0.0D, 0.4D, 0.0D), 1.8D * strong, tone.color(1), 3.5D, 0.85D);
        lights(ground, 3.0D * strong, tone.color(1), 6.0D, 0.6D);
        crown(ground.add(0.0D, 0.05D, 0.0D), tone, (int) Math.round(24.0D * strong), 2.0D * strong, 0.75D, 0.3D, 0.036D, 0.8D * strong, 8.0D);
        rubble(ground, (int) Math.round(6.0D * strong), 0.24D * root, 0.33D * root, 0.13D * root);
        dust(ground, strong);
        RunicEffects.shake(ground, 0.6D * strong);
        RunicEffects.sound(ground, SoundEvents.GENERIC_EXPLODE, 0.45D * root, 1.0D);
    }

    /** Fine cracks in the ground, as where Thor strikes, only in her light. */
    static void rift(Vec3 ground, double radius, Glow glow) {
        GroundCracks.open(ground, radius, radius < 2.0D ? 6 : 8, glow.bright());
    }
}
