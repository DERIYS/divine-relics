package com.deriys.divinerelics.progression.reward;

import com.deriys.divinerelics.progression.ProgressionSettings;
import com.deriys.divinerelics.util.PlayerMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What Sigrun leaves to whoever has beaten her. One glides with them as with an elytra, they never wear out, and every few seconds one strong beat carries their bearer up. */
public class ValkyrieWings extends ElytraItem {
    private static final String BEAT = "divinerelics_wing_beat";
    /** The messages of a client do not come at an even pace. */
    private static final int LEEWAY = 5;
    /** So much of the beat goes where the bearer looks. */
    private static final double AHEAD = 0.4D;

    public ValkyrieWings(Properties properties) {
        super(properties.stacksTo(1).fireResistant());
    }

    public static boolean areWornBy(LivingEntity somebody) {
        return somebody.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ValkyrieWings;
    }

    /** How somebody flies on after a beat. They move themselves, so their own game does this. */
    public static Vec3 beaten(Vec3 movement, Vec3 look) {
        double strength = ProgressionSettings.WINGS_STRENGTH.get();
        return new Vec3(movement.x + look.x * AHEAD * strength, Math.max(movement.y, 0.0D) + strength, movement.z + look.z * AHEAD * strength);
    }

    /** So many ticks lie between two beats. */
    public static int rest() {
        return (int) Math.round(ProgressionSettings.WINGS_REST.get() * 20.0D);
    }

    /** A player says that their wings have beaten. */
    public static void beat(ServerPlayer player) {
        long now = player.level.getGameTime();
        long last = PlayerMemory.of(player).getLong(BEAT);
        if (!player.isFallFlying() || !areWornBy(player) || last <= now && now - last < rest() - LEEWAY) {
            return;
        }
        PlayerMemory.of(player).putLong(BEAT, now);
        player.resetFallDistance();
        player.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.8F, 1.3F);
        player.getLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 14, 0.8D, 0.2D, 0.8D, 0.06D);
    }

    /** Minecraft only knows this about its own elytra. */
    @Override
    public EquipmentSlot getEquipmentSlot(ItemStack stack) {
        return EquipmentSlot.CHEST;
    }

    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity bearer) {
        return true;
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity bearer, int ticks) {
        return true;
    }

    @Override
    public boolean isValidRepairItem(@NotNull ItemStack stack, @NotNull ItemStack with) {
        return false;
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean canBeHurtBy(@NotNull DamageSource source) {
        return source.isBypassInvul();
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> lines, @NotNull TooltipFlag flag) {
        lines.add(Component.translatable("item.divinerelics.valkyrie_wings.about").withStyle(ChatFormatting.GRAY));
    }

}
