package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.dreki.DrekiSpark;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import static com.deriys.divinerelics.entities.client.miniboss.dreki.StormLight.STORM;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** The ball of lightning that the Dreki spits, on the players' side: how it flies, bursts, and what it leaves on the ground. */
@OnlyIn(Dist.CLIENT)
public final class DrekiSparkView {
    private static final double SIZE = 0.46D;
    private static final double LONGEST_FLIGHT = 60.0D;
    /** The net is there for as long as the server says, this is only the longest one that is drawn. */
    private static final double LONGEST_NET = 400.0D;
    /** The light around it is renewed every so many ticks, so that it goes out soon after the net. */
    private static final int GLOWS_AGAIN = 6;

    private final DrekiSpark spark;
    private boolean hasBurst;

    private DrekiSparkView(DrekiSpark spark) {
        this.spark = spark;
        if (!spark.hasBurst()) {
            this.fly();
        }
    }

    /** Every tick of such a ball. */
    public static void tick(DrekiSpark spark) {
        if (!(spark.getView() instanceof DrekiSparkView)) {
            spark.setView(new DrekiSparkView(spark));
        }
        ((DrekiSparkView) spark.getView()).tick();
    }

    private void fly() {
        double seed = some() * 50.0D;
        RunicEffects.light(LONGEST_FLIGHT, 0.0D, (canvas, age, part) -> {
            if (this.hasBurst || this.spark.isRemoved()) {
                return;
            }
            Vec3 place = this.spark.getPosition(canvas.partialTick);
            Vec3 back = this.spark.getDeltaMovement().scale(-0.25D);
            Vec3[] tail = new Vec3[9];
            for (int i = 0; i < tail.length; i++) {
                tail[i] = place.add(back.scale(Math.min(i, age * 4.0D)));
            }
            if (back.lengthSqr() > 1.0E-4D && age > 0.3D) {
                canvas.band(tail, along -> SIZE * 0.55D * (1.0D - 0.8D * along), along -> 1.0D - 0.7D * along, seed, StormLight.TONE.palette(), 6.0D);
            }
            canvas.glow(place, SIZE * 2.4D, STORM, 0.8D);
            canvas.glow(place, SIZE * 0.9D, PURE, 0.9D);
        });
    }

    private void tick() {
        Vec3 place = this.spark.position();
        if (!this.spark.hasBurst()) {
            for (int i = 0; i < 2; i++) {
                dash(place.add(any(0.1D)), any(0.05D).add(0.0D, 0.03D, 0.0D), StormLight.TONE.color(i), 9.0D, 0.01D, 1.2D);
            }
        } else if (!this.hasBurst) {
            this.hasBurst = true;
            if (this.spark.tickCount > 2) { // otherwise it only came into sight now, and its net may lie there for long
                this.burst(place);
            }
            if (this.spark.getNet() > 0.0F) {
                StormLight.net(place, this.spark.getNet(), LONGEST_NET, () -> this.spark.isRemoved() ? 0.0D : 1.0D);
            }
        }
        if (this.hasBurst && this.spark.getNet() > 0.0F) {
            if (this.spark.tickCount % GLOWS_AGAIN == 0) {
                lights(place, this.spark.getNet() * 1.2D, STORM, 2.0D * GLOWS_AGAIN, 0.3D);
            }
            if (some() < 0.5D) {
                Vec3 out = around(some() * Math.PI * 2.0D).scale(this.spark.getNet() * Math.sqrt(some()));
                dash(place.add(out).add(0.0D, 0.08D, 0.0D), any(0.03D).add(0.0D, 0.08D, 0.0D), StormLight.TONE.color(0), 8.0D, 0.012D, 1.2D);
            }
        }
    }

    private void burst(Vec3 place) {
        boolean lies = this.spark.getNet() > 0.0F;
        Vec3 middle = place.add(0.0D, lies ? 0.6D : 0.0D, 0.0D);
        sparkBall(middle, 1.0D, 14, StormLight.TONE, new Vec3(0.0D, 0.3D, 0.0D), 7.0D);
        flare(middle, 1.5D, STORM, 5.0D, 0.9D);
        lights(place, 2.4D, STORM, 6.0D, 0.6D);
        if (!lies) {
            StormLight.net(place, 1.5D, 8.0D, () -> 0.9D); // only a flash: nothing of it stays
        }
        RunicEffects.shake(place, 0.4D);
        if (!Recordings.has(BossSounds.of("dreki", "spark_hit")) || !Recordings.has(BossSounds.of("dreki", "spark_ground"))) {
            RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6D, 1.5D);
        }
    }
}
