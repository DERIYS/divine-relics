package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.render.LightningCrest;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.runic.strikes.RiftOfThrudheim;
import com.deriys.divinerelics.util.GroundRun;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Random;

import static com.deriys.divinerelics.entities.client.runic.Lightning.VOLT;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Thor's shockwave out of the Rift of Thrúdheim. It gets lower when it runs out, and its columns go out one after the other, the outer ones first. */
@OnlyIn(Dist.CLIENT)
final class RiftWave {
    private static final double HALF = RiftOfThrudheim.HALF_WIDTH;
    private static final double LOWEST = 0.28D;

    private final RiftOfThrudheim.Front front;
    private final long seed = random().nextLong();
    private final ResourceLocation earth;
    private Vec3 before;
    private double[] heights;
    private double[] heightsBefore;
    private double overBefore;
    private boolean ended;

    private RiftWave(ClientLevel level, Vec3 place, Vec3 way) {
        this.front = new RiftOfThrudheim.Front(place, way);
        this.earth = earthAt(place);
        this.before = place;
        this.heights = GroundRun.heights(level, place, way, HALF);
        this.heightsBefore = this.heights;
    }

    /** How high it still is. */
    private static double left(double over) {
        return 1.0D - (1.0D - LOWEST) * Curves.smooth(1.1D * over);
    }

    private void tick(int age) {
        ClientLevel level = RunicEffects.level();
        if (this.ended || level == null) {
            return;
        }
        this.before = this.front.place();
        this.heightsBefore = this.heights;
        this.overBefore = this.front.over();
        this.ended = !this.front.tick(level);
        Vec3 place = this.front.place();
        Vec3 way = this.front.way();
        this.heights = GroundRun.heights(level, place, way, HALF);
        if (this.ended) {
            if (this.front.isAtWall()) {
                flare(place.add(0.0D, 1.0D, 0.0D), 3.0D, VOLT, 6.0D, 1.0D);
                sparkBall(place.add(0.0D, 0.9D, 0.0D), 1.8D, 50, Tone.LIGHTNING, way.scale(-1.0D), 9.0D);
                RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8D, 1.0D);
            }
            return;
        }
        double strong = 1.0D - this.front.over();
        Vec3 side = new Vec3(way.z, 0.0D, -way.x);
        lumps(place, (int) Math.round(3.0D * strong), 0.13D + 0.13D * strong, 0.37D * (0.45D + 0.55D * strong), 0.12D, 1.1D, this.earth);
        stones(place, 3, 0.10D);
        for (int i = 0; i < many(3.0D); i++) {
            Vec3 from = place.add(side.scale(HALF * both())).add(0.0D, 0.1D + 1.6D * some() * strong, 0.0D);
            dash(from, way.scale(0.12D + 0.22D * some()).add(0.07D * both(), 0.03D + 0.12D * some(), 0.07D * both()), Tone.LIGHTNING.color(i), 8.0D + 6.0D * some(), 0.010D, 1.6D);
        }
        if (age % 3 == 0) {
            RunicEffects.shake(place, 0.32D * strong);
            RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.3D * strong, 1.5D);
        }
    }

    private void draw(Canvas canvas, double age) {
        if (this.ended) {
            return;
        }
        Vec3 middle = this.before.lerp(this.front.place(), canvas.partialTick);
        double over = Mth.lerp(canvas.partialTick, this.overBefore, this.front.over());
        double power = Curves.smooth((age + 1.0D) / 2.0D);
        double low = left(over);
        double[] ground = new double[GroundRun.COLUMNS];
        float[] strong = new float[GroundRun.COLUMNS];
        double[] tall = new double[GroundRun.COLUMNS];
        for (int i = 0; i < ground.length; i++) {
            double outside = Math.abs(GroundRun.aside(i, 1.0D));
            double goes = 0.62D * (1.0D - outside) * (0.55D + 0.45D * Lightning.chance(this.seed + i));
            strong[i] = (float) (power * (1.0D - Curves.smooth((over - goes) / 0.38D)));
            tall[i] = low * (0.35D + 0.65D * strong[i]);
            ground[i] = Mth.lerp(canvas.partialTick, this.heightsBefore[i], this.heights[i]) - middle.y;
        }
        LightningCrest.draw(canvas.buffers().getBuffer(UnshadedRenderType.LIGHTNING), canvas.view.pose, new Random(this.seed + Mth.lfloor(canvas.now()) * 7919L), middle.subtract(canvas.view.eye), this.front.way(), HALF,
                ground, strong, tall);
        canvas.shine(middle, 3.2D * power, Canvas.FLAT, VOLT, 0.8D * power * (1.0D - over));
        canvas.glow(middle.add(0.0D, 0.7D * low, 0.0D), 2.0D * power * low, VOLT, 0.5D * power * (1.0D - over));
    }

    /** It begins, and runs until it is over. */
    static void run(Vec3 place, Vec3 way) {
        ClientLevel level = RunicEffects.level();
        if (level != null && RunicEffects.isNear(place)) {
            RiftWave wave = new RiftWave(level, place, way);
            RunicEffects.every(RiftOfThrudheim.Front.LASTS, wave::tick);
            RunicEffects.light(RiftOfThrudheim.Front.LASTS + 1.0D, 0.0D, (canvas, age, part) -> wave.draw(canvas, age));
        }
    }
}
