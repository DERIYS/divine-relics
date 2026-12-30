package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** When after-images of King Hrolf are due, by the clock of his age, and what they are like. His renderer takes them, for only then his model is in the pose of that moment. */
@OnlyIn(Dist.CLIENT)
final class HrolfImages {
    private final Hrolf hrolf;
    private double next;
    private double last = -1.0D;
    private double apart;
    private double life;
    private double strong;

    HrolfImages(Hrolf hrolf) {
        this.hrolf = hrolf;
    }

    /** Pictures of him between now and so many seconds later, each fading within {@code life} ticks. */
    void leave(int count, double seconds, double life, double strong) {
        double from = this.hrolf.tickCount;
        double lasts = HrolfStage.ticks(seconds);
        this.next = from + 0.5D;
        this.last = from + lasts + 0.5D;
        this.apart = lasts / Math.max(1, count - 1);
        this.life = life;
        this.strong = strong;
    }

    /** Whether the renderer has to take one now. The next one is due later then. */
    boolean takeNext(float partialTick) {
        double clock = this.hrolf.tickCount + partialTick;
        if (clock < this.next || clock > this.last + this.apart) {
            return false;
        }
        this.next = Math.max(this.next + this.apart, clock);
        return this.next <= this.last + this.apart;
    }

    /** Shows the one it has taken. */
    void show(AfterImages image, Vec3 place) {
        image.shines(place, this.life, this.strong);
    }
}
