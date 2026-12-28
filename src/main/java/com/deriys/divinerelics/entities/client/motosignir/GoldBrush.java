package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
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

/**
 * What the sound of Motosignir is drawn with: thin golden lines and clear faces. They cover what is behind them instead of adding light to it, or they would turn white in front of the
 * sky, and unlike most effects of the mod they may be very faint.
 *
 * @param eye         all places are seen from there
 * @param left        of the picture
 * @param up          of the picture
 * @param firstPerson whether one looks through a player's eyes
 */
@OnlyIn(Dist.CLIENT)
record GoldBrush(MultiBufferSource buffers, Matrix4f pose, Vec3 eye, Vec3 left, Vec3 up, boolean firstPerson) {
    static final int GOLD = 0xFFCC57;
    static final int PALE = 0xFFF2C7;
    static final int AMBER = 0xED9929;
    static final double LEAST = 0.03D;
    /** Lines far away are drawn wider, or they would flicker. */
    private static final double THINNEST = 0.0013D;

    /** A line along a closed way. */
    record Line(double width, int color, double strong) {
    }

    static GoldBrush of(Canvas canvas) {
        return new GoldBrush(canvas.buffers(), canvas.view.pose, canvas.view.eye, canvas.view.left, canvas.view.up, canvas.view.firstPerson);
    }

    /** Whatever passes right in front of the eye fades, or a thin line would become a thick band: 0 up to the first distance, 1 so much farther away. */
    static double near(double far, double from, double over) {
        return Curves.smooth((far - from) / over);
    }

    private static void corner(VertexConsumer buffer, Matrix4f pose, Vec3 seen, int color, double strong) {
        buffer.vertex(pose, (float) seen.x, (float) seen.y, (float) seen.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0D * Mth.clamp(strong, 0.0D, 1.0D))).endVertex();
    }

    /** Four corners in one go, each with its own strength. */
    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double strongA, double strongB, double strongC, double strongD) {
        this.seen(a.subtract(this.eye), b.subtract(this.eye), c.subtract(this.eye), d.subtract(this.eye), color, strongA, strongB, strongC, strongD);
    }

    private void seen(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double strongA, double strongB, double strongC, double strongD) {
        VertexConsumer buffer = this.buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        corner(buffer, this.pose, a, color, strongA);
        corner(buffer, this.pose, b, color, strongB);
        corner(buffer, this.pose, c, color, strongC);
        corner(buffer, this.pose, d, color, strongD);
    }

    /** Closed lines on the same way that always show their broad side. */
    void loops(Vec3[] way, Line... lines) {
        int count = way.length;
        Vec3[] places = new Vec3[count];
        Vec3[] sides = new Vec3[count];
        double[] thinnest = new double[count];
        double[] near = new double[count];
        for (int i = 0; i < count; i++) {
            places[i] = way[i].subtract(this.eye);
            sides[i] = way[(i + 1) % count].subtract(way[(i + count - 1) % count]).cross(places[i]).normalize();
            double far = places[i].length();
            thinnest[i] = far * THINNEST;
            near[i] = near(far, 0.8D, 1.6D);
        }
        for (Line line : lines) {
            if (line.strong < LEAST) {
                continue;
            }
            for (int i = 0; i < count; i++) {
                int next = (i + 1) % count;
                double strong = line.strong * near[i];
                double then = line.strong * near[next];
                if (strong > 0.02D || then > 0.02D) {
                    Vec3 side = sides[i].scale(Math.max(line.width, thinnest[i]));
                    Vec3 after = sides[next].scale(Math.max(line.width, thinnest[next]));
                    this.seen(places[i].subtract(side), places[i].add(side), places[next].add(after), places[next].subtract(after), line.color, strong, strong, then, then);
                }
            }
        }
    }

    /** A golden line with a pale core. */
    void gilded(Vec3[] way, double width, double strong) {
        this.loops(way, new Line(width * 1.7D, GOLD, strong * 0.55D), new Line(width, GOLD, strong), new Line(width * 0.42D, PALE, strong));
    }

    /** A pointed line from its tail to its head. */
    void ray(Vec3 tail, Vec3 head, double width, int color, double strong) {
        if (strong < LEAST) {
            return;
        }
        Vec3 a = tail.subtract(this.eye);
        Vec3 b = head.subtract(this.eye);
        Vec3 side = b.subtract(a).cross(b).normalize().scale(Math.max(width, b.length() * THINNEST));
        Vec3 middle = a.lerp(b, 0.7D);
        this.seen(a, middle.add(side.scale(0.8D)), b.add(side.scale(0.35D)), b.subtract(side.scale(0.35D)), color, 0.0D, strong, strong, strong);
        this.seen(a, b.subtract(side.scale(0.35D)), middle.subtract(side.scale(0.8D)), a, color, 0.0D, strong, strong, 0.0D);
    }

    /** A bright square, for the point where metal meets metal. */
    void square(Vec3 place, double half, int color, double strong) {
        Vec3 middle = place.subtract(this.eye);
        Vec3 a = this.left.scale(half);
        Vec3 b = this.up.scale(half);
        this.seen(middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b), middle.subtract(a).add(b), color, strong, strong, strong, strong);
    }

    /** Light in the air. */
    void glow(Vec3 place, double half, int color, double strong) {
        Vec3 middle = place.subtract(this.eye);
        Vec3 a = this.left.scale(half);
        Vec3 b = this.up.scale(half);
        FireRenderType.picture(this.buffers.getBuffer(FireRenderType.LIGHT), this.pose, FireRenderType.GLOW, middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b), middle.subtract(a).add(b), color,
                (float) Mth.clamp(strong, 0.0D, 1.0D), LightTexture.FULL_BRIGHT);
    }
}
