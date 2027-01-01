package com.deriys.divinerelics.core.networking;

import net.minecraft.network.FriendlyByteBuf;
import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.core.networking.packets.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class DRMessages {
    /** Bump whenever packet layouts or registrations change (1.3: forced shield release, 1.4: flying with Mjölnir, 1.6: the Blades of Chaos,
     * 1.7: without the gauntlet's particles, 1.8: runic attacks, spears that go right through somebody,
     * 2.1: the spear's blow on the ground, 2.2: parries with the Guardian Shield, 2.3: the strike of the Motosignir,
     * 2.4: dodges with Heimdall's Gauntlet, 2.5: no spears any more that go right through somebody, 2.6: a broken guard,
     * 2.7: the thrown Leviathan Axe says whom it has frozen, and without two packets that nobody sent,
     * 2.8: the player's own game tells of every step of a flight with Mjölnir, and hears how the hammer flies on,
     * 2.9: a player's own game hears when the second blade of a pull has cut them, 3.0: King Hrolf's ship,
     * 3.1: the choice of a realm at a Mystic Gateway). */
    private static final String PROTOCOL_VERSION = "3.2";
    private static SimpleChannel INSTANCE;

    private static int packetId = 0;

    public static void register() {
        INSTANCE = NetworkRegistry.ChannelBuilder
                .named(new ResourceLocation(DivineRelics.MODID, "messages"))
                .networkProtocolVersion(() -> PROTOCOL_VERSION)
                // Reject peers with a different (or missing) channel version instead of accepting anything: packet ids
                // and layouts are positional, so a mismatched mod version would silently decode garbage.
                .clientAcceptedVersions(PROTOCOL_VERSION::equals)
                .serverAcceptedVersions(PROTOCOL_VERSION::equals)
                .simpleChannel();

        // Their place in this list is the number they are sent with: a new one comes last.
        toServer(CallMjolnirC2SPacket.class, CallMjolnirC2SPacket::new, CallMjolnirC2SPacket::toBytes, CallMjolnirC2SPacket::handle);
        toServer(CallLeviathanC2SPacket.class, CallLeviathanC2SPacket::new, CallLeviathanC2SPacket::toBytes, CallLeviathanC2SPacket::handle);
        toClient(MotosignirStrikeS2CPacket.class, MotosignirStrikeS2CPacket::new, MotosignirStrikeS2CPacket::toBytes, MotosignirStrikeS2CPacket::handle);
        toClient(MotosignirStunS2CPacket.class, MotosignirStunS2CPacket::new, MotosignirStunS2CPacket::toBytes, MotosignirStunS2CPacket::handle);
        toClient(SpearExplosionParticleS2CPacket.class, SpearExplosionParticleS2CPacket::new, SpearExplosionParticleS2CPacket::toBytes, SpearExplosionParticleS2CPacket::handle);
        toClient(StuckSpearsS2CPacket.class, StuckSpearsS2CPacket::new, StuckSpearsS2CPacket::toBytes, StuckSpearsS2CPacket::handle);
        toClient(ThorPlayMusicS2CPacket.class, ThorPlayMusicS2CPacket::new, ThorPlayMusicS2CPacket::toBytes, ThorPlayMusicS2CPacket::handle);
        toClient(ThorStopMusicS2CPacket.class, ThorStopMusicS2CPacket::new, ThorStopMusicS2CPacket::toBytes, ThorStopMusicS2CPacket::handle);
        toClient(ThorKnockbackS2CPacket.class, ThorKnockbackS2CPacket::new, ThorKnockbackS2CPacket::toBytes, ThorKnockbackS2CPacket::handle);
        toClient(StopShieldUseS2CPacket.class, StopShieldUseS2CPacket::new, StopShieldUseS2CPacket::toBytes, StopShieldUseS2CPacket::handle);
        toClient(HammerFlightS2CPacket.class, HammerFlightS2CPacket::new, HammerFlightS2CPacket::toBytes, HammerFlightS2CPacket::handle);
        toClient(BifrostDodgeS2CPacket.class, BifrostDodgeS2CPacket::new, BifrostDodgeS2CPacket::toBytes, BifrostDodgeS2CPacket::handle);
        toServer(BladesActionC2SPacket.class, BladesActionC2SPacket::new, BladesActionC2SPacket::toBytes, BladesActionC2SPacket::handle);
        toClient(BladesActionS2CPacket.class, BladesActionS2CPacket::new, BladesActionS2CPacket::toBytes, BladesActionS2CPacket::handle);
        toClient(BladesChargeS2CPacket.class, BladesChargeS2CPacket::new, BladesChargeS2CPacket::toBytes, BladesChargeS2CPacket::handle);
        toClient(FireWheelS2CPacket.class, FireWheelS2CPacket::new, FireWheelS2CPacket::toBytes, FireWheelS2CPacket::handle);
        toServer(RunicActionC2SPacket.class, RunicActionC2SPacket::new, RunicActionC2SPacket::toBytes, RunicActionC2SPacket::handle);
        toServer(RunicChoiceC2SPacket.class, RunicChoiceC2SPacket::new, RunicChoiceC2SPacket::toBytes, RunicChoiceC2SPacket::handle);
        toClient(RunicActionS2CPacket.class, RunicActionS2CPacket::new, RunicActionS2CPacket::toBytes, RunicActionS2CPacket::handle);
        toClient(RunicEventS2CPacket.class, RunicEventS2CPacket::new, RunicEventS2CPacket::toBytes, RunicEventS2CPacket::handle);
        toClient(RunicRestS2CPacket.class, RunicRestS2CPacket::new, RunicRestS2CPacket::toBytes, RunicRestS2CPacket::handle);
        toClient(SpearStrikeS2CPacket.class, SpearStrikeS2CPacket::new, SpearStrikeS2CPacket::toBytes, SpearStrikeS2CPacket::handle);
        toClient(ShieldParryS2CPacket.class, ShieldParryS2CPacket::new, ShieldParryS2CPacket::toBytes, ShieldParryS2CPacket::handle);
        toClient(GuardBreakS2CPacket.class, GuardBreakS2CPacket::new, GuardBreakS2CPacket::toBytes, GuardBreakS2CPacket::handle);
        toClient(HrolfShipS2CPacket.class, HrolfShipS2CPacket::new, HrolfShipS2CPacket::toBytes, HrolfShipS2CPacket::handle);
        toServer(HammerPullC2SPacket.class, HammerPullC2SPacket::new, HammerPullC2SPacket::toBytes, HammerPullC2SPacket::handle);
        toServer(GatewayChoiceC2SPacket.class, GatewayChoiceC2SPacket::new, GatewayChoiceC2SPacket::toBytes, GatewayChoiceC2SPacket::handle);
        toServer(WingBeatC2SPacket.class, WingBeatC2SPacket::new, WingBeatC2SPacket::toBytes, WingBeatC2SPacket::handle);
    }

    private static <MSG> void toServer(Class<MSG> type, Function<FriendlyByteBuf, MSG> decoder, BiConsumer<MSG, FriendlyByteBuf> encoder, BiConsumer<MSG, Supplier<NetworkEvent.Context>> handler) {
        add(NetworkDirection.PLAY_TO_SERVER, type, decoder, encoder, handler);
    }

    private static <MSG> void toClient(Class<MSG> type, Function<FriendlyByteBuf, MSG> decoder, BiConsumer<MSG, FriendlyByteBuf> encoder, BiConsumer<MSG, Supplier<NetworkEvent.Context>> handler) {
        add(NetworkDirection.PLAY_TO_CLIENT, type, decoder, encoder, handler);
    }

    private static <MSG> void add(NetworkDirection direction, Class<MSG> type, Function<FriendlyByteBuf, MSG> decoder, BiConsumer<MSG, FriendlyByteBuf> encoder, BiConsumer<MSG, Supplier<NetworkEvent.Context>> handler) {
        INSTANCE.messageBuilder(type, packetId++, direction).decoder(decoder).encoder(encoder).consumerMainThread(handler).add();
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
