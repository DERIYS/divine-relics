package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.flight.HammerFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The wind in the ears of a player who flies with Mjölnir: the faster, the louder. */
@OnlyIn(Dist.CLIENT)
public class FlightWind extends AbstractTickableSoundInstance {
    private final LocalPlayer player;

    public FlightWind(LocalPlayer player) {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.05F;
        this.relative = true;
    }

    @Override
    public void tick() {
        boolean flying = !this.player.isRemoved() && HammerFlight.of(this.player) != null;
        float wanted = flying ? Mth.clamp((float) this.player.getDeltaMovement().length() / 2.6F, 0.0F, 1.0F) * 0.8F : 0.0F;
        this.volume += (wanted - this.volume) * 0.3F;
        this.pitch = 0.9F + 0.35F * this.volume;
        if (!flying && this.volume < 0.02F) {
            this.stop();
        }
    }
}
