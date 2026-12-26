package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Lets the view tremble for a moment when something mighty strikes nearby. It only moves the picture, not where the player aims. Players who do not like that
 * can turn it down with Minecraft's own setting "Distortion Effects".
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class CameraShake {
    /** From how far away it can be felt, in blocks. */
    private static final double RANGE = 26.0D;
    /** How much of it is left after each tick. */
    private static final float FADE = 0.80F;
    private static final float STRONGEST = 1.2F;
    /** The largest turns of the view in degrees. */
    private static final float PITCH = 1.9F;
    private static final float YAW = 1.3F;
    private static final float ROLL = 2.2F;

    private static float strength;
    private static float oldStrength;
    private static int ticks;

    private CameraShake() {
    }

    /** @param power 1 for something like a smash with both fists right in front of the player */
    public static void start(Vec3 place, float power) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double near = 1.0D - eye.distanceTo(place) / RANGE;
        if (near > 0.0D) {
            // Several at once do not add up.
            strength = Math.min(STRONGEST, Math.max(strength, (float) (power * near * near)));
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused()) {
            ticks++;
            oldStrength = strength;
            strength = strength < 0.01F ? 0.0F : strength * FADE;
        }
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        float partialTick = (float) event.getPartialTick();
        float now = Mth.lerp(partialTick, oldStrength, strength) * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (now <= 0.0F) {
            return;
        }
        float time = ticks + partialTick;
        event.setPitch(event.getPitch() + PITCH * now * wave(time, 0.0F));
        event.setYaw(event.getYaw() + YAW * now * wave(time, 11.0F));
        event.setRoll(event.getRoll() + ROLL * now * wave(time, 23.0F));
    }

    /** Between about -1 and 1, without a rhythm that one would notice. */
    private static float wave(float time, float shift) {
        return 0.6F * Mth.sin((time + shift) * 2.3F) + 0.4F * Mth.sin((time + shift) * 3.9F + shift);
    }
}
