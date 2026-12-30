package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.DoubleFunction;

import static com.deriys.divinerelics.entities.client.gauntlet.Bifrost.hue;
import static com.deriys.divinerelics.entities.client.gauntlet.Bifrost.pale;
import static com.deriys.divinerelics.entities.client.runic.Shapes.chance;

/** Everything of Heimdall's Gauntlet that is made of lines and sparks. Each of them is given how many ticks ago it began, and big says how large it is: 1 in the world, less in front of the own eyes. */
@OnlyIn(Dist.CLIENT)
final class BifrostEffects {
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    static final int BANDS = 7;
    /** How long the light stays in the air behind the hand that draws it. */
    static final double STAYS = 5.0D;
    private static final int POINTS = 22;

    private BifrostEffects() {
    }

    /** Two hairlines, split into colours, that run out. */
    static void rings(BifrostBrush brush, Vec3 middle, double from, double to, double part, double strong) {
        if (part <= 0.0D || part >= 1.0D) {
            return;
        }
        double radius = Mth.lerp(1.0D - Math.pow(1.0D - part, 2.4D), from, to);
        double bright = strong * Curves.smooth(part * 6.0D) * Math.pow(1.0D - part, 1.2D);
        double width = 0.013D + 0.012D * (1.0D - part);
        brush.hoop(middle, radius * 1.035D, width * 0.75D, hue(0.0D), bright * 0.55D);
        brush.hoop(middle, radius, width, pale(hue(0.35D), 0.55D), bright);
        brush.hoop(middle, radius * 0.965D, width * 0.75D, hue(1.0D), bright * 0.55D);
        brush.hoop(middle, radius * 0.80D, width * 0.75D, pale(hue(0.2D), 0.3D), bright * 0.6D);
    }

    /**
     * Little squares of light that come off and sink slowly.
     *
     * @param big   how fast they fly and how large they are
     * @param way   where they are carried
     * @param floor they do not sink below that
     */
    static void flecks(BifrostBrush brush, Vec3 from, double ticks, double seed, int count, double big, Vec3 way, double floor) {
        for (int i = 0; i < count; i++) {
            double life = 9.0D + 13.0D * chance(i, seed);
            double age = ticks - chance(i, seed + 1.0D) * 1.6D;
            if (age <= 0.0D || age >= life) {
                continue;
            }
            Vec3 off = new Vec3(chance(i, seed + 2.0D) - 0.5D, chance(i, seed + 3.0D) - 0.34D, chance(i, seed + 4.0D) - 0.5D).normalize();
            double far = (1.0D - Math.pow(0.8D, age)) / 0.2D;
            Vec3 place = from.add(off.scale((0.05D + 0.13D * chance(i, seed + 5.0D)) * big * far)).add(way.scale(far * (0.3D + 0.7D * chance(i, seed + 6.0D))));
            place = new Vec3(place.x, Math.max(floor + 0.03D, place.y - 0.0021D * age * age), place.z);
            double part = age / life;
            double size = (0.016D + 0.016D * chance(i, seed + 7.0D)) * (part > 0.7D ? (1.0D - part) / 0.3D : 1.0D) * Math.sqrt(big) * nearEyes(brush, place);
            if (size > 0.002D) {
                brush.square(place, size, pale(hue(chance(i, seed + 8.0D)), 0.25D + 0.5D * chance(i, seed + 9.0D)), 1.0D);
            }
        }
    }

    /** Sparks right in front of the eyes would be huge. */
    private static double nearEyes(BifrostBrush brush, Vec3 place) {
        double far = place.distanceTo(brush.eye());
        return brush.canvas() == null ? 0.75D * Curves.smooth((far - 0.42D) / 0.5D) : brush.isFirstPerson() ? Curves.smooth((far - 0.6D) / 1.2D) : 1.0D;
    }

    /** A few sparks that come off the burning gauntlet all the time. */
    static void smoulders(BifrostBrush brush, Vec3 stone, double now, double big, double floor) {
        for (int i = 0; i < 3; i++) {
            double life = 26.0D;
            double time = now + i * 9.7D + 4.0D * Bifrost.drifting(i * 3.0D);
            double number = Math.floor(time / life);
            flecks(brush, stone, time - number * life, number * 13.0D % 9973.0D + i * 5.0D + 3.0D, 2, 0.55D * big, Vec3.ZERO, floor);
        }
    }

    /** The light breaks out: a white core and a flat flash. */
    static void flash(BifrostBrush brush, Vec3 place, double ticks, double big) {
        double part = ticks / 5.0D;
        if (ticks < 0.0D || part >= 1.0D) {
            return;
        }
        double left = 1.0D - part;
        brush.square(place, 0.085D * big * left, 0xFFFFFF, 1.0D);
        Vec3 aside = brush.left().scale(0.95D * big * (0.4D + part));
        brush.line(new Vec3[]{place.subtract(aside), place, place.add(aside)}, along -> 0.016D * (1.0D - Math.abs(along * 2.0D - 1.0D)), along -> pale(hue(0.2D), 0.55D),
                along -> left * (1.0D - Math.abs(along * 2.0D - 1.0D) * 0.6D));
        brush.glow(place, 0.85D * big * (0.55D + 0.6D * part), Bifrost.MAIN, 0.85D * left);
    }

    /**
     * What the hand leaves in the air while it draws the light: seven bands side by side, on the way the fist has gone.
     *
     * @param fist  where it was so many ticks after the click
     * @param ticks since the click
     * @param tall  how broad all of them are together
     */
    static void drawn(BifrostBrush brush, DoubleFunction<Vec3> fist, double ticks, double tall, double stays) {
        if (ticks <= GauntletMove.DRAWS || ticks > GauntletMove.HAS_DRAWN + stays) {
            return;
        }
        double from = Math.max(GauntletMove.DRAWS, ticks - stays);
        double to = Math.min(ticks, GauntletMove.HAS_DRAWN);
        Vec3[] way = new Vec3[POINTS + 1];
        for (int i = 0; i <= POINTS; i++) {
            way[i] = fist.apply(Mth.lerp((double) i / POINTS, from, to));
        }
        for (int band = 0; band < BANDS; band++) {
            double part = (double) band / (BANDS - 1);
            Vec3 up = UP.scale(tall * (0.5D - part));
            Vec3[] line = new Vec3[way.length];
            for (int i = 0; i < line.length; i++) {
                line[i] = way[i].add(up);
            }
            brush.line(line, along -> tall * 0.082D, along -> pale(hue(part), 0.55D * Curves.smooth(1.0D - (ticks - Mth.lerp(along, from, to)) / 1.4D)), along -> {
                double tick = Mth.lerp(along, from, to);
                return Curves.smooth((tick - GauntletMove.DRAWS) / 1.2D) * Math.pow(Math.max(0.0D, 1.0D - (ticks - tick) / stays), 1.15D) * 0.92D;
            });
        }
    }

    /**
     * Light that runs from the gauntlet up the arm and round the body.
     *
     * @param middle of the body
     */
    static void runsUp(BifrostBrush brush, Vec3 fist, Vec3 shoulder, Vec3 middle, double ticks) {
        if (ticks <= 0.0D || ticks >= 11.0D) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            double head = Curves.smooth((ticks - i * 0.5D) / 6.0D) * 1.02D;
            double tail = Curves.smooth((ticks - 2.6D - i * 0.5D) / 7.0D);
            if (head - tail < 0.02D) {
                continue;
            }
            Vec3[] way = new Vec3[27];
            for (int j = 0; j < way.length; j++) {
                double along = Mth.lerp(j / 26.0D, tail, head);
                double angle = i * Mth.TWO_PI / 3.0D + along * 9.5D;
                if (along < 0.36D) {
                    way[j] = fist.lerp(shoulder, along / 0.36D).add(brush.left().scale(Math.cos(angle) * 0.19D)).add(brush.up().scale(Math.sin(angle) * 0.19D));
                } else {
                    double down = (along - 0.36D) / 0.64D;
                    double radius = Mth.lerp(Math.sin(down * Math.PI), 0.24D, 0.40D);
                    way[j] = middle.add(Math.cos(angle) * radius * 1.15D, Mth.lerp(down, 0.62D, -1.05D), Math.sin(angle) * radius);
                }
            }
            int color = pale(hue(i / 2.0D), 0.35D);
            brush.line(way, along -> 0.017D * Math.sin(along * Math.PI * 0.5D + 0.2D), along -> color, along -> Curves.smooth(along * 3.0D) * (1.0D - Curves.smooth((ticks - 7.0D) / 4.0D)));
        }
    }

    /**
     * The way of a dodge: a bridge of seven bands from where the wearer stood to where they are now, one over the other through the whole body. It runs after them and is gone when they stand.
     * Through the own eyes it keeps to the edges of the picture.
     */
    static void bridge(BifrostBrush brush, Vec3 from, Vec3 to, double ticks) {
        Vec3 way = to.subtract(from);
        if (ticks <= 0.0D || ticks >= 12.0D || way.length() < 0.05D) {
            return;
        }
        boolean own = brush.isFirstPerson();
        Vec3 level = way.multiply(1.0D, 0.0D, 1.0D).normalize();
        Vec3 aside = UP.cross(level);
        Vec3 shorter = own ? way.subtract(level.scale(0.42D)) : way;
        Vec3 ahead = own ? brush.canvas().view.ahead.multiply(0.95D, 0.0D, 0.95D) : Vec3.ZERO;
        double run = GauntletMove.slides(ticks);
        for (int band = 0; band < BANDS; band++) {
            double part = (double) band / (BANDS - 1);
            double tail = Curves.smooth((ticks - 0.8D - band * 0.22D) / (6.4D + band * 0.35D));
            double head = run * (1.0D - 0.05D * (band * 3 % BANDS) / 6.0D);
            if (head - tail < 0.012D) {
                continue;
            }
            Vec3[] line = new Vec3[19];
            double[] free = new double[line.length];
            for (int i = 0; i < line.length; i++) {
                double along = Mth.lerp(i / 18.0D, tail, head);
                double bow = Math.sin(along * Math.PI);
                line[i] = from.add(shorter.scale(along)).add(aside.scale(0.10D * Math.sin(band * 2.4D) * bow)).add(0.0D, 1.70D - band * 0.225D + 0.07D * bow * (band < 3 ? 1.0D : -0.4D), 0.0D).add(ahead);
                free[i] = own ? besideTheMiddle(brush, line[i]) : 1.0D;
            }
            double width = (own ? 0.022D : 0.044D) * (1.0D - 0.55D * Curves.smooth(ticks / 10.0D));
            double ends = 0.95D * (1.0D - Curves.smooth((ticks - 6.0D) / 5.0D));
            brush.line(line, along -> width * Math.sin(Math.min(1.0D, along * 1.6D) * Math.PI / 2.0D), along -> pale(hue(part), 0.16D + 0.5D * along * along * (1.0D - Curves.smooth(ticks / 5.0D))),
                    along -> free[(int) Math.round(along * 18.0D)] * ends * Curves.smooth(along * 2.2D));
        }
    }

    /** 0 in the middle of the own picture, where one looks, and 1 at its sides. */
    private static double besideTheMiddle(BifrostBrush brush, Vec3 place) {
        Vec3 seen = place.subtract(brush.eye());
        double ahead = seen.dot(brush.canvas().view.ahead);
        return ahead <= 0.05D ? 1.0D : Curves.smooth((Math.abs(seen.dot(brush.left())) / ahead - 0.5D) / 0.43D);
    }

    /** The light goes back into the stone: rings that close. */
    static void inward(BifrostBrush brush, Vec3 stone, double part, double big) {
        if (part <= 0.0D || part >= 1.0D) {
            return;
        }
        double radius = Mth.lerp(Curves.smooth(part), 1.05D, 0.06D) * big;
        double strong = 0.9D * Math.pow(Math.sin(Math.PI * part), 0.7D);
        double width = 0.007D * big + 0.002D;
        brush.hoop(stone, radius * 1.03D, width, hue(0.0D), strong);
        brush.hoop(stone, radius, width, pale(hue(0.35D), 0.5D), strong);
        brush.hoop(stone, radius * 0.96D, width, hue(1.0D), strong);
    }

    /** One star of light on the stone, once. */
    static void glint(BifrostBrush brush, Vec3 stone, double ticks, double big) {
        double part = ticks / 7.0D;
        double size = 0.34D * big * Math.sin(Math.PI * Math.min(1.0D, part * 1.15D + 0.08D));
        if (part < 0.0D || part > 1.0D || size <= 0.0D) {
            return;
        }
        int color = pale(hue(0.3D), 0.7D);
        for (Vec3 way : new Vec3[]{brush.left().scale(size), brush.up().scale(size * 0.7D)}) {
            brush.line(new Vec3[]{stone.subtract(way), stone, stone.add(way)}, along -> 0.020D * big * (1.0D - Math.abs(along * 2.0D - 1.0D)), along -> color, along -> 1.0D - Math.abs(along * 2.0D - 1.0D) * 0.5D);
        }
        brush.glow(stone, 0.35D * big, Bifrost.MAIN, 0.7D * (1.0D - part));
    }

    /**
     * Violet eyes, as Heimdall has them. Whoever runs draws a short line of light behind them.
     *
     * @param heads where the head is now and was shortly before, the newest first
     */
    static void eyes(BifrostBrush brush, Joint[] heads, double strong) {
        Joint head = heads[0];
        if (strong <= 0.02D || head.z().scale(-1.0D).dot(brush.eye().subtract(head.place())) < 0.0D) {
            return; // from behind
        }
        for (int side = -1; side <= 1; side += 2) {
            eye(brush, head, side > 0 ? 1.0D : -2.0D, pale(0xCC47FF, 0.45D), strong);
            eye(brush, head, side > 0 ? 2.0D : -3.0D, 0x9E33F2, strong);
            brush.glow(head.at(side * 2.0D, -3.5D, -4.3D), 0.12D, 0x9E3DFF, 0.55D * strong);
            Vec3[] way = new Vec3[heads.length];
            for (int i = 0; i < way.length; i++) {
                way[i] = heads[i].at(side * 2.2D, -3.5D, -4.2D);
            }
            if (way[0].distanceTo(way[way.length - 1]) > 0.12D) {
                brush.line(way, along -> 0.020D * (1.0D - along), along -> 0xB84DFF, along -> 0.75D * strong * (1.0D - along));
            }
        }
    }

    /** One pixel of the face. */
    private static void eye(BifrostBrush brush, Joint head, double x, int color, double strong) {
        brush.face(head.at(x, -4.0D, -4.07D), head.at(x, -3.0D, -4.07D), head.at(x + 1.0D, -3.0D, -4.07D), head.at(x + 1.0D, -4.0D, -4.07D), color, strong);
    }

    /** From how a player sees it (to the left, up, ahead) to how their picture is drawn (to the right, up, towards the eyes). */
    static Vec3 inView(Vec3 v, boolean leftHanded) {
        return new Vec3(leftHanded ? v.x : -v.x, v.y, -v.z);
    }

    static Turn inView(Turn arm, boolean leftHanded) {
        Turn turn = Turn.y(180.0D).times(arm).times(Turn.x(180.0D));
        return leftHanded ? turn.mirrored() : turn;
    }
}
