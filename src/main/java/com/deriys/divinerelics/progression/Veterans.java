package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.miniboss.MiniBossSettings;
import com.deriys.divinerelics.miniboss.spot.BossCompany;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A mini boss is harder for whoever has beaten one of its kind before. The boss itself is the same for everybody, so somebody new at their side is not in over their head. It also notices here who takes
 * part in its fight.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Veterans {
    private Veterans() {
    }

    private static boolean isVeteran(Entity player, Entity boss) {
        BossKind kind = BossKind.of(boss);
        return kind != null && player instanceof Player somebody && !somebody.level.isClientSide && Deeds.isVeteran(somebody, kind);
    }

    /** How often a boss begins a streak when it goes for this one. */
    public static double streaks(MiniBoss boss, LivingEntity target) {
        return isVeteran(target, boss) ? ProgressionSettings.VETERAN_STREAKS.get() : MiniBossSettings.STREAKS.get();
    }

    /** What a player takes from a boss, after its armor. */
    @SubscribeEvent
    public static void onBossDamaged(LivingDamageEvent event) {
        if (event.getEntity() instanceof MiniBoss boss && event.getSource().getEntity() instanceof Player player && event.getAmount() > 0.0F && !player.level.isClientSide) {
            boss.getFighters().fights(player.getUUID(), player.level.getGameTime()); // right before the blow that may kill it
        }
        if (isVeteran(event.getSource().getEntity(), event.getEntity())) {
            event.setAmount((float) (event.getAmount() / ProgressionSettings.VETERAN_HEALTH.get()));
        }
    }

    /** What a boss takes from a player, before their armor. */
    @SubscribeEvent
    public static void onPlayerHurt(LivingHurtEvent event) {
        if (isVeteran(event.getEntity(), event.getSource().getEntity())) {
            event.setAmount((float) (event.getAmount() * ProgressionSettings.VETERAN_DAMAGE.get()));
        }
    }

    /** Whoever stops its blows with a shield fights it too, so every blow counts, whatever becomes of it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onStruckAt(LivingAttackEvent event) {
        if (event.getEntity() instanceof Player player && event.getSource().getEntity() instanceof MiniBoss boss && !player.level.isClientSide && BossCompany.FIGHTS.test(player)) {
            boss.getFighters().fights(player.getUUID(), player.level.getGameTime());
        }
    }
}
