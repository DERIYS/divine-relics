package com.deriys.divinerelics.entities.client.miniboss.frostancient;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.FrostGround;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.frostancient.IcyGround;
import com.deriys.divinerelics.runic.IceSheet;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** What the blows of the Frost Ancient are drawn with: snow and stones that fall off him, blows into the ground, bursts of cold. */
@OnlyIn(Dist.CLIENT)
final class FrostEffects {
    static final ResourceLocation SNOW = new ResourceLocation("block/snow");
    static final ResourceLocation SLATE = new ResourceLocation("block/deepslate");
    private static final int YELLOW = 0xFFDB6B;
    private static final double GRAVITY = 0.055D;
    private static final double SPIKE_GROWS = 2.2D;
    private static final int RING_CORNERS = 40;

    private FrostEffects() {
    }

    static Vec3 onGround(Vec3 place) {
        return Minecraft.getInstance().level == null ? place : Wielder.onGround(Minecraft.getInstance().level, place);
    }

    // ---------------------------------------------------------------- what falls off him

    /** Pieces that come off in the air, fall to the ground and lie there for a moment. */
    static void pieces(Vec3 from, double floor, int count, double size, double up, double out, double radius, ResourceLocation block) {
        for (int i = 0; i < many(count); i++) {
            Vec3 way = around(some() * Mth.TWO_PI);
            Vec3 speed = way.scale(out * (0.4D + some())).add(0.0D, up * (0.6D + 0.6D * some()), 0.0D);
            double large = size * (0.5D + 0.9D * some());
            double lowest = floor + large * 0.3D;
            Vec3 start = from.add(around(some() * Mth.TWO_PI).scale(radius * some()));
            double high = Math.max(0.0D, start.y - lowest);
            double lands = (speed.y + Math.sqrt(speed.y * speed.y + 2.0D * GRAVITY * high)) / GRAVITY;
            double seed = some();
            RunicEffects.solid(lands + 7.0D, some() * 1.2D, (canvas, age, part) -> {
                double flown = Math.min(age, lands);
                Vec3 now = new Vec3(start.x + speed.x * flown, Math.max(lowest, start.y + speed.y * flown - GRAVITY * flown * flown * 0.5D), start.z + speed.z * flown);
                lump(canvas, now, large * Math.min(1.0D, (lands + 7.0D - age) / 5.0D), flown, seed, block);
            });
        }
    }

    /** Snow that slides off him. */
    static void crumbs(Vec3 place, double floor, int count, double strong) {
        pieces(place, floor, count, 0.13D * strong, 0.05D, 0.05D, 0.5D, SNOW);
        puffs(place, Mth.ceil(count / 2.0D), 0.10D * strong);
    }

    // ---------------------------------------------------------------- blows

    /** Dust that rolls away over the ground. */
    static void dust(Vec3 ground, double strong) {
        stones(ground, (int) Math.round(11.0D * strong), 0.14D * Math.sqrt(strong));
        puffs(ground, (int) Math.round(9.0D * strong), 0.15D * Math.sqrt(strong));
    }

    /** Something heavy comes down in the snow. */
    static void thud(Vec3 ground, double strong) {
        dust(ground, strong);
        lumps(ground, (int) Math.round(4.0D * strong), 0.18D, 0.22D, 0.1D, 0.6D, SNOW);
        RunicEffects.sound(ground, SoundEvents.DEEPSLATE_BREAK, 0.9D * strong, 0.5D);
    }

    /** The first moment of a hit: a bright point that is gone at once. */
    private static void flash(Vec3 place, double size) {
        RunicEffects.light(2.6D, 0.0D, (canvas, age, part) -> {
            double now = size * (0.6D + 0.5D * part) * (1.0D - 0.5D * part);
            canvas.spot(place, now * 0.34D, 0xEBFAFF, 1.0D - part * 0.5D);
            canvas.spot(place, now * 0.18D, PURE, 1.0D);
        });
    }

    /** A blow on his body: short and bright. */
    static void strike(Vec3 place, double strong) {
        flash(place, 0.42D * strong);
        flare(place, 0.8D * strong, COLD, 5.0D, 0.8D);
        sparkBall(place, 0.9D * strong, (int) Math.round(16.0D * strong), Tone.FROST, new Vec3(0.0D, 0.4D, 0.0D), 8.0D);
    }

    /** A heavy blow into the ground: light, a crown of sparks, lumps of what the ground is made of, dust. */
    static void slam(Vec3 ground, double strong) {
        double root = Math.sqrt(strong);
        flash(ground.add(0.0D, 0.25D, 0.0D), 0.65D * strong);
        flare(ground.add(0.0D, 0.4D, 0.0D), 1.8D * strong, COLD, 3.5D, 0.85D);
        lights(ground, 3.0D * strong, COLD, 6.0D, 0.6D);
        crown(ground.add(0.0D, 0.05D, 0.0D), Tone.FROST, (int) Math.round(24.0D * strong), 2.0D * strong, 0.75D, 0.3D, 0.036D, 0.8D * strong, 8.0D);
        lumps(ground, (int) Math.round(6.0D * strong), 0.24D * root, 0.33D * root, 0.13D * root, 0.6D, earthAt(ground));
        dust(ground, strong);
        RunicEffects.shake(ground, 0.6D * strong);
        RunicEffects.sound(ground, SoundEvents.GENERIC_EXPLODE, 0.35D * strong, 0.8D);
        RunicEffects.sound(ground, SoundEvents.DEEPSLATE_BREAK, 1.2D * strong, 0.5D);
    }

    /** A clear ring that runs outwards over the ground. */
    static void ring(Vec3 ground, double from, double to, double life, double wide) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double radius = Mth.lerp(1.0D - Math.pow(1.0D - part, 1.8D), from, to);
            double strong = Math.pow(1.0D - part, 0.8D);
            Vec3[] points = new Vec3[RING_CORNERS + 4]; // a little more than all the way round: its ends are faint
            for (int i = 0; i < points.length; i++) {
                points[i] = canvas.ground(ground.add(around((double) i / RING_CORNERS * Mth.TWO_PI).scale(radius)), ground.y).add(0.0D, 0.06D, 0.0D);
            }
            canvas.ribbon(points, wide * 1.7D, COLD, 0.5D * strong, false);
            canvas.ribbon(points, wide * 0.5D, PURE, strong, false);
        });
    }

    /** The ring in front of his chest that tells of an attack a shield can hold. A red one, as the red attacks have it, would say that none helps. */
    static void warn(Vec3 core, Vec3 facing) {
        for (int late = 0; late <= 3; late += 3) {
            windRing(core.add(facing.scale(0.35D)), facing, 0.25D, 1.35D, 8.0D, late, YELLOW);
        }
    }

    /** Rings of cold air out of his chest. */
    static void shout(Vec3 place, Vec3 way, double strong) {
        for (int i = 0; i < 3; i++) {
            windRing(place.add(way.scale(0.3D * i)), way, 0.15D, 1.5D * strong, 9.0D, i * 2.0D, COLD);
        }
    }

    // ---------------------------------------------------------------- cold

    /** The ice that lies on the ground after something cold at this place, where it does on the server too. */
    static void freezeGround(Vec3 place, IceSheet sheet) {
        Vec3 ground = Minecraft.getInstance().level == null ? null : IcyGround.below(Minecraft.getInstance().level, place);
        if (ground != null) {
            FrostGround.freeze(ground, sheet, new Vec3(0.0D, 0.0D, 1.0D));
        }
    }

    /**
     * Cold bursts out of a place: ice in the air, frost on the ground, spikes of ice around it.
     *
     * @param low    the place, as the server knows it
     * @param up     how far above it the cold comes from
     * @param height of the spikes
     */
    static void coldBurst(Vec3 low, double up, double strong, IceSheet sheet, int spikes, double height) {
        Vec3 place = low.add(0.0D, up, 0.0D);
        Vec3 ground = onGround(low);
        double radius = sheet.radius();
        iceBurst(place, 0.8D * strong, 6);
        flare(place, 1.7D * strong, COLD, 3.5D, 0.85D);
        sparkBall(place, 1.6D * strong, 14, Tone.FROST, new Vec3(0.0D, 0.3D, 0.0D), 7.0D);
        freezeGround(low, sheet);
        ring(ground, 0.4D, radius * 1.15D, 9.0D, 0.16D);
        crown(ground.add(0.0D, 0.1D, 0.0D), Tone.FROST, (int) Math.round(22.0D * strong), 2.1D * strong, 0.55D, 0.4D, 0.038D, 0.8D, 8.0D);
        lumps(ground, (int) Math.round(4.0D * strong), 0.26D, 0.34D, 0.13D, 0.6D, Canvas.ICE);
        for (int i = 0; i < spikes; i++) {
            Vec3 out = around((i + some() * 0.6D) / spikes * Mth.TWO_PI);
            spike(onGround(ground.add(out.scale(radius * (0.55D + 0.3D * some())))), out.scale(0.5D).add(0.0D, 1.0D, 0.0D).normalize(), height * (0.6D + 0.7D * some()), 0.34D,
                    sheet.life() * (0.5D + 0.3D * some()), 1.0D + some() * 2.0D);
        }
        RunicEffects.shake(ground, 0.6D * strong);
        RunicEffects.sound(ground, SoundEvents.GLASS_BREAK, 0.9D * strong, 0.6D);
        RunicEffects.sound(ground, SoundEvents.PLAYER_HURT_FREEZE, 0.7D * strong, 0.5D);
    }

    /** A block of ice that shoots out of the ground and breaks after a while. It only looks sharp: he has already struck. */
    private static void spike(Vec3 foot, Vec3 lean, double height, double wide, double life, double late) {
        double seed = some();
        RunicEffects.solid(life, late, (canvas, age, part) -> {
            double grown = Curves.smooth(age / SPIKE_GROWS) * (1.0D + 0.12D * Math.max(0.0D, 1.0D - Math.abs(age - 2.4D) / 1.2D));
            canvas.pillar(foot, lean, height * grown, wide * (life - age < 1.2D ? 0.8D : 1.0D), seed);
        });
        RunicEffects.after(late + life, () -> {
            for (int i = 0; i < many(3.0D); i++) {
                shard(foot.add(lean.scale(height * (0.2D + 0.7D * some()))), new Vec3(both() * 0.07D, 0.05D + 0.06D * some(), both() * 0.07D));
            }
        });
    }
}
