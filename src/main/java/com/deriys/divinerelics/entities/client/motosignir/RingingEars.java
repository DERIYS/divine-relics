package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.entities.client.sound.HeldSound;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

/** What a staggering player hears: everything is far away under a tone that rings on in their ears. */
@OnlyIn(Dist.CLIENT)
final class RingingEars {
    /** So much quieter everything is at first. */
    private static final double DULLED = 0.65D;
    /** Minecraft's bell rings on for just under four seconds, and this low for almost five. */
    private static final double LOW = 0.8D;

    private RingingEars() {
    }

    /** Begins the tone. Everything else goes quiet under it, so it sounds as if it only died away. */
    static void ring(BooleanSupplier lasts, DoubleSupplier strong) {
        Minecraft.getInstance().getSoundManager().play(HeldSound.once(SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, lasts).inTheEars().loud(strong).high(() -> LOW));
    }

    /** Once per tick. With 0 everything is as loud as the player has set it. */
    static void dull(double strong) {
        Minecraft minecraft = Minecraft.getInstance();
        float loud = minecraft.options.getSoundSourceVolume(SoundSource.MASTER);
        if (loud > 0.0F) { // whoever has turned the sound off has nothing to hear, and Minecraft would stop all of it
            minecraft.getSoundManager().updateSourceVolume(SoundSource.MASTER, (float) (loud * (1.0D - DULLED * strong)));
        }
    }
}
