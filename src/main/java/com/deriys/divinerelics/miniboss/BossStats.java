package com.deriys.divinerelics.miniboss;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.common.ForgeConfigSpec;

/** The settings every mini boss has. */
public record BossStats(ForgeConfigSpec.DoubleValue health, ForgeConfigSpec.DoubleValue armor, ForgeConfigSpec.DoubleValue toughness, ForgeConfigSpec.DoubleValue knockbackResistance,
                        ForgeConfigSpec.DoubleValue followRange, ForgeConfigSpec.IntValue experience) {
    /** So many blocks a second a mob walks on level ground, divided by the square of its speed attribute. */
    private static final double WALK = 44.05D;

    /** @param name as in the settings, such as "Hateful" */
    public static BossStats define(ForgeConfigSpec.Builder builder, String name, double health, double armor, double toughness, double knockbackResistance, int experience) {
        return new BossStats(
                builder.comment(name + " HP. Minecraft allows no more than 1024").defineInRange(name + " Health", health, 1.0D, 10000.0D),
                builder.comment(name + " Armor. Minecraft allows no more than 30").defineInRange(name + " Armor", armor, 0.0D, 100.0D),
                builder.comment("How well this armor holds against strong blows, as the armor toughness of netherite does: 0 to 20").defineInRange(name + " Armor Toughness", toughness, 0.0D, 20.0D),
                builder.comment(name + " Knockback Resistance").defineInRange(name + " KB Resistance", knockbackResistance, 0.0D, 1.0D),
                builder.comment("How far " + name + " can see its target").defineInRange(name + " Follow Range", 40.0D, 0.0D, 1000.0D),
                builder.comment("Amount of XP dropped upon the death of " + name).defineInRange(name + " XP Amount", experience, 0, 100000));
    }

    /** One number of an attack. */
    public static ForgeConfigSpec.DoubleValue number(ForgeConfigSpec.Builder builder, String name, String comment, double value) {
        return builder.comment(comment).defineInRange(name, value, 0.0D, 1000.0D);
    }

    /** A part of the whole, from 0 to 1. */
    public static ForgeConfigSpec.DoubleValue part(ForgeConfigSpec.Builder builder, String name, String comment, double value) {
        return builder.comment(comment).defineInRange(name, value, 0.0D, 1.0D);
    }

    /** @param blocksPerSecond how fast its feet walk in the animation, or they would slide */
    public AttributeSupplier.Builder attributes(double blocksPerSecond) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, this.health.get())
                .add(Attributes.ARMOR, this.armor.get())
                .add(Attributes.ARMOR_TOUGHNESS, this.toughness.get())
                .add(Attributes.KNOCKBACK_RESISTANCE, this.knockbackResistance.get())
                .add(Attributes.FOLLOW_RANGE, this.followRange.get())
                .add(Attributes.MOVEMENT_SPEED, speed(blocksPerSecond))
                .add(Attributes.ATTACK_DAMAGE, 1.0D);
    }

    /** The speed attribute with which a mob walks that fast. */
    public static double speed(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / WALK);
    }

    /** How many blocks a second a mob with this speed attribute walks. */
    public static double walked(double speed) {
        return speed * speed * WALK;
    }
}
