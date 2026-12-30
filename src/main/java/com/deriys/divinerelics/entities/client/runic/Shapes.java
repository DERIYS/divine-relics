package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.particle.FrostParticle;
import com.deriys.divinerelics.entities.client.render.ThrownSpearDrawing;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The shapes that the effects of the runic attacks are made of: bursts, crowns, rings, waves, lumps of ice. */
@OnlyIn(Dist.CLIENT)
public final class Shapes {
    /**
     * The colours that everything of one kind shares.
     *
     * @param palette of its sheets
     * @param colors  of its sparks and lines
     */
    public record Tone(FireColors.Palette palette, int... colors) {
        public static final Tone FIRE = new Tone(FireColors.FIRE, 0xFFDB80, 0xFF8524, 0xFF570F);
        public static final Tone FROST = new Tone(FireColors.FROST, 0xFFFFFF, 0x8CD9FF, 0x5CB3FF);
        public static final Tone WIND = new Tone(FireColors.WIND, 0xFFFFFF, 0xF0F6FA, 0xFFD675);
        public static final Tone LIGHTNING = new Tone(FireColors.LIGHTNING, 0xEDFCFF, 0x9CEBFF, 0x4CC3F8);

        public int color(int i) {
            return this.colors[Math.floorMod(i, this.colors.length)];
        }
    }

    public static final int COLD = 0x8CD9FF;
    public static final int PURE = 0xFFFFFF;
    public static final int AIR = 0xF0F6FA;
    public static final int GOLD = 0xEDCC73;
    public static final int SUN = 0xFFD675;
    public static final int FIRE = 0xFF8524;
    public static final int HOT = 0xFFDB80;
    public static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    /** Shorter than this a beam is not drawn. */
    private static final double SHORTEST_BEAM = 0.2D;

    private Shapes() {
    }

    // ---------------------------------------------------------------- chance

    public static RandomSource random() {
        return BladesFire.random();
    }

    /** Between 0 and 1. */
    public static double some() {
        return BladesFire.random().nextDouble();
    }

    /** Between -1 and 1. */
    public static double both() {
        return BladesFire.both();
    }

    /** Always the same for the same two numbers, between 0 and 1. */
    public static double chance(double seed, double number) {
        return Mth.frac(Math.sin(seed * 127.1D + number * 311.7D + 0.5D) * 43758.5453D);
    }

    public static Vec3 any(double much) {
        return new Vec3(both(), both(), both()).scale(much);
    }

    /** How many pieces the player wants to see of so many. */
    public static int many(double count) {
        return (int) Math.round(count * BladesFire.amount());
    }

    /** All around, seen from above. */
    public static Vec3 around(double angle) {
        return new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
    }

    /** Two directions across a third one and each other. */
    public static Vec3[] across(Vec3 way) {
        Vec3 x = way.cross(Math.abs(way.y) > 0.9D ? new Vec3(1.0D, 0.0D, 0.0D) : UP).normalize();
        return new Vec3[]{x, way.cross(x)};
    }

    // ---------------------------------------------------------------- particles

    public static void flake(Vec3 place, Vec3 speed) {
        FrostParticle.add(DRParticles.FROST_FLAKE.get(), place, speed, 1.0F);
    }

    public static void shard(Vec3 place, Vec3 speed) {
        FrostParticle.add(DRParticles.FROST_SHARD.get(), place, speed, 1.0F);
    }

    public static void mist(Vec3 place, Vec3 speed, double size) {
        FrostParticle.add(DRParticles.FROST_MIST.get(), place, speed, (float) (size * 5.0D));
    }

    public static void splinter(Vec3 place, Vec3 speed) {
        FrostParticle.add(DRParticles.SPEAR_SHARD.get(), place, speed, 1.0F);
    }

    /** Dust that is blown away along the ground. */
    public static void puffs(Vec3 place, int count, double speed) {
        for (int i = 0; i < many(count); i++) {
            Vec3 way = around(some() * Mth.TWO_PI);
            mist(place.add(way.scale(0.3D)).add(0.0D, 0.1D, 0.0D), way.scale(speed * (0.5D + some())).add(0.0D, 0.012D, 0.0D), 0.24D + 0.16D * some());
        }
    }

    /** The first moment of a hit: a bright point that is gone at once. */
    public static void flash(Vec3 place, double size, int color) {
        RunicEffects.light(2.6D, 0.0D, (canvas, age, part) -> {
            double now = size * (0.6D + 0.5D * part) * (1.0D - 0.5D * part);
            canvas.spot(place, now * 0.34D, color, 1.0D - part * 0.5D);
            canvas.spot(place, now * 0.18D, PURE, 1.0D);
        });
    }

    /** Dust and little stones out of the ground. */
    public static void stones(Vec3 place, int count, double speed) {
        ClientLevel level = RunicEffects.level();
        if (level != null) {
            FireWheelEffects.dust(level, place, many(count), speed);
        }
    }

    /** Something heavy has come down: stones jump up and dust rolls away over the ground. @param strong 1 for a big step */
    public static void dust(Vec3 ground, double strong) {
        stones(ground, (int) Math.round(11.0D * strong), 0.14D * Math.sqrt(strong));
        puffs(ground, (int) Math.round(9.0D * strong), 0.15D * Math.sqrt(strong));
    }

    public static void ember(Vec3 place, Vec3 speed, double life, double size) {
        BladesFire.spark(BladesFire.now(), place, speed, life, -0.004D, size);
    }

    // ---------------------------------------------------------------- sparks and light

    /** A spark that is drawn as a line along its way. */
    public static void dash(Vec3 place, Vec3 speed, int color, double life, double gravity, double length) {
        RunicEffects.dash(place, speed, color, life, 0.0D, 0.86D, gravity, length, 0.022D + 0.016D * some());
    }

    /** The same, but nothing holds it back. */
    public static void streams(Vec3 place, Vec3 speed, int color, double life, double length) {
        RunicEffects.dash(place, speed, color, life, 0.0D, 0.98D, 0.0D, length, 0.022D + 0.016D * some());
    }

    /** Light in the air that flares up and goes out. */
    public static void flare(Vec3 place, double size, int color, double life, double strong) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> canvas.glow(place, size * (0.55D + 0.6D * (1.0D - (1.0D - part) * (1.0D - part))), color, strong * Math.pow(1.0D - part, 1.4D)));
    }

    /** Light on the ground. */
    public static void lights(Vec3 place, double radius, int color, double life, double strong) {
        Vec3 ground = RunicEffects.onGround(place);
        float[] heights = RunicEffects.heights(ground, radius);
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> canvas.shine(ground, radius * (0.5D + 0.5D * (1.0D - Math.pow(1.0D - part, 3.0D))), heights, color, strong * Math.pow(1.0D - part, 1.3D)));
    }

    /** Strength that gathers in a weapon: sparks are drawn to a point. */
    public static void gather(Vec3 place, Tone tone, int count, double far) {
        for (int i = 0; i < many(count); i++) {
            Vec3 way = any(1.0D).normalize();
            double from = far * (0.6D + 0.6D * some());
            RunicEffects.dash(place.add(way.scale(from)), way.scale(-from / 8.0D), tone.color(i), 8.0D, 0.0D, 1.0D, 0.0D, 2.2D, 0.018D);
        }
    }

    private record Ray(Vec3 way, double speed, double from, double length, double width, int color, double life) {
    }

    /**
     * The crown of a blow into the ground: many pointed lines shoot out of it, up and outwards, slow down and break into sparks.
     *
     * @param steep 0 for a flat one, 1 for one that goes up
     * @param from  how far from the middle they begin
     */
    public static void crown(Vec3 place, Tone tone, int count, double far, double steep, double from, double width, double length, double life) {
        int rays = many(count);
        Ray[] all = new Ray[rays];
        for (int i = 0; i < rays; i++) {
            double angle = (i + some()) / rays * Mth.TWO_PI;
            double up = (0.10D + steep * (0.25D + 0.95D * some())) * (0.75D + 0.5D * some());
            all[i] = new Ray(around(angle).scale(Math.cos(up)).add(0.0D, Math.sin(up), 0.0D), far * (0.55D + 0.6D * some()) * 0.42D, from * (0.7D + 0.6D * some()), length * (0.5D + 0.9D * some()),
                    width * (0.5D + 0.9D * some()), tone.color(i), life * (0.6D + 0.4D * some()));
        }
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            for (Ray ray : all) {
                double over = age / ray.life;
                if (over < 1.0D) {
                    Vec3 head = place.add(ray.way.scale(ray.from + ray.speed * (1.0D - Math.pow(0.62D, age)) / 0.38D)).subtract(0.0D, 0.01D * age * age, 0.0D);
                    canvas.dart(head.subtract(ray.way.scale(ray.length * Math.min(1.0D, age * 0.7D) * (1.0D - over * 0.75D))), head, ray.width * (1.0D - 0.5D * over), ray.color, 1.0D - over * over);
                }
            }
        });
        for (int i = 0; i < rays * 0.45D; i++) {
            Ray ray = all[random().nextInt(rays)];
            RunicEffects.dash(place.add(ray.way.scale(ray.from + ray.speed * 1.7D)), ray.way.scale(0.10D + 0.16D * some()), ray.color, 9.0D + 10.0D * some(), 3.0D + 4.0D * some(), 0.86D, 0.02D, 1.1D, 0.025D);
        }
    }

    /**
     * A whole ball of sparks that flies apart around a point.
     *
     * @param way they fly more in this direction
     */
    public static void sparkBall(Vec3 place, double radius, int count, Tone tone, Vec3 way, double life) {
        int rays = many(count);
        Ray[] all = new Ray[rays];
        for (int i = 0; i < rays; i++) {
            all[i] = new Ray(any(1.0D).normalize().add(way.scale(0.55D * some())).normalize(), radius * (0.55D + 0.6D * some()) * 0.40D, 0.16D * radius, radius * (0.22D + 0.4D * some()), 0.018D + 0.020D * some(),
                    tone.color(i), life * (0.6D + 0.4D * some()));
        }
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            for (Ray ray : all) {
                double over = age / ray.life;
                if (over < 1.0D) {
                    Vec3 head = place.add(ray.way.scale(ray.from + ray.speed * (1.0D - Math.pow(0.60D, age)) / 0.40D));
                    canvas.dart(head.subtract(ray.way.scale(ray.length * Math.min(1.0D, age * 0.8D) * (1.0D - over * 0.7D))), head, ray.width, ray.color, 1.0D - over * over);
                }
            }
        });
        for (int i = 0; i < rays * 0.5D; i++) {
            Ray ray = all[random().nextInt(rays)];
            RunicEffects.dash(place.add(ray.way.scale(0.7D * radius)), ray.way.scale(0.06D + 0.10D * some()), ray.color, 10.0D + 12.0D * some(), 3.0D + 3.0D * some(), 0.86D, 0.022D, 1.0D, 0.025D);
        }
    }

    /** A ring of short rays around the way of a thrust. */
    public static void wheel(Vec3 place, Vec3 way, double radius, Tone tone, double life, int count) {
        Vec3[] axes = across(way);
        double turned = some() * Mth.TWO_PI;
        int rays = Math.max(6, many(count));
        Ray[] all = new Ray[rays];
        for (int i = 0; i < rays; i++) {
            double angle = turned + (i + some() * 0.6D) / rays * Mth.TWO_PI;
            all[i] = new Ray(axes[0].scale(Math.cos(angle)).add(axes[1].scale(Math.sin(angle))), 0.0D, 0.0D, 0.45D + 0.55D * some(), 0.024D, tone.color(i), life);
        }
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double outer = radius * (1.0D - Math.pow(1.0D - part, 2.4D));
            double inner = outer * (0.35D + 0.55D * part);
            for (Ray ray : all) {
                canvas.dart(place.add(ray.way.scale(inner)), place.add(ray.way.scale(inner + (outer - inner) * (0.5D + ray.length))), ray.width, ray.color, 1.0D - part * part);
            }
        });
        windRing(place, way, radius * 0.25D, radius * 0.95D, life, 0.0D, AIR);
    }

    // ---------------------------------------------------------------- air

    /** A thin ring of moving air that widens. */
    public static void windRing(Vec3 place, Vec3 way, double from, double to, double life, double late, int color) {
        Vec3[] axes = across(way);
        double turned = some() * Mth.TWO_PI;
        RunicEffects.light(life, late, (canvas, age, part) -> {
            double radius = Mth.lerp(1.0D - Math.pow(1.0D - part, 2.2D), from, to);
            for (int k = 0; k < 3; k++) {
                Vec3[] points = new Vec3[13];
                for (int i = 0; i < points.length; i++) {
                    double angle = turned + k * Mth.TWO_PI / 3.0D + i / 12.0D * 1.75D + age * 0.12D;
                    points[i] = place.add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
                }
                canvas.ribbon(points, 0.030D * (1.0D - 0.4D * part), color, 0.85D * (1.0D - part), false);
            }
        });
    }

    /** A small ball of wind: bent lines that run around a point and drift apart. */
    public static void windBall(Vec3 place, double radius, double life, int count, double late) {
        for (int k = 0; k < many(count); k++) {
            Vec3 x = any(1.0D).normalize();
            Vec3 y = x.cross(any(1.0D).add(0.0D, 0.0D, 0.01D).normalize()).normalize();
            double start = some() * Mth.TWO_PI;
            double speed = (random().nextBoolean() ? -1.0D : 1.0D) * (0.30D + 0.20D * some());
            double wide = 0.75D + 0.45D * some();
            RunicEffects.light(life, late, (canvas, age, part) -> {
                double far = radius * wide * (0.45D + 0.75D * (1.0D - (1.0D - part) * (1.0D - part)));
                Vec3[] points = new Vec3[10];
                for (int i = 0; i < points.length; i++) {
                    double angle = start + speed * age + i / 9.0D * 1.5D;
                    points[i] = place.add(x.scale(Math.cos(angle) * far)).add(y.scale(Math.sin(angle) * far));
                }
                canvas.ribbon(points, 0.026D, AIR, 0.95D * (1.0D - part * part), false);
            });
        }
        for (int i = 0; i < many(count * 0.6D); i++) {
            Vec3 way = any(1.0D).add(0.0D, 0.4D, 0.0D).normalize();
            splinter(place.add(way.scale(0.15D)), way.scale(0.12D + 0.16D * some()));
        }
    }

    /** Where a line of air is after so many blocks or turns. */
    @FunctionalInterface
    public interface Path {
        Vec3 at(double way);
    }

    /** A line of air that runs along a path. */
    public static void streak(Path path, double life, double speed, double length, double width, int color, double strong) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            Vec3[] points = new Vec3[15];
            for (int i = 0; i < points.length; i++) {
                points[i] = path.at(speed * age - length * i / 14.0D);
            }
            canvas.ribbon(points, width, color, strong * Math.min(1.0D, part * 6.0D) * Curves.smooth((1.0D - part) * 3.2D), true);
        });
    }

    /** Curtains of light that rise around a place. */
    public static void curtains(Vec3 place, double radius, int count, double height, Tone tone, double life) {
        for (int i = 0; i < count; i++) {
            double angle = (i + 0.6D * some()) / count * Mth.TWO_PI;
            Vec3 foot = place.add(around(angle).scale(radius));
            double high = height * (0.6D + 0.6D * some());
            double wide = 0.09D + 0.12D * some();
            double seed = some() * 40.0D;
            int color = tone.color(i);
            RunicEffects.light(life * (0.7D + 0.4D * some()), some() * 3.0D, (canvas, age, part) -> {
                double strong = 0.34D * Curves.smooth(age / 3.0D) * Curves.smooth((1.0D - part) * 2.2D) * (canvas.view.firstPerson ? 0.3D : 1.0D) * (0.75D + 0.25D * Math.sin(canvas.now() * 0.9D + seed));
                canvas.curtain(foot, high * (0.5D + 0.5D * Curves.smooth(age / 5.0D)), wide, color, strong);
            });
        }
    }

    // ---------------------------------------------------------------- waves

    /** Two sheets that run outwards: one stands up from the ground, the other one is a flat blade in it. */
    private static void crescent(Canvas canvas, Vec3 middle, Vec3 ahead, double radius, double half, double part, double seed, double height, double flat, double wide, double strong, Tone tone) {
        boolean whole = half >= 179.0D;
        int count = whole ? 44 : 26;
        double power = Curves.smooth((1.0D - part) * 3.4D) * strong;
        double start = Mth.atan2(ahead.x, ahead.z);
        Canvas.Edge last = null;
        Canvas.Edge lastFlat = null;
        for (int i = 0; i <= count; i++) {
            double angle = ((double) i / count * 2.0D - 1.0D) * half * Mth.DEG_TO_RAD;
            double full = whole ? 0.86D + 0.14D * Math.sin((i % count) * 2.7D + seed) : 1.0D - Math.pow(Math.abs(angle) / (half * Mth.DEG_TO_RAD), 2.4D);
            Vec3 out = new Vec3(Math.sin(start + angle), 0.0D, Math.cos(start + angle));
            Vec3 foot = canvas.ground(middle.add(out.scale(radius)), middle.y);
            double high = height * full;
            Canvas.Edge edge = new Canvas.Edge(foot.add(0.0D, 0.03D, 0.0D), foot.subtract(out.scale(0.21D * height)).add(0.0D, 0.03D + high, 0.0D), angle * radius, height, full * power);
            if (last != null) {
                canvas.sheet(last, edge, seed, 0.6D, false, tone.palette);
            }
            last = edge;
            if (flat > 0.0D) {
                double broad = 1.15D * wide;
                Canvas.Edge blade = new Canvas.Edge(foot.subtract(out.scale(broad * full)).add(0.0D, flat, 0.0D), foot.add(out.scale(0.22D)).add(0.0D, flat + 0.04D, 0.0D), angle * radius, 1.3D, full * power);
                if (lastFlat != null) {
                    canvas.sheet(lastFlat, blade, seed + 7.0D, 0.6D, false, tone.palette);
                }
                lastFlat = blade;
            }
        }
    }

    /**
     * What a {@link Wave} looks like.
     *
     * @param height how high it is
     * @param flat   how high the flat blade in it is, 0 for none
     * @param chips  how much it throws up in every tick
     */
    public static void wave(Vec3 middle, Vec3 ahead, Wave.Shape shape, Tone tone, double height, double flat, double wide, double strong, int chips) {
        double seed = some() * 90.0D;
        double life = (shape.far() - shape.from()) / shape.speed() + 3.0D;
        boolean whole = shape.half() >= 179.0D;
        RunicEffects.solid(life, 0.0D, (canvas, age, part) -> crescent(canvas, middle, ahead, shape.from() + shape.speed() * age, whole ? shape.half() : shape.half() * Curves.smooth(0.35D + age / 3.0D), part, seed,
                height, flat, wide, strong, tone));
        double start = Mth.atan2(ahead.x, ahead.z);
        RunicEffects.every((int) ((shape.far() - shape.from()) / shape.speed()), age -> {
            double radius = shape.from() + shape.speed() * age;
            for (int i = 0; i < many(chips); i++) {
                double angle = start + both() * shape.half() * 0.94D * Mth.DEG_TO_RAD;
                Vec3 out = new Vec3(Math.sin(angle), 0.0D, Math.cos(angle));
                Vec3 place = middle.add(out.scale(radius));
                if (tone == Tone.FROST) {
                    shard(place.add(0.0D, 0.15D + 0.9D * some(), 0.0D), out.scale(0.22D + 0.14D * some()).add(0.0D, 0.07D + 0.08D * some(), 0.0D));
                    if (i % 2 == 1) {
                        mist(place.add(0.0D, 0.15D, 0.0D), out.scale(0.2D), 0.4D);
                    }
                } else if (tone == Tone.FIRE) {
                    ember(place.add(0.0D, 0.2D + 0.5D * some(), 0.0D), out.scale(0.2D).add(0.0D, 0.06D * some(), 0.0D), 8.0D, 0.06D);
                    if (i % 3 == 0) {
                        flame(place, 6.0D + 4.0D * some(), 0.8D, 0.55D);
                    }
                } else {
                    puffs(place, 1, 0.12D);
                }
                dash(place.add(0.0D, 0.1D + 0.7D * some(), 0.0D), out.scale(0.34D + 0.2D * some()).add(0.0D, 0.10D + 0.14D * some(), 0.0D), tone.color(i), 7.0D + 5.0D * some(), 0.018D, 1.5D);
            }
        });
    }

    // ---------------------------------------------------------------- ice, earth

    /** Ice bursts: splinters fly, flakes hang in the air, mist rolls out along the ground. */
    public static void iceBurst(Vec3 place, double big, int mist) {
        double fast = Math.sqrt(big);
        for (int i = 0; i < many(12.0D * big); i++) {
            Vec3 way = new Vec3(both(), some() * 0.9D + 0.25D, both()).normalize();
            shard(place.add(way.scale(0.15D * big)), way.scale((0.14D + 0.18D * some()) * fast));
        }
        for (int i = 0; i < many(9.0D * big); i++) {
            Vec3 way = new Vec3(both(), both() * 0.6D + 0.3D, both()).normalize();
            flake(place.add(way.scale(0.2D * big)), way.scale(0.08D + 0.10D * some()));
        }
        for (int i = 0; i < many(mist * big); i++) {
            Vec3 way = around(some() * Mth.TWO_PI);
            mist(place.add(way.scale(0.25D * big)).add(0.0D, 0.05D + 0.3D * some(), 0.0D), way.scale((0.10D + 0.12D * some()) * fast).add(0.0D, 0.02D, 0.0D), (0.30D + 0.2D * some()) * fast);
        }
    }

    /** Lumps of a block that are blown out of the ground, fall back and lie there for a moment. */
    public static void lumps(Vec3 place, int count, double size, double up, double out, double from, ResourceLocation block) {
        for (int i = 0; i < many(count); i++) {
            Vec3 way = around(some() * Mth.TWO_PI);
            Vec3 speed = way.scale(out * (0.4D + some())).add(0.0D, up * (0.6D + 0.6D * some()), 0.0D);
            Vec3 start = place.add(way.scale(from * some())).add(0.0D, 0.05D, 0.0D);
            double seed = some();
            double large = size * (0.5D + 0.9D * some());
            double gravity = 0.055D;
            double lands = 2.0D * speed.y / gravity + 2.0D;
            RunicEffects.solid(Math.min(lands + 7.0D, 40.0D), some() * 1.2D, (canvas, age, part) -> {
                double flown = Math.min(age, lands);
                Vec3 now = new Vec3(start.x + speed.x * flown, Math.max(place.y + large * 0.3D, start.y + speed.y * flown - gravity * flown * flown * 0.5D), start.z + speed.z * flown);
                lump(canvas, now, large * (part > 0.85D ? (1.0D - part) / 0.15D : 1.0D), flown, seed, block);
            });
        }
    }

    public static void lump(Canvas canvas, Vec3 place, double size, double turned, double seed, ResourceLocation block) {
        Turn turn = Turn.y(seed * 360.0D + turned * 17.0D).times(Turn.x(turned * (14.0D + 20.0D * seed)));
        int light = canvas.lightAt(place.add(0.0D, 0.3D, 0.0D));
        canvas.box(place, turn, new Vec3(size, size * 0.72D, size * 0.85D), Canvas.sprite(block), 0xFFFFFF, block == Canvas.ICE ? Canvas.icy(light) : light, seed);
    }

    /** Lumps of whatever the ground is made of. */
    public static void rubble(Vec3 ground, int count, double size, double up, double out) {
        lumps(ground, count, size, up, out, 0.6D, earthAt(ground));
    }

    /** The block that the ground there is made of, as a picture. */
    public static ResourceLocation earthAt(Vec3 place) {
        ClientLevel level = RunicEffects.level();
        if (level != null) {
            BlockState ground = level.getBlockState(new BlockPos(place.x, place.y - 0.2D, place.z));
            if (!ground.isAir() && ground.getFluidState().isEmpty()) {
                return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(ground).getName();
            }
        }
        return Canvas.STONE;
    }

    // ---------------------------------------------------------------- fire

    /** A flame that stands on the ground for a while. */
    public static void flame(Vec3 place, double life, double height, double width) {
        int shift = random().nextInt(100);
        RunicEffects.solid(life, 0.0D, (canvas, age, part) -> {
            double grown = Curves.smooth(age / 2.5D) * Curves.smooth((1.0D - part) * 4.0D);
            canvas.flame(place, width * (0.7D + 0.3D * grown), height * (0.45D + 0.55D * grown), 0.55D + 0.4D * grown, shift);
        });
    }

    /** An explosion of fire as in the game: the one of the fire wheel, and on top of it a crown of burning lines, sparks and light. */
    public static void inferno(LivingEntity owner, Vec3 ground, double size, double dense, double steep, Vec3 way) {
        ClientLevel level = RunicEffects.level();
        if (level == null) {
            return;
        }
        FireWheelEffects.blast(level, owner, ground, size, dense, way);
        Vec3 middle = ground.add(0.0D, 0.3D * size, 0.0D);
        crown(ground.add(0.0D, 0.1D, 0.0D), Tone.FIRE, (int) Math.round(34.0D * size), 1.5D * size, steep, 0.35D * size, 0.045D * Math.sqrt(size), 0.62D * size, 11.0D + size);
        flare(middle, 2.1D * size, FIRE, 8.0D, 1.0D);
        flare(ground.add(0.0D, 0.2D, 0.0D), 1.1D * size, HOT, 4.0D, 1.0D);
        lights(ground, 3.1D * size, FIRE, 20.0D, 1.0D);
        for (int i = 0; i < many(16.0D * size); i++) {
            Vec3 out = new Vec3(both(), some() * 0.9D + 0.15D, both()).normalize();
            dash(ground.add(out.scale(0.4D * size)), out.scale((0.22D + 0.36D * some()) * Math.sqrt(size)), Tone.FIRE.color(i), 12.0D + 12.0D * some(), 0.03D, 1.8D);
        }
    }

    /** Where something is that was thrown and arrives after so many ticks. */
    public static Vec3 thrown(Vec3 from, Vec3 to, double arrives, double age) {
        double gravity = 0.055D;
        double part = age / arrives;
        double up = gravity * arrives * arrives * 0.5D / arrives;
        return from.lerp(to, part).add(0.0D, up * age - gravity * age * age * 0.5D, 0.0D);
    }

    /** A streamer of fire that shoots up, bends over and comes down. */
    public static void streamer(Vec3 from, Vec3 to, int arrives, double width, double length) {
        double seed = some() * 60.0D;
        RunicEffects.solid(arrives + 3.0D, 0.0D, (canvas, age, part) -> {
            double head = Math.min(age, arrives);
            Vec3[] points = new Vec3[10];
            for (int i = 0; i < points.length; i++) {
                points[i] = thrown(from, to, arrives, Math.max(0.0D, head - i / 9.0D * Math.min(length, age)));
            }
            if (age > 1.0D) {
                canvas.band(points, u -> width * (1.0D - 0.55D * u), u -> (1.0D - 0.85D * u) * (age > arrives ? 1.0D - (age - arrives) / 3.0D : 1.0D), seed, FireColors.FIRE, 12.0D);
            }
            if (age < arrives) {
                canvas.fireBall(points[0], width * 1.35D, age, true);
            }
        });
        RunicEffects.light(arrives, 0.0D, (canvas, age, part) -> canvas.glow(thrown(from, to, arrives, age), width * 5.0D, FIRE, 0.7D));
    }

    // ---------------------------------------------------------------- spears

    /** A whole spear that flies. */
    public static void spear(Canvas canvas, Vec3 tip, Vec3 way, double spin) {
        Vec3 place = tip.subtract(way.scale(0.75D)).subtract(canvas.view.eye);
        PoseStack poseStack = canvas.view.poseStack;
        poseStack.pushPose();
        poseStack.translate(place.x, place.y, place.z);
        PlayerPose.turn(poseStack, Turn.between(UP, way).times(Turn.y(spin)));
        ThrownSpearDrawing.draw(poseStack, canvas.buffers(), canvas.lightAt(tip), -1.0D);
        poseStack.popPose();
    }

    public static Vec3 middle(LivingEntity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
    }

    public static Vec3 ahead(float yaw) {
        return Wielder.ahead(yaw);
    }

    // ---------------------------------------------------------------- a beam

    /**
     * A beam of ice: the frost that streams along it. {@link #frostBeamLight} belongs to it.
     *
     * @param own whether it begins right in front of the eyes, where it is thinner
     */
    public static void frostBeam(Canvas canvas, Vec3 from, Vec3 to, boolean own) {
        Vec3 whole = to.subtract(from);
        double length = whole.length();
        if (length < SHORTEST_BEAM) {
            return;
        }
        Vec3[] axes = across(whole.scale(1.0D / length));
        for (int i = 0; i < 3; i++) {
            double angle = i * Math.PI / 3.0D;
            Vec3 side = axes[0].scale(Math.cos(angle)).add(axes[1].scale(Math.sin(angle)));
            double near = 0.17D * (own ? 0.55D : 0.75D);
            double wide = 0.17D * 1.45D * (0.9D + 0.1D * Math.sin(canvas.now() * 2.3D + i));
            canvas.sheet(new Canvas.Edge(from.subtract(side.scale(near)), from.add(side.scale(near)), 0.0D, near * 2.0D, 1.0D),
                    new Canvas.Edge(to.subtract(side.scale(wide)), to.add(side.scale(wide)), length, wide * 2.0D, 1.0D), i * 60.0D, 14.0D, true, FireColors.FROST);
        }
    }

    /** The light of a beam of ice: lines that wind along it, and a glow at both of its ends. */
    public static void frostBeamLight(Canvas canvas, Vec3 from, Vec3 to, boolean own) {
        Vec3 whole = to.subtract(from);
        double length = whole.length();
        if (length < SHORTEST_BEAM) {
            return;
        }
        Vec3 way = whole.scale(1.0D / length);
        Vec3[] axes = across(way);
        double now = canvas.now();
        int count = Math.max(3, (int) Math.ceil(length * 2.2D));
        for (int k = 0; k < 3; k++) {
            Vec3[] points = new Vec3[count + 1];
            for (int i = 0; i <= count; i++) {
                double along = (double) i / count * length;
                double angle = k * Mth.TWO_PI / 3.0D + along * 1.5D - now * 0.8D;
                double radius = (0.2D + 0.015D * along) * Math.min(1.0D, along * 1.2D + 0.2D);
                points[i] = from.add(way.scale(along)).add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
            }
            canvas.ribbon(points, 0.016D, k == 0 ? PURE : 0xD6F3FA, 0.8D, false);
        }
        double end = 0.16D + 0.05D * Math.sin(now * 3.0D);
        canvas.spot(to, end * 1.6D, 0xD6F3FA, 0.55D);
        canvas.spot(to, end * 0.88D, PURE, 0.9D);
        canvas.spot(from, own ? 0.05D : 0.13D, PURE, 0.8D);
        canvas.glow(from, own ? 0.42D : 0.75D + 0.12D * Math.sin(now * 2.3D), COLD, 0.95D);
        canvas.glow(to, 0.95D + 0.15D * Math.sin(now * 1.7D), COLD, 0.9D);
    }
}
