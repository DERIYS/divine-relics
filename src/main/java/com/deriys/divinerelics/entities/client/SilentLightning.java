package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.entities.entity.LightningStrike;
import com.deriys.divinerelics.entities.entity.RelicLightning;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.thor.ThorFall;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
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
 * Minecraft's lightning thunders even if it was made silent. The strikes of Thor's lightning attack are already in the sound of the attack, and
 * four claps of thunder on top of it would drown it. The same goes for the bolts around Mjölnir and at Thor's landing, once there are recordings of them.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class SilentLightning {
    /** Bolts come down at most so far from where the hammer has struck, and a moment after one hears it. */
    private static final double AROUND = LightningStrike.THROWN_BOLT_RADIUS * 1.5D;
    private static final int LATE = 10;

    /** A strike that is in a recording: around which place, and between which ticks of the world. */
    record Strike(Vec3 place, long from, long until) {
        boolean has(Vec3 lightning, long now) {
            return now >= this.from && now <= this.until && lightning.closerThan(this.place, AROUND);
        }
    }

    private static final List<Strike> RECORDED = new ArrayList<>();

    private SilentLightning() {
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
            event.setSound(null);
        }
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
