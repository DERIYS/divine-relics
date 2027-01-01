package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.entities.client.CameraShake;
import com.deriys.divinerelics.entities.client.sound.HeldSound;
import com.deriys.divinerelics.entities.client.sound.LoopTrack;
import com.deriys.divinerelics.gateway.GatewayState;
import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/** What one hears of a gateway besides the sounds of the server: every blow of its stones while it builds itself up or falls apart, when the ground trembles as well, and its hum as long as it stands. */
@OnlyIn(Dist.CLIENT)
public final class GatewayShow {
    /** Whoever comes later does not hear everything at once. */
    private static final double LONGEST_GAP = 0.25D;
    private static final float TREMBLES = 0.35F;
    private static final Set<String> BLOWS = Set.of("lock", "catch", "blow");
    /** Up to which second of moving the blows of each gateway have been heard. */
    private static final Map<MysticGatewayEntity, Double> HEARD = new WeakHashMap<>();
    private static final Map<MysticGatewayEntity, LoopTrack> HUMS = new WeakHashMap<>();

    private GatewayShow() {
    }

    /** Every tick of one of them on the client. */
    public static void tick(MysticGatewayEntity gateway) {
        hum(gateway);
        GatewayState state = gateway.getState();
        if (state != GatewayState.ASSEMBLING && state != GatewayState.FALLING) {
            HEARD.remove(gateway);
            return;
        }
        double now = gateway.getAge(0.0F) / 20.0D;
        double before = HEARD.getOrDefault(gateway, 0.0D);
        double heard = Math.max(before > now ? 0.0D : before, now - LONGEST_GAP);
        double loudest = 0.0D;
        for (GatewayTimes.Event event : state == GatewayState.FALLING ? GatewayTimes.TIMES.falls : GatewayTimes.TIMES.events) {
            if (event.t > heard && event.t <= now && BLOWS.contains(event.kind)) {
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

    private static void hum(MysticGatewayEntity gateway) {
        GatewayState state = gateway.getState();
        SoundEvent hum = state == GatewayState.WHOLE ? DRSounds.MYSTIC_GATEWAY_LOOP.get() : state.stands() ? DRSounds.MYSTIC_GATEWAY_OPEN_LOOP.get() : null;
        Vec3 middle = gateway.getMiddle().add(0.0D, 1.3D, 0.0D);
        Level level = gateway.getLevel();
        HUMS.computeIfAbsent(gateway, one -> new LoopTrack()).play(hum, event -> HeldSound.loop(event, SoundSource.BLOCKS, lasts(new WeakReference<>(gateway), level)).at(() -> middle));
    }

    /** Until the gateway is gone, or the player is in another world. The sound must not keep either of them in the memory. */
    private static BooleanSupplier lasts(WeakReference<MysticGatewayEntity> gateway, Level level) {
        WeakReference<Level> world = new WeakReference<>(level);
        return () -> {
            MysticGatewayEntity now = gateway.get();
            return now != null && !now.isRemoved() && world.get() == Minecraft.getInstance().level;
        };
    }
}
