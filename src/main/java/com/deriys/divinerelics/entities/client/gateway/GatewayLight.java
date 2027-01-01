package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.gateway.GatewayState;
import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.DoubleUnaryOperator;

/**
 * The light of a Mystic Gateway: a thin line that draws the door into the air before the stones come, the two beams that climb up its edges when a realm opens, and the door of light between them. For a closed realm
 * the beams climb a third of the way and die.
 */
@OnlyIn(Dist.CLIENT)
final class GatewayLight {
    /** The door: how high the middle of its round top is, how wide that is, and the sill. */
    private static final double ROUND = 26.0D;
    private static final double RADIUS = 13.0D;
    private static final double SILL = 2.5D;
    /** From the ground up one edge to the middle of the top. */
    private static final double LONG = ROUND - SILL + RADIUS * Math.PI / 2.0D;
    private static final int PARTS = 36;
    /** The light fades so many ticks after the door has closed. */
    private static final double FADES = 8.0D;
    private static final double SLIDES = 0.22D;
    private static final double FRONT = -4.5D;
    private static final double BACK = 2.6D;

    private GatewayLight() {
    }

    static void draw(MysticGatewayEntity gateway, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        GatewayState state = gateway.getState();
        if (state == GatewayState.BROKEN) {
            return;
        }
        GatewayPlace place = new GatewayPlace(gateway, poseStack);
        double seconds = gateway.getAge(partialTick) / 20.0D;
        if (state == GatewayState.FALLING) {
            GatewayDust.falling(buffers.getBuffer(UnshadedRenderType.LIGHTNING), place, seconds, brightness(light));
            return;
        }
        double now = GatewayTimes.seconds(gateway, partialTick);
        double open = state == GatewayState.OPEN ? gateway.isWayBack() ? 1.0D : GatewayTimes.part(seconds, 0.0D, SLIDES) : gateway.hasJustClosed() ? 1.0D - GatewayTimes.part(seconds * 20.0D, 0.0D, FADES) : 0.0D;
        if (open > 0.0D) {
            DoorOfLight.draw(place, buffers, open, now, FRONT, BACK);
        }
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        double grown = Math.max(open > 0.0D ? 1.0D : state == GatewayState.OPENING ? GatewayTimes.part(seconds, 1.0D, 4.3D) : 0.0D, tries(gateway.getRefusedAge(partialTick) / 20.0D)) * LONG;
        double strong = state == GatewayState.OPEN || state == GatewayState.OPENING ? 1.0D : open > 0.0D ? open : 1.0D;
        if (grown > 0.5D) {
            beams(buffer, place, grown, now, strong, FRONT);
            if (open > 0.0D) {
                beams(buffer, place, grown, now, strong, BACK + 1.4D);
            }
        }
        if (state == GatewayState.ASSEMBLING) {
            outline(buffer, place, seconds);
            GatewayDust.assembling(buffer, place, seconds, brightness(light));
        } else if (state == GatewayState.OPENING) {
            GatewayDust.opening(buffer, place, seconds);
        }
    }

    /** Dust is only as bright as the light around it. */
    private static double brightness(int light) {
        return 0.25D + 0.75D * Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15.0D;
    }

    /** How far the beams get when a realm is closed. */
    private static double tries(double since) {
        if (since < 0.15D || since >= 1.5D) {
            return 0.0D;
        }
        double up = Math.sin(Math.min(1.0D, (since - 0.15D) / 0.45D) * Math.PI / 2.0D);
        double dies = since > 0.75D ? Math.max(0.0D, 1.0D - (since - 0.75D) / 0.5D) : 1.0D;
        return 0.34D * up * dies * ((int) (since * 22.0D) % 5 == 3 ? 0.8D : 1.0D);
    }

    private static void beams(VertexConsumer buffer, GatewayPlace place, double grown, double now, double strong, double z) {
        for (int side = -1; side <= 1; side += 2) {
            beam(buffer, place, side, grown, now, strong, 1.5D, z - 0.5D, 0x6B9EFF);
            beam(buffer, place, side, grown, now, strong, 1.0D, z - 0.7D, 0xBDDEFF);
            beam(buffer, place, side, grown, now, strong, 0.5D, z - 0.9D, 0xFFFFFF);
        }
    }

    private static void beam(VertexConsumer buffer, GatewayPlace place, int side, double grown, double now, double strong, double wide, double z, int color) {
        double top = Math.min(LONG, grown + (wide < 0.8D ? 1.5D : 0.0D));
        line(buffer, place, side, top, 0.3D, z, s -> wide * (1.0D + 0.10D * Math.sin(now * 23.0D + s * 0.5D + side)) * (grown < LONG ? Math.min(1.0D, (top - s) / 3.0D + 0.25D) : 1.0D), color, strong);
    }

    private static void outline(VertexConsumer buffer, GatewayPlace place, double t) {
        double grow = GatewayTimes.part(t, 0.2D, 0.78D);
        double keep = 1.0D - GatewayTimes.smooth(GatewayTimes.part(t, 1.45D, 1.8D));
        if (grow > 0.0D && keep > 0.0D) {
            double head = LONG * (1.0D - Math.pow(1.0D - grow, 1.6D));
            for (int side = -1; side <= 1; side += 2) {
                line(buffer, place, side, head, 0.5D, -4.4D, s -> 0.75D * (grow < 1.0D && s > head - 4.0D ? 1.7D : 1.0D) * keep, 0x428CFA, 1.0D);
                line(buffer, place, side, head, 0.5D, -4.6D, s -> 0.32D * (grow < 1.0D && s > head - 4.0D ? 1.7D : 1.0D) * keep, 0xD1EDFF, 1.0D);
            }
        }
    }

    /** Along the edge of the door, from the sill up one side and round to the middle of the top. */
    private static void line(VertexConsumer buffer, GatewayPlace place, int side, double to, double outside, double z, DoubleUnaryOperator wide, int color, double strong) {
        Vec3 innerBefore = null;
        Vec3 outerBefore = null;
        for (int i = 0; i <= PARTS; i++) {
            double s = to * i / PARTS;
            boolean isStraight = s < ROUND - SILL;
            double angle = isStraight ? 0.0D : (s - ROUND + SILL) / RADIUS;
            double x = Math.cos(angle) * (RADIUS + outside);
            double y = isStraight ? SILL + s : ROUND + Math.sin(angle) * (RADIUS + outside);
            double half = wide.applyAsDouble(s);
            Vec3 inner = place.at(side * (x - Math.cos(angle) * half), y - Math.sin(angle) * half, z);
            Vec3 outer = place.at(side * (x + Math.cos(angle) * half), y + Math.sin(angle) * half, z);
            if (innerBefore != null) {
                UnshadedRenderType.corner(buffer, place.pose, innerBefore, color, strong);
                UnshadedRenderType.corner(buffer, place.pose, inner, color, strong);
                UnshadedRenderType.corner(buffer, place.pose, outer, color, strong);
                UnshadedRenderType.corner(buffer, place.pose, outerBefore, color, strong);
            }
            innerBefore = inner;
            outerBefore = outer;
        }
    }
}
