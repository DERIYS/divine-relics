package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.resources.ResourceLocation;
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

/**
 * Her death. What falls is only the shell: her light gathers in threads above her and becomes a bird of light, while the shell turns to ash and is blown away. The bird beats its wings twice and flies off,
 * and the last light rises from the ground under it, lifts off and fades.
 */
@OnlyIn(Dist.CLIENT)
final class SigrunFarewell {
    private static final ResourceLocation ASH = new ResourceLocation("block/gravel");
    /** The seconds at which the threads begin, the bird is born, it leaves, and nothing of it is left. */
    private static final double THREADS = 2.95D;
    private static final double BORN = 3.25D;
    private static final double LEAVES = 5.05D;
    private static final double GONE = 6.5D;
    /** Where the threads come from. */
    private static final String[] ALL_OF_HER = {"right_tip", "right_blade", "right_short_3", "left_tip", "left_blade", "left_short_3", "right_fingers", "left_fingers", "right_toes", "left_toes", "head", "body"};
    /** Where ash comes off. */
    private static final String[] SHELL = {"chest", "body", "right_elbow", "left_elbow", "right_wrist", "left_wrist", "right_shin", "left_shin", "head"};

    private final SigrunShow show;
    /** Where the bird is made: above her back as she lies there. */
    private Vec3 heart = Vec3.ZERO;

    SigrunFarewell(SigrunShow show) {
        this.show = show;
    }

    void show(int tick) {
        if (this.heart == Vec3.ZERO && tick >= BossMove.ticks(THREADS)) { // also for whoever only comes now
            this.heart = this.show.of("chest").add(0.0D, 1.55D, 0.0D);
        }
        if (tick == 0) {
            Vec3 chest = this.show.of("chest");
            strike(chest, 1.3D, Glow.GLORY);
            plumage(chest, 9, 2.0D, 0.35D, 0.42D, Glow.GLORY, 0.0D);
        } else if (isAt(tick, 0.25D)) {
            this.breastCracks();
        } else if (isAt(tick, 1.92D)) {
            for (String side : SIDES) {
                dust(this.show.groundBelow(side + "_shin"), 0.8D);
            }
            RunicEffects.shake(this.show.here(), 0.3D);
        } else if (isAt(tick, 2.80D)) {
            dust(this.show.groundBelow("chest"), 1.0D);
        } else if (isAt(tick, THREADS)) {
            SigrunRunes.sign(this.show.here(), this.show.way(0.0D, 0.0D, 1.0D), 1.9D, 64.0D, 0.8D, Glow.GLORY);
            for (int i = 0; i < ALL_OF_HER.length; i++) {
                this.thread(this.show.of(ALL_OF_HER[i]), i * 0.9D);
            }
            RunicEffects.sound(this.heart, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6D, 0.8D);
        } else if (isAt(tick, BORN)) {
            this.bird();
        } else if (isAt(tick, 3.95D)) {
            Vec3 bird = this.birdAt(3.95D);
            windRing(bird, this.show.way(0.0D, 0.0D, 1.0D), 0.2D, 1.6D, 10.0D, 0.0D, AIR);
            moult(bird, 5, 0.7D, 0.05D, -0.012D, 40.0D, 0.24D, 2.0D, Glow.GLORY, 0.0D);
        } else if (isAt(tick, 4.15D) || isAt(tick, 4.77D)) { // it beats its wings
            windRing(this.birdAt(tick / 20.0D).subtract(0.0D, 0.4D, 0.0D), UP, 0.3D, 1.4D, 9.0D, 0.0D, AIR);
            RunicEffects.sound(this.heart, SoundEvents.PHANTOM_FLAP, 0.8D, 1.6D);
        } else if (isAt(tick, LEAVES)) {
            this.fliesOff();
        }
        if (isBetween(tick, 3.65D, 5.1D)) {
            this.crumbles();
        }
    }

    /** Light shines through her breast while she reaches for the sky. */
    private void breastCracks() {
        double[] angles = new double[6];
        double[] lengths = new double[6];
        for (int i = 0; i < angles.length; i++) {
            angles[i] = i / 6.0D * Mth.TWO_PI + some();
            lengths[i] = 0.08D + 0.13D * some();
        }
        RunicEffects.light(56.0D, 0.0D, (canvas, age, part) -> {
            double strong = Curves.smooth(age / 8.0D) * (1.0D - Curves.smooth((age - 44.0D) / 12.0D));
            Vec3 breast = this.show.of("breast");
            Vec3 out = breast.subtract(this.show.of("chest")).normalize();
            Vec3[] axes = across(out);
            for (int i = 0; i < angles.length; i++) {
                double length = lengths[i] * Curves.smooth(age / 14.0D - 0.1D * i);
                Vec3[] points = new Vec3[5];
                for (int k = 0; k < points.length; k++) {
                    double angle = angles[i] + 0.35D * Math.sin(k * 2.1D + i);
                    points[k] = breast.add(out.scale(0.03D)).add(axes[0].scale(Math.cos(angle) * length * k / 4.0D)).add(axes[1].scale(Math.sin(angle) * length * k / 4.0D));
                }
                ray(canvas, points, 0.028D, along -> strong * (1.0D - 0.6D * along), Glow.GLORY, 0.3D);
            }
            glimmer(canvas, breast, 0.30D + 0.06D * Math.sin(canvas.now() * 0.7D), 0.75D * strong, Glow.GLORY);
        });
    }

    /** A thread of light that is drawn out of her up into one point. */
    private void thread(Vec3 from, double late) {
        double turned = some() * Mth.TWO_PI;
        Vec3 to = this.heart;
        RunicEffects.light(26.0D, late, (canvas, age, part) -> {
            double head = Curves.smooth(part * 1.25D);
            double tail = Curves.smooth(part * 1.25D - 0.42D);
            double strong = Math.min(1.0D, (1.0D - part) * 5.0D);
            Vec3[] points = new Vec3[17];
            for (int i = 0; i < points.length; i++) {
                double along = Mth.lerp(i / 16.0D, tail, head);
                double bends = Math.sin(along * Math.PI);
                points[i] = from.lerp(to, along).add(around(turned + along * 7.0D + canvas.now() * 0.10D).scale(0.42D * bends)).add(0.0D, 0.55D * bends, 0.0D);
            }
            ray(canvas, points, 0.030D, along -> Math.pow(Math.max(0.0D, Math.sin(along * Math.PI)), 0.7D) * strong * 0.95D, Glow.GLORY, 1.0D);
            glimmer(canvas, points[16], 0.13D, 0.9D * strong, Glow.GLORY);
        });
    }

    // ---------------------------------------------------------------- the bird of light

    /** Where the bird is at a second of her death. */
    private Vec3 birdAt(double seconds) {
        double age = Math.max(0.0D, seconds - 3.5D);
        double climbs = seconds > LEAVES ? Math.min(26.0D, 30.4D * Math.pow(seconds - LEAVES, 2.3D)) : 0.0D;
        return this.heart.add(this.show.way(0.10D * Math.sin(age * 2.1D), 0.42D * Curves.smooth(age / 1.4D) + climbs, 0.0D));
    }

    private void bird() {
        Vec3 right = this.show.way(1.0D, 0.0D, 0.0D);
        Vec3 ahead = this.show.way(0.0D, 0.0D, 1.0D);
        RunicEffects.light((GONE - BORN) * 20.0D, 0.0D, (canvas, age, part) -> this.draw(canvas, BORN + age / 20.0D, right, ahead));
    }

    private void draw(Canvas canvas, double seconds, Vec3 right, Vec3 ahead) {
        Vec3 bird = this.birdAt(seconds);
        double born = Curves.smooth((seconds - 3.3D) / 0.9D);
        double open = Curves.smooth((seconds - 3.95D) / 0.75D);
        boolean leaves = seconds > LEAVES;
        double far = bird.y - this.heart.y;
        double strong = Math.min(1.0D, born) * (far > 16.0D ? Math.max(0.0D, 1.0D - (far - 16.0D) / 9.0D) : 1.0D);
        if (strong < 0.03D) {
            return;
        }
        glimmer(canvas, bird, (0.26D + 0.34D * born) * (leaves ? 0.8D : 1.0D), strong, Glow.GLORY);
        glimmer(canvas, bird, 0.16D + 0.10D * born, strong, Glow.GLORY);
        double beat = leaves ? 0.25D * Math.sin(canvas.now() * 1.1D) - 1.05D : 0.55D * Math.sin((seconds - 4.0D) * Mth.TWO_PI / 0.62D) * open;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 8; i++) {
                double along = i / 7.0D;
                double angle = Mth.lerp(along, 0.42D, -1.15D) + beat * (1.0D - 0.35D * along);
                Vec3 way = right.scale(side * Math.cos(angle) * (leaves ? 0.45D : 1.0D)).add(0.0D, Math.sin(angle) - (leaves ? 0.9D : 0.0D), 0.0D).subtract(ahead.scale(0.25D));
                quill(canvas, bird.add(right.scale(side * 0.10D)).add(0.0D, 0.03D - 0.05D * along, 0.0D), way, ahead, Mth.lerp(along, 1.45D, 0.55D) * open, strong * (0.95D - 0.25D * along), Glow.GLORY, false);
            }
        }
        for (int i = -1; i <= 1; i++) { // its tail
            quill(canvas, bird.subtract(0.0D, 0.06D, 0.0D), right.scale(Math.sin(i * 0.30D)).add(0.0D, -1.0D, 0.0D).subtract(ahead.scale(0.35D)), ahead, 0.62D * open, strong * 0.8D, Glow.GLORY, false);
        }
        for (int side = 0; side < 2 && seconds > LEAVES + 0.05D; side++) { // two lines wind up behind it
            Vec3[] points = new Vec3[21];
            for (int i = 0; i < points.length; i++) {
                double then = Math.max(LEAVES, seconds - i * 0.018D);
                points[i] = this.birdAt(then).add(around(then * 16.0D + side * Math.PI).scale(0.35D));
            }
            ray(canvas, points, 0.030D, along -> (1.0D - along) * strong * 0.9D, Glow.GLORY, 0.3D);
        }
    }

    private void fliesOff() {
        Vec3 bird = this.birdAt(LEAVES);
        Vec3 foot = SigrunRunes.lifted(SigrunRunes.below(bird));
        rays(() -> bird, 7.0D, 1.5D, 11, 0.45D, Glow.GLORY, true);
        windRing(bird, UP, 0.3D, 2.2D, 10.0D, 0.0D, AIR);
        pool(foot, 1.5D, 20.0D, 0.6D, Glow.GLORY);
        double turned = some() * Mth.TWO_PI;
        RunicEffects.light(41.0D, 0.0D, (canvas, age, part) -> this.ascent(canvas, foot, age / 20.0D, turned));
        moult(bird.add(0.0D, 1.2D, 0.0D), 9, 1.3D, 0.05D, -0.012D, 52.0D, 0.24D, 9.0D, Glow.GLORY, 0.0D);
        RunicEffects.sound(bird, SoundEvents.BEACON_DEACTIVATE, 1.4D, 1.6D);
        RunicEffects.sound(bird, SoundEvents.PHANTOM_FLAP, 1.2D, 1.2D);
    }

    /** A shaft of light that leaves the ground: its head climbs first, then its foot lets go and follows, and it grows fainter all the way up. */
    private void ascent(Canvas canvas, Vec3 foot, double seconds, double turned) {
        double strong = Curves.smooth(seconds / 0.12D) * (1.0D - Curves.smooth((seconds - 0.70D) / 1.25D));
        double top = Math.min(27.0D, (this.birdAt(LEAVES + seconds).y - foot.y) * Curves.smooth(seconds / 0.42D) + 3.0D * Math.max(0.0D, seconds - 0.9D));
        double low = 11.0D * Math.pow(Math.max(0.0D, (seconds - 0.62D) / 1.4D), 1.7D);
        double length = top - low;
        if (strong < 0.03D || length < 0.15D) {
            return;
        }
        Along soft = along -> Math.min(1.0D, along * length / 1.6D + (low < 0.05D ? 1.0D : 0.0D)) * Math.min(1.0D, (1.0D - along) * length / 3.2D);
        Vec3[] shaft = new Vec3[13];
        for (int i = 0; i < shaft.length; i++) {
            double up = low + length * i / 12.0D;
            shaft[i] = foot.add(0.05D * Math.sin(up * 0.5D + canvas.now() * 0.12D + turned), up, 0.05D * Math.cos(up * 0.45D + canvas.now() * 0.10D + turned));
        }
        ray(canvas, shaft, 0.13D, along -> strong * soft.at(along), Glow.GLORY, 0.5D);
        for (int line = 0; line < 2; line++) {
            Vec3[] winds = new Vec3[27];
            for (int i = 0; i < winds.length; i++) {
                double up = low + length * i / 26.0D;
                winds[i] = foot.add(around(turned + line * Math.PI + up * 0.85D - canvas.now() * 0.32D).scale(0.34D + 0.10D * Math.sin(up * 0.6D + turned))).add(0.0D, up, 0.0D);
            }
            ray(canvas, winds, 0.030D, along -> strong * 0.75D * soft.at(along), Glow.GLORY, 0.6D);
        }
        for (int i = 0; i < 10; i++) { // motes that are carried up with it
            double along = (i * 0.137D + seconds * (0.5D + 0.05D * i)) % 1.0D;
            glimmer(canvas, foot.add(around(i * 2.4D + canvas.now() * 0.08D).scale(0.3D + 0.05D * i)).add(0.0D, low + length * along, 0.0D), 0.07D + 0.005D * i, strong * 0.8D * soft.at(along), Glow.GLORY);
        }
    }

    // ---------------------------------------------------------------- the shell

    /** Ash that the wind carries off to one side. */
    private void crumbles() {
        for (int i = 0; i < many(7.0D); i++) {
            Vec3 from = this.show.of(SHELL[random().nextInt(SHELL.length)]).add(both() * 0.7D, both() * 0.35D, both() * 0.6D);
            double floor = this.show.sigrun().getY() + 0.03D;
            Vec3 start = new Vec3(from.x, Math.max(floor + 0.05D + 0.2D * some(), from.y), from.z);
            Vec3 speed = this.show.way(0.035D + 0.06D * some(), 0.012D + 0.035D * some(), 0.01D + both() * 0.02D);
            double size = 0.045D + 0.05D * some();
            double seed = some();
            RunicEffects.solid(20.0D + 18.0D * some(), 0.0D, (canvas, age, part) -> {
                double blown = age * (1.0D + 0.02D * age);
                Vec3 now = new Vec3(start.x + speed.x * blown, Math.max(floor, start.y + speed.y * age - 0.0009D * age * age), start.z + speed.z * blown + 0.04D * Math.sin(age * 0.3D + seed * 9.0D));
                lump(canvas, now, size * (1.0D - part * part), age * 0.5D, seed, ASH);
            });
        }
        if (some() < 0.6D) {
            mist(this.show.of("body").add(both() * 1.2D, 0.1D, both() * 0.9D), this.show.way(0.05D, 0.03D, 0.0D), 0.4D);
        }
    }
}
