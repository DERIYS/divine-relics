package com.deriys.divinerelics.runic;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

import java.util.EnumMap;
import java.util.Map;

/** All numbers of the runic attacks that decide about their strength. They are part of the mod's settings file. */
public final class RunicSettings {
    private static final Map<RunicAttack, IntValue> COOLDOWNS = new EnumMap<>(RunicAttack.class);

    public static DoubleValue STRENGTH;
    public static DoubleValue AGAINST_PLAYERS;
    public static DoubleValue FROST_AGAINST_ICE;
    /** How much of a push gets through to somebody whom their runic attack holds. */
    public static DoubleValue PUSHED;

    public static DoubleValue WRATH_BEAM;
    public static DoubleValue WRATH_BLAST;
    public static DoubleValue UTGARD_FIRST;
    public static DoubleValue UTGARD_SECOND;
    public static DoubleValue ANVIL_SLAM;
    public static DoubleValue ANVIL_WAVE;
    public static DoubleValue ICE_SPIKE;
    public static IntValue ICE_SPIKE_FREEZES;
    public static IntValue LONGEST_FREEZE;
    public static DoubleValue BREATH_STORM;
    public static DoubleValue BREATH_GUST;
    public static DoubleValue HULDRA_LUNGE;
    public static DoubleValue HULDRA_WIND;
    public static DoubleValue THRUST_STAB;
    public static DoubleValue THRUST_LAST;
    public static DoubleValue ARTILLERY_SPEAR;
    public static IntValue ARTILLERY_MOST;
    public static IntValue SPEARS_LEFT;
    public static DoubleValue FINGER_ERUPTION;
    public static DoubleValue FINGER_WHIRL;
    public static DoubleValue FINGER_WHIRL_HEAVY;
    public static DoubleValue FINGER_LANDING;
    public static DoubleValue CYCLONE_TURN;
    public static IntValue CYCLONE_MOST;
    public static DoubleValue CYCLONE_LAST;
    public static DoubleValue HELIOS_BITE;
    public static DoubleValue HELIOS_BURST;
    public static DoubleValue NEMEAN_CRUSH;
    public static DoubleValue NEMEAN_PIECE;
    public static DoubleValue METEORIC_BLADES;
    public static DoubleValue METEORIC_METEOR;
    public static IntValue METEORIC_MOST;
    public static DoubleValue DRUM_BOLT;
    public static DoubleValue DRUM_LAST;
    public static DoubleValue RIFT_WAVE;
    public static DoubleValue HUNT_HIT;
    public static IntValue HUNT_MOST;
    public static DoubleValue STAR_MIDDLE;
    public static DoubleValue STAR_RING;
    public static DoubleValue CLAP;
    public static DoubleValue CLAP_ECHO;
    public static DoubleValue EYE_BOLT;
    public static DoubleValue EYE_LAST;

    private RunicSettings() {
    }

    /** Adds them to the settings of the mod. */
    public static void define(ForgeConfigSpec.Builder builder) {
        STRENGTH = damage(builder, "Runic Attack Strength", "How much of the damages below runic attacks really do: 1 is all of it, 0.5 half. Makes all of them stronger or weaker at once.", 0.6D);
        AGAINST_PLAYERS = damage(builder, "Runic Attacks Against Players", "How much of their damage runic attacks do to other players: 1 is all of it, 0.5 half.", 0.5D);
        FROST_AGAINST_ICE = damage(builder, "Runic Frost Against Creatures Of Ice", "How much of their damage the runic attacks of the Leviathan Axe do to Hel Walkers and other creatures of ice.", 0.5D);
        PUSHED = builder.comment("How far a blow or a shockwave throws somebody who is in the middle of a runic attack: 1 as far as always, 0.15 is hardly at all, 0 not at all. Not in the Hunt of Mjölnir, in which one runs about freely")
                .defineInRange("Runic Attack Pushed", 0.15D, 0.0D, 1.0D);

        rest(builder, RunicAttack.WRATH_OF_THE_FROST_ANCIENT, "Wrath of the Frost Ancient", 15);
        WRATH_BEAM = damage(builder, "Wrath of the Frost Ancient Beam Damage", "Damage of the beam of ice, four times a second, up to eleven times.", 4.0D);
        WRATH_BLAST = damage(builder, "Wrath of the Frost Ancient Blast Damage", "Damage of the last blast at the end of the beam.", 20.0D);
        rest(builder, RunicAttack.STRIKE_OF_THE_UTGARD, "Strike of the Utgard", 12);
        UTGARD_FIRST = damage(builder, "Strike of the Utgard First Damage", "Damage of the first crescent of frost.", 26.0D);
        UTGARD_SECOND = damage(builder, "Strike of the Utgard Second Damage", "Damage of the second crescent of frost.", 38.0D);
        rest(builder, RunicAttack.IVALDIS_ANVIL, "Ivaldi's Anvil", 30);
        ANVIL_SLAM = damage(builder, "Ivaldi's Anvil Slam Damage", "Damage of the first shockwave, which freezes everybody in the air.", 26.0D);
        ANVIL_WAVE = damage(builder, "Ivaldi's Anvil Second Wave Damage", "Damage of the second shockwave, when the axe is pulled out of the ground.", 84.0D);
        ICE_SPIKE = damage(builder, "Ice Spike Damage", "Damage of an ice spike that somebody steps on.", 4.0D);
        ICE_SPIKE_FREEZES = builder.comment("For how many ticks longer an exploding ice spike keeps its victim frozen solid.").defineInRange("Ice Spike Freezing Time", 60, 0, 1200);
        LONGEST_FREEZE = builder.comment("Nobody is frozen solid by runic attacks for more than this many ticks from now on, however many ice spikes explode.").defineInRange("Longest Runic Freezing Time", 100, 0, 1200);
        rest(builder, RunicAttack.BREATH_OF_THAMUR, "Breath of Thamur", 45);
        BREATH_STORM = damage(builder, "Breath of Thamur Storm Damage", "Damage of the blizzard, twice a second, eight times in all.", 12.0D);
        BREATH_GUST = damage(builder, "Breath of Thamur Last Gust Damage", "Damage of the last gust, when the storm lets go.", 40.0D);

        rest(builder, RunicAttack.HULDRA_CHARGE, "Huldra Charge", 10);
        HULDRA_LUNGE = damage(builder, "Huldra Charge Damage", "Damage to whoever the spear runs through.", 44.0D);
        HULDRA_WIND = damage(builder, "Huldra Charge Wind Damage", "Damage to everybody right next to them.", 18.0D);
        rest(builder, RunicAttack.THRUST_OF_A_THOUSAND_SOLDIERS, "Thrust of a Thousand Soldiers", 14);
        THRUST_STAB = damage(builder, "Thrust of a Thousand Soldiers Stab Damage", "Damage of each of the eight quick stabs.", 4.0D);
        THRUST_LAST = damage(builder, "Thrust of a Thousand Soldiers Last Damage", "Damage of the last, great thrust.", 34.0D);
        rest(builder, RunicAttack.ARTILLERY_OF_THE_ANCIENTS, "Artillery of the Ancients", 40);
        ARTILLERY_SPEAR = damage(builder, "Artillery of the Ancients Spear Damage", "Damage of each spear that falls from the sky.", 20.0D);
        ARTILLERY_MOST = builder.comment("How many of the falling spears can hit the same enemy.").defineInRange("Artillery of the Ancients Hits", 5, 0, 100);
        SPEARS_LEFT = builder.comment("How many spears the runic attacks can leave behind, besides the ones that were thrown. The oldest makes room for a new one.").defineInRange("Runic Spears Left", 8, 0, 100);
        rest(builder, RunicAttack.FINGER_OF_RUIN, "Finger of Ruin", 60);
        FINGER_ERUPTION = damage(builder, "Finger of Ruin Eruption Damage", "Damage where the whirlwind breaks out of the ground.", 30.0D);
        FINGER_WHIRL = damage(builder, "Finger of Ruin Whirlwind Damage", "Damage to whoever is whirled around, twice a second.", 8.0D);
        FINGER_WHIRL_HEAVY = damage(builder, "Finger of Ruin Heavy Damage", "The same for those who are too heavy to be lifted.", 18.0D);
        FINGER_LANDING = damage(builder, "Finger of Ruin Landing Damage", "Damage when somebody hits the ground after the whirlwind has thrown them out.", 12.0D);

        rest(builder, RunicAttack.CYCLONE_OF_CHAOS, "Cyclone of Chaos", 15);
        CYCLONE_TURN = damage(builder, "Cyclone of Chaos Damage", "Damage of a blade that circles around the player.", 18.0D);
        CYCLONE_MOST = builder.comment("How many times the circling blades can hit the same enemy.").defineInRange("Cyclone of Chaos Hits", 3, 0, 100);
        CYCLONE_LAST = damage(builder, "Cyclone of Chaos Last Turn Damage", "Damage of the fire that the last turn lets go.", 14.0D);
        rest(builder, RunicAttack.HELIOS_FLARE, "Helios Flare", 14);
        HELIOS_BITE = damage(builder, "Helios Flare Damage", "Damage of the flare when it reaches somebody.", 18.0D);
        HELIOS_BURST = damage(builder, "Helios Flare Explosion Damage", "Damage when it explodes a moment later.", 30.0D);
        rest(builder, RunicAttack.NEMEAN_CRUSH, "Nemean Crush", 30);
        NEMEAN_CRUSH = damage(builder, "Nemean Crush Damage", "Damage of the explosion between the two blades.", 84.0D);
        NEMEAN_PIECE = damage(builder, "Nemean Crush Burning Piece Damage", "Damage of each burning piece that comes down around it.", 14.0D);
        rest(builder, RunicAttack.METEORIC_SLAM, "Meteoric Slam", 50);
        METEORIC_BLADES = damage(builder, "Meteoric Slam Blades Damage", "Damage of the blades: where they hit the ground behind the player, when they are torn out of it again, and where they hit the ground in front.", 18.0D);
        METEORIC_METEOR = damage(builder, "Meteoric Slam Meteor Damage", "Damage of each falling meteor.", 30.0D);
        METEORIC_MOST = builder.comment("How many meteors can hit the same enemy.").defineInRange("Meteoric Slam Hits", 3, 0, 100);

        rest(builder, RunicAttack.THUNDERS_DRUM, "Thunder's Drum", 14);
        DRUM_BOLT = damage(builder, "Thunder's Drum Damage", "Damage of the lightning that the first and the second blow call down.", 15.0D);
        DRUM_LAST = damage(builder, "Thunder's Drum Last Damage", "Damage of the lightning of the third blow.", 30.0D);
        rest(builder, RunicAttack.RIFT_OF_THRUDHEIM, "Rift of Thrudheim", 35);
        RIFT_WAVE = damage(builder, "Rift of Thrudheim Damage", "Damage of the shockwave. It strikes everybody only once.", 98.0D);
        rest(builder, RunicAttack.HUNT_OF_MJOLNIR, "Hunt of Mjolnir", 13);
        HUNT_HIT = damage(builder, "Hunt of Mjolnir Damage", "Damage of each blow of the flying hammer, five in all.", 19.0D);
        HUNT_MOST = builder.comment("How many of these blows can hit the same enemy.").defineInRange("Hunt of Mjolnir Hits", 3, 1, 5);
        rest(builder, RunicAttack.FALLEN_STAR, "Fallen Star", 40);
        STAR_MIDDLE = damage(builder, "Fallen Star Damage", "Damage right where the hammer falls out of the sky.", 104.0D);
        STAR_RING = damage(builder, "Fallen Star Ring Damage", "Damage farther away from it.", 44.0D);
        rest(builder, RunicAttack.THUNDERCLAP, "Thunderclap", 12);
        CLAP = damage(builder, "Thunderclap Damage", "Damage of the clap to everybody in front.", 36.0D);
        CLAP_ECHO = damage(builder, "Thunderclap Echo Damage", "Damage when the lightning jumps out of them again a moment later.", 22.0D);
        rest(builder, RunicAttack.EYE_OF_THE_STORM, "Eye of the Storm", 45);
        EYE_BOLT = damage(builder, "Eye of the Storm Lightning Damage", "Damage of the lightning that strikes everybody around the player, four times in all.", 17.0D);
        EYE_LAST = damage(builder, "Eye of the Storm Last Damage", "Damage when the storm goes into the ground at the end.", 44.0D);
    }

    private static DoubleValue damage(ForgeConfigSpec.Builder builder, String name, String comment, double value) {
        return builder.comment(comment).defineInRange(name, value, 0.0D, 1000.0D);
    }

    private static void rest(ForgeConfigSpec.Builder builder, RunicAttack attack, String name, int seconds) {
        COOLDOWNS.put(attack, builder.comment("How long " + name + " has to rest after it has let go of the player (in ticks).").defineInRange(name + " Cooldown", seconds * 20, 0, 72000));
    }

    static int cooldown(RunicAttack attack) {
        return COOLDOWNS.get(attack).get();
    }
}
