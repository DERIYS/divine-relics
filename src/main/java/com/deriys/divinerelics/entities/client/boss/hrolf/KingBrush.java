package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.gauntlet.Bifrost;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/**
 * What King Hrolf's light is drawn with. It covers what is behind it instead of adding to it: otherwise his green turns ice blue on snow and in front of the sky. All of it is collected in buffers
 * of its own and drawn by {@link KingPieces}: first light in the air, then the lines, and then what lies over them, balls and smoke.
 */
@OnlyIn(Dist.CLIENT)
record KingBrush(Canvas canvas) {
    private static final double FAINTEST = 0.03D;
    /** Lines far away are drawn wider, or they would flicker. */
    private static final double THINNEST = 0.0013D;
    /** The pictures hold the light darker by this much, so that its middle has all of it. */
    private static final double BRIGHTEST = 1.2D;
    private static final double SMOKE_BRIGHTEST = 1.34D;
    private static final int CELL = 16;
    private static final float WIDTH = 128.0F;
    private static final float HEIGHT = 96.0F;
    private static final int SMOKE_ROW = 5;
    private static final int KINDS_OF_SMOKE = 8;
    private static final int SMOKE_PIXELS = 9;
    private static final int BALL_PIXELS = 11;
    /** Light on the ground: from its middle outwards, as parts of its radius, and how strong it is there. */
    private static final double[] FIELD_RINGS = {0.0D, 0.22D, 0.5D, 0.78D, 1.0D};
    private static final double[] FIELD_STRONG = {0.74D, 0.60D, 0.36D, 0.14D, 0.0D};
    private static final int FIELD_CORNERS = 28;

    /** How high the ground is, by block and by the height from which it was asked for. */
    private static final Long2DoubleOpenHashMap GROUND = new Long2DoubleOpenHashMap();
    static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediateWithBuffers(Map.of(Pictures.LIGHT, new BufferBuilder(Pictures.LIGHT.bufferSize()),
            Pictures.ABOVE, new BufferBuilder(Pictures.ABOVE.bufferSize()), UnshadedRenderType.LIGHTNING, new BufferBuilder(32768)), new BufferBuilder(256));

    static final class Pictures extends RenderType {
        static final RenderType LIGHT = of("divinerelics_hrolf_light");
        /** The same, for what lies over the lines. */
        static final RenderType ABOVE = of("divinerelics_hrolf_above");

        private static RenderType of(String name) {
            return create(name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 32768, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                    .setTextureState(new TextureStateShard(new ResourceLocation(DivineRelics.MODID, "textures/effect/hrolf_light.png"), false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));
        }

        /** Only there to reach the building blocks of render types, which are protected. */
        private Pictures(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
        }
    }

    private Vec3 eye() {
        return this.canvas.view.eye;
    }

    /** One's own light must not blind: it is weaker close to the own eyes. */
    private double near(double far, double from, double over) {
        return this.canvas.view.firstPerson ? Curves.smooth((far - from) / over) : 1.0D;
    }

    // ---------------------------------------------------------------- pictures

    private void picture(RenderType type, Vec3 middle, double half, int column, int row, int pixels, int color, double strong) {
        VertexConsumer buffer = BUFFERS.getBuffer(type);
        Vec3 a = this.canvas.view.left.scale(half);
        Vec3 b = this.canvas.view.up.scale(half);
        int alpha = (int) (255.0D * Mth.clamp(strong, 0.0D, 1.0D));
        this.corner(buffer, middle.add(a).add(b), column * CELL, row * CELL, color, alpha);
        this.corner(buffer, middle.add(a).subtract(b), column * CELL, row * CELL + pixels, color, alpha);
        this.corner(buffer, middle.subtract(a).subtract(b), column * CELL + pixels, row * CELL + pixels, color, alpha);
        this.corner(buffer, middle.subtract(a).add(b), column * CELL + pixels, row * CELL, color, alpha);
    }

    private void corner(VertexConsumer buffer, Vec3 place, int u, int v, int color, int alpha) {
        buffer.vertex(this.canvas.view.pose, (float) place.x, (float) place.y, (float) place.z).uv(u / WIDTH, v / HEIGHT).color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }

    /** Light in the air, made of pixels. */
    void haze(Vec3 place, double half, double strong, KingLight light) {
        this.haze(place, half, strong, light, true);
    }

    /** @param core whether its middle is nearly white */
    private void haze(Vec3 place, double half, double strong, KingLight light, boolean core) {
        Vec3 middle = place.subtract(this.eye());
        double bright = strong * (this.canvas.view.firstPerson ? 0.75D : 1.0D) * this.near(middle.length(), 0.6D, 2.0D);
        if (bright < FAINTEST || half < 0.02D) {
            return;
        }
        int size = half > 1.0D ? 0 : half > 0.55D ? 1 : 2;
        this.picture(Pictures.LIGHT, middle, half, size * 2 + (core ? 0 : 1), light.ordinal(), size == 0 ? 15 : size == 1 ? 9 : 5, 0xFFFFFF, bright * BRIGHTEST);
    }

    /** A round ball of light with a hard edge and a white middle. */
    void ball(Vec3 place, double half, double strong, KingLight light) {
        this.haze(place, half * 2.3D, 0.55D * strong, light, false);
        Vec3 middle = place.subtract(this.eye());
        double bright = strong * this.near(middle.length(), 0.3D, 1.2D);
        if (bright > 0.05D) {
            this.picture(Pictures.ABOVE, middle, half, 6 + Math.floorMod((int) (this.canvas.now() / 2.0D), 2), light.ordinal(), BALL_PIXELS, 0xFFFFFF, bright);
        }
    }

    /** @param bright how light it is there, from 0 to 1 */
    void puff(Vec3 place, double half, double dense, int color, double seed, double bright) {
        Vec3 middle = place.subtract(this.eye());
        double strong = dense * this.near(middle.length(), 0.8D, 2.0D);
        if (strong >= FAINTEST) {
            int shade = 0;
            for (int shift = 16; shift >= 0; shift -= 8) {
                shade |= Math.min(255, (int) ((color >> shift & 255) * SMOKE_BRIGHTEST * bright)) << shift;
            }
            this.picture(Pictures.ABOVE, middle, half, (int) (seed * KINDS_OF_SMOKE), SMOKE_ROW, SMOKE_PIXELS, shade, strong);
        }
    }

    // ---------------------------------------------------------------- lines and faces

    private void corner(VertexConsumer buffer, Vec3 seen, int color, double strong) {
        buffer.vertex(this.canvas.view.pose, (float) seen.x, (float) seen.y, (float) seen.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0D * Mth.clamp(strong, 0.0D, 1.0D))).endVertex();
    }

    /** Four corners in the world, each with its own strength. What flies right past the own eyes is not drawn, or it would fill the whole picture; the ground below the own feet is. */
    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double strongA, double strongB, double strongC, double strongD) {
        VertexConsumer buffer = BUFFERS.getBuffer(UnshadedRenderType.LIGHTNING);
        this.fadingCorner(buffer, a.subtract(this.eye()), color, strongA);
        this.fadingCorner(buffer, b.subtract(this.eye()), color, strongB);
        this.fadingCorner(buffer, c.subtract(this.eye()), color, strongC);
        this.fadingCorner(buffer, d.subtract(this.eye()), color, strongD);
    }

    private void fadingCorner(VertexConsumer buffer, Vec3 seen, int color, double strong) {
        this.corner(buffer, seen, color, this.canvas.view.firstPerson ? strong * this.near(seen.length(), 0.6D, 0.9D) : strong);
    }

    /** A bright line through many points, as wide at its end as at its beginning. */
    void line(Vec3[] way, double width, double strong, KingLight light) {
        this.line(way, width, part -> strong, light, 1.0D);
    }

    /**
     * A bright line through many points that always shows its broad side.
     *
     * @param strong by how far along the line it is, from 0 to 1
     * @param thin   how wide it is at its end, as a part of its beginning
     */
    void line(Vec3[] way, double width, DoubleUnaryOperator strong, KingLight light, double thin) {
        int count = way.length;
        if (count < 2) {
            return;
        }
        Vec3[] places = new Vec3[count];
        Vec3[] sides = new Vec3[count];
        double[] alphas = new double[count];
        for (int i = 0; i < count; i++) {
            double part = (double) i / (count - 1);
            places[i] = way[i].subtract(this.eye());
            double far = places[i].length();
            sides[i] = way[Math.min(count - 1, i + 1)].subtract(way[Math.max(0, i - 1)]).cross(places[i]).normalize().scale(Math.max(width * (1.0D - (1.0D - thin) * part), far * THINNEST));
            alphas[i] = strong.applyAsDouble(part) * this.near(far, 0.35D, 1.5D);
        }
        this.layer(places, sides, alphas, 2.6D, light.deep(), 0.42D);
        this.layer(places, sides, alphas, 1.5D, light.bright(), 0.85D);
        this.layer(places, sides, alphas, 0.65D, light.core(), 1.0D);
    }

    private void layer(Vec3[] places, Vec3[] sides, double[] alphas, double wide, int color, double strong) {
        VertexConsumer buffer = BUFFERS.getBuffer(UnshadedRenderType.LIGHTNING);
        for (int i = 1; i < places.length; i++) {
            if (alphas[i - 1] + alphas[i] >= 0.05D) {
                Vec3 a = sides[i - 1].scale(wide);
                Vec3 b = sides[i].scale(wide);
                this.corner(buffer, places[i - 1].subtract(a), color, alphas[i - 1] * strong);
                this.corner(buffer, places[i - 1].add(a), color, alphas[i - 1] * strong);
                this.corner(buffer, places[i].add(b), color, alphas[i] * strong);
                this.corner(buffer, places[i].subtract(b), color, alphas[i] * strong);
            }
        }
    }

    /** A pointed spark from its tail to its head. */
    void needle(Vec3 tail, Vec3 head, double width, double strong, int color) {
        Vec3 a = tail.subtract(this.eye());
        Vec3 b = head.subtract(this.eye());
        double far = b.length();
        double bright = strong * this.near(far, 0.7D, 2.4D);
        double wide = width * (this.canvas.view.firstPerson ? Math.min(1.0D, 0.3D + far * 0.16D) : 1.0D);
        if (bright < FAINTEST || a.distanceToSqr(b) < 1.0E-4D) {
            return;
        }
        Vec3 side = b.subtract(a).cross(b).normalize().scale(Math.max(wide, far * THINNEST));
        Vec3 middle = a.lerp(b, 0.7D);
        VertexConsumer buffer = BUFFERS.getBuffer(UnshadedRenderType.LIGHTNING);
        this.corner(buffer, a, color, 0.2D * bright);
        this.corner(buffer, middle.add(side), color, bright);
        this.corner(buffer, b, color, bright);
        this.corner(buffer, middle.subtract(side), color, bright);
    }

    // ---------------------------------------------------------------- on the ground

    /** A place on the ground, so far above it. Thousands of them are asked for in every picture, but they lie on a few hundred blocks, and the ground does not change so fast. */
    Vec3 onGround(Vec3 place, double height, double above) {
        double ground = GROUND.computeIfAbsent(BlockPos.asLong(Mth.floor(place.x), Mth.floor(height * 16.0D), Mth.floor(place.z)), column -> this.canvas.ground(place, height).y);
        return new Vec3(place.x, ground + above, place.z);
    }

    /** Every tick it looks at the ground again. */
    static void forgetGround() {
        GROUND.clear();
    }

    /** A circle on the ground, or anything like it. */
    Vec3[] circle(Vec3 middle, double radius, int corners, double above) {
        Vec3[] way = new Vec3[corners + 1];
        for (int i = 0; i < corners; i++) {
            double angle = Mth.TWO_PI * i / corners;
            way[i] = this.onGround(new Vec3(middle.x + Math.cos(angle) * radius, middle.y, middle.z + Math.sin(angle) * radius), middle.y, above);
        }
        way[corners] = way[0];
        return way;
    }

    /** Light that lies on the ground: the snow round him turns green. */
    void field(Vec3 middle, double radius, double strong, KingLight light) {
        if (strong < 0.02D || radius < 0.1D) {
            return;
        }
        int[] colors = {Bifrost.between(light.bright(), light.core(), 0.35D), light.bright(), Bifrost.between(light.bright(), light.deep(), 0.6D), light.deep(), light.deep()};
        Vec3[] inner = null;
        for (int ring = 0; ring < FIELD_RINGS.length; ring++) {
            Vec3[] outer = this.circle(middle, radius * FIELD_RINGS[ring], FIELD_CORNERS, 0.02D);
            for (int i = 0; inner != null && i < FIELD_CORNERS; i++) {
                double a = FIELD_STRONG[ring - 1] * strong;
                double b = FIELD_STRONG[ring] * strong;
                if (Math.abs(outer[i].y - inner[i].y) < 1.1D && Math.abs(outer[i + 1].y - inner[i + 1].y) < 1.1D) {
                    VertexConsumer buffer = BUFFERS.getBuffer(UnshadedRenderType.LIGHTNING);
                    this.corner(buffer, inner[i].subtract(this.eye()), colors[ring - 1], a);
                    this.corner(buffer, outer[i].subtract(this.eye()), colors[ring], b);
                    this.corner(buffer, outer[i + 1].subtract(this.eye()), colors[ring], b);
                    this.corner(buffer, inner[i + 1].subtract(this.eye()), colors[ring - 1], a);
                }
            }
            inner = outer;
        }
    }
}
