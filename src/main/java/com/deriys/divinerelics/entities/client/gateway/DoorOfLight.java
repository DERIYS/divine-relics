package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.DivineRelics;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The light in an open gateway: white, with grey-blue streaks that run upwards, in the outline of the wooden door. It is pulled open from one side to the other. The picture is painted anew for every frame, two
 * pixels to a unit like everything else of the gate. There is one picture for doors that stand open and one for those that move, so that two gates side by side do not take it from each other.
 */
@OnlyIn(Dist.CLIENT)
final class DoorOfLight {
    private static final double HALF_WIDE = 14.5D;
    private static final double LOW = 2.5D;
    private static final double HIGH = 40.5D;
    private static final int PIXELS_WIDE = 58;
    private static final int PIXELS_HIGH = 76;
    private static final int WHITE = 0xFFFFFFFF;

    private static DoorOfLight open;
    private static DoorOfLight moving;

    private final DynamicTexture texture = new DynamicTexture(PIXELS_WIDE, PIXELS_HIGH, true);
    private final RenderType type;
    private double paintedAt = Double.NaN;
    private double paintedOpen;

    private DoorOfLight(String name) {
        ResourceLocation location = new ResourceLocation(DivineRelics.MODID, "door_of_light_" + name);
        Minecraft.getInstance().getTextureManager().register(location, this.texture);
        this.type = RenderType.entityTranslucentEmissive(location);
    }

    /** @param part how far it is open, from 0 to 1 */
    static void draw(GatewayPlace place, MultiBufferSource buffers, double part, double seconds, double front, double back) {
        if (open == null) {
            open = new DoorOfLight("open");
            moving = new DoorOfLight("moving");
        }
        DoorOfLight door = part >= 1.0D ? open : moving;
        door.paint(part, seconds);
        VertexConsumer buffer = buffers.getBuffer(door.type);
        door.side(buffer, place, front);
        door.side(buffer, place, back);
    }

    private void side(VertexConsumer buffer, GatewayPlace place, double z) {
        corner(buffer, place, HALF_WIDE, LOW, z, 0.0F, 1.0F);
        corner(buffer, place, -HALF_WIDE, LOW, z, 1.0F, 1.0F);
        corner(buffer, place, -HALF_WIDE, HIGH, z, 1.0F, 0.0F);
        corner(buffer, place, HALF_WIDE, HIGH, z, 0.0F, 0.0F);
    }

    private static void corner(VertexConsumer buffer, GatewayPlace place, double x, double y, double z, float u, float v) {
        Vec3 at = place.at(x, y, z);
        buffer.vertex(place.pose, (float) at.x, (float) at.y, (float) at.z).color(WHITE).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0.0F, 1.0F, 0.0F).endVertex();
    }

    private void paint(double part, double seconds) {
        NativeImage picture = this.texture.getPixels();
        if (picture == null || seconds == this.paintedAt && part == this.paintedOpen) {
            return;
        }
        this.paintedAt = seconds;
        this.paintedOpen = part;
        for (int j = 0; j < PIXELS_HIGH; j++) {
            for (int i = 0; i < PIXELS_WIDE; i++) {
                picture.setPixelRGBA(i, j, pixel(i + 0.5D - PIXELS_WIDE / 2.0D, PIXELS_HIGH / 2.0D - j - 0.5D, part, seconds));
            }
        }
        this.texture.upload();
    }

    /** @param x to the right of the middle, in pixels. @param y above it */
    private static int pixel(double x, double y, double part, double seconds) {
        double wide = PIXELS_WIDE / 2.0D;
        double turn = y - (PIXELS_HIGH / 2.0D - wide);
        double rim = turn > 0.0D ? Math.sqrt(x * x + turn * turn) : Math.abs(x); // straight sides, then half a circle
        double edge = wide - part * (2.0D * wide + 24.0D) + 10.0D * chance(Math.floor(y / 2.0D), 3.0D);
        if (rim > wide || x < edge) {
            return 0;
        }
        double streak = soft(x * 0.16D, 1.0D) * 0.6D + soft(x * 0.43D, 2.0D) * 0.4D;
        double runs = soft(y * 0.035D + seconds * 1.9D + streak * 6.0D, Math.floor(x / 5.0D));
        double white = x < edge + 9.0D || rim > wide - 4.0D ? 1.0D : GatewayTimes.smooth((Mth.clamp(streak * 0.7D + runs * 0.55D, 0.0D, 1.0D) - 0.28D) / 0.34D);
        return 0xFF000000 | step(0.95D, white) << 16 | step(0.74D, white) << 8 | step(0.62D, white); // blue comes first here
    }

    private static int step(double dark, double white) {
        return (int) (Math.floor(Mth.lerp(white, dark, 1.0D) * 14.0D) / 14.0D * 255.0D);
    }

    private static double chance(double a, double b) {
        return Mth.frac(Math.sin(a * 12.99D + b * 78.23D) * 43758.5D);
    }

    private static double soft(double x, double k) {
        double whole = Math.floor(x);
        return Mth.lerp(GatewayTimes.smooth(x - whole), chance(whole, k), chance(whole + 1.0D, k));
    }
}
