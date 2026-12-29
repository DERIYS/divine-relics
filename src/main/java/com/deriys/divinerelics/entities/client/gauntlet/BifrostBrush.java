package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.function.DoubleToIntFunction;
import java.util.function.DoubleUnaryOperator;

/**
 * What the light of the Bifrost is drawn with: thin lines and little squares. They cover what is behind them instead of adding light to it, or they would turn white in front of the sky.
 *
 * @param eye    all places are seen from there
 * @param left   of the picture
 * @param up     of the picture
 * @param canvas for light in the world, or {@code null} for light right in front of the own eyes
 */
@OnlyIn(Dist.CLIENT)
public record BifrostBrush(MultiBufferSource buffers, Matrix4f pose, Vec3 eye, Vec3 left, Vec3 up, @Nullable Canvas canvas) {
    private static final double FAINTEST = 0.02D;
    /** Lines far away are drawn wider, or they would flicker. */
    private static final double THINNEST = 0.0012D;
    private static final double OWN_LINES = 0.7D;
    private static final int CORNERS = 56;

    public static BifrostBrush inWorld(Canvas canvas) {
        return new BifrostBrush(canvas.buffers(), canvas.view.pose, canvas.view.eye, canvas.view.left, canvas.view.up, canvas);
    }

    /** In front of the own eyes: to the right, up, and towards the eyes. */
    static BifrostBrush inOwnView(MultiBufferSource buffers, Matrix4f pose) {
        return new BifrostBrush(buffers, pose, Vec3.ZERO, new Vec3(-1.0D, 0.0D, 0.0D), new Vec3(0.0D, 1.0D, 0.0D), null);
    }

    /** Whether it is drawn in the world, but one looks through the eyes of a player. */
    boolean isFirstPerson() {
        return this.canvas != null && this.canvas.view.firstPerson;
    }

    private void corner(VertexConsumer buffer, Vec3 seen, int color, double strong) {
        buffer.vertex(this.pose, (float) seen.x, (float) seen.y, (float) seen.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0D * Mth.clamp(strong, 0.0D, 1.0D))).endVertex();
    }

    /** Four corners in one go. */
    public void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double strong) {
        VertexConsumer buffer = this.buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        this.corner(buffer, a.subtract(this.eye), color, strong);
        this.corner(buffer, b.subtract(this.eye), color, strong);
        this.corner(buffer, c.subtract(this.eye), color, strong);
        this.corner(buffer, d.subtract(this.eye), color, strong);
    }

    /** A line through many points that always shows its broad side. Everything else depends on how far along the line it is, from 0 to 1. */
    public void line(Vec3[] way, DoubleUnaryOperator width, DoubleToIntFunction color, DoubleUnaryOperator strong) {
        VertexConsumer buffer = this.buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        int last = way.length - 1;
        Vec3 before = Vec3.ZERO;
        Vec3 sideBefore = Vec3.ZERO;
        double strongBefore = 0.0D;
        for (int i = 0; i <= last; i++) {
            double part = (double) i / last;
            Vec3 place = way[i].subtract(this.eye);
            Vec3 side = way[Math.min(last, i + 1)].subtract(way[Math.max(0, i - 1)]).cross(place).normalize()
                    .scale(Math.max(width.applyAsDouble(part) * (this.isFirstPerson() ? OWN_LINES : 1.0D), place.length() * THINNEST));
            double now = strong.applyAsDouble(part);
            if (i > 0 && (now > FAINTEST || strongBefore > FAINTEST)) {
                int shade = color.applyAsInt(part);
                this.corner(buffer, before.subtract(sideBefore), shade, strongBefore);
                this.corner(buffer, before.add(sideBefore), shade, strongBefore);
                this.corner(buffer, place.add(side), shade, now);
                this.corner(buffer, place.subtract(side), shade, now);
            }
            before = place;
            sideBefore = side;
            strongBefore = now;
        }
    }

    /** A thin circle that turns to whoever looks. */
    public void hoop(Vec3 middle, double radius, double width, int color, double strong) {
        Vec3[] way = new Vec3[CORNERS + 1];
        for (int i = 0; i <= CORNERS; i++) {
            double angle = Mth.TWO_PI * i / CORNERS;
            way[i] = middle.add(this.left.scale(Math.cos(angle) * radius)).add(this.up.scale(Math.sin(angle) * radius));
        }
        this.line(way, part -> width, part -> color, part -> strong);
    }

    public void square(Vec3 place, double half, int color, double strong) {
        Vec3 a = this.left.scale(half);
        Vec3 b = this.up.scale(half);
        this.face(place.add(a).add(b), place.add(a).subtract(b), place.subtract(a).subtract(b), place.subtract(a).add(b), color, strong);
    }

    /** Light in the air. */
    public void glow(Vec3 place, double half, int color, double strong) {
        if (this.canvas != null) {
            this.canvas.glow(place, half, color, strong);
            return;
        }
        Vec3 a = this.left.scale(half);
        Vec3 b = this.up.scale(half);
        FireRenderType.picture(this.buffers.getBuffer(FireRenderType.LIGHT), this.pose, FireRenderType.GLOW, place.add(a).add(b), place.add(a).subtract(b), place.subtract(a).subtract(b), place.subtract(a).add(b), color,
                (float) Mth.clamp(strong, 0.0D, 1.0D), LightTexture.FULL_BRIGHT);
    }
}
