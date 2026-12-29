package com.deriys.divinerelics.core.networking;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.entities.client.blades.BladesClient;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.gauntlet.GauntletClient;
import com.deriys.divinerelics.entities.client.particle.SpearBlast;
import com.deriys.divinerelics.core.networking.packets.MotosignirStrikeS2CPacket;
import com.deriys.divinerelics.core.networking.packets.MotosignirStunS2CPacket;
import com.deriys.divinerelics.core.networking.packets.SpearExplosionParticleS2CPacket;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.render.StuckSpearRenderer;
import com.deriys.divinerelics.entities.client.runic.RunicClient;
import com.deriys.divinerelics.entities.client.shield.ShieldClient;
import com.deriys.divinerelics.items.BrokenGuard;
import com.deriys.divinerelics.entities.client.spear.SpearClient;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.runic.RunicAction;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.event.DRClientGameEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Client-side bodies of the S2C packets.
 * <p>
 * The packet classes themselves are loaded on both physical sides (they are registered in common setup). When their
 * handlers referenced {@code ClientLevel}/{@code SoundInstance} directly, the bytecode verifier had to load those
 * client-only classes while linking the packet class, which made the mod fail to load on dedicated servers
 * ("Attempted to load class net/minecraft/client/multiplayer/ClientLevel for invalid dist DEDICATED_SERVER").
 * Everything that touches client classes now lives here and is only reached through
 * {@link net.minecraftforge.fml.DistExecutor} on the physical client.
 */
public final class DRClientPacketHandler {
    private DRClientPacketHandler() {
    }

    public static void handleStopShieldUse() {
        DRClientGameEvents.interruptShieldUse();
    }

    public static void handleShieldParry(int playerId) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof Player player) {
            ShieldClient.hearParry(player);
        }
    }

    public static void handleGuardBreak(int playerId, BrokenGuard way) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof Player player) {
            ShieldClient.hearBroken(player, way);
        }
    }

    public static void handleHammerFlight(int playerId, HammerFlight.Kind kind, int duration, Vec3 heading, int hammerId, Vec3 hammerPlace) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof Player player) {
            HammerFlight.hear(player, kind, duration, heading, hammerId, hammerPlace);
        }
    }

    public static void handleBifrostDodge(int entityId, Vec3 to, Vec3 blow) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(entityId) instanceof AbstractClientPlayer player) {
            GauntletClient.hearDodge(player, to, blow);
        }
    }

    public static void handleBladesAction(int playerId, BladesAction action) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof Player player) {
            BladesClient.hear(player, action);
        }
    }

    public static void handleBladesCharge(int playerId, float charge, boolean full) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof Player player) {
            BladesClient.hearCharge(player, charge, full);
        }
    }

    public static void handleFireWheel(int playerId, boolean charged, Vec3 direction, List<Vec3> places) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            FireWheelEffects.start(level, level.getEntity(playerId), charged, direction, places);
        }
    }

    public static void handleRunicAction(int playerId, RunicAction action) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof Player player) {
            RunicClient.hear(player, action);
        }
    }

    public static void handleRunicEvent(int playerId, RunicEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && (playerId == RunicEvent.NOBODY ? Minecraft.getInstance().player : level.getEntity(playerId)) instanceof Player player) {
            RunicClient.hear(player, event);
        }
    }

    public static void handleRunicRest(int[] rests) {
        if (Minecraft.getInstance().player != null) {
            RunicClient.hearRest(Minecraft.getInstance().player, rests);
        }
    }

    public static void handleThorKnockback(Vec3 motion) {
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.setDeltaMovement(motion);
            Minecraft.getInstance().player.hasImpulse = true;
        }
    }

    public static void handleMotosignirStrike(MotosignirStrikeS2CPacket strike) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(strike.playerId()) instanceof Player player) {
            MotosignirClient.hear(player, strike.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, strike.radius(), strike.cooldown());
        }
    }

    public static void handleMotosignirStun(MotosignirStunS2CPacket stun) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(stun.entityId()) instanceof LivingEntity stunned) {
            MotosignirClient.hearStun(stunned, stun.ticks());
        }
    }

    public static void handleSpearExplosion(SpearExplosionParticleS2CPacket.Kind kind, Vec3 place, Vec3 direction) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            switch (kind) {
                case BLAST -> SpearBlast.burst(level, place);
                case HIT -> SpearBlast.hit(level, place, direction);
            }
        }
    }

    public static void handleSpearStrike(int playerId) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(playerId) instanceof Player player) {
            SpearClient.strikes(player);
        }
    }

    public static void handleSpearParticles(double x, double y, double z, double throwerX, double throwerY, double throwerZ, float pitch, float height) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            ThrownDraupnirSpear.spawnSpearParticles(level, x, y, z, throwerX, throwerY, throwerZ, pitch, height);
        }
    }

    public static void handleStuckSpears(int entityId, List<StuckSpear> stuckSpears) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            Entity entity = level.getEntity(entityId);
            if (entity instanceof LivingEntity livingEntity) {
                livingEntity.getCapability(StuckSpearsProvider.STUCK_SPEARS).ifPresent(cap -> {
                    StuckSpearRenderer.onSpearsChanged(livingEntity, cap.getSpears(), stuckSpears);
                    cap.setSpears(stuckSpears);
                });
            }
        }
    }

    public static void handlePlayMusic(ResourceLocation soundLocation, int x, int y, int z) {
        SoundEvent soundEvent = ForgeRegistries.SOUND_EVENTS.getValue(soundLocation);
        if (soundEvent != null) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forRecord(soundEvent, x, y, z));
        }
    }

    public static void handleStopMusic(ResourceLocation soundLocation, SoundSource soundSource) {
        Minecraft.getInstance().getSoundManager().stop(soundLocation, soundSource);
    }
}
