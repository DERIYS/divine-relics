package com.deriys.divinerelics.progression.reward;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.ProgressionSettings;
import com.deriys.divinerelics.util.PlayerMemory;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The charm of King Hrolf Kraki. When the health of whoever carries it falls low, they rage for a few seconds: they hit harder, and nobody throws them about. Then it has to rest for some minutes, also after a death. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class BerserkersWrath {
    /** The game time from which on it may rage again. */
    private static final String RESTS = "divinerelics_wrath_rests";

    private BerserkersWrath() {
    }

    public static boolean isRaging(LivingEntity somebody) {
        return somebody.hasEffect(DREffects.BERSERKERS_WRATH.get());
    }

    /** How long it still has to rest, in ticks. */
    public static int rest(ServerPlayer player) {
        return (int) Math.max(0L, PlayerMemory.of(player).getLong(RESTS) - player.level.getGameTime());
    }

    /** Last, when nobody changes the damage any more. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            float left = player.getHealth() - event.getAmount();
            if (left > 0.0F && left <= player.getMaxHealth() * ProgressionSettings.WRATH_BELOW.get() && rest(player) == 0 && player.getInventory().contains(DRItems.BERSERKERS_WRATH.get().getDefaultInstance())) {
                rage(player);
            }
        }
    }

    private static void rage(ServerPlayer player) {
        int lasts = (int) Math.round(ProgressionSettings.WRATH_LASTS.get() * 20.0D);
        int rests = lasts + (int) Math.round(ProgressionSettings.WRATH_RESTS.get() * 1200.0D);
        player.addEffect(new MobEffectInstance(DREffects.BERSERKERS_WRATH.get(), lasts, 0, false, false, true));
        PlayerMemory.of(player).putLong(RESTS, player.level.getGameTime() + rests);
        showRest(player);
        player.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.2F, 0.8F);
        player.getLevel().sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.2D, player.getZ(), 30, 0.7D, 0.1D, 0.7D, 0.04D); // round the feet, not before the eyes
    }

    /** Darkens the charm in the bag until it is ready. */
    private static void showRest(ServerPlayer player) {
        int rest = rest(player);
        if (rest > 0) {
            player.getCooldowns().addCooldown(DRItems.BERSERKERS_WRATH.get(), rest);
        }
    }

    @SubscribeEvent
    public static void onStrike(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity raging && isRaging(raging)) {
            event.setAmount((float) (event.getAmount() * ProgressionSettings.WRATH_DAMAGE.get()));
        }
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (isRaging(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            showRest(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            showRest(player);
        }
    }
}
