package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.RelicLightning;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Minecraft's lightning thunders even if it was made silent. The strikes of Thor's lightning attack are already in the sound of the attack, and
 * four claps of thunder on top of it would drown it.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class SilentLightning {
    private SilentLightning() {
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        ClientLevel level = Minecraft.getInstance().level;
        if (sound == null || level == null || !isLightning(sound.getLocation())) {
            return;
        }
        AABB place = AABB.ofSize(new Vec3(sound.getX(), sound.getY(), sound.getZ()), 0.5D, 0.5D, 0.5D);
        if (!level.getEntitiesOfClass(RelicLightning.class, place, Entity::isSilent).isEmpty()) {
            event.setSound(null);
        }
    }

    private static boolean isLightning(ResourceLocation name) {
        return name.equals(SoundEvents.LIGHTNING_BOLT_THUNDER.getLocation()) || name.equals(SoundEvents.LIGHTNING_BOLT_IMPACT.getLocation());
    }
}
