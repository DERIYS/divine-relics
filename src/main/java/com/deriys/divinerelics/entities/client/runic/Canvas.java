package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.CameraView;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.util.GroundSurface;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Arrays;
import java.util.List;

/**
 * What the effects of the runic attacks are drawn with in one frame. All places are in the world. Solid things and sheets of frost, fire and wind are drawn first, light and
 * thin lines of air at the very end.
 */
@OnlyIn(Dist.CLIENT)
public final class Canvas {
    public static final ResourceLocation ICE = new ResourceLocation("block/packed_ice");
    public static final ResourceLocation STONE = new ResourceLocation("block/stone");
    /** The heights of ground that is flat. */
    static final float[] FLAT = new float[24];
    /** How many little squares a sheet has in every block, close by and farther away. */
    private static final int FINE = 10;
    private static final int COARSE = 6;
    private static final double FAR_AWAY = 14.0D;
    private static final double OWN_LINES = 0.72D;
    private static final int ICE_SHIMMERS = 11;
    private static final List<Side> SIDES = Arrays.stream(Direction.values()).map(Side::of).toList();

    public final CameraView view;
    public final ClientLevel level;
    public final float partialTick;
    private final MultiBufferSource buffers;
    private final boolean solid;

    public Canvas(CameraView view, ClientLevel level, MultiBufferSource buffers, float partialTick, boolean solid) {
        this.view = view;
        this.level = level;
        this.buffers = buffers;
        this.partialTick = partialTick;
        this.solid = solid;
    }

    /** Whether solid things are drawn right now, or light. */
    public boolean isSolid() {
        return this.solid;
    }

    /** The clock of the effects, in ticks. */
    public double now() {
        return this.view.now;
    }

    public double seconds() {
        return this.view.now / 20.0D;
    }

    public MultiBufferSource buffers() {
        return this.buffers;
    }

    public int lightAt(Vec3 place) {
        return LevelRenderer.getLightColor(this.level, new BlockPos(place));
    }

    /** Ice catches a little light even in the dark. */
    public static int icy(int light) {
        return LightTexture.pack(Math.max(LightTexture.block(light), ICE_SHIMMERS), LightTexture.sky(light));
    }

    // ---------------------------------------------------------------- light

    private void lit(VertexConsumer buffer, Vec3 place, int color, double alpha) {
        FireRenderType.vertex(buffer, this.view.pose, place, FireRenderType.WHITE.x() + 2.0F, FireRenderType.WHITE.y() + 2.0F, color, (float) Mth.clamp(alpha, 0.0D, 1.0D), LightTexture.FULL_BRIGHT);
    }

    /** Light that shines in the air. */
    public void glow(Vec3 place, double size, int color, double strong) {
        Vec3 middle = place.subtract(this.view.eye);
        double far = middle.length();
        double bright = strong;
        double half = size;
        if (this.view.firstPerson) { // one's own light must not blind
            bright *= 0.62D * Curves.smooth((far - 0.3D) / 1.4D);
            half *= Math.min(1.0D, 0.35D + far * 0.22D);
        }
        if (bright < 0.02D) {
            return;
        }
        Vec3 a = this.view.left.scale(half);
        Vec3 b = this.view.up.scale(half);
        FireRenderType.picture(this.buffers.getBuffer(FireRenderType.LIGHT), this.view.pose, FireRenderType.GLOW, middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b),
                middle.subtract(a).add(b), color, (float) Math.min(1.0D, bright), LightTexture.FULL_BRIGHT);
    }

    /** @param heights how high the ground is around the place, see {@link RunicEffects#heights}, or {@link #FLAT} where that does not matter */
    public void shine(Vec3 ground, double radius, float[] heights, int color, double strong) {
        double bright = this.view.firstPerson ? strong * 0.6D : strong;
        if (bright < 0.02D) {
            return;
        }
        VertexConsumer buffer = this.buffers.getBuffer(FireRenderType.LIGHT);
        Vec3 middle = ground.subtract(this.view.eye).add(0.0D, 0.03D, 0.0D);
        FireRenderType.Tile tile = FireRenderType.GLOW;
        float u = tile.x() + 16.0F;
        float v = tile.y() + 16.0F;
        int corners = heights.length;
        for (int i = 0; i < corners; i += 2) { // two slices of the disc in each quad
            FireRenderType.vertex(buffer, this.view.pose, middle, u, v, color, (float) Math.min(1.0D, bright), LightTexture.FULL_BRIGHT);
            for (int j = i; j <= i + 2; j++) {
                int corner = j % corners;
                double angle = Mth.TWO_PI * corner / corners;
                FireRenderType.vertex(buffer, this.view.pose, middle.add(Math.cos(angle) * radius, heights[corner], Math.sin(angle) * radius), u + 15.0F * (float) Math.cos(angle), v + 15.0F * (float) Math.sin(angle), color,
                        (float) Math.min(1.0D, bright), LightTexture.FULL_BRIGHT);
            }
        }
    }

    /** A pointed line of light from its tail to its head. */
    public void dart(Vec3 tail, Vec3 head, double width, int color, double strong) {
        Vec3 a = tail.subtract(this.view.eye);
        Vec3 b = head.subtract(this.view.eye);
        double far = b.length();
        double bright = strong;
        double half = width;
        if (this.view.firstPerson) {
            bright *= Curves.smooth((far - 0.7D) / 2.4D);
            half *= Math.min(1.0D, 0.3D + far * 0.16D);
        }
        if (bright < 0.03D) {
            return;
        }
        Vec3 side = b.subtract(a).cross(b).normalize().scale(Math.max(half, far * 0.0012D));
        Vec3 middle = a.lerp(b, 0.72D);
        VertexConsumer buffer = this.buffers.getBuffer(FireRenderType.LIGHT);
        this.lit(buffer, a, color, 0.0D);
        this.lit(buffer, middle.add(side), color, bright);
        this.lit(buffer, b, color, bright);
        this.lit(buffer, middle.subtract(side), color, bright);
    }

    // ---------------------------------------------------------------- lines of air

    /**
     * A thin line through many points that always shows its broad side.
     *
     * @param tail whether it fades towards its end
     */
    public void ribbon(Vec3[] points, double width, int color, double strong, boolean tail) {
        int count = points.length;
        if (strong <= 0.01D) {
            return;
        }
        Vec3[] places = new Vec3[count];
        Vec3[] sides = new Vec3[count];
        double[] alphas = new double[count];
        for (int i = 0; i < count; i++) {
            places[i] = points[i].subtract(this.view.eye);
            double far = places[i].length();
            Vec3 way = points[Math.min(count - 1, i + 1)].subtract(points[Math.max(0, i - 1)]);
            double near = Curves.smooth((far - 0.5D) / 1.6D);
            double part = (double) i / (count - 1);
            sides[i] = way.cross(places[i]).normalize().scale(Math.max(width * (this.view.firstPerson ? OWN_LINES : 1.0D), far * 0.0014D) * (tail ? 1.0D - 0.6D * part : 1.0D));
            alphas[i] = strong * near * (tail ? Math.pow(1.0D - part, 1.15D) : Math.min(1.0D, (count - 1 - i) * 0.6D + 0.1D) * Math.min(1.0D, i * 0.6D + 0.1D));
        }
        VertexConsumer buffer = this.buffers.getBuffer(FireRenderType.SOFT);
        for (int i = 0; i < count - 1; i++) {
            if (alphas[i] + alphas[i + 1] >= 0.2D) { // the game leaves out what is fainter than a tenth
                this.lit(buffer, places[i].subtract(sides[i]), color, alphas[i]);
                this.lit(buffer, places[i].add(sides[i]), color, alphas[i]);
                this.lit(buffer, places[i + 1].add(sides[i + 1]), color, alphas[i + 1]);
                this.lit(buffer, places[i + 1].subtract(sides[i + 1]), color, alphas[i + 1]);
            }
        }
    }

    // ---------------------------------------------------------------- sheets of frost, fire and wind

    /**
     * An edge across a sheet.
     *
     * @param along how far along the sheet it is, in blocks
     * @param tall  how long the edge itself is
     * @param power how dense the sheet is there, from 0 to 1
     */
    public record Edge(Vec3 low, Vec3 high, double along, double tall, double power) {
    }

    /**
     * A sheet of something that streams: made of little squares that are there or not, like everything in this world.
     *
     * @param speed how fast it streams
     * @param beam  whether it is brightest in the middle, and not at its upper edge
     */
    public void sheet(Edge a, Edge b, double seed, double speed, boolean beam, FireColors.Palette palette) {
        if (a.power + b.power < 0.05D) {
            return;
        }
        Vec3 aLow = a.low.subtract(this.view.eye);
        Vec3 aHigh = a.high.subtract(this.view.eye);
        Vec3 bLow = b.low.subtract(this.view.eye);
        Vec3 bHigh = b.high.subtract(this.view.eye);
        int fine = aLow.lengthSqr() > FAR_AWAY * FAR_AWAY ? COARSE : FINE;
        int rows = Mth.clamp((int) Math.round(Math.max(a.tall, b.tall) * fine), beam ? 4 : 3, 20);
        double time = this.seconds() * speed;
        double length = b.along - a.along;
        if (Math.abs(length) < 1.0E-4D) {
            return;
        }
        VertexConsumer buffer = this.buffers.getBuffer(FireRenderType.FIRE);
        double from = Math.min(a.along, b.along);
        double to = Math.max(a.along, b.along);
        int[] colors = new int[rows];
        for (int column = Mth.floor(from * fine); column < to * fine; column++) {
            double part0 = (Math.max(from, (double) column / fine) - a.along) / length;
            double part1 = (Math.min(to, (column + 1.0D) / fine) - a.along) / length;
            double power = Mth.lerp((part0 + part1) * 0.5D, a.power, b.power);
            if (power < 0.03D || Math.abs(part1 - part0) < 1.0E-5D) {
                continue;
            }
            double x = (double) column / fine;
            for (int row = 0; row < rows; row++) {
                double y = (row + 0.5D) / rows;
                double noise = FireColors.noise(x * 1.5D - time + seed, y * 3.2D + seed) * 0.62D + FireColors.noise(x * 4.0D - time * 1.6D, y * 8.0D + seed * 3.0D) * 0.38D;
                double value = beam ? (1.0D - Math.abs(y - 0.5D) * 2.0D) * 1.05D + (noise - 0.55D) * 0.9D - 0.06D
                        : (0.30D + 0.85D * y) * Curves.smooth(y / 0.1D) * (0.55D + 0.6D * noise) + (noise - 0.62D) * 0.75D;
                value = value * power - (1.0D - power) * 0.35D;
                colors[row] = value < 0.13D ? -1 : palette.pick(value * 1.12D);
            }
            Vec3 low0 = aLow.lerp(bLow, part0);
            Vec3 high0 = aHigh.lerp(bHigh, part0);
            Vec3 low1 = aLow.lerp(bLow, part1);
            Vec3 high1 = aHigh.lerp(bHigh, part1);
            for (int row = 0; row < rows; ) { // squares of the same colour become one
                int until = row + 1;
                while (until < rows && colors[until] == colors[row]) {
                    until++;
                }
                if (colors[row] >= 0) {
                    double y0 = (double) row / rows;
                    double y1 = (double) until / rows;
                    FireRenderType.plain(buffer, this.view.pose, low0.lerp(high0, y1), low0.lerp(high0, y0), low1.lerp(high1, y0), low1.lerp(high1, y1), colors[row]);
                }
                row = until;
            }
        }
    }

    public interface Along {
        /** @param part from 0 at the first point to 1 at the last one */
        double at(double part);
    }

    /** A band of streaming fire, frost or air through many points, brightest in the middle. */
    public void band(Vec3[] points, Along width, Along power, double seed, FireColors.Palette palette, double speed) {
        Edge last = null;
        double along = 0.0D;
        int count = points.length;
        for (int i = 0; i < count; i++) {
            Vec3 way = points[Math.min(count - 1, i + 1)].subtract(points[Math.max(0, i - 1)]);
            double part = (double) i / (count - 1);
            double half = width.at(part);
            Vec3 side = way.cross(points[i].subtract(this.view.eye)).normalize().scale(half);
            along += i == 0 ? 0.0D : points[i].distanceTo(points[i - 1]);
            Edge edge = new Edge(points[i].subtract(side), points[i].add(side), along, half * 2.0D, power.at(part));
            if (last != null) {
                this.sheet(last, edge, seed, speed, true, palette);
            }
            last = edge;
        }
    }

    // ---------------------------------------------------------------- blocks

    public static TextureAtlasSprite sprite(ResourceLocation block) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(block);
    }

    /**
     * A box with the picture of a block on it, whose pixels keep about their size.
     *
     * @param middle of the box
     * @param size   along its own three directions
     */
    public void box(Vec3 middle, Turn turn, Vec3 size, TextureAtlasSprite picture, int color, int light, double seed) {
        Vec3 place = middle.subtract(this.view.eye);
        double near = this.view.near(place, 0.6D, 1.6D);
        if (near < 0.05D) {
            return;
        }
        PoseStack poseStack = this.view.poseStack;
        poseStack.pushPose();
        poseStack.translate(place.x, place.y, place.z);
        PlayerPose.turn(poseStack, turn);
        poseStack.scale((float) (size.x * near), (float) (size.y * near), (float) (size.z * near));
        VertexConsumer buffer = this.buffers.getBuffer(Sheets.cutoutBlockSheet());
        Matrix4f pose = poseStack.last().pose();
        float red = shade(color >> 16);
        float green = shade(color >> 8);
        float blue = shade(color);
        for (Side side : SIDES) {
            double wide = Mth.clamp(16.0D * (Math.abs(side.a.x) * size.x + Math.abs(side.a.z) * size.z), 1.0D, 16.0D);
            double high = Mth.clamp(16.0D * (Math.abs(side.b.y) * size.y + Math.abs(side.b.z) * size.z), 1.0D, 16.0D);
            double u = (16.0D - wide) * (seed * 97.0D % 1.0D);
            double v = (16.0D - high) * (seed * 53.0D % 1.0D);
            Vec3 normal = turn.apply(side.out);
            for (int corner = 0; corner < 4; corner++) {
                double x = corner < 2 ? -0.5D : 0.5D;
                double y = corner == 0 || corner == 3 ? 0.5D : -0.5D;
                Vector4f p = side.corners[corner];
                Vector4f seen = new Vector4f(p.x(), p.y(), p.z(), 1.0F);
                seen.transform(pose);
                buffer.vertex(seen.x(), seen.y(), seen.z(), red, green, blue, 1.0F, picture.getU(u + (x + 0.5D) * wide), picture.getV(v + (0.5D - y) * high), OverlayTexture.NO_OVERLAY, light,
                        (float) normal.x, (float) normal.y, (float) normal.z);
            }
        }
        poseStack.popPose();
    }

    /** So much of a colour, from 0 to 1, that the game makes exactly the same number out of it again. */
    static float shade(int color) {
        return ((color & 255) + 0.5F) / 255.0F;
    }

    /** One side of a box: where it points, its own two directions, and its corners. */
    private record Side(Vec3 out, Vec3 a, Vec3 b, Vector4f[] corners) {
        private static Side of(Direction direction) {
            Vec3 out = Vec3.atLowerCornerOf(direction.getNormal());
            Vec3 b = direction.getAxis().isVertical() ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 a = b.cross(out);
            Vector4f[] corners = new Vector4f[4];
            for (int corner = 0; corner < corners.length; corner++) {
                Vec3 place = out.scale(0.5D).add(a.scale(corner < 2 ? -0.5D : 0.5D)).add(b.scale(corner == 0 || corner == 3 ? 0.5D : -0.5D));
                corners[corner] = new Vector4f((float) place.x, (float) place.y, (float) place.z, 1.0F);
            }
            return new Side(out, a, b, corners);
        }
    }

    /** A box in one colour that glows by itself. */
    public void glowingBox(Vec3 middle, Turn turn, Vec3 size, int color) {
        Vec3 place = middle.subtract(this.view.eye);
        VertexConsumer buffer = this.buffers.getBuffer(FireRenderType.FIRE);
        Vec3 x = turn.apply(size.x * 0.5D, 0.0D, 0.0D);
        Vec3 y = turn.apply(0.0D, size.y * 0.5D, 0.0D);
        Vec3 z = turn.apply(0.0D, 0.0D, size.z * 0.5D);
        for (Vec3[] side : List.of(new Vec3[]{x, y, z}, new Vec3[]{y, z, x}, new Vec3[]{z, x, y})) {
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 face = place.add(side[0].scale(sign));
                FireRenderType.plain(buffer, this.view.pose, face.add(side[1]).add(side[2]), face.add(side[1]).subtract(side[2]), face.subtract(side[1]).subtract(side[2]), face.subtract(side[1]).add(side[2]), color);
            }
        }
    }

    /** Ice that stands out of the ground: three blocks, one on the other, thinner and thinner. */
    public void pillar(Vec3 foot, Vec3 lean, double height, double width, double seed) {
        if (height < 0.04D) {
            return;
        }
        Turn turn = Turn.between(new Vec3(0.0D, 1.0D, 0.0D), lean).times(Turn.y(seed * 90.0D));
        TextureAtlasSprite ice = sprite(ICE);
        int light = icy(this.lightAt(foot.add(0.0D, 0.5D, 0.0D)));
        double[][] parts = {{-0.12D, 0.46D, 1.0D}, {0.40D, 0.78D, 0.70D}, {0.72D, 1.0D, 0.40D}};
        for (int i = 0; i < parts.length; i++) {
            double[] part = parts[i];
            double thick = width * part[2];
            int shade = 225 + 15 * i;
            this.box(foot.add(lean.scale(height * (part[0] + part[1]) * 0.5D)), turn, new Vec3(thick, height * (part[1] - part[0]), thick), ice, shade << 16 | shade << 8 | 255, light, seed + i * 0.31D);
        }
    }

    // ---------------------------------------------------------------- fire

    /**
     * A small ball of fire.
     *
     * @param clock   makes it seethe
     * @param flies   whether it is on its way; otherwise its middle is white-hot
     */
    public void fireBall(Vec3 place, double size, double clock, boolean flies) {
        Vec3 middle = place.subtract(this.view.eye);
        double near = this.view.firstPerson ? Curves.smooth((middle.length() - 0.35D) / 0.7D) : 1.0D;
        if (near < 0.05D) {
            return;
        }
        this.ball(middle, size * 1.9D * near, 2, clock);
        this.ball(middle, size * 1.15D * near, 0, clock * 1.6D + 2.0D);
        if (!flies) {
            double half = size * 0.42D * near;
            Vec3 a = this.view.left.scale(half);
            Vec3 b = this.view.up.scale(half);
            FireRenderType.plain(this.buffers.getBuffer(FireRenderType.FIRE), this.view.pose, middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b), middle.subtract(a).add(b), FireColors.FLAME[0]);
        }
    }

    private void ball(Vec3 middle, double half, int step, double clock) {
        FireRenderType.Tile tile = FireRenderType.BALLS[half < 0.36D ? 0 : half < 0.63D ? 1 : 2].cell(step + Math.floorMod((int) (clock * 0.5D), 3), Math.floorMod((int) (clock * 0.35D), FireRenderType.BALL_KINDS));
        Vec3 a = this.view.left.scale(half);
        Vec3 b = this.view.up.scale(half);
        FireRenderType.picture(this.buffers.getBuffer(FireRenderType.FIRE), this.view.pose, tile, middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b), middle.subtract(a).add(b), 0xFFFFFF, 1.0F,
                LightTexture.FULL_BRIGHT);
    }

    /** A bright square, for the hottest or coldest point of something. */
    public void spot(Vec3 place, double half, int color, double alpha) {
        Vec3 middle = place.subtract(this.view.eye);
        VertexConsumer buffer = this.buffers.getBuffer(FireRenderType.SOFT);
        Vec3 a = this.view.left.scale(half);
        Vec3 b = this.view.up.scale(half);
        this.lit(buffer, middle.add(a).add(b), color, alpha);
        this.lit(buffer, middle.add(a).subtract(b), color, alpha);
        this.lit(buffer, middle.subtract(a).subtract(b), color, alpha);
        this.lit(buffer, middle.subtract(a).add(b), color, alpha);
    }

    /** A flame that stands on the ground and always turns to whoever looks. One's own stays low in front of the eyes; others see it in full height. */
    public void flame(Vec3 foot, double width, double height, double power, int shift) {
        Vec3 place = foot.subtract(this.view.eye);
        double high = height;
        double wide = width;
        if (this.view.firstPerson) {
            double near = Curves.smooth((place.horizontalDistance() - 1.6D) / 2.6D);
            high *= Mth.lerp(near, 0.42D, 1.0D);
            wide *= Mth.lerp(near, 0.8D, 1.0D);
        }
        Vec3 left = this.view.left.multiply(1.0D, 0.0D, 1.0D).normalize();
        BladesFire.flame(this.buffers.getBuffer(FireRenderType.FIRE), this.view.pose, place, left, new Vec3(0.0D, 1.0D, 0.0D), wide, high, power, shift);
    }

    /** A strip of light that stands on the ground and fades towards its upper end. */
    public void curtain(Vec3 foot, double height, double half, int color, double strong) {
        Vec3 place = foot.subtract(this.view.eye);
        Vec3 side = new Vec3(0.0D, 1.0D, 0.0D).cross(place).normalize().scale(half);
        VertexConsumer buffer = this.buffers.getBuffer(FireRenderType.LIGHT);
        Vec3 top = place.add(0.0D, height, 0.0D);
        this.lit(buffer, place.subtract(side), color, strong);
        this.lit(buffer, place.add(side), color, strong);
        this.lit(buffer, top.add(side), color, 0.0D);
        this.lit(buffer, top.subtract(side), color, 0.0D);
    }

    /** The place on the ground there, if the ground is not much higher or lower. */
    public Vec3 ground(Vec3 place, double height) {
        double ground = GroundSurface.nearest(this.level, place.x, place.z, height, 1, 2);
        return new Vec3(place.x, Double.isInfinite(ground) ? height : ground, place.z);
    }
}
