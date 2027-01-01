package com.deriys.divinerelics.progression;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Who has fought a boss lately: whoever has struck it or was struck at by it. It counts game time, and is saved with the boss. */
public final class Fighters {
    /** Whoever has not been in the fight for so many ticks has nothing to do with its end any more. */
    static final int FORGETS = 2400;

    private static final String ENDED = "Ended";

    private final Map<UUID, Long> last = new HashMap<>();
    /** When the fight was over. From then on no time passes for who belongs to it. */
    @Nullable
    private Long ended;

    public void fights(UUID player, long now) {
        this.last.put(player, now);
    }

    /** The fight is over, but what it brings comes only later. */
    public void ends(long now) {
        this.ended = now;
    }

    public List<UUID> lately(long time) {
        long now = this.ended == null ? time : this.ended;
        return this.last.entrySet().stream().filter(one -> now - one.getValue() <= FORGETS).map(Map.Entry::getKey).sorted().toList();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        this.last.forEach((player, when) -> tag.putLong(player.toString(), when));
        if (this.ended != null) {
            tag.putLong(ENDED, this.ended);
        }
        return tag;
    }

    public void load(CompoundTag tag) {
        this.last.clear();
        this.ended = tag.contains(ENDED) ? tag.getLong(ENDED) : null;
        for (String player : tag.getAllKeys()) {
            try {
                this.last.put(UUID.fromString(player), tag.getLong(player));
            } catch (IllegalArgumentException notAPlayer) {
                // somebody has changed the file by hand
            }
        }
    }
}
