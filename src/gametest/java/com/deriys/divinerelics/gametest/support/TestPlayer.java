package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.CallLeviathanC2SPacket;
import com.deriys.divinerelics.core.networking.packets.CallMjolnirC2SPacket;
import com.deriys.divinerelics.core.networking.packets.ThorKnockbackS2CPacket;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket.RelativeArgument;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * A real player without a person: the server treats it like anyone who joined. It can be hurt, knocked back, fall, use and
 * throw items, die, respawn and reconnect. Forge's own FakePlayer can do none of that.
 * <p>
 * Normally a player's own client moves the player; {@link #clientTick} does that job here. Everything the server sends is
 * recorded, so a test can also check what the player's client was told: sounds, chat, boss bars and the mod's messages.
 */
public final class TestPlayer extends ServerPlayer {
    /** Highest speed per axis that fits into Minecraft's own motion message. */
    private static final double MAX_SENT_SPEED = 3.9D;

    /** Who is only moved along by the server keeps their speed. */
    private static final Set<RelativeArgument> MOVED_ALONG = EnumSet.of(RelativeArgument.X, RelativeArgument.Y, RelativeArgument.Z);

    private final Arena arena;
    private Mailbox mailbox;
    /** The player's speed as their own client knows it, see {@link #clientTick}. */
    private Vec3 clientMotion = Vec3.ZERO;
    /** Whether the player stands on the ground after their own last movement. That is what a client tells the server. */
    private boolean standing;
    /** Whether the player did something since the last tick: the client does it as well, including its effect on the speed. */
    private boolean acted;
    private final Chains chains = new Chains();
    private int heardOfChains;

    private TestPlayer(Arena arena, ServerLevel level, GameProfile profile) {
        super(level.getServer(), level, profile, null);
        this.arena = arena;
        this.setGameMode(GameType.SURVIVAL);
    }

    static TestPlayer join(Arena arena, ServerLevel level, String name, Vec3 pos) {
        level.getServer().setPvpAllowed(true);
        TestPlayer player = new TestPlayer(arena, level, new GameProfile(UUID.randomUUID(), name));
        player.mailbox = new Mailbox();
        new ServerGamePacketListenerImpl(level.getServer(), player.mailbox, player);
        player.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        player.enter();
        return player;
    }

    private void enter() {
        // New players cannot be hurt for three seconds; tests should not have to wait for that.
        Arena.Reflect.set(this, ServerPlayer.class, "spawnInvulnerableTime", 0);
        // Without this, people who watch the tests in the game would not see the player.
        this.server.getPlayerList().broadcastAll(new ClientboundPlayerInfoPacket(ClientboundPlayerInfoPacket.Action.ADD_PLAYER, this));
        this.getLevel().addNewPlayer(this);
        this.listed(true);
        this.arena.track(this);
        this.initInventoryMenu(); // from now on the game notices new items (advancements)
        ForgeEventFactory.firePlayerLoggedIn(this);
    }

    /** Adds or removes the player in the server's player list, which decides who hears sounds and sees messages. */
    private void listed(boolean online) {
        List<ServerPlayer> players = Arena.Reflect.get(this.server.getPlayerList(), PlayerList.class, "players");
        Map<UUID, ServerPlayer> byId = Arena.Reflect.get(this.server.getPlayerList(), PlayerList.class, "playersByUUID");
        players.remove(this);
        byId.remove(this.getUUID());
        if (online) {
            players.add(this);
            byId.put(this.getUUID(), this);
        }
    }

    // ---------------------------------------------------------------- what the player's own client does

    /**
     * Moves the player, makes it fall, continues using items, and so on. Called every tick.
     * <p>
     * A real player is moved by their own client. If the server changes the speed of a player but forgets to tell the client,
     * nothing happens on their screen. The same is true here: a push only counts if the client is told about it, or if the
     * player caused it by doing something (which the client does as well).
     */
    void clientTick() {
        if (this.isRemoved() || this.remote) {
            return;
        }
        for (this.heardOfChains = Math.min(this.heardOfChains, this.messages().size()); this.heardOfChains < this.messages().size(); this.heardOfChains++) {
            this.chains.hear(this.messages().get(this.heardOfChains), this);
        }
        if (this.hurtMarked) { // the game tells the client in its next tick
            this.clientMotion = limited(this.getDeltaMovement());
        } else if (this.acted) {
            this.clientMotion = this.getDeltaMovement();
        }
        this.clientMotion = this.mailbox.applyPushes(this.clientMotion);
        this.acted = false;
        this.setDeltaMovement(this.clientMotion);
        this.chains.drag(this);
        double yBefore = this.getY();
        this.standing = this.isOnGround();
        this.doTick();
        // The same steps as when the server gets the client's message about its movement.
        this.doCheckFallDamage(this.getY() - yBefore, this.standing);
        this.setOnGround(this.standing);
        this.clientMotion = this.getDeltaMovement();
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        super.move(type, movement);
        if (type == MoverType.SELF) {
            this.standing = this.isOnGround();
        }
    }

    /** Whether the test itself plays this player's client, with real messages. */
    private boolean remote;

    /**
     * From now on the player only moves when the test says so, with {@link #serverTick} and {@link #sendPosition}. Those go through Minecraft's own
     * code, which works out a movement for the player as well and compares it with what their client says.
     */
    public void playByHand() {
        this.remote = true;
        this.connection.resetPosition();
    }

    /** One tick of the server for this player. */
    public void serverTick() {
        this.connection.tick();
    }

    /** The player's client tells the server where it has moved the player. */
    public void sendPosition(Vec3 place, boolean onGround) {
        this.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(place.x, place.y, place.z, onGround));
    }

    private static Vec3 limited(Vec3 motion) {
        return new Vec3(Mth.clamp(motion.x, -MAX_SENT_SPEED, MAX_SENT_SPEED), Mth.clamp(motion.y, -MAX_SENT_SPEED, MAX_SENT_SPEED),
                Mth.clamp(motion.z, -MAX_SENT_SPEED, MAX_SENT_SPEED));
    }

    /** Everything the server has told this player's client so far, in order; see {@link ClientCopy}. */
    List<Packet<?>> messages() {
        return this.mailbox.received;
    }

    /** For tests: puts the player somewhere, standing still. */
    @Override
    public void moveTo(double x, double y, double z, float yaw, float pitch) {
        super.moveTo(x, y, z, yaw, pitch);
        this.setDeltaMovement(Vec3.ZERO);
        this.clientMotion = Vec3.ZERO;
    }

    /** Teleports the player, who stands still there. Its own game is told, unlike with {@link #moveTo}. */
    public void standAt(Vec3 place) {
        this.teleportTo(place.x, place.y, place.z);
        this.setDeltaMovement(Vec3.ZERO);
    }

    // ---------------------------------------------------------------- things a player does

    /** Puts an item into the main hand. Weapon damage and attack speed apply one or two ticks later, as in the game. */
    public ItemStack hold(Item item) {
        return this.hold(new ItemStack(item));
    }

    public ItemStack hold(ItemStack stack) {
        this.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    public ItemStack holdOffhand(Item item) {
        ItemStack stack = new ItemStack(item);
        this.setItemInHand(InteractionHand.OFF_HAND, stack);
        return stack;
    }

    /** Turns the head and body towards a world position. */
    public void face(Vec3 target) {
        this.lookAt(EntityAnchorArgument.Anchor.EYES, target);
        this.setYBodyRot(this.getYRot());
        this.setYHeadRot(this.getYRot());
    }

    /** Looks in this direction: yaw 0 = south (+z), 90 = west, 180 = north, -90 = east; pitch 90 = straight down. */
    public void look(float yaw, float pitch) {
        this.setYRot(yaw);
        this.setXRot(pitch);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
    }

    /** Left-clicks an entity with a fully charged attack. */
    public void leftClick(Entity target) {
        this.attackStrengthTicker = 1000;
        this.attack(target);
        this.acted = true;
    }

    /** Presses the right mouse button with the main hand (in the air). Keep holding, or call {@link #release}. */
    public InteractionResult rightClick() {
        return this.rightClick(InteractionHand.MAIN_HAND);
    }

    public InteractionResult rightClick(InteractionHand hand) {
        ItemStack stack = this.getItemInHand(hand);
        if (this.getCooldowns().isOnCooldown(stack.getItem())) {
            return InteractionResult.PASS; // as in the game: nothing happens
        }
        this.acted = true;
        return this.gameMode.useItem(this, this.level, stack, hand);
    }

    /** Right-clicks the given side of a block with the main hand. */
    public InteractionResult rightClickBlock(BlockPos pos, Direction side) {
        Vec3 hit = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.5D));
        InteractionResult result = this.gameMode.useItemOn(this, this.level, this.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(hit, side, pos, false));
        // The client goes on with "use item" when the block did not react.
        return result.consumesAction() || this.getMainHandItem().isEmpty() ? result : this.rightClick();
    }

    /** Right-clicks an entity with the main hand. */
    public InteractionResult rightClickEntity(Entity target) {
        InteractionResult result = target.interactAt(this, Vec3.ZERO, InteractionHand.MAIN_HAND);
        return result.consumesAction() ? result : this.interactOn(target, InteractionHand.MAIN_HAND);
    }

    /** Lets go of the right mouse button. */
    public void release() {
        this.releaseUsingItem();
        this.acted = true;
    }

    /** The player's own client has changed how the player moves, for example because something pulls them along. */
    public void movesItself() {
        this.acted = true;
    }

    /** Charges the held item for some ticks (default throw time is under one second) and lets go. */
    public void holdRightClickFor(int ticks, Runnable afterRelease) {
        this.rightClick();
        this.arena.after(ticks, () -> {
            this.release();
            afterRelease.run();
        });
    }

    /**
     * Right-clicks with an empty main hand. That click is only noticed by the client, which then sends the mod's two
     * "call my weapon back" messages; they go through the real network code here. While sneaking, the player wants to be pulled to
     * Mjölnir instead.
     */
    public void rightClickWithEmptyHand() {
        this.sendToServer(new CallMjolnirC2SPacket(this.isShiftKeyDown()));
        this.sendToServer(new CallLeviathanC2SPacket());
    }

    /** Sends one of the mod's messages from this player's client to the server, byte for byte. */
    public void sendToServer(Object message) {
        Packet<?> packet = channel().toVanillaPacket(message, NetworkDirection.PLAY_TO_SERVER);
        this.connection.handleCustomPayload((ServerboundCustomPayloadPacket) packet);
    }

    // ---------------------------------------------------------------- dying, respawning, reconnecting, portals

    /** Respawns after death at {@code pos}. The game creates a new player object for this; use the returned one. */
    public TestPlayer respawn(Vec3 pos) {
        return this.replace(this.server.overworld(), pos, false);
    }

    /** What happens when a player leaves the End through the exit portal: also a new player object, but nobody died. */
    public TestPlayer returnFromTheEnd(Vec3 pos) {
        return this.replace(this.server.overworld(), pos, true);
    }

    /** The same steps as PlayerList.respawn. */
    private TestPlayer replace(ServerLevel level, Vec3 pos, boolean keepEverything) {
        this.listed(false);
        this.arena.untrack(this);
        this.getLevel().removePlayerImmediately(this, RemovalReason.DISCARDED);
        TestPlayer fresh = new TestPlayer(this.arena, level, this.getGameProfile());
        fresh.mailbox = this.mailbox;
        fresh.connection = this.connection;
        fresh.connection.player = fresh;
        fresh.restoreFrom(this, keepEverything);
        fresh.setId(this.getId());
        fresh.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        Arena.Reflect.set(fresh, ServerPlayer.class, "spawnInvulnerableTime", 0);
        level.addRespawnedPlayer(fresh);
        fresh.listed(true);
        fresh.initInventoryMenu();
        fresh.setHealth(fresh.getHealth());
        this.arena.track(fresh);
        ForgeEventFactory.firePlayerRespawnEvent(fresh, keepEverything);
        return fresh;
    }

    /** Leaves the server. */
    public void leave() {
        ForgeEventFactory.firePlayerLoggedOut(this);
        this.listed(false);
        this.arena.untrack(this);
        this.getLevel().removePlayerImmediately(this, RemovalReason.UNLOADED_WITH_PLAYER);
        this.server.getPlayerList().broadcastAll(new ClientboundPlayerInfoPacket(ClientboundPlayerInfoPacket.Action.REMOVE_PLAYER, this));
    }

    Arena arena() {
        return this.arena;
    }

    boolean isFrom(Arena arena) {
        return this.arena == arena;
    }

    /** What a real server does as well when somebody has left: it no longer keeps their advancements and statistics. Tests may still look at the player. */
    void isForgotten() {
        this.getAdvancements().stopListening();
        Arena.Reflect.<Map<UUID, ?>>get(this.server.getPlayerList(), PlayerList.class, "advancements").remove(this.getUUID());
        Arena.Reflect.<Map<UUID, ?>>get(this.server.getPlayerList(), PlayerList.class, "stats").remove(this.getUUID());
        this.clearMailbox();
    }

    /** Leaves the server and joins again with the saved player data; use the returned player. */
    public TestPlayer reconnect() {
        this.leave();
        return this.rejoin();
    }

    /** Joins again after having left. Use the returned player. */
    public TestPlayer rejoin() {
        CompoundTag saved = new CompoundTag();
        this.saveWithoutId(saved);
        TestPlayer again = new TestPlayer(this.arena, this.getLevel(), this.getGameProfile());
        again.mailbox = new Mailbox();
        new ServerGamePacketListenerImpl(this.server, again.mailbox, again);
        again.load(saved);
        again.enter();
        return again;
    }

    /** Travels to another dimension like through a portal, to these world coordinates. */
    public void travelTo(ServerLevel level, Vec3 pos) {
        this.teleportTo(level, pos.x, pos.y, pos.z, this.getYRot(), this.getXRot());
    }

    // ---------------------------------------------------------------- what the player's client was told

    /** All recorded vanilla packets of this kind, oldest first. (Chunk and light data is not recorded.) */
    public <P extends Packet<?>> List<P> packets(Class<P> type) {
        return this.mailbox.received.stream().filter(type::isInstance).map(type::cast).toList();
    }

    /** All of the mod's messages of this kind the client received, oldest first, decoded from the bytes that were sent. */
    public <M> List<M> messages(Class<M> type) {
        List<M> messages = new ArrayList<>();
        for (ClientboundCustomPayloadPacket packet : this.packets(ClientboundCustomPayloadPacket.class)) {
            if ("divinerelics".equals(packet.getIdentifier().getNamespace())) {
                FriendlyByteBuf data = new FriendlyByteBuf(packet.getData().copy());
                Object message = decode(data);
                if (type.isInstance(message)) {
                    messages.add(type.cast(message));
                }
            }
        }
        return messages;
    }

    /** Chat lines shown to the player, as plain text. */
    public List<String> chat() {
        return this.packets(ClientboundSystemChatPacket.class).stream().map(packet -> packet.content().getString()).toList();
    }

    /** Whether the player was sent this sound. */
    public boolean heard(SoundEvent sound) {
        return this.packets(ClientboundSoundPacket.class).stream().anyMatch(packet -> packet.getSound() == sound)
                || this.packets(ClientboundSoundEntityPacket.class).stream().anyMatch(packet -> packet.getSound() == sound)
                || this.packets(ClientboundCustomSoundPacket.class).stream().anyMatch(packet -> packet.getName().equals(sound.getLocation()));
    }

    /** Forgets everything recorded so far. */
    public void clearMailbox() {
        this.mailbox.received.clear();
    }

    private static SimpleChannel channel() {
        return Arena.Reflect.get(null, DRMessages.class, "INSTANCE");
    }

    /** The mod's own message in this packet, or {@code null} if it is one of Minecraft's. */
    static Object read(Packet<?> packet) {
        return packet instanceof ClientboundCustomPayloadPacket custom && "divinerelics".equals(custom.getIdentifier().getNamespace()) ? decode(new FriendlyByteBuf(custom.getData().copy())) : null;
    }

    private static Object decode(FriendlyByteBuf data) {
        Object codec = Arena.Reflect.get(channel(), SimpleChannel.class, "indexedCodec");
        Map<Short, Object> handlers = Arena.Reflect.get(codec, codec.getClass(), "indicies");
        Object handler = handlers.get((short) data.readUnsignedByte());
        Optional<Function<FriendlyByteBuf, Object>> decoder = Arena.Reflect.get(handler, handler.getClass(), "decoder");
        return decoder.orElseThrow().apply(data);
    }

    /** The end of the line to the "client": writes down what arrives. */
    private static final class Mailbox extends Connection {
        private final List<Packet<?>> received = new ArrayList<>();
        /** Messages that change the speed of the player's client, in the order they arrived. */
        private final List<UnaryOperator<Vec3>> pushes = new ArrayList<>();

        private Mailbox() {
            super(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(this); // Forge looks things up on the network channel, so there has to be one
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            if (packet instanceof ClientboundLevelChunkWithLightPacket || packet instanceof ClientboundLightUpdatePacket) {
                return; // huge, and of no interest here
            }
            this.received.add(packet);
            if (packet instanceof ClientboundSetEntityMotionPacket motion && this.getPacketListener() instanceof ServerGamePacketListenerImpl game
                    && motion.getId() == game.player.getId()) {
                Vec3 speed = new Vec3(motion.getXa() / 8000.0D, motion.getYa() / 8000.0D, motion.getZa() / 8000.0D);
                this.pushes.add(before -> speed);
            } else if (packet instanceof ClientboundExplodePacket explosion) {
                this.pushes.add(before -> before.add(explosion.getKnockbackX(), explosion.getKnockbackY(), explosion.getKnockbackZ()));
            } else if (packet instanceof ClientboundPlayerPositionPacket position && Collections.disjoint(position.getRelativeArguments(), MOVED_ALONG)) {
                this.pushes.add(before -> Vec3.ZERO); // a teleported client stops
            } else if (packet instanceof ClientboundCustomPayloadPacket custom && "divinerelics".equals(custom.getIdentifier().getNamespace())
                    && decode(new FriendlyByteBuf(custom.getData().copy())) instanceof ThorKnockbackS2CPacket knockback) {
                FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
                knockback.toBytes(data);
                Vec3 speed = new Vec3(data.readDouble(), data.readDouble(), data.readDouble());
                this.pushes.add(before -> speed);
            }
        }

        private Vec3 applyPushes(Vec3 motion) {
            for (UnaryOperator<Vec3> push : this.pushes) {
                motion = push.apply(motion);
            }
            this.pushes.clear();
            return motion;
        }

        @Override
        public boolean isConnected() {
            return true;
        }
    }

    /** Health lost since it was at its full health. */
    public static double lost(LivingEntity entity) {
        return entity.getMaxHealth() - entity.getHealth();
    }

    /** Health lost since {@code before}; a small helper that reads well in tests. */
    public static float lost(LivingEntity entity, float before) {
        return before - entity.getHealth();
    }
}
