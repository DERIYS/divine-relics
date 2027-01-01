package com.deriys.divinerelics.gateway;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.capabilities.ThrownWeapons;
import com.deriys.divinerelics.capabilities.leviathan.LeviathanBindingProvider;
import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBindingProvider;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.peaks.PeaksLand;
import com.deriys.divinerelics.peaks.ValkyriePeaks;
import com.deriys.divinerelics.recall.ReturningWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** The way through a Mystic Gateway to {@link ValkyriePeaks Sigrun's world}, and back to the gateway through which each of them has come. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class GatewayTravel {
    /** The land behind the door is kept for so many ticks after somebody has asked for it. */
    private static final TicketType<ChunkPos> BEHIND_THE_DOOR = TicketType.create("divinerelics_gateway", Comparator.comparingLong(ChunkPos::toLong), 600);
    /** All of it, in chunks around the court: from the way one sees the farthest peaks. */
    private static final ChunkPos COURT = new ChunkPos(0, 0);
    private static final int ALL = 13;
    private static final int NEEDED = 11;
    /** If the computer is too slow for that, the door does not wait longer than so many ticks for more than what lies around the arrival. */
    private static final int PATIENCE = 800;
    private static final int AROUND_THE_ARRIVAL = 3;
    /** Around the gateway itself. */
    private static final int STILL_HERE = 2;
    private static final String CAME_FROM = "divinerelics_came_from";
    /** Beside each other, or they would all stand in one place. */
    private static final double SIDEWAYS = 1.4D;
    /** So many ticks lie between two looks for the way back. */
    private static final int BETWEEN_LOOKS = 20;
    /** Where one may stand who comes back: so far in front of the gateway, or behind it. All of that lies within so many blocks. */
    private static final int AROUND = 4;
    private static final double[] BEFORE = {1.8D, 2.6D, -1.8D, -2.6D, 1.2D};

    private GatewayTravel() {
    }

    // ---------------------------------------------------------------- before the door opens

    /** Has the land behind the door loaded, in the background. It begins as soon as somebody touches a gateway with the seed. @return whether there is any */
    static boolean prepare(MinecraftServer server) {
        ServerLevel peaks = server.getLevel(ValkyriePeaks.WORLD);
        if (peaks == null || !PeaksLand.isThere(server)) {
            return false;
        }
        peaks.getChunkSource().addRegionTicket(BEHIND_THE_DOOR, COURT, ALL, COURT);
        return true;
    }

    /** Whether the door may open. @param waited for so many ticks already */
    static boolean isReady(MinecraftServer server, double waited) {
        return waited > PATIENCE ? isArrivalReady(server) : isLoaded(server, COURT, NEEDED);
    }

    /** Whether one may step through: there is ground on the other side. */
    static boolean isArrivalReady(MinecraftServer server) {
        return isLoaded(server, new ChunkPos(new BlockPos(ValkyriePeaks.ARRIVAL)), AROUND_THE_ARRIVAL);
    }

    private static boolean isLoaded(MinecraftServer server, ChunkPos middle, int around) {
        ServerLevel peaks = server.getLevel(ValkyriePeaks.WORLD);
        return peaks != null && ChunkPos.rangeClosed(middle, around).allMatch(chunk -> peaks.getChunkSource().getChunkNow(chunk.x, chunk.z) != null);
    }

    /** Whether one could come back from there. Without the land one would step into nothing, and somebody in creative mode may have broken the gateway there. One only knows when the arrival is loaded. */
    static boolean hasWayBack(MinecraftServer server) {
        ServerLevel peaks = server.getLevel(ValkyriePeaks.WORLD);
        return peaks != null && hasWayBack(peaks);
    }

    private static boolean hasWayBack(ServerLevel peaks) {
        return peaks.getBlockEntity(ValkyriePeaks.WAY_BACK) instanceof MysticGatewayEntity gateway && gateway.isWayBack();
    }

    /** Whoever is there and finds no way back any more is brought home. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % BETWEEN_LOOKS == 0 && player.isAlive() && !player.isSpectator()
                && ValkyriePeaks.isProtected(player.level, player) && player.level.isLoaded(ValkyriePeaks.WAY_BACK) && !hasWayBack(player.getLevel())) {
            player.displayClientMessage(Component.translatable("block.divinerelics.mystic_gateway.lost"), true);
            leave(player);
        }
    }

    // ---------------------------------------------------------------- there

    static void enter(ServerPlayer player, MysticGatewayEntity gateway) {
        ServerLevel peaks = player.server.getLevel(ValkyriePeaks.WORLD);
        if (peaks != null && hasWayBack(peaks)) {
            CompoundTag from = new CompoundTag();
            from.putString("World", player.level.dimension().location().toString());
            from.put("Place", NbtUtils.writeBlockPos(gateway.getBlockPos()));
            remembered(player).put(CAME_FROM, from);
            gateway.isGoneThrough();
            ChunkPos here = new ChunkPos(gateway.getBlockPos());
            player.getLevel().getChunkSource().addRegionTicket(BEHIND_THE_DOOR, here, STILL_HERE, here); // or it would stand still half-way when nobody is left
            Vec3 place = ValkyriePeaks.ARRIVAL.add((player.getRandom().nextDouble() * 2.0D - 1.0D) * SIDEWAYS, 0.0D, 0.0D);
            go(player, peaks, place, ValkyriePeaks.TO_THE_COURT);
        }
    }

    // ---------------------------------------------------------------- and back

    static void leave(ServerPlayer player) {
        CompoundTag from = remembered(player).getCompound(CAME_FROM);
        ResourceLocation name = ResourceLocation.tryParse(from.getString("World"));
        ServerLevel level = name == null || !from.contains("Place", Tag.TAG_COMPOUND) ? null : player.server.getLevel(ResourceKey.create(Registry.DIMENSION_REGISTRY, name));
        if (level != null) {
            BlockPos place = NbtUtils.readBlockPos(from.getCompound("Place"));
            BlockState gateway = level.getBlockState(place);
            if (gateway.getBlock() instanceof MysticGateway) {
                Direction facing = gateway.getValue(MysticGateway.FACING);
                Vec3 free = before(player, level, Vec3.atBottomCenterOf(place), facing);
                if (free != null) {
                    float yaw = facing.toYRot();
                    if (!gateway.getValue(MysticGateway.STATE).stands()) { // they look at it while it builds itself up
                        Vec3 look = Vec3.atBottomCenterOf(place).subtract(free);
                        yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                    }
                    if (level.getBlockEntity(place) instanceof MysticGatewayEntity home) {
                        home.welcome();
                    }
                    go(player, level, free, yaw);
                    return;
                }
            }
        }
        goHome(player);
    }

    /** A free place in front of the gateway through which they have come, or {@code null} if everything around it is built up. */
    @Nullable
    private static Vec3 before(ServerPlayer player, ServerLevel level, Vec3 gateway, Direction facing) {
        Vec3 ahead = Vec3.atLowerCornerOf(facing.getNormal());
        BlockPos middle = new BlockPos(gateway);
        ChunkPos.rangeClosed(new ChunkPos(middle.offset(-AROUND, 0, -AROUND)), new ChunkPos(middle.offset(AROUND, 0, AROUND))).forEach(chunk -> level.getChunk(chunk.x, chunk.z)); // what is not loaded counts as free
        for (double far : BEFORE) {
            Vec3 place = gateway.add(ahead.scale(far));
            for (double high : new double[]{0.0D, 1.0D, -1.0D}) {
                Vec3 there = place.add(0.0D, high, 0.0D);
                boolean isFree = level.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(there));
                boolean hasGround = !level.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(there.add(0.0D, -1.0D, 0.0D)));
                if (isFree && hasGround) {
                    return there;
                }
            }
        }
        return null;
    }

    /** Their gateway is gone: to their bed, or to where the world begins. */
    private static void goHome(ServerPlayer player) {
        BlockPos bed = player.getRespawnPosition();
        ServerLevel level = player.server.getLevel(player.getRespawnDimension());
        if (bed != null && level != null && level.dimension() != ValkyriePeaks.WORLD) {
            Vec3 place = Player.findRespawnPositionAndUseSpawnBlock(level, bed, player.getRespawnAngle(), player.isRespawnForced(), true).orElse(null);
            if (place != null) {
                go(player, level, place, player.getRespawnAngle());
                return;
            }
        }
        ServerLevel overworld = player.server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        overworld.getChunkAt(spawn); // or it does not know yet how high the ground is
        go(player, overworld, Vec3.atBottomCenterOf(overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn)), overworld.getSharedSpawnAngle());
    }

    // ---------------------------------------------------------------- the step through the light

    private static void go(ServerPlayer player, ServerLevel level, Vec3 place, float yaw) {
        takeAlong(player);
        player.stopRiding();
        sound(player);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.setPortalCooldown();
        player.teleportTo(level, place.x, place.y, place.z, yaw, 0.0F);
        // In a new world the player's own game begins with nothing. Minecraft tells it this for its own portals, but not here.
        player.connection.send(new ClientboundPlayerAbilitiesPacket(player.getAbilities()));
        for (MobEffectInstance effect : player.getActiveEffects()) {
            player.connection.send(new ClientboundUpdateMobEffectPacket(player.getId(), effect));
        }
        sound(player);
    }

    private static void sound(ServerPlayer player) {
        player.level.playSound(null, player.getX(), player.getY() + 1.0D, player.getZ(), DRSounds.MYSTIC_GATEWAY_PASS.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Hammer and axe can only be called in the world in which they are, so whoever has thrown one takes it along. */
    private static void takeAlong(ServerPlayer player) {
        player.getCapability(MjolnirBindingProvider.MJOLNIR_BINDING).ifPresent(thrown -> takeAlong(player, thrown));
        player.getCapability(LeviathanBindingProvider.LEVIATHAN_BINDING).ifPresent(thrown -> takeAlong(player, thrown));
    }

    private static void takeAlong(ServerPlayer player, ThrownWeapons thrown) {
        for (String id : List.copyOf(thrown.getAll())) {
            if (player.getLevel().getEntity(UUID.fromString(id)) instanceof ReturningWeapon weapon && weapon.getOwner() == player) {
                weapon.goAlong(player);
            }
        }
    }

    private static CompoundTag remembered(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }
}
