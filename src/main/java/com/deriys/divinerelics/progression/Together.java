package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A boss is harder the more players fight it, because in the end every one of them gets their own. It counts exactly those who would get something, so nobody earns anything by striking once and
 * watching from afar without making it harder for the others. It changes what a blow does, and not the health itself: Minecraft allows no more than 1024 of that.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Together {
    private Together() {
    }

    /** So many times as strong as against one player. */
    private static double times(Fought boss, Level level, double perFurther) {
        return 1.0D + perFurther * Math.max(0, boss.getFighters().lately(level.getGameTime()).size() - 1);
    }

    /** What a boss takes, whoever strikes it. After {@link Veterans}, where whoever strikes it for the first time begins to count. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBossDamaged(LivingDamageEvent event) {
        if (event.getEntity() instanceof Fought boss && !event.getEntity().level.isClientSide) {
            event.setAmount((float) (event.getAmount() / times(boss, event.getEntity().level, ProgressionSettings.TOGETHER_HEALTH.get())));
        }
    }

    /** What a boss does to a player, before their armor. */
    @SubscribeEvent
    public static void onPlayerHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof Player player && event.getSource().getEntity() instanceof Fought boss && !player.level.isClientSide) {
            event.setAmount((float) (event.getAmount() * times(boss, player.level, ProgressionSettings.TOGETHER_DAMAGE.get())));
        }
    }
}
