package com.deriys.divinerelics.gateway;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.entities.client.gateway.GatewayShow;
import com.deriys.divinerelics.init.DRBlockEntities;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.util.GeckoLibUtil;

import javax.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A Mystic Gateway. It lies broken until somebody brings a Yggdrasil Seed, and builds itself up. When somebody chooses a realm that is open, its door turns into light, and for a while everybody can
 * walk through, also without a seed. As soon as nobody is left near it, it falls apart again; whoever comes back through it finds it building itself up for them. The one that stands in another world is the way back: always open, and it asks for nothing.
 */
public class MysticGatewayEntity extends BlockEntity implements IAnimatable {
    private static final int STAYS_OPEN = 20 * DivineRelicsCommonConfig.MYSTIC_GATEWAY_STAYS_OPEN.get();
    /** How far from its middle somebody may stand who chooses a realm. */
    private static final double REACH = 8.0D;
    /** The opening of the door: half as wide, as high and half as deep, in blocks. */
    private static final double DOOR_WIDE = 0.75D;
    private static final double DOOR_HIGH = 2.4D;
    private static final double DOOR_DEEP = 0.3D;
    /** So far away it still remembers where somebody was in the last tick. */
    private static final double SEES = 24.0D;
    private static final int REFUSES = 0;
    /** Whoever is so near to its stones keeps it standing. From so far away one can also still reach it with a click. While its door is open, those count as well who still walk up to it. */
    private static final double NEAR = 5.0D;
    private static final double NEAR_THE_OPEN_DOOR = 8.0D;
    /** Half as wide and half as deep as its stones, in blocks. */
    private static final double HALF_WIDE = 1.5D;
    private static final double HALF_DEEP = 0.5D;
    /** So many ticks nobody may be near, so that a friend right behind still gets through the open door. Somebody may have built it up from farther away, so before anybody has been near it waits longer. */
    private static final int WAITS = 40;
    private static final int WAITS_FOR_THE_FIRST = 600;
    /** One sees the light fade before the stones fall. */
    private static final int AFTER_THE_LIGHT = 12;
    /** Whoever comes back sees nothing of the first moment. */
    private static final int BEFORE_THE_WELCOME = 25;

    /** After so many ticks of falling apart all its stones lie where they lie in the heap. A little later the animation ends, and GeckoLib would show the whole gate again. */
    private static final double FALL_MOVES = 56.0D;

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    /** Game time at which its state began: everybody sees it at the same moment of its animation. */
    private long since;
    private boolean wayBack;
    /** Whether the light has just gone out of its door. */
    private boolean closed;
    /** Whether anybody has been near since it was built up. */
    private boolean visited;
    /** Server: for so many ticks nobody has been near. */
    private int lonely;
    /** Game time at which it builds itself up for somebody who comes back, or 0. */
    private long welcomesAt;
    /** Server: where everybody near the open door was in the last tick. */
    private Map<UUID, Vec3> places = Map.of();
    /** Client: which realm it has refused last, and when. */
    @Nullable
    private Realm refused;
    private long refusedAt;

    public MysticGatewayEntity(BlockPos pos, BlockState state) {
        super(DRBlockEntities.MYSTIC_GATEWAY.get(), pos, state);
    }

    public GatewayState getState() {
        return this.getBlockState().getValue(MysticGateway.STATE);
    }

    public Direction getFacing() {
        return this.getBlockState().getValue(MysticGateway.FACING);
    }

    /** Whether it stands in another world and leads home. */
    public boolean isWayBack() {
        return this.wayBack;
    }

    /** Whether nobody can walk through any more, but one still sees the light fade. */
    public boolean hasJustClosed() {
        return this.closed && this.getState() == GatewayState.WHOLE;
    }

    /** The ground in its middle. */
    public Vec3 getMiddle() {
        return Vec3.atBottomCenterOf(this.worldPosition);
    }

    /** How many ticks ago its state began. */
    public double getAge(float partialTick) {
        return this.level == null ? 0.0D : this.level.getGameTime() - this.since + partialTick;
    }

    @Nullable
    public Realm getRefused() {
        return this.refused;
    }

    /** How many ticks ago it has refused somebody. */
    public double getRefusedAge(float partialTick) {
        return this.level == null ? 0.0D : this.level.getGameTime() - this.refusedAt + partialTick;
    }

    // ---------------------------------------------------------------- what happens to it, on the server

    private void change(GatewayState state) {
        if (this.level != null) {
            this.since = this.level.getGameTime();
            this.closed = this.getState() == GatewayState.OPEN;
            MysticGateway.change(this.level, this.worldPosition, state);
            this.setChanged();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), MysticGateway.UPDATE_CLIENTS);
        }
    }

    private void play(SoundEvent sound, float volume) {
        Vec3 middle = this.getMiddle();
        this.level.playSound(null, middle.x, middle.y + 1.5D, middle.z, sound, SoundSource.BLOCKS, volume, 1.0F);
    }

    /** Somebody has touched the heap with a seed. */
    public void assemble() {
        if (this.getState() == GatewayState.BROKEN) {
            this.expectVisitors();
            this.build();
        }
    }

    private void build() {
        this.welcomesAt = 0L;
        this.lonely = 0;
        this.visited = false;
        this.change(GatewayState.ASSEMBLING);
        this.play(DRSounds.MYSTIC_GATEWAY_ASSEMBLE.get(), 1.5F);
    }

    // ---------------------------------------------------------------- and falls apart again

    /** Somebody comes back through it. If it does not stand any more, it builds itself up before their eyes. */
    void welcome() {
        this.lonely = 0;
        long now = this.level.getGameTime();
        if (this.getState() == GatewayState.BROKEN) {
            this.welcomesAt = now + BEFORE_THE_WELCOME;
        } else if (this.getState() == GatewayState.FALLING) {
            this.welcomesAt = Math.max(now + BEFORE_THE_WELCOME, this.since + GatewayState.FALLING.getTicks() + WAITS);
        }
        this.setChanged();
    }

    /** Whether somebody is so near to its stones, in blocks. */
    public boolean isNear(Entity somebody, double blocks) {
        Vec3 away = somebody.position().subtract(this.getMiddle());
        boolean isAcross = this.getFacing().getAxis() == Direction.Axis.X;
        double x = Math.max(0.0D, Math.abs(away.x) - (isAcross ? HALF_DEEP : HALF_WIDE));
        double z = Math.max(0.0D, Math.abs(away.z) - (isAcross ? HALF_WIDE : HALF_DEEP));
        double y = away.y < 0.0D ? away.y : Math.max(0.0D, away.y - DOOR_HIGH);
        return x * x + y * y + z * z <= blocks * blocks;
    }

    /** Whether somebody may go on looking at its menu. As long as they do it does not fall. */
    public boolean isNear(Entity somebody) {
        return this.isNear(somebody, NEAR);
    }

    /** Nobody has to see to it: as soon as everybody has gone, it falls apart. Only while the door is opening it waits, for whoever has chosen a realm. */
    private void fallWhenLeft(double age) {
        boolean isOpen = this.getState() == GatewayState.OPEN;
        boolean isSomebodyThere = !((ServerLevel) this.level).getPlayers(player -> player.isAlive() && !player.isSpectator() && this.isNear(player, isOpen ? NEAR_THE_OPEN_DOOR : NEAR)).isEmpty();
        if (isSomebodyThere) {
            if (!this.visited) {
                this.visited = true;
                this.setChanged();
            }
            this.lonely = 0;
            return;
        }
        this.lonely++;
        if (this.lonely < (this.visited ? WAITS : WAITS_FOR_THE_FIRST)) {
            return;
        }
        if (isOpen) {
            this.change(GatewayState.WHOLE); // first the light goes out
        } else if (!this.closed || age >= AFTER_THE_LIGHT) {
            this.lonely = 0;
            this.change(GatewayState.FALLING);
            this.play(DRSounds.MYSTIC_GATEWAY_DISASSEMBLE.get(), 1.5F);
        }
    }

    /** Somebody has touched it with a seed. They may go through soon, so the land behind the door is made ready. */
    void expectVisitors() {
        GatewayTravel.prepare(((ServerLevel) this.level).getServer());
    }

    /** Somebody has chosen a realm. What their game says is not believed: they need a seed in their hand and have to stand in front of it. */
    public void choose(ServerPlayer player, Realm realm) {
        boolean isThere = player.isAlive() && !player.isSpectator() && player.level == this.level && player.position().closerThan(this.getMiddle(), REACH);
        if (!isThere || this.wayBack || this.getState() != GatewayState.WHOLE || !YggdrasilSeed.isInHand(player)) {
            return;
        }
        if (realm.isOpen() && GatewayTravel.prepare(player.server)) {
            this.visited = true;
            this.change(GatewayState.OPENING);
            this.play(DRSounds.MYSTIC_GATEWAY_OPEN.get(), 1.5F);
        } else if (realm.isOpen()) {
            this.leadsNowhere();
        } else {
            this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), REFUSES, realm.ordinal());
            this.play(DRSounds.MYSTIC_GATEWAY_REFUSE.get(), 1.0F);
        }
    }

    /** Behind the door is nothing, or no way back. It closes, or does not open at all. */
    private void leadsNowhere() {
        if (this.getState() != GatewayState.WHOLE) {
            this.change(GatewayState.WHOLE);
        }
        this.play(DRSounds.MYSTIC_GATEWAY_REFUSE.get(), 1.0F);
        for (ServerPlayer player : ((ServerLevel) this.level).getPlayers(player -> player.position().closerThan(this.getMiddle(), REACH))) {
            player.displayClientMessage(Component.translatable("block.divinerelics.mystic_gateway.nowhere"), true);
        }
    }

    @Override
    public boolean triggerEvent(int event, int number) {
        if (event != REFUSES || number < 0 || number >= Realm.values().length) {
            return super.triggerEvent(event, number);
        }
        this.refused = Realm.values()[number];
        this.refusedAt = this.level == null ? 0L : this.level.getGameTime();
        return true;
    }

    void tick() {
        if (this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GatewayShow.tick(this));
            return;
        }
        GatewayState state = this.getState();
        double age = this.getAge(0.0F);
        if (state == GatewayState.BROKEN && this.welcomesAt > 0L && this.level.getGameTime() >= this.welcomesAt) {
            this.build();
        } else if (state == GatewayState.ASSEMBLING && age >= state.getTicks()) {
            this.change(GatewayState.WHOLE);
        } else if (state == GatewayState.FALLING && age >= state.getTicks()) {
            this.change(GatewayState.BROKEN);
        } else if (state == GatewayState.WHOLE) {
            this.fallWhenLeft(age);
        } else if (state == GatewayState.OPENING) {
            MinecraftServer server = ((ServerLevel) this.level).getServer();
            if (!GatewayTravel.prepare(server)) {
                this.leadsNowhere();
            } else if (age >= state.getTicks() && GatewayTravel.isReady(server, age)) {
                if (GatewayTravel.hasWayBack(server)) {
                    this.change(GatewayState.OPEN);
                } else {
                    this.leadsNowhere();
                }
            }
        } else if (state == GatewayState.OPEN) {
            this.stayOpen(age);
        }
    }

    private void stayOpen(double age) {
        if (!this.wayBack) {
            MinecraftServer server = ((ServerLevel) this.level).getServer();
            if (!GatewayTravel.prepare(server) || !GatewayTravel.isArrivalReady(server)) {
                return; // the game was started anew meanwhile, and the land is not there yet
            }
            if (!GatewayTravel.hasWayBack(server)) {
                this.leadsNowhere();
                return;
            }
            if (age >= STAYS_OPEN) {
                this.change(GatewayState.WHOLE);
                return;
            }
        }
        this.letThrough();
        if (!this.wayBack) {
            this.fallWhenLeft(age);
        }
    }

    /**
     * Whoever touches the light is on the other side, also if they were in front of the door in the last tick and are behind it now: somebody flies fast, or the messages of their game come several at once. When
     * this is asked, Minecraft has already forgotten where they were, so the gateway remembers it.
     */
    private void letThrough() {
        Vec3 middle = this.getMiddle();
        Map<UUID, Vec3> now = new HashMap<>();
        for (ServerPlayer player : ((ServerLevel) this.level).getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(middle, SEES))) {
            Vec3 before = this.places.getOrDefault(player.getUUID(), player.position());
            now.put(player.getUUID(), player.position());
            if (player.isOnPortalCooldown() || !this.touchesTheLight(player, before)) {
                continue;
            }
            now.remove(player.getUUID()); // where they are from now on has nothing to do with this place
            if (this.wayBack) {
                GatewayTravel.leave(player);
            } else {
                GatewayTravel.enter(player, this);
            }
        }
        this.places = now;
    }

    /** The feet of the player go through a box that is larger than the door by the size of their body. */
    private boolean touchesTheLight(ServerPlayer player, Vec3 before) {
        Vec3 middle = this.getMiddle();
        boolean isAcross = this.getFacing().getAxis() == Direction.Axis.X;
        double body = player.getBbWidth() / 2.0D;
        double x = body + (isAcross ? DOOR_DEEP : DOOR_WIDE);
        double z = body + (isAcross ? DOOR_WIDE : DOOR_DEEP);
        AABB door = new AABB(middle.x - x, middle.y - player.getBbHeight(), middle.z - z, middle.x + x, middle.y + DOOR_HIGH, middle.z + z);
        return door.contains(player.position()) || door.clip(before, player.position()).isPresent();
    }

    // ---------------------------------------------------------------- saving, and what the clients know

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Since", this.since);
        tag.putBoolean("WayBack", this.wayBack);
        tag.putBoolean("Closed", this.closed);
        tag.putBoolean("Visited", this.visited);
        tag.putLong("WelcomesAt", this.welcomesAt);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        this.since = tag.getLong("Since");
        this.wayBack = tag.getBoolean("WayBack");
        this.closed = tag.getBoolean("Closed");
        this.visited = tag.getBoolean("Visited");
        this.welcomesAt = tag.getLong("WelcomesAt");
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---------------------------------------------------------------- animation

    /** Its stones lie and fly farther away than one block. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(4.0D);
    }

    private <E extends IAnimatable> PlayState animate(AnimationEvent<E> event) {
        GatewayState state = this.getState();
        boolean isMoving = state == GatewayState.ASSEMBLING || state == GatewayState.FALLING && this.getAge(event.getPartialTick()) < FALL_MOVES;
        if (isMoving && event.getController() instanceof SyncedAnimationController<?> controller) {
            boolean falls = state == GatewayState.FALLING;
            controller.playSynced("animation.mystic_gateway." + (falls ? "fall_apart" : "assemble"), (int) this.since, Math.min(this.getAge(event.getPartialTick()), state.getTicks() - 0.1D));
        } else {
            event.getController().setAnimation(new AnimationBuilder().addAnimation("animation.mystic_gateway." + (state.stands() ? "whole" : "broken"), ILoopType.EDefaultLoopTypes.LOOP));
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new SyncedAnimationController<>(this, "controller", 0, this::animate));
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
