package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraftforge.common.ForgeConfigSpec;

/** The balance of Sigrun. */
public final class SigrunSettings {
    public static BossStats STATS;
    public static ForgeConfigSpec.DoubleValue WING_BLOW_DAMAGE;
    public static ForgeConfigSpec.DoubleValue LAST_WING_BLOW_DAMAGE;
    public static ForgeConfigSpec.DoubleValue WING_SPEAR_DAMAGE;
    public static ForgeConfigSpec.DoubleValue LUNGE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue PLUNGE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue PLUNGE_AROUND_DAMAGE;
    public static ForgeConfigSpec.DoubleValue SWOOP_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FEATHERS_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FEATHERS_BLIND;
    public static ForgeConfigSpec.DoubleValue PILLAR_DAMAGE;
    public static ForgeConfigSpec.DoubleValue PILLAR_BURNS;
    public static ForgeConfigSpec.DoubleValue PILLAR_GROUND_DAMAGE;
    public static ForgeConfigSpec.DoubleValue PILLAR_GROUND_CATCHES;
    public static ForgeConfigSpec.DoubleValue ICE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue ICE_SLOWS;
    public static ForgeConfigSpec.DoubleValue HAMMER_DAMAGE;
    public static ForgeConfigSpec.DoubleValue HAMMER_RING_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FLASH_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FLASH_BLINDS;
    public static ForgeConfigSpec.DoubleValue SCYTHE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue LAST_SCYTHE_DAMAGE;
    public static ForgeConfigSpec.DoubleValue GUARD_DAMAGE;
    public static ForgeConfigSpec.IntValue GUARD_AFTER;
    public static ForgeConfigSpec.DoubleValue FURY_DAMAGE;
    public static ForgeConfigSpec.DoubleValue FURY_BELOW;
    public static ForgeConfigSpec.DoubleValue FURY_PAUSE;

    private SigrunSettings() {
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        STATS = BossStats.define(builder, "Sigrun", 900.0D, 22.0D, 10.0D, 0.8D, 2000);
        WING_BLOW_DAMAGE = BossStats.number(builder, "Sigrun Wing Blow Damage", "Damage of the first two of her three wing blows, each.", 22.0D);
        LAST_WING_BLOW_DAMAGE = BossStats.number(builder, "Sigrun Last Wing Blow Damage", "Damage of the third one.", 28.0D);
        WING_SPEAR_DAMAGE = BossStats.number(builder, "Sigrun Wing Spear Damage", "Damage when she thrusts one wing forward like a spear. A shield that is only held up cannot be used for a while afterwards.", 38.0D);
        LUNGE_DAMAGE = BossStats.number(builder, "Sigrun Lunge Damage", "Damage of her lunge from afar. It does the same to a shield.", 34.0D);
        PLUNGE_DAMAGE = BossStats.number(builder, "Sigrun Plunge Damage", "Damage of her plunge from the sky to whoever she lands on. No shield stops it.", 44.0D);
        PLUNGE_AROUND_DAMAGE = BossStats.number(builder, "Sigrun Plunge Damage Around", "Damage to everybody else within the red ring. No shield stops it.", 26.0D);
        SWOOP_DAMAGE = BossStats.number(builder, "Sigrun Swoop Damage", "Damage when she shoots through somebody with one wing dipped.", 30.0D);
        FEATHERS_DAMAGE = BossStats.number(builder, "Sigrun Feathers Damage", "Damage of each of the three lashes that throw her feathers.", 12.0D);
        FEATHERS_BLIND = BossStats.number(builder, "Sigrun Feathers Blind Seconds", "For so many seconds after the last lash that has hit them somebody sees less, and nothing after three. In the last of these seconds their sight clears.", 2.0D);
        PILLAR_DAMAGE = BossStats.number(builder, "Sigrun Pillar Damage", "Damage of each of her two pillars of fire. No shield stops them.", 28.0D);
        PILLAR_BURNS = BossStats.number(builder, "Sigrun Pillar Burns Seconds", "For so many seconds the ground burns where a pillar has come down.", 3.0D);
        PILLAR_GROUND_DAMAGE = BossStats.number(builder, "Sigrun Pillar Ground Damage", "Damage of the burning ground every half second.", 4.0D);
        PILLAR_GROUND_CATCHES = BossStats.number(builder, "Sigrun Pillar Ground Catches Seconds", "For so many seconds whoever steps into it burns on.", 2.0D);
        ICE_DAMAGE = BossStats.number(builder, "Sigrun Ice Damage", "Damage of each of the five splinters of ice out of her mist.", 14.0D);
        ICE_SLOWS = BossStats.number(builder, "Sigrun Ice Slows Seconds", "For so many seconds whoever is hit by one is slow.", 2.0D);
        HAMMER_DAMAGE = BossStats.number(builder, "Sigrun Hammer Damage", "Damage where the light of her hammer strikes the ground. No shield stops it.", 42.0D);
        HAMMER_RING_DAMAGE = BossStats.number(builder, "Sigrun Hammer Ring Damage", "Damage of the ring of light that runs out from there. No shield stops it, but one can jump over it.", 30.0D);
        FLASH_DAMAGE = BossStats.number(builder, "Sigrun Blinding Light Damage", "Damage of her blinding light to whoever looks at it. No shield stops it.", 4.0D);
        FLASH_BLINDS = BossStats.number(builder, "Sigrun Blinding Light Blind Seconds", "For so many seconds they see nothing afterwards.", 4.0D);
        SCYTHE_DAMAGE = BossStats.number(builder, "Sigrun Scythe Damage", "Damage of the first two strokes of her scythe, each. A shield that is only held up cannot be used for a while afterwards.", 26.0D);
        LAST_SCYTHE_DAMAGE = BossStats.number(builder, "Sigrun Last Scythe Damage", "Damage of the third one, all the way round.", 34.0D);
        GUARD_DAMAGE = BossStats.number(builder, "Sigrun Shield Of Wings Damage", "Damage when her closed wings burst open.", 18.0D);
        GUARD_AFTER = builder.comment("After so many blows in a row she closes her wings before her").defineInRange("Sigrun Shield Of Wings After Blows", 3, 1, 100);
        FURY_DAMAGE = BossStats.number(builder, "Sigrun Fury Damage", "Damage of the burst with which her second phase begins. No shield stops it.", 32.0D);
        FURY_BELOW = builder.comment("When only this part of her health is left, her second phase begins.").defineInRange("Sigrun Fury Below", 0.5D, 0.0D, 1.0D);
        FURY_PAUSE = builder.comment("How long her pauses between two attacks are from then on, compared with before.").defineInRange("Sigrun Fury Pause", 0.5D, 0.0D, 10.0D);
    }
}
