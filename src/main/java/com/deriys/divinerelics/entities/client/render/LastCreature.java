package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib3.core.molang.LazyVariable;
import software.bernie.geckolib3.core.molang.MolangParser;

import java.util.List;

/**
 * GeckoLib's formulas can ask the creature that is being drawn for its health and the like. They still know how to ask the last one after the player has left its world, and
 * through that they would keep all of it in the memory.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
final class LastCreature {
    /** What GeckoLib sets anew for every creature it draws, and what leads to the creature or its world. */
    private static final List<String> ASKED = List.of("query.actor_count", "query.moon_phase", "query.distance_from_camera", "query.is_on_ground", "query.is_in_water", "query.is_in_water_or_rain",
            "query.health", "query.max_health", "query.is_on_fire", "query.ground_speed", "query.yaw_speed");

    private LastCreature() {
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            for (String name : ASKED) {
                LazyVariable variable = MolangParser.VARIABLES.get(name);
                if (variable != null) {
                    variable.set(0.0D);
                }
            }
        }
    }
}
