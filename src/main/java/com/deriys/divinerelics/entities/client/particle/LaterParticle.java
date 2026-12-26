package com.deriys.divinerelics.entities.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.NoRenderParticle;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Cannot be seen; it only sets off something a few ticks later. Smoke needs that: even while it is still transparent it hides the glowing effects behind it,
 * so together with a flash it would cut holes into it.
 */
@OnlyIn(Dist.CLIENT)
class LaterParticle extends NoRenderParticle {
    private final Runnable effect;
    private int delay;

    LaterParticle(ClientLevel level, Vec3 place, int delay, Runnable effect) {
        super(level, place.x, place.y, place.z);
        this.delay = delay;
        this.effect = effect;
    }

    @Override
    public void tick() {
        if (--this.delay <= 0) {
            this.effect.run();
            this.remove();
        }
    }
}
