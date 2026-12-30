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
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static com.deriys.divinerelics.entities.entity.ThrownMjolnir.*;

/**
 * The music of a fight with Thor. It begins with his arrival for everybody around, and goes on in a loop for whoever comes later or comes
 * back. Every player remembers which Thors they are fighting (see {@link FightsThor}).
 */
public final class ThorMusic {
    /** How long the beginning plays, in ticks. The loop fits onto its end. */
    private static final int BEGINNING = 549;
    /** Whoever comes back to life farther away than this (squared) is out of the fight and does not hear the music any more. */
    private static final double FAR_AWAY = 70000.0D;
    /** So many blocks around him everybody hears his fight begin. */
    private static final double HEARD = 50.0D;
    private static final String DEATH_POSITION = "DRdeathPosition";

    private final ThorEntity thor;
    /** Who is to hear the loop as soon as the beginning is over. */
    private List<UUID> waiting = new ArrayList<>();
    /** Who has been in this fight. */
    private List<UUID> fighters = new ArrayList<>();

    public ThorMusic(ThorEntity thor) {
        this.thor = thor;
    }

    /** He is being summoned: the music starts for everybody around him. */
    public void begin() {
        AABB around = new AABB(this.thor.getX() - HEARD, this.thor.getY() - HEARD, this.thor.getZ() - HEARD, this.thor.getX() + HEARD, this.thor.getY() + HEARD, this.thor.getZ() + HEARD);
        for (Player player : this.thor.level.getEntitiesOfClass(Player.class, around)) {
            this.addFighter(player);
        }
        this.thor.level.levelEvent(null, 1010, this.thor.getOnPos(), Item.getId(DRItems.THOR_FIGHT_MUSIC_DISC.get()));
    }

    /** Every tick on the server, once he has arrived. */
    public void tick() {
        if (this.thor.tickCount < BEGINNING || this.waiting.isEmpty()) {
            return;
        }
        for (UUID uuid : List.copyOf(this.waiting)) {
            if (this.find(uuid) instanceof ServerPlayer player) {
                stop(player);
                BlockPos place = this.thor.getOnPos();
                DRMessages.sendToPlayer(new ThorPlayMusicS2CPacket(DRSounds.THOR_FIGHT_MUSIC_LOOP.get().getLocation(), place.getX(), place.getY(), place.getZ()), player);
                this.addFighter(player);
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
            if (fightsThor.hasLoggedOut() && fightsThor.getThorList().contains(this.thor.getStringUUID())) {
                this.waiting.add(uuid);
                fightsThor.setHasLoggedOut(false);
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

    private void addFighter(Player player) {
        if (this.fighters.contains(player.getUUID())) {
            return; // the arrival restarts when the world is reloaded during it, which listed the same players again
        }
        player.getCapability(FightsThorProvider.FIGHTS_THOR).ifPresent(fightsThor -> fightsThor.addThor(this.thor.getStringUUID()));
        this.fighters.add(player.getUUID());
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
        player.getCapability(FightsThorProvider.FIGHTS_THOR).ifPresent(fightsThor -> {
            if (!fightsThor.getThorList().isEmpty()) {
                fightsThor.setHasLoggedOut(true);
            }
        });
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
    }

    public void load(CompoundTag tag) {
        this.waiting = fromTag(tag.getList("NeedMusicReplay", Tag.TAG_STRING));
        this.fighters = fromTag(tag.getList("initialPlayersNearby", Tag.TAG_STRING));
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
