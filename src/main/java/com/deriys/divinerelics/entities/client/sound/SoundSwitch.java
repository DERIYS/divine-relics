package com.deriys.divinerelics.entities.client.sound;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.shield.ShieldClient;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Where a new recording takes the place of an older sound that is not its own stand-in, so that the two are never heard together. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class SoundSwitch {
    /** An older sound, and the new one after which it is not needed any more. */
    private record Replaced(Supplier<SoundEvent> old, Supplier<SoundEvent> by) {
    }

    /** The whole way back in one sound, the spears that rain down in a runic attack, and the parts of Thor's arrival. */
    private static final List<Replaced> REPLACED = List.of(
            new Replaced(DRSounds.MJOLNIR_RETURN, RelicSound.MJOLNIR_BACK_LOOP),
            new Replaced(DRSounds.LEVIATHAN_AXE_RETURN, RelicSound.LEVIATHAN_BACK_LOOP),
            new Replaced(RelicSound.DRAUPNIR_SPEAR_PLANTED, RelicSound.RUNIC_ARTILLERY_OF_THE_ANCIENTS),
            new Replaced(RelicSound.THOR_ARRIVAL_THUNDER, RelicSound.THOR_INTRODUCTION),
            new Replaced(RelicSound.THOR_ARRIVAL_FALL, RelicSound.THOR_INTRODUCTION),
            new Replaced(RelicSound.THOR_ARRIVAL_LANDING, RelicSound.THOR_INTRODUCTION),
            new Replaced(RelicSound.THOR_ARRIVAL_BLAST, RelicSound.THOR_INTRODUCTION));

    private SoundSwitch() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        ClientLevel level = Minecraft.getInstance().level;
        if (sound == null || level == null) {
            return;
        }
        ResourceLocation name = sound.getLocation();
        if (DivineRelics.MODID.equals(name.getNamespace())) {
            // The server does not know which recordings there are. Minecraft would write a warning about an event without any.
            if (Recordings.isSilent(name) || isReplaced(name)) {
                event.setSound(null);
            } else if (isOf(name, RelicSound.MJOLNIR_DIVE_HIT) || isOf(name, RelicSound.MJOLNIR_LAND_SOFT)) {
                event.setSound(asRecorded(sound, Minecraft.getInstance().getSoundManager(), Recordings.pitch()));
            }
        } else if (name.equals(SoundEvents.SHIELD_BLOCK.getLocation())) {
            ofGuardianShield(event, level, RelicSound.GUARDIAN_SHIELD_BLOCK.get());
        } else if (name.equals(SoundEvents.SHIELD_BREAK.getLocation())) {
            withoutGuardianShield(event, level, ShieldClient::isOpen);
        }
    }

    /** The Guardian Shield has a sound of its own for being knocked down, which goes along with the player. An ordinary shield only has Minecraft's. */
    static void withoutGuardianShield(PlaySoundEvent event, ClientLevel level, Predicate<Player> isOpen) {
        if (isAt(level, event.getSound(), isOpen)) {
            event.setSound(null);
        }
    }

    /** What stands in for a landing is played lower the harder it is. A recording is played as it was made. */
    static SoundInstance asRecorded(SoundInstance sound, SoundManager sounds, float pitch) {
        sound.resolve(sounds); // before that it does not know its own volume
        return new SimpleSoundInstance(sound.getLocation(), sound.getSource(), sound.getVolume(), pitch, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR,
                sound.getX(), sound.getY(), sound.getZ(), false);
    }

    /** Whether it is this event, and there is a recording for it. */
    private static boolean isOf(ResourceLocation name, RelicSound sound) {
        return sound.get().getLocation().equals(name) && Recordings.has(sound.get());
    }

    private static boolean isReplaced(ResourceLocation name) {
        for (Replaced replaced : REPLACED) {
            if (replaced.old.get().getLocation().equals(name)) {
                return Recordings.has(replaced.by.get());
            }
        }
        return false;
    }

    /** Minecraft plays the same sound for every shield, at the place of whoever holds it. */
    private static void ofGuardianShield(PlaySoundEvent event, ClientLevel level, SoundEvent ours) {
        SoundInstance sound = event.getSound();
        if (!Recordings.has(ours)) {
            return;
        }
        if (!isAt(level, sound, SoundSwitch::hasGuardianShield)) {
            return;
        }
        event.setSound(new SimpleSoundInstance(ours, sound.getSource(), 1.0F, Recordings.pitch(), SoundInstance.createUnseededRandom(), sound.getX(), sound.getY(), sound.getZ()));
    }

    private static boolean isAt(ClientLevel level, SoundInstance sound, Predicate<Player> who) {
        AABB place = AABB.ofSize(new Vec3(sound.getX(), sound.getY(), sound.getZ()), 0.5D, 0.5D, 0.5D);
        return !level.getEntitiesOfClass(Player.class, place, who).isEmpty();
    }

    private static boolean hasGuardianShield(Player player) {
        return player.isUsingItem() ? GuardianShield.isHeldUp(player)
                : player.getMainHandItem().getItem() instanceof GuardianShield || player.getOffhandItem().getItem() instanceof GuardianShield;
    }
}
