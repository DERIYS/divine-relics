package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.entities.entity.LightningStrike;
import com.deriys.divinerelics.entities.entity.RelicLightning;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.thor.ThorFall;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Some lightning is already in a recording: the strikes of Thor's lightning attack, the bolts around Mjölnir, and Thor's landing. Up to five claps of Minecraft's thunder at once would
 * drown that, so there the thunder is quieter. All other lightning thunders as usual.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class QuietLightning {
    /** Bolts come down at most so far from where the hammer has struck, and a moment after one hears it. */
    private static final double AROUND = LightningStrike.THROWN_BOLT_RADIUS * 1.5D;
    private static final int LATE = 10;
    /** How loud the thunder is then, from 0 (silent) to 1 (as Minecraft plays it). */
    static final float QUIETER = 0.4F;

    /** A strike that is in a recording: around which place, and between which ticks of the world. */
    record Strike(Vec3 place, long from, long until) {
        boolean has(Vec3 lightning, long now) {
            return now >= this.from && now <= this.until && lightning.closerThan(this.place, AROUND);
        }
    }

    private static final List<Strike> RECORDED = new ArrayList<>();

    private QuietLightning() {
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        ClientLevel level = Minecraft.getInstance().level;
        if (sound == null || level == null) {
            return;
        }
        Vec3 place = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        long now = level.getGameTime();
        remember(sound.getLocation(), RelicSound.MJOLNIR_BOLTS, new Strike(place, now, now + LATE));
        remember(sound.getLocation(), RelicSound.THOR_INTRODUCTION, new Strike(place, now + ThorFall.TICKS - LATE, now + ThorFall.TICKS + LATE));
        if (!isLightning(sound.getLocation())) {
            return;
        }
        boolean isHeardAlready = RECORDED.stream().anyMatch(strike -> strike.has(place, now));
        if (!level.getEntitiesOfClass(RelicLightning.class, AABB.ofSize(place, 0.5D, 0.5D, 0.5D), bolt -> isHeardAlready || bolt.isSilent()).isEmpty()) {
            event.setSound(quieter(sound, Minecraft.getInstance().getSoundManager(), Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(place)));
        }
    }

    /**
     * Minecraft lets a sound that is not at its full volume be heard for only 16 blocks. So this one does not fade by itself, but is as loud from the beginning as it would be at this distance.
     */
    static SoundInstance quieter(SoundInstance thunder, SoundManager sounds, double distance) {
        thunder.resolve(sounds); // before that it does not know its own volume
        float volume = thunder.getVolume();
        double reach = Math.max(1.0F, volume) * thunder.getSound().getAttenuationDistance();
        float loud = QUIETER * Math.min(1.0F, volume) * (float) Math.max(0.0D, 1.0D - distance / reach);
        return new SimpleSoundInstance(thunder.getLocation(), thunder.getSource(), loud, thunder.getPitch(), SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                thunder.getX(), thunder.getY(), thunder.getZ(), false);
    }

    private static void remember(ResourceLocation heard, RelicSound recording, Strike strike) {
        if (heard.equals(recording.get().getLocation()) && Recordings.has(recording.get())) {
            RECORDED.removeIf(old -> old.until < strike.from || old.from > strike.until); // over, or from another world
            RECORDED.add(strike);
        }
    }

    private static boolean isLightning(ResourceLocation name) {
        return name.equals(SoundEvents.LIGHTNING_BOLT_THUNDER.getLocation()) || name.equals(SoundEvents.LIGHTNING_BOLT_IMPACT.getLocation());
    }
}
