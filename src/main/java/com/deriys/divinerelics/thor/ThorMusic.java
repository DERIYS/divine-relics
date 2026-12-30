package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.capabilities.thor.FightsThor;
import com.deriys.divinerelics.capabilities.thor.FightsThorProvider;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.ThorPlayMusicS2CPacket;
import com.deriys.divinerelics.core.networking.packets.ThorStopMusicS2CPacket;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.deriys.divinerelics.entities.entity.ThrownMjolnir.*;

/**
 * The music of a fight with Thor. It begins with his arrival for everybody around. Whoever comes later or comes back hears its loop, and so does everybody whose music has come to its end.
 * Every player remembers which Thors they are fighting (see {@link FightsThor}).
 */
public final class ThorMusic {
    /** How long the two recordings are, in ticks: the one that begins with his arrival, and the loop, which fits onto the end of both. */
    static final int WHOLE = 10147;
    static final int LOOP = 9065;
    /** Whoever comes back to life farther away than this (squared) is out of the fight and does not hear the music any more. */
    private static final double FAR_AWAY = 70000.0D;
    /** So many blocks around him Minecraft tells everybody that a music disc begins. */
    private static final double HEARD = 64.0D;
    private static final String DEATH_POSITION = "DRdeathPosition";

    private final ThorEntity thor;
    /** Who is to hear the loop as soon as he has arrived. */
    private List<UUID> waiting = new ArrayList<>();
    /** Who has been in this fight. */
    private List<UUID> fighters = new ArrayList<>();
    /** How old he is when their music comes to its end. */
    private final Map<UUID, Integer> endsAt = new HashMap<>();

    public ThorMusic(ThorEntity thor) {
        this.thor = thor;
    }

    /** He is being summoned: the music starts for everybody around him. */
    public void begin() {
        BlockPos place = this.thor.getOnPos();
        for (Player player : this.thor.level.players()) {
            if (place.distToLowCornerSqr(player.getX(), player.getY(), player.getZ()) < HEARD * HEARD) {
                this.hears(player, WHOLE);
            }
        }
        this.thor.level.levelEvent(null, LevelEvent.SOUND_PLAY_RECORDING, place, Item.getId(DRItems.THOR_FIGHT_MUSIC_DISC.get()));
    }

    /** Every tick on the server, once he has arrived. */
    public void tick() {
        this.endsAt.forEach((uuid, end) -> {
            if (this.thor.tickCount >= end && !this.waiting.contains(uuid)) {
                this.waiting.add(uuid);
            }
        });
        for (UUID uuid : List.copyOf(this.waiting)) {
            if (this.find(uuid) instanceof ServerPlayer player) {
                stop(player);
                BlockPos place = this.thor.getOnPos();
                DRMessages.sendToPlayer(new ThorPlayMusicS2CPacket(DRSounds.THOR_FIGHT_MUSIC_LOOP.get().getLocation(), place.getX(), place.getY(), place.getZ()), player);
                this.hears(player, LOOP);
                this.waiting.remove(uuid);
            }
        }
    }

    /** A player comes near enough to see him. */
    public void seenBy(ServerPlayer player) {
        UUID uuid = player.getUUID();
        if (this.waiting.contains(uuid)) {
            return;
        }
        if (!this.fighters.contains(uuid)) { // sees him for the first time
            this.waiting.add(uuid);
            return;
        }
        // Somebody who has fought him before, and then logged out or came back to life far away.
        player.getCapability(FightsThorProvider.FIGHTS_THOR).ifPresent(fightsThor -> {
            if (fightsThor.hasLeft(this.thor.getStringUUID())) {
                this.waiting.add(uuid);
            }
        });
    }

    /** He is beaten: the music stops, and nobody is fighting him any more. */
    public void end() {
        for (UUID uuid : this.fighters) {
            if (this.find(uuid) instanceof ServerPlayer player) {
                player.getCapability(FightsThorProvider.FIGHTS_THOR).ifPresent(fightsThor -> fightsThor.removeThor(this.thor.getStringUUID()));
                stop(player);
            }
        }
    }

    /** From now on this player hears a recording that lasts for so many ticks. Nothing may start another one before its end. */
    private void hears(Player player, int ticks) {
        player.getCapability(FightsThorProvider.FIGHTS_THOR).ifPresent(fightsThor -> fightsThor.addThor(this.thor.getStringUUID()));
        if (!this.fighters.contains(player.getUUID())) { // the arrival begins again when the world is loaded in the middle of it
            this.fighters.add(player.getUUID());
        }
        this.endsAt.put(player.getUUID(), this.thor.tickCount + ticks);
    }

    @Nullable
    private Entity find(UUID uuid) {
        return ((ServerLevel) this.thor.level).getEntity(uuid);
    }

    private static void stop(ServerPlayer player) {
        DRMessages.sendToPlayer(new ThorStopMusicS2CPacket(DRSounds.THOR_FIGHT_MUSIC.get().getLocation(), SoundSource.RECORDS), player);
        DRMessages.sendToPlayer(new ThorStopMusicS2CPacket(DRSounds.THOR_FIGHT_MUSIC_LOOP.get().getLocation(), SoundSource.RECORDS), player);
    }

    // ---------------------------------------------------------------- players who leave the fight

    /** The player's game does not play the music any more, so it has to start again when they come back to him. */
    public static void leave(Player player) {
        player.getCapability(FightsThorProvider.FIGHTS_THOR).ifPresent(FightsThor::leaveAll);
    }

    public static void rememberDeath(Player player) {
        CompoundTag place = new CompoundTag();
        place.putDouble("x", player.getX());
        place.putDouble("y", player.getY());
        place.putDouble("z", player.getZ());
        player.getPersistentData().put(DEATH_POSITION, place);
    }

    /** After a death: whoever comes back to life far away leaves the fight. */
    public static void afterRespawn(Player dead, ServerPlayer player) {
        if (!dead.getPersistentData().contains(DEATH_POSITION, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag place = dead.getPersistentData().getCompound(DEATH_POSITION);
        BlockPos deathPos = new BlockPos(place.getDouble("x"), place.getDouble("y"), place.getDouble("z"));
        Objects.requireNonNull(player.getServer()).execute(() -> { // a moment later, when the new player is in their place
            if (player.position().distanceToSqr(deathPos.getX(), deathPos.getY(), deathPos.getZ()) > FAR_AWAY) {
                stop(player);
                leave(player);
            }
        });
    }

    // ---------------------------------------------------------------- saving

    public void save(CompoundTag tag) {
        tag.put("NeedMusicReplay", toTag(this.waiting));
        tag.put("initialPlayersNearby", toTag(this.fighters));
        CompoundTag ends = new CompoundTag();
        this.endsAt.forEach((uuid, end) -> ends.putInt(uuid.toString(), end));
        tag.put("MusicEnds", ends);
    }

    public void load(CompoundTag tag) {
        this.waiting = fromTag(tag.getList("NeedMusicReplay", Tag.TAG_STRING));
        this.fighters = fromTag(tag.getList("initialPlayersNearby", Tag.TAG_STRING));
        CompoundTag ends = tag.getCompound("MusicEnds");
        for (UUID uuid : this.fighters) { // the last one is for a world from an older version
            this.endsAt.put(uuid, ends.contains(uuid.toString()) ? ends.getInt(uuid.toString()) : this.thor.tickCount + WHOLE);
        }
    }

    private static ListTag toTag(List<UUID> players) {
        ListTag list = new ListTag();
        players.forEach(uuid -> list.add(StringTag.valueOf(uuid.toString())));
        return list;
    }

    private static List<UUID> fromTag(ListTag list) {
        List<UUID> players = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            players.add(UUID.fromString(list.getString(i)));
        }
        return players;
    }
}
