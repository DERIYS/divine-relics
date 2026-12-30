package com.deriys.divinerelics.runic;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * Something about a runic attack that only the server knows: whom it hit, and where things come down. The clients show it.
 *
 * @param target whom it is about, -1 for nobody
 * @param place  where it happens
 * @param way    where it goes; what that means depends on the kind
 * @param number a number more, for example which one of many it is
 */
public record RunicEvent(Kind kind, int target, Vec3 place, Vec3 way, int number) {
    /** No target. In the packet also no player, when something else than an attack of theirs has done it. */
    public static final int NOBODY = -1;

    public enum Kind {
        /** Somebody can not move for a number of ticks. */
        FROZEN,
        /** Whom the beam of ice meets from now on, or nobody. Clients know neither teammates nor whether players may hurt each other. */
        BEAM_MEETS,
        BEAM_HITS, BEAM_BLAST, CRESCENT_HITS,
        /** Spikes of ice grow around a place: way is where the player looks, number the seed; the second time they are more and larger. */
        ICE_GROWS, MORE_ICE_GROWS,
        /** One of them explodes. */
        SPIKE_BURSTS,
        ANVIL_HITS, ANVIL_WAVE_HITS, STORM_HITS, GUST_HITS,
        LUNGE_HITS, STAB_HITS, LAST_THRUST_HITS,
        /** Where spears will fall: at somebody, or at a place. */
        AREA, AREA_STAYS,
        /** A spear is on its way down. Number 1: it stays standing. */
        SPEAR_FALLS, SPEAR_HITS,
        WHIRLWIND, WHIRLWIND_IS_AT, WHIRL_HITS,
        CYCLONE_HITS,
        /** From place to way. */
        FLARE_FLIES, FLARE_BITES, FLARE_BURSTS,
        /** A burning piece flies from place to way and arrives after so many ticks. */
        PIECE_FLIES,
        /** A stone comes out of the ground: way is how high it rises, how large it is and how long it waits. */
        STONE_RISES,
        /** It falls to a place. */
        STONE_FALLS,
        /** The blades hit somebody when they are torn out of the ground. */
        BLADES_TEAR,
        /** Lightning out of the sky strikes somebody, or a place on the ground. Number: how hard, in percent. */
        BOLT_HITS, BOLT_STRIKES,
        /** A shockwave runs on from a place, see RiftOfThrudheim.Front. */
        RIFT_RUNS, RIFT_HITS,
        /** The hammer flies on to somebody, or to a place in the air. Number: with which of its blows it arrives there. */
        HUNT_FLIES, HUNT_HITS,
        /** Where the hammer will fall out of the sky, and the moment from which on that does not change any more. */
        STAR_AREA, STAR_FALLS, STAR_HITS,
        CLAP_HITS, CLAP_ECHOES,
        EYE_HITS
    }

    public static RunicEvent read(FriendlyByteBuf buf) {
        return new RunicEvent(buf.readEnum(Kind.class), buf.readVarInt() - 1, new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(this.kind);
        buf.writeVarInt(this.target + 1);
        for (Vec3 v : new Vec3[]{this.place, this.way}) {
            buf.writeDouble(v.x);
            buf.writeDouble(v.y);
            buf.writeDouble(v.z);
        }
        buf.writeVarInt(this.number);
    }
}
