package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The shapes that only the cyan light in the Traveller's sword takes: rings on the ground, scratches that glow, and the wings of his charge. */
@OnlyIn(Dist.CLIENT)
final class SwordLight {
    static final FireColors.Palette PALETTE = new FireColors.Palette(new int[]{0xF0FFFF, 0x9CF7F4, 0x54E4E4, 0x1BB5C0, 0x0B7F8C}, new double[]{0.80D, 0.56D, 0.36D, 0.20D}, 0.55D);
    static final int BRIGHT = 0xF0FFFF;
    static final int CYAN = 0x6EF2F0;
    static final int DEEP = 0x0DA8B3;
    static final Shapes.Tone SEIDR = new Shapes.Tone(PALETTE, BRIGHT, CYAN, DEEP);
    /** The heart of the charge. */
    private static final FireColors.Palette GOLD = new FireColors.Palette(new int[]{0xFFFBE0, 0xFFE89A, 0xFFC94A, 0xF09A22}, new double[]{0.62D, 0.34D, 0.20D}, 0.55D);
    private static final int EMBER = 0xFF9E1F;
    private static final int HOT_EMBER = 0xFFDB59;
    private static final int[] SCRATCH = {0xFFDB80, 0xFF8524, 0xFF570F};
    /** So high above the ground lies what must not sink into it. */
    private static final double ABOVE = 0.045D;

    private SwordLight() {
    }

    // ---------------------------------------------------------------- in the air

    /** The short white star where something is struck. */
    static void star(Canvas canvas, Vec3 place, double size, double part) {
        double now = size * (0.6D + 0.5D * part) * (1.0D - 0.5D * part);
        canvas.spot(place, 0.30D * now, BRIGHT, 1.0D - 0.5D * part);
        for (Vec3 way : new Vec3[]{canvas.view.up, canvas.view.left}) {
            for (int side = -1; side <= 1; side += 2) {
                canvas.dart(place.add(way.scale(side * 0.9D * now)), place, 0.12D * now, BRIGHT, 1.0D);
            }
        }
    }

    // ---------------------------------------------------------------- on the ground

    /** A clear, flat ring, brightest at its outer edge. */
    static void ring(Canvas canvas, Vec3 middle, double radius, double width, double strong) {
        int corners = Mth.clamp((int) Math.round(radius * 9.0D), 28, 60);
        Vec3[] out = new Vec3[corners + 1];
        double[] heights = new double[corners + 1];
        for (int i = 0; i <= corners; i++) {
            out[i] = Shapes.around(Mth.TWO_PI * (i % corners) / corners);
            heights[i] = canvas.ground(middle.add(out[i].scale(radius)), middle.y).y + ABOVE;
        }
        strip(canvas, middle, out, heights, radius - 3.0D * width, radius, CYAN, 0.0D, 0.55D * strong);
        strip(canvas, middle, out, heights, radius, radius + width, BRIGHT, strong, strong);
        strip(canvas, middle, out, heights, radius + width, radius + 2.0D * width, CYAN, 0.5D * strong, 0.0D);
    }

    private static void strip(Canvas canvas, Vec3 middle, Vec3[] out, double[] heights, double inner, double outer, int color, double innerStrong, double outerStrong) {
        VertexConsumer buffer = canvas.buffers().getBuffer(FireRenderType.SOFT);
        for (int i = 0; i < out.length - 1; i++) {
            corner(canvas, buffer, middle, out[i], heights[i], inner, color, innerStrong);
            corner(canvas, buffer, middle, out[i], heights[i], outer, color, outerStrong);
            corner(canvas, buffer, middle, out[i + 1], heights[i + 1], outer, color, outerStrong);
            corner(canvas, buffer, middle, out[i + 1], heights[i + 1], inner, color, innerStrong);
        }
    }

    private static void corner(Canvas canvas, VertexConsumer buffer, Vec3 middle, Vec3 out, double height, double far, int color, double strong) {
        double from = Math.max(0.0D, far);
        Vec3 place = new Vec3(middle.x + out.x * from, height, middle.z + out.z * from).subtract(canvas.view.eye);
        FireRenderType.vertex(buffer, canvas.view.pose, place, FireRenderType.WHITE.x() + 2.0F, FireRenderType.WHITE.y() + 2.0F, color, (float) Mth.clamp(strong, 0.0D, 1.0D), LightTexture.FULL_BRIGHT);
    }

    /** A thin jagged ring that changes its shape all the time. */
    static void jaggedRing(Canvas canvas, Vec3 middle, double radius, double seed, double strong) {
        int corners = 44;
        double beat = Math.floor(canvas.now() / 2.0D) * 0.31D + seed;
        Vec3[] points = new Vec3[corners + 3]; // a line fades at its ends, so the ends lie over each other
        for (int i = 0; i < points.length; i++) {
            int corner = i % corners;
            double far = radius * (1.0D + 0.10D * (chance(beat, corner) - 0.5D) + 0.05D * (chance(seed, corner + 60) - 0.5D));
            Vec3 foot = canvas.ground(middle.add(Shapes.around(Mth.TWO_PI * corner / corners).scale(far)), middle.y);
            points[i] = foot.add(0.0D, 0.06D + 0.10D * chance(beat, corner + 90), 0.0D);
        }
        canvas.ribbon(points, 0.055D, CYAN, 0.8D * strong, false);
        canvas.ribbon(points, 0.022D, BRIGHT, strong, false);
    }

    private static double chance(double seed, int number) {
        double x = Math.sin(seed * 127.1D + number * 311.7D + 0.5D) * 43758.5453D;
        return x - Math.floor(x);
    }

    /** The glowing line that the point of his sword has scratched into the ground. */
    static void groove(Canvas canvas, Vec3[] points, double strong) {
        canvas.ribbon(points, 0.055D, SCRATCH[2], 0.30D * strong, false);
        canvas.ribbon(points, 0.032D, SCRATCH[1], 0.55D * strong, false);
        canvas.ribbon(points, 0.016D, SCRATCH[0], strong, false);
    }

    static int scratchColor(int number) {
        return SCRATCH[Math.floorMod(number, SCRATCH.length)];
    }

    // ---------------------------------------------------------------- the charge

    /**
     * Two wings of light with a yellow heart that stand up from the ground at the point of his sword and run along with it.
     *
     * @param foot  below the point, on the ground
     * @param ahead the way he runs
     * @param part  how much of their life is over, from 0 to 1
     */
    static void wings(Canvas canvas, Vec3 foot, Vec3 ahead, double age, double part) {
        Vec3 right = new Vec3(-ahead.z, 0.0D, ahead.x);
        double strong = Curves.smooth(age / 1.5D) * (1.0D - Curves.smooth((part - 0.72D) / 0.28D));
        double grown = 0.75D + 0.45D * Curves.smooth(part * 1.6D);
        double[][] feathers = {{0.78D, 0.74D, 0.40D, 0.40D}, {0.46D, 0.30D, 0.10D, 0.24D}}; // how far aside, how high, how far back, how broad
        for (int side = -1; side <= 1; side += 2) {
            for (double[] feather : feathers) {
                double flutters = 1.0D + 0.12D * Math.sin(canvas.now() * 2.3D + side * feather[0] * 9.0D);
                Vec3[] points = new Vec3[6];
                for (int i = 0; i < points.length; i++) {
                    double along = i / 5.0D;
                    points[i] = foot.add(right.scale(side * feather[0] * grown * along)).subtract(ahead.scale(feather[2] * grown * along))
                            .add(0.0D, 0.06D + feather[1] * grown * flutters * Math.pow(along, 1.6D), 0.0D);
                }
                canvas.band(points, u -> feather[3] * grown * (0.35D + 0.65D * Math.sin(Math.PI * Math.min(1.0D, 0.18D + 0.82D * u))) * (1.0D - 0.35D * u), u -> 0.95D * strong, 3.0D + side, PALETTE, 12.0D);
            }
        }
        for (int side = -1; side <= 1; side++) {
            Vec3[] points = new Vec3[4];
            for (int i = 0; i < points.length; i++) {
                double along = i / 3.0D;
                points[i] = foot.add(right.scale(side * 0.24D * grown * along)).subtract(ahead.scale(0.06D * along)).add(0.0D, 0.05D + (side == 0 ? 0.36D : 0.24D) * grown * along, 0.0D);
            }
            canvas.band(points, u -> 0.13D * grown * (1.0D - 0.8D * u), u -> strong, 7.0D + side, GOLD, 12.0D);
        }
        Vec3 heart = foot.add(ahead.scale(0.06D)).add(0.0D, 0.16D, 0.0D);
        canvas.glow(heart, 0.80D * grown, EMBER, strong);
        canvas.glow(heart, 0.42D * grown, HOT_EMBER, strong);
        canvas.shine(foot, 1.9D * grown, FireWheelEffects.heights(canvas.level, foot, 1.9D * grown), CYAN, 0.55D * strong);
    }
}
