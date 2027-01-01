package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.entities.client.CameraShake;
import com.deriys.divinerelics.gateway.GatewayState;
import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

/** The blows of the stones while a gateway builds itself up: one hears each of them, and the ground trembles. */
@OnlyIn(Dist.CLIENT)
public final class GatewayShow {
    /** Whoever comes later does not hear everything at once. */
    private static final double LONGEST_GAP = 0.25D;
    private static final float TREMBLES = 0.35F;
    /** Up to which second of building itself up the blows of each gateway have been heard. */
    private static final Map<MysticGatewayEntity, Double> HEARD = new WeakHashMap<>();

    private GatewayShow() {
    }

    /** Every tick of one of them on the client. */
    public static void tick(MysticGatewayEntity gateway) {
        if (gateway.getState() != GatewayState.ASSEMBLING) {
            HEARD.remove(gateway);
            return;
        }
        double now = gateway.getAge(0.0F) / 20.0D;
        double heard = Math.max(HEARD.getOrDefault(gateway, 0.0D), now - LONGEST_GAP);
        double loudest = 0.0D;
        for (GatewayTimes.Event event : GatewayTimes.TIMES.events) {
            if (event.t > heard && event.t <= now && (event.kind.equals("lock") || event.kind.equals("catch"))) {
                loudest = Math.max(loudest, event.force);
            }
        }
        if (loudest > 0.0D) { // several stones in one tick are one blow
            Vec3 middle = gateway.getMiddle().add(0.0D, 1.5D, 0.0D);
            gateway.getLevel().playLocalSound(middle.x, middle.y, middle.z, DRSounds.MYSTIC_GATEWAY_STONE.get(), SoundSource.BLOCKS, (float) (0.35D + 0.5D * loudest), (float) (1.15D - 0.35D * loudest), false);
            CameraShake.start(middle, (float) loudest * TREMBLES);
        }
        HEARD.put(gateway, now);
    }
}
