package com.deriys.divinerelics.core.networking;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.core.networking.packets.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class DRMessages {
    /** Bump whenever packet layouts or registrations change (1.3: forced shield release, 1.4: flying with Mjölnir, 1.6: the Blades of Chaos,
     * 1.7: without the gauntlet's particles, 1.8: runic attacks, spears that go right through somebody,
     * 2.1: the spear's blow on the ground, 2.2: parries with the Guardian Shield, 2.3: the strike of the Motosignir,
     * 2.4: dodges with Heimdall's Gauntlet, 2.5: no spears any more that go right through somebody, 2.6: a broken guard). */
    private static final String PROTOCOL_VERSION = "2.6";
    private static SimpleChannel INSTANCE;

    private static int packetId = 0;

    public static int id() {
        return packetId++;
    }

    public static void register() {
        SimpleChannel net = NetworkRegistry.ChannelBuilder
                .named(new ResourceLocation(DivineRelics.MODID, "messages"))
                .networkProtocolVersion(() -> PROTOCOL_VERSION)
                // Reject peers with a different (or missing) channel version instead of accepting anything: packet ids
                // and layouts are positional, so a mismatched mod version would silently decode garbage.
                .clientAcceptedVersions(PROTOCOL_VERSION::equals)
                .serverAcceptedVersions(PROTOCOL_VERSION::equals)
                .simpleChannel();

        INSTANCE = net;

        net.messageBuilder(MjolnirBindingC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(MjolnirBindingC2SPacket::new)
                .encoder(MjolnirBindingC2SPacket::toBytes)
                .consumerMainThread(MjolnirBindingC2SPacket::handle)
                .add();

        net.messageBuilder(LeviathanBindingC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(LeviathanBindingC2SPacket::new)
                .encoder(LeviathanBindingC2SPacket::toBytes)
                .consumerMainThread(LeviathanBindingC2SPacket::handle)
                .add();

        net.messageBuilder(ThorAnimationC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(ThorAnimationC2SPacket::new)
                .encoder(ThorAnimationC2SPacket::toBytes)
                .consumerMainThread(ThorAnimationC2SPacket::handle)
                .add();

        net.messageBuilder(MotosignirStrikeS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(MotosignirStrikeS2CPacket::new)
                .encoder(MotosignirStrikeS2CPacket::toBytes)
                .consumerMainThread(MotosignirStrikeS2CPacket::handle)
                .add();

        net.messageBuilder(MotosignirStunS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(MotosignirStunS2CPacket::new)
                .encoder(MotosignirStunS2CPacket::toBytes)
                .consumerMainThread(MotosignirStunS2CPacket::handle)
                .add();

        net.messageBuilder(SpearExplosionParticleS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SpearExplosionParticleS2CPacket::new)
                .encoder(SpearExplosionParticleS2CPacket::toBytes)
                .consumerMainThread(SpearExplosionParticleS2CPacket::handle)
                .add();

        net.messageBuilder(SpearParticleS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SpearParticleS2CPacket::new)
                .encoder(SpearParticleS2CPacket::toBytes)
                .consumerMainThread(SpearParticleS2CPacket::handle)
                .add();

        net.messageBuilder(StuckSpearsS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(StuckSpearsS2CPacket::new)
                .encoder(StuckSpearsS2CPacket::toBytes)
                .consumerMainThread(StuckSpearsS2CPacket::handle)
                .add();

        net.messageBuilder(ThorPlayMusicS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ThorPlayMusicS2CPacket::new)
                .encoder(ThorPlayMusicS2CPacket::toBytes)
                .consumerMainThread(ThorPlayMusicS2CPacket::handle)
                .add();

        net.messageBuilder(ThorStopMusicS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ThorStopMusicS2CPacket::new)
                .encoder(ThorStopMusicS2CPacket::toBytes)
                .consumerMainThread(ThorStopMusicS2CPacket::handle)
                .add();

        net.messageBuilder(ThorKnockbackS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ThorKnockbackS2CPacket::new)
                .encoder(ThorKnockbackS2CPacket::toBytes)
                .consumerMainThread(ThorKnockbackS2CPacket::handle)
                .add();

        net.messageBuilder(StopShieldUseS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(StopShieldUseS2CPacket::new)
                .encoder(StopShieldUseS2CPacket::toBytes)
                .consumerMainThread(StopShieldUseS2CPacket::handle)
                .add();

        net.messageBuilder(HammerFlightS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(HammerFlightS2CPacket::new)
                .encoder(HammerFlightS2CPacket::toBytes)
                .consumerMainThread(HammerFlightS2CPacket::handle)
                .add();

        net.messageBuilder(BifrostDodgeS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(BifrostDodgeS2CPacket::new)
                .encoder(BifrostDodgeS2CPacket::toBytes)
                .consumerMainThread(BifrostDodgeS2CPacket::handle)
                .add();

        net.messageBuilder(BladesActionC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(BladesActionC2SPacket::new)
                .encoder(BladesActionC2SPacket::toBytes)
                .consumerMainThread(BladesActionC2SPacket::handle)
                .add();

        net.messageBuilder(BladesActionS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(BladesActionS2CPacket::new)
                .encoder(BladesActionS2CPacket::toBytes)
                .consumerMainThread(BladesActionS2CPacket::handle)
                .add();

        net.messageBuilder(BladesChargeS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(BladesChargeS2CPacket::new)
                .encoder(BladesChargeS2CPacket::toBytes)
                .consumerMainThread(BladesChargeS2CPacket::handle)
                .add();

        net.messageBuilder(FireWheelS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(FireWheelS2CPacket::new)
                .encoder(FireWheelS2CPacket::toBytes)
                .consumerMainThread(FireWheelS2CPacket::handle)
                .add();

        net.messageBuilder(RunicActionC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(RunicActionC2SPacket::new)
                .encoder(RunicActionC2SPacket::toBytes)
                .consumerMainThread(RunicActionC2SPacket::handle)
                .add();

        net.messageBuilder(RunicChoiceC2SPacket.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(RunicChoiceC2SPacket::new)
                .encoder(RunicChoiceC2SPacket::toBytes)
                .consumerMainThread(RunicChoiceC2SPacket::handle)
                .add();

        net.messageBuilder(RunicActionS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(RunicActionS2CPacket::new)
                .encoder(RunicActionS2CPacket::toBytes)
                .consumerMainThread(RunicActionS2CPacket::handle)
                .add();

        net.messageBuilder(RunicEventS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(RunicEventS2CPacket::new)
                .encoder(RunicEventS2CPacket::toBytes)
                .consumerMainThread(RunicEventS2CPacket::handle)
                .add();

        net.messageBuilder(RunicRestS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(RunicRestS2CPacket::new)
                .encoder(RunicRestS2CPacket::toBytes)
                .consumerMainThread(RunicRestS2CPacket::handle)
                .add();

        net.messageBuilder(SpearStrikeS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(SpearStrikeS2CPacket::new)
                .encoder(SpearStrikeS2CPacket::toBytes)
                .consumerMainThread(SpearStrikeS2CPacket::handle)
                .add();

        net.messageBuilder(ShieldParryS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ShieldParryS2CPacket::new)
                .encoder(ShieldParryS2CPacket::toBytes)
                .consumerMainThread(ShieldParryS2CPacket::handle)
                .add();

        net.messageBuilder(GuardBreakS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(GuardBreakS2CPacket::new)
                .encoder(GuardBreakS2CPacket::toBytes)
                .consumerMainThread(GuardBreakS2CPacket::handle)
                .add();
    }

    public static <MSG> void sendToServer(MSG message) {
        INSTANCE.sendToServer(message);
    }

    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static <MSG> void sendToChunk(MSG message, LevelChunk chunk) {
        INSTANCE.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), message);
    }

    public static <MSG> void sendToTrackingEntity(MSG message, Entity entity) {
        INSTANCE.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }

    /** Players tracking {@code entity}, plus the entity itself when it is a player. */
    public static <MSG> void sendToTrackingEntityAndSelf(MSG message, Entity entity) {
        INSTANCE.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), message);
    }
}
