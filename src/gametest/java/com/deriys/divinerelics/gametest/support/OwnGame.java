package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.core.networking.packets.CallMjolnirC2SPacket;
import com.deriys.divinerelics.core.networking.packets.HammerFlightS2CPacket;
import com.deriys.divinerelics.core.networking.packets.HammerPullC2SPacket;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.flight.PullSteps;
import com.deriys.divinerelics.init.DREntityTypes;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket.RelativeArgument;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The game on the player's own computer. In multiplayer a player exists twice: their own game moves them, through the world as that game knows it, and tells the server
 * where they are. The server works the movement out as well, compares, and puts them back if it does not believe them. {@link TestPlayer} alone has only the server's half, so
 * nothing that goes wrong between the two could ever show. This is the other half, at the end of a line that may be slow and may stutter.
 * <p>
 * It does the same as Minecraft's LocalPlayer and ClientPacketListener, which do not exist on a server: Minecraft's own code moves the player, in an {@link OwnWorld}.
 */
public final class OwnGame {
    /**
     * How good the connection is, in ticks. Nothing gets lost and nothing overtakes anything, as in the game.
     *
     * @param down  how long a message from the server takes
     * @param up    how long a message to the server takes
     * @param burst messages in both directions only get through every so many ticks, then all at once. 1 is an even line.
     */
    public record Line(int down, int up, int burst) {
        /** Both on the same computer. */
        public static final Line NONE = new Line(0, 0, 1);

        private int arrival(int sent, int delay) {
            int due = sent + delay;
            return (due + this.burst - 1) / this.burst * this.burst;
        }
    }

    private record Letter(int due, Runnable reading) {
    }

    private final Arena arena;
    private final TestPlayer player;
    private final Line line;
    private final OwnWorld world;
    private final Body body;
    private final Deque<Letter> fromServer = new ArrayDeque<>();
    private final Deque<Letter> toServer = new ArrayDeque<>();
    /** How many of the server's messages are already on their way. */
    private int sent;
    /** What this game has read of them. */
    private final List<Packet<?>> read = new ArrayList<>();
    @Nullable
    private ClientCopy<ThrownMjolnir> hammer;
    private final PullSteps steps = new PullSteps();
    private final Chains chains = new Chains();
    private Vec3 told;
    private boolean toldStanding;
    private boolean toldSneaking;
    private int silentTicks;
    private int setBacks;
    /** Until then nothing gets through, in either direction. */
    private int blockedUntil;

    /** From now on the player is moved by their own game, and the server only knows what that says. */
    public static OwnGame start(Arena arena, TestPlayer player, Line line) {
        OwnGame game = new OwnGame(arena, player, line);
        arena.everyTick(game::tick);
        return game;
    }

    private OwnGame(Arena arena, TestPlayer player, Line line) {
        this.arena = arena;
        this.player = player;
        this.line = line;
        this.world = new OwnWorld(arena.level(), arena.bounds().expandTowards(0.0D, 110.0D, 0.0D)); // up to where the hammer pulls somebody into the sky
        this.body = new Body(this.world, player);
        this.world.add(this.body);
        this.told = player.position();
        this.toldStanding = player.isOnGround();
        this.read.addAll(player.messages());
        this.sent = this.read.size();
        player.playByHand();
        for (Packet<?> packet : this.read) {
            if (packet instanceof ClientboundPlayerPositionPacket place) {
                player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(place.getId())); // the test has put the player there, and the server still waits
            }
        }
        int shown = -1;
        for (Packet<?> packet : this.read) {
            if (this.showsHammer(packet)) {
                shown = ((ClientboundAddEntityPacket) packet).getId();
            } else if (packet instanceof ClientboundRemoveEntitiesPacket gone && gone.getEntityIds().contains(shown)) {
                shown = -1; // it may only be too far away
            }
        }
        if (shown < 0) {
            return;
        }
        if (arena.level().getEntity(shown) instanceof ThrownMjolnir thrown && thrown.isStuck()) {
            // As if they had just come to see it: this game has not watched it land, and the test may have put it somewhere else.
            this.read.add(thrown.getAddEntityPacket());
            this.read.add(new ClientboundSetEntityDataPacket(shown, thrown.getEntityData(), true));
        }
        this.see(shown);
    }

    /** Whether the server tells of a hammer of this player. */
    private boolean showsHammer(Packet<?> packet) {
        return packet instanceof ClientboundAddEntityPacket added && added.getType() == DREntityTypes.THROWN_MJOLNIR.get() && added.getData() == this.body.getId();
    }

    private void see(int hammer) {
        this.hammer = ClientCopy.of(this.read, hammer, this.world);
        this.world.add(this.hammer.entity());
    }

    // ---------------------------------------------------------------- what the person does, and sees

    /** Presses the sneak key, or lets go of it. */
    public void holdSneakKey(boolean down) {
        this.body.sneakKey = down;
    }

    /** Runs where they look, as fast as they can, or stops. */
    public void run(boolean runs) {
        this.body.runs = runs;
    }

    public void rightClickWithEmptyHand() {
        CallMjolnirC2SPacket call = new CallMjolnirC2SPacket(HammerFlight.holdsSneakKey(this.body));
        this.send(() -> this.player.sendToServer(call));
    }

    /** Looks in this direction, see {@link TestPlayer#look}. */
    public void look(float yaw, float pitch) {
        this.player.look(yaw, pitch); // the server knows at once
        this.body.setYRot(yaw);
        this.body.setXRot(pitch);
    }

    /** Charges what is in the hand for so many ticks and lets go. */
    public void holdRightClickFor(int ticks, Runnable afterRelease) {
        this.send(this.player::rightClick);
        this.arena.after(ticks, () -> {
            this.send(this.player::release);
            afterRelease.run();
        });
    }

    /** Whether this game shows the player's thrown hammer. It does not hear of one that is too far away. */
    public boolean seesHammer() {
        return this.hammer != null;
    }

    /** The player as this game shows them. */
    public Player body() {
        return this.body;
    }

    /** How often the server has put the player back, because it did not believe where they were. */
    public int setBacks() {
        return this.setBacks;
    }

    /** For tests: puts the player somewhere in both games at once, with this speed. */
    public void putAt(Vec3 place, Vec3 speed) {
        this.player.setPos(place);
        this.player.connection.resetPosition();
        this.body.setPos(place);
        this.body.setDeltaMovement(speed);
        this.body.setYRot(this.player.getYRot());
        this.body.setXRot(this.player.getXRot());
        this.toServer.clear(); // what the player did before is over
    }

    /** For so many ticks neither side hears of the other one. Then everything comes at once. */
    public void blockTheLine(int ticks) {
        this.blockedUntil = this.arena.time() + ticks;
    }

    /** Blocks that only this player sees, or everybody but them, as places in the arena. Ask once nothing is on its way any more. */
    public List<Vec3> wrongBlocks() {
        return this.world.mistakes().stream().map(pos -> this.arena.relative(Vec3.atBottomCenterOf(pos))).toList();
    }

    // ---------------------------------------------------------------- the line

    private void send(Runnable reading) {
        this.toServer.add(new Letter(this.line.arrival(this.arena.time(), this.line.up), reading));
    }

    private void tick() {
        int now = this.arena.time();
        if (this.player.isRemoved()) {
            return;
        }
        this.player.serverTick();
        for (List<Packet<?>> all = this.player.messages(); this.sent < all.size(); this.sent++) {
            Packet<?> packet = all.get(this.sent);
            this.fromServer.add(new Letter(this.line.arrival(now, this.line.down), () -> this.read(packet)));
        }
        deliver(this.fromServer, now);
        this.play();
        deliver(this.toServer, now);
    }

    private void deliver(Deque<Letter> letters, int now) {
        while (now >= this.blockedUntil && !letters.isEmpty() && letters.peek().due <= now) {
            letters.poll().reading.run();
        }
    }

    // ---------------------------------------------------------------- the same as in ClientPacketListener

    private void read(Packet<?> packet) {
        this.read.add(packet);
        this.chains.hear(packet, this.body);
        if (packet instanceof ClientboundPlayerPositionPacket place) {
            this.setBack(place);
        } else if (packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId() == this.body.getId()) {
            this.body.lerpMotion(motion.getXa() / 8000.0D, motion.getYa() / 8000.0D, motion.getZa() / 8000.0D);
        } else if (this.showsHammer(packet)) {
            this.see(((ClientboundAddEntityPacket) packet).getId());
        } else if (packet instanceof ClientboundBlockUpdatePacket update) {
            this.world.know(update.getPos(), update.getBlockState());
        } else if (packet instanceof ClientboundSectionBlocksUpdatePacket update) {
            update.runUpdates(this.world::know);
        } else if (packet instanceof ClientboundRemoveEntitiesPacket gone && this.hammer != null && gone.getEntityIds().contains(this.hammer.entity().getId())) {
            this.world.remove(this.hammer.entity().getId());
            this.hammer = null;
        } else if (TestPlayer.read(packet) instanceof HammerFlightS2CPacket flight) {
            FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
            flight.toBytes(data);
            if (data.readVarInt() == this.body.getId()) {
                HammerFlight.hear(this.body, HammerFlight.Kind.values()[data.readByte()], data.readVarInt(), new Vec3(data.readFloat(), data.readFloat(), data.readFloat()), data.readVarInt(),
                        new Vec3(data.readDouble(), data.readDouble(), data.readDouble()), new Vec3(data.readDouble(), data.readDouble(), data.readDouble()));
            }
        }
    }

    private void setBack(ClientboundPlayerPositionPacket packet) {
        this.setBacks++;
        Vec3 speed = this.body.getDeltaMovement();
        boolean x = packet.getRelativeArguments().contains(RelativeArgument.X);
        boolean y = packet.getRelativeArguments().contains(RelativeArgument.Y);
        boolean z = packet.getRelativeArguments().contains(RelativeArgument.Z);
        this.body.setPos((x ? this.body.getX() : 0.0D) + packet.getX(), (y ? this.body.getY() : 0.0D) + packet.getY(), (z ? this.body.getZ() : 0.0D) + packet.getZ());
        this.body.setOldPosAndRot();
        this.body.setDeltaMovement(x ? speed.x : 0.0D, y ? speed.y : 0.0D, z ? speed.z : 0.0D);
        Vec3 place = this.body.position();
        this.send(() -> new ServerboundAcceptTeleportationPacket(packet.getId()).handle(this.player.connection));
        this.send(() -> new ServerboundMovePlayerPacket.PosRot(place.x, place.y, place.z, this.body.getYRot(), this.body.getXRot(), false).handle(this.player.connection));
    }

    // ---------------------------------------------------------------- the same as in LocalPlayer

    private void play() {
        this.body.setItemInHand(InteractionHand.MAIN_HAND, this.player.getMainHandItem().copy()); // the one thing it knows without delay
        this.body.setOldPosAndRot();
        this.body.tickCount++;
        this.chains.drag(this.body);
        this.body.isHeld = this.chains.hold();
        this.body.tick();
        HammerPullC2SPacket news = this.steps.after(this.body);
        if (news != null) {
            this.send(() -> this.player.sendToServer(news));
        }
        this.report();
        if (this.hammer != null) {
            this.hammer.tick();
        }
    }

    private void report() {
        boolean sneaking = this.body.isShiftKeyDown();
        if (sneaking != this.toldSneaking) {
            this.toldSneaking = sneaking;
            this.send(() -> new ServerboundPlayerCommandPacket(this.body, sneaking ? ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY : ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY).handle(this.player.connection));
        }
        Vec3 place = this.body.position();
        boolean standing = this.body.isOnGround();
        if (place.distanceToSqr(this.told) > 4.0E-8D || ++this.silentTicks >= 20) {
            this.told = place;
            this.silentTicks = 0;
            this.send(() -> this.player.sendPosition(place, standing));
        } else if (standing != this.toldStanding) {
            this.send(() -> new ServerboundMovePlayerPacket.StatusOnly(standing).handle(this.player.connection));
        }
        this.toldStanding = standing;
    }

    /** The player in their own game: what LocalPlayer changes about a player, as far as it matters for how they move. */
    private static final class Body extends Player {
        private final TestPlayer real;
        private boolean sneakKey;
        /** What the key was at the last step: Minecraft asks for it once per tick, right before it moves the player. */
        private boolean sneaks;
        private boolean runs;
        /** Somebody's chain has them, so the keys do nothing. */
        private boolean isHeld;

        private Body(OwnWorld world, TestPlayer real) {
            super(world, real.blockPosition(), real.getYRot(), real.getGameProfile(), null);
            this.real = real;
            this.setId(real.getId());
            this.moveTo(real.getX(), real.getY(), real.getZ(), real.getYRot(), real.getXRot());
            this.setDeltaMovement(real.getDeltaMovement());
            this.setOnGround(real.isOnGround());
            this.getAbilities().mayBuild = real.getAbilities().mayBuild;
        }

        @Override
        public void aiStep() {
            this.sneaks = HammerFlight.letsSneak(this, this.sneakKey) && !this.isHeld;
            super.aiStep();
        }

        @Override
        protected void serverAiStep() {
            super.serverAiStep();
            this.zza = this.runs && !this.isHeld ? 1.0F : 0.0F;
            this.setSprinting(this.zza > 0.0F);
        }

        @Override
        public boolean isShiftKeyDown() {
            return this.sneaks;
        }

        @Override
        public boolean isLocalPlayer() {
            return true;
        }

        @Override
        public boolean isEffectiveAi() {
            return true;
        }

        @Override
        public boolean isSpectator() {
            return this.real != null && this.real.isSpectator(); // also asked before this player is complete
        }

        @Override
        public boolean isCreative() {
            return this.real != null && this.real.isCreative();
        }
    }
}
