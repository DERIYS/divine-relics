package com.deriys.divinerelics.progression.crater;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Those whom the light of a crystal has called only exist as long as it calls. Whoever was not loaded when it ended goes as soon as they are. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class CalledDead {
    private static final String CALLED_BY = "divinerelics_called_by";
    private static final int LOOKS = 40;

    private CalledDead() {
    }

    static void call(Mob one, BlockPos crystal) {
        one.getPersistentData().putLong(CALLED_BY, crystal.asLong());
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        LivingEntity one = event.getEntity();
        if (one.tickCount % LOOKS == 0 && one instanceof Mob && !one.level.isClientSide && one.getPersistentData().contains(CALLED_BY)) {
            BlockPos crystal = BlockPos.of(one.getPersistentData().getLong(CALLED_BY));
            if (one.level.isLoaded(crystal) && !(one.level.getBlockEntity(crystal) instanceof CrystalEntity calling && calling.calls(one))) {
                one.discard();
            }
        }
    }
}
