package com.deriys.divinerelics.sound;

import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * What happens to the relics, one sound for each event. The recordings are put into {@code assets/divinerelics/sounds} and are called like the event: {@code mjolnir_fly_loop.ogg}
 * for a loop or a whole movement, {@code mjolnir_hit_wall_1.ogg}, {@code _2} and so on for something of which there are several. As long as none of them is there, what
 * {@code sounds.json} names first stands in for them, or nothing is heard. The older events are in {@link DRSounds}.
 */
public enum RelicSound implements Supplier<SoundEvent> {
    MJOLNIR_READY_START, MJOLNIR_READY_LOOP, MJOLNIR_CALL, MJOLNIR_CATCH, MJOLNIR_MELEE,
    MJOLNIR_FLY_LOOP, MJOLNIR_PASS, MJOLNIR_HIT_WALL(250), MJOLNIR_HIT_CEILING(250), MJOLNIR_BOLTS(250), MJOLNIR_BREAK(250),
    MJOLNIR_TUMBLE_LOOP, MJOLNIR_TOP, MJOLNIR_FALL_LOOP, MJOLNIR_LAND(250), MJOLNIR_LOOSE(250), MJOLNIR_BACK_LOOP, MJOLNIR_BACK_END,
    MJOLNIR_PULL_START, MJOLNIR_PULL_LOOP, MJOLNIR_PULL_BREAK, MJOLNIR_EDGE, MJOLNIR_SAIL_LOOP, MJOLNIR_DIVE_START, MJOLNIR_DIVE_LOOP, MJOLNIR_DIVE_HIT, MJOLNIR_LAND_SOFT,

    LEVIATHAN_READY_START, LEVIATHAN_READY_LOOP, LEVIATHAN_CALL, LEVIATHAN_FLY_LOOP, LEVIATHAN_HIT_ENEMY(250), LEVIATHAN_OFF, LEVIATHAN_FREEZE(250), LEVIATHAN_TUMBLE_LOOP,
    LEVIATHAN_HIT_WALL(250), LEVIATHAN_HIT_CEILING(250), LEVIATHAN_HIT_WOOD(250), LEVIATHAN_LOOSE(250), LEVIATHAN_BACK_LOOP, LEVIATHAN_BREAK(250), LEVIATHAN_HIT_BACK(250), LEVIATHAN_BACK_END,
    /** The charged throw. */
    LEVIATHAN_FROST_READY, LEVIATHAN_FROST_READY_LOOP, LEVIATHAN_FROST_HIT, LEVIATHAN_FROST_GROW, LEVIATHAN_FROST_FROZEN_LOOP, LEVIATHAN_FROST_STRUCK, LEVIATHAN_FROST_BREAK,
    LEVIATHAN_FROST_SHATTER, LEVIATHAN_FROST_MELT, LEVIATHAN_FROST_LEGS, LEVIATHAN_FROST_LEGS_BREAK,

    DRAUPNIR_SPEAR_STAB, DRAUPNIR_SPEAR_READY_START, DRAUPNIR_SPEAR_READY_LOOP, DRAUPNIR_SPEAR_REGEN, DRAUPNIR_SPEAR_FLY_LOOP, DRAUPNIR_SPEAR_HIT_ENEMY, DRAUPNIR_SPEAR_HIT_WALL(32),
    DRAUPNIR_SPEAR_HIT_CEILING(32), DRAUPNIR_SPEAR_HIT_WOOD(32), DRAUPNIR_SPEAR_PLANTED, DRAUPNIR_SPEAR_SHORT, DRAUPNIR_SPEAR_HUM_LOOP, DRAUPNIR_SPEAR_EXPLODE_ENEMY, DRAUPNIR_SPEAR_EXPLODE_LAST,

    GUARDIAN_SHIELD_CLOSE, GUARDIAN_SHIELD_BLOCK, GUARDIAN_SHIELD_KNOCKED_DOWN, GUARDIAN_SHIELD_FALL_LOOP, GUARDIAN_SHIELD_LAND,
    HEIMDALL_GAUNTLET_SWITCH_ON, HEIMDALL_GAUNTLET_LOOP, HEIMDALL_GAUNTLET_DODGE, HEIMDALL_GAUNTLET_DODGE_ARROW, HEIMDALL_GAUNTLET_ENDS, HEIMDALL_GAUNTLET_READY,
    MOTOSIGNIR_READY,

    /** The first of the five cuts, or all but the last one, as long as the others have no recording. */
    BLADES_CUT, BLADES_CUT_SECOND, BLADES_CUT_THIRD, BLADES_CUT_FOURTH, BLADES_CUT_LAST, BLADES_CUT_HIT, BLADES_HOOK_THROW, BLADES_HOOK_HIT, BLADES_HOOK_PULL, BLADES_HOOK_SWING, BLADES_HOOK_CUT, BLADES_HOOK_BACK, BLADES_HOOK_MISS, BLADES_CHARGED,
    BLADES_COOLED, BLADES_WHEEL_START, BLADES_WHEEL_LOOP, BLADES_WHEEL_SPIN, BLADES_WHEEL_BLOW, BLADES_WHEEL_GROUND, BLADES_WHEEL_EXPLODE, BLADES_WHEEL_SMALL, BLADES_WHEEL_LAST,

    /** Thor's way down in one piece. As long as it is missing, the four parts after it are heard. */
    THOR_INTRODUCTION, THOR_ARRIVAL_THUNDER, THOR_ARRIVAL_FALL, THOR_ARRIVAL_LANDING, THOR_ARRIVAL_BLAST, THOR_LEAVES, THOR_HURT, THOR_HURT_HEAVY,

    /** A runic attack from its beginning to its end, called like the attack. As long as one is missing, its effects make their own sounds. */
    RUNIC_WRATH_OF_THE_FROST_ANCIENT, RUNIC_STRIKE_OF_THE_UTGARD, RUNIC_IVALDIS_ANVIL, RUNIC_BREATH_OF_THAMUR, RUNIC_HULDRA_CHARGE, RUNIC_THRUST_OF_A_THOUSAND_SOLDIERS,
    RUNIC_ARTILLERY_OF_THE_ANCIENTS, RUNIC_FINGER_OF_RUIN, RUNIC_CYCLONE_OF_CHAOS, RUNIC_HELIOS_FLARE, RUNIC_NEMEAN_CRUSH, RUNIC_METEORIC_SLAM, RUNIC_THUNDERS_DRUM,
    RUNIC_RIFT_OF_THRUDHEIM, RUNIC_HUNT_OF_MJOLNIR, RUNIC_FALLEN_STAR, RUNIC_THUNDERCLAP, RUNIC_EYE_OF_THE_STORM,
    /** The burning pieces that come down after the Nemean Crush, each time at other moments. Its recording can not have them in it, so they are heard besides it. */
    RUNIC_NEMEAN_CRUSH_PIECE_FALL, RUNIC_NEMEAN_CRUSH_PIECE_LAND;

    private final int reach;
    private RegistryObject<SoundEvent> event;

    RelicSound() {
        this(0);
    }

    /** @param reach how many blocks away players are told about it, as far as {@code sounds.json} lets its recordings be heard; 0 to leave that to the volume it is played with */
    RelicSound(int reach) {
        this.reach = reach;
    }

    /** A whole runic attack. */
    public static RelicSound of(RunicAttack attack) {
        return valueOf("RUNIC_" + attack.name());
    }

    /** One of the five cuts with the Blades of Chaos, from 1 on: no two of them sound the same. */
    public static RelicSound ofCut(int cut) {
        return values()[BLADES_CUT.ordinal() + cut - 1];
    }

    /** The name of the event, and of its recordings. */
    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    int reach() {
        return this.reach;
    }

    @Override
    public SoundEvent get() {
        return this.event.get();
    }

    /** Together with the other sounds of the mod, when the game starts. */
    public static void register() {
        for (RelicSound sound : values()) {
            sound.event = sound.reach == 0 ? DRSounds.registerSoundEvent(sound.id()) : DRSounds.registerSoundEvent(sound.id(), sound.reach);
        }
    }
}
