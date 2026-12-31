package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.ThorPlayMusicS2CPacket;
import com.deriys.divinerelics.core.networking.packets.ThorStopMusicS2CPacket;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The music of a fight with Thor. It begins with his arrival for everybody around. Whoever sees him and hears no such music hears its loop: because they came later, came back, or heard
 * theirs to its end.
 */
public final class ThorMusic {
    /** How long the two recordings are, in ticks: the one that begins with his arrival, and the loop, which fits onto the end of both. */
    static final int WHOLE = 10147;
    static final int LOOP = 9065;
    /** Whoever comes back to life farther away than this (squared) is out of the fight and does not hear the music any more. */
    private static final double FAR_AWAY = 70000.0D;
    /** So many blocks around him his arrival is heard, as far as a jukebox. */
    private static final double HEARD = 64.0D;
    private static final String DEATH_POSITION = "DRdeathPosition";

    /** What every player's game plays at the moment. This is never saved, because whoever joins a world hears nothing yet. */
    private static final Map<UUID, Recording> PLAYING = new HashMap<>();

    private final ThorEntity thor;
    /** Who is near enough to see him. */
    private final Set<ServerPlayer> seeHim = new HashSet<>();

    public ThorMusic(ThorEntity thor) {
        this.thor = thor;
    }

    /** He is being summoned: the music starts for everybody around him. */
    public void begin() {
        BlockPos place = this.thor.getOnPos();
        for (ServerPlayer player : ((ServerLevel) this.thor.level).players()) {
            Recording playing = this.playingFor(player);
            boolean ofAnotherThor = playing != null && !playing.thor.equals(this.thor.getUUID());
            if (!ofAnotherThor && place.distToLowCornerSqr(player.getX(), player.getY(), player.getZ()) < HEARD * HEARD) {
                stop(player); // his arrival begins again when the world is loaded in the middle of it
                player.connection.send(new ClientboundLevelEventPacket(LevelEvent.SOUND_PLAY_RECORDING, place, Item.getId(DRItems.THOR_FIGHT_MUSIC_DISC.get()), false));
                this.plays(player, WHOLE);
            }
        }
    }

    /** Every tick on the server, from his landing until he is beaten. */
    public void tick() {
        for (ServerPlayer player : this.seeHim) {
            if (this.playingFor(player) == null) {
                stop(player);
                BlockPos place = this.thor.getOnPos();
                DRMessages.sendToPlayer(new ThorPlayMusicS2CPacket(DRSounds.THOR_FIGHT_MUSIC_LOOP.get().getLocation(), place.getX(), place.getY(), place.getZ()), player);
                this.plays(player, LOOP);
            }
        }
    }

    public void seenBy(ServerPlayer player) {
        this.seeHim.add(player);
    }

    public void unseenBy(ServerPlayer player) {
        this.seeHim.remove(player);
    }

    /**
     * He is beaten: his music stops for everybody, also for those who are far away or have just died. Whoever sees him may still hear the music of another Thor they ran away from; that stops
     * as well, and if the other one is near he starts it again.
     */
    public void end() {
        for (ServerPlayer player : Objects.requireNonNull(this.thor.getServer()).getPlayerList().getPlayers()) {
            Recording playing = PLAYING.get(player.getUUID());
            if (this.seeHim.contains(player) || playing != null && playing.thor.equals(this.thor.getUUID())) {
                stop(player);
                PLAYING.remove(player.getUUID());
            }
        }
    }

    private void plays(ServerPlayer player, int ticks) {
        PLAYING.put(player.getUUID(), new Recording(this.thor.getUUID(), this.thor.level.getGameTime() + ticks));
    }

    /** The music of a fight with Thor that this player hears now, his or another one's. */
    @Nullable
    private Recording playingFor(ServerPlayer player) {
        Recording playing = PLAYING.get(player.getUUID());
        return playing == null || this.thor.level.getGameTime() >= playing.end ? null : playing;
    }

    private static void stop(ServerPlayer player) {
        DRMessages.sendToPlayer(new ThorStopMusicS2CPacket(DRSounds.THOR_FIGHT_MUSIC.get().getLocation(), SoundSource.RECORDS), player);
        DRMessages.sendToPlayer(new ThorStopMusicS2CPacket(DRSounds.THOR_FIGHT_MUSIC_LOOP.get().getLocation(), SoundSource.RECORDS), player);
    }

    // ---------------------------------------------------------------- players who leave the fight

    /** The player's game has fallen silent, as it does in a new world and in another dimension: the music has to start again when they come to him. */
    public static void fallsSilent(Player player) {
        PLAYING.remove(player.getUUID());
    }

    public static void rememberDeath(Player player) {
        CompoundTag place = new CompoundTag();
        place.putDouble("x", player.getX());
        place.putDouble("y", player.getY());
        place.putDouble("z", player.getZ());
        player.getPersistentData().put(DEATH_POSITION, place);
    }

    /** After a death: whoever comes back to life far away or in another dimension leaves the fight. */
    public static void afterRespawn(Player dead, ServerPlayer player) {
        if (!dead.getPersistentData().contains(DEATH_POSITION, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag place = dead.getPersistentData().getCompound(DEATH_POSITION);
        BlockPos deathPos = new BlockPos(place.getDouble("x"), place.getDouble("y"), place.getDouble("z"));
        Objects.requireNonNull(player.getServer()).execute(() -> { // a moment later, when the new player is in their place
            if (player.level != dead.level || player.position().distanceToSqr(deathPos.getX(), deathPos.getY(), deathPos.getZ()) > FAR_AWAY) {
                stop(player);
                fallsSilent(player);
            }
        });
    }

    /** The music of the fight with this Thor, until the world is so many ticks old. */
    private record Recording(UUID thor, long end) {
    }
}
