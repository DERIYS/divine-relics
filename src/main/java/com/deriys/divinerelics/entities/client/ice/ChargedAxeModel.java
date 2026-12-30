package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.BakedModelWrapper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Leviathan Axe while it is being charged, and once it is: the two circles at its handle burn brighter than their picture, and frost creeps pixel by pixel from the edge of the
 * blade over its head. Both lie on the model of the axe itself, so they are there in every hand and in the air, and a changed model takes them along.
 */
@OnlyIn(Dist.CLIENT)
public final class ChargedAxeModel extends BakedModelWrapper<BakedModel> {
    /** The two circles, seen from the middle of the item, in blocks. They are three pixels wide. */
    static final Vec3[] CIRCLES = {new Vec3(-0.75D / 16.0D, 6.25D / 16.0D, 0.0D), new Vec3(-0.75D / 16.0D, 4.25D / 16.0D, 0.0D)};
    private static final double PIXEL = 0.5D / 16.0D;
    /** How thick the handle is there, and how far everything new lies above the surface. */
    private static final double CIRCLE_ABOVE = 0.55D / 16.0D;
    private static final double ABOVE = 0.0015D;
    /** Where the frost begins, seen from the middle of the item, and how far it gets. It never reaches the circles. */
    private static final double EDGE_X = 0.66D;
    private static final double EDGE_Y = 0.34D;
    private static final double FROST_REACH = 0.506D;
    private static final int[] FROST = {0xF5FCFF, 0xCCEBFA, 0xA8D6F0, 0x8CC2E6};
    private static final ResourceLocation SNOW = new ResourceLocation("block/snow");
    /** The rim and the middle of a circle, as they are painted and when they are charged. */
    private static final int[][] RIM = {{63, 220, 242}, {150, 250, 255}};
    private static final int[][] MIDDLE = {{196, 248, 255}, {255, 255, 255}};
    private static final int STRIDE = 8;
    private static final int SHIMMERS = 10;

    /** A pixel of frost, and how much frost there has to be until it is seen. */
    private record Flake(BakedQuad quad, double from) {
    }

    private final ItemOverrides overrides = new ItemOverrides() {
        @Nullable
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
            BakedModel chosen = ChargedAxeModel.this.originalModel.getOverrides().resolve(ChargedAxeModel.this.originalModel, stack, level, holder, seed);
            AxeCharge charge = chosen == null ? AxeCharge.NONE : AxeCharge.of(stack, level, holder, seed);
            return charge.isSeen() ? new Charged(chosen, charge) : chosen;
        }
    };
    @Nullable
    private List<Flake> frost;

    public ChargedAxeModel(BakedModel model) {
        super(model);
    }

    @Override
    public ItemOverrides getOverrides() {
        return this.overrides;
    }

    private final class Charged extends BakedModelWrapper<BakedModel> {
        private final AxeCharge charge;

        private Charged(BakedModel model, AxeCharge charge) {
            super(model);
            this.charge = charge;
        }

        @Override
        public BakedModel applyTransform(TransformType type, PoseStack poseStack, boolean leftHand) {
            super.applyTransform(type, poseStack, leftHand);
            CircleLight.remember(type, poseStack.last().pose(), this.charge);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            List<BakedModel> passes = new ArrayList<>(super.getRenderPasses(stack, fabulous));
            if (this.charge.frost() > 0.0D) {
                List<BakedQuad> seen = new ArrayList<>();
                for (Flake flake : ChargedAxeModel.this.frost(passes.get(0))) {
                    if (flake.from > this.charge.frost()) {
                        break;
                    }
                    seen.add(flake.quad);
                }
                passes.add(new Layer(this.originalModel, seen, Sheets.cutoutBlockSheet()));
            }
            passes.add(new Layer(this.originalModel, circles(Math.min(1.0D, this.charge.glow())), UnshadedRenderType.ITEM));
            return passes;
        }
    }

    /** Some faces more on a model. */
    private static final class Layer extends BakedModelWrapper<BakedModel> {
        private final List<BakedQuad> quads;
        private final RenderType type;

        private Layer(BakedModel model, List<BakedQuad> quads, RenderType type) {
            super(model);
            this.quads = quads;
            this.type = type;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return side == null ? this.quads : List.of();
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            return List.of(this.type);
        }
    }

    // ---------------------------------------------------------------- the frost

    /** Every pixel of the head that can freeze, those that freeze first in front. */
    private List<Flake> frost(BakedModel axe) {
        if (this.frost == null) {
            List<Flake> found = new ArrayList<>();
            RandomSource random = RandomSource.create(42L);
            for (int side = -1; side < 6; side++) {
                for (BakedQuad quad : axe.getQuads(null, side < 0 ? null : Direction.from3DDataValue(side), random)) {
                    cover(quad, found);
                }
            }
            found.sort(Comparator.comparingDouble(Flake::from));
            this.frost = found;
        }
        return this.frost;
    }

    private static Vec3 corner(BakedQuad quad, int corner) {
        int[] data = quad.getVertices();
        return new Vec3(Float.intBitsToFloat(data[corner * STRIDE]), Float.intBitsToFloat(data[corner * STRIDE + 1]), Float.intBitsToFloat(data[corner * STRIDE + 2]));
    }

    private static void cover(BakedQuad quad, List<Flake> found) {
        Vec3 from = corner(quad, 0);
        Vec3 along = corner(quad, 1).subtract(from);
        Vec3 across = corner(quad, 3).subtract(from);
        Vec3 out = along.cross(across).normalize().scale(ABOVE);
        int rows = Math.max(1, (int) Math.round(along.length() / PIXEL));
        int columns = Math.max(1, (int) Math.round(across.length() / PIXEL));
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                Vec3 place = from.add(along.scale((double) row / rows)).add(across.scale((double) column / columns)).add(out);
                Vec3 a = along.scale(1.0D / rows);
                Vec3 b = across.scale(1.0D / columns);
                Vec3 middle = place.add(a.scale(0.5D)).add(b.scale(0.5D));
                double chance = Grain.at(Mth.floor(middle.x * 32.0D), Mth.floor(middle.y * 32.0D), Mth.floor(middle.z * 32.0D));
                double freezes = freezesAt(Math.hypot(middle.x - 0.5D - EDGE_X, middle.y - 0.5D - EDGE_Y), chance);
                if (freezes <= 1.0D) {
                    double white = chance * 0.65D + 0.35D * Grain.at(Mth.floor(middle.x * 11.0D), Mth.floor(middle.y * 11.0D), 7);
                    int color = FROST[white > 0.62D ? 0 : white > 0.40D ? 1 : white > 0.22D ? 2 : 3];
                    found.add(new Flake(pixel(new Vec3[]{place, place.add(a), place.add(a).add(b), place.add(b)}, color, quad), freezes));
                }
            }
        }
    }

    /** How much frost there has to be until a pixel so far from the edge of the blade is white, or more than 1. */
    static double freezesAt(double far, double chance) {
        for (int step = 1; step <= 20; step++) {
            double frost = step / 20.0D;
            double ahead = frost * FROST_REACH - far + (chance - 0.5D) * 0.18D;
            if (ahead > 0.0D && chance * 0.8D + 0.12D < 1.25D * (ahead + 0.09D) / Math.max(frost * FROST_REACH, 0.06D)) {
                return frost;
            }
        }
        return 2.0D;
    }

    /** One pixel in one colour. It borrows a little piece of snow, the whitest block there is. */
    private static BakedQuad pixel(Vec3[] corners, int color, BakedQuad like) {
        return quad(corners, color, like.getDirection(), like.isShade());
    }

    private static BakedQuad quad(Vec3[] corners, int color, Direction direction, boolean shade) {
        TextureAtlasSprite snow = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(SNOW);
        int[] data = new int[STRIDE * 4];
        for (int i = 0; i < 4; i++) {
            data[i * STRIDE] = Float.floatToRawIntBits((float) corners[i].x);
            data[i * STRIDE + 1] = Float.floatToRawIntBits((float) corners[i].y);
            data[i * STRIDE + 2] = Float.floatToRawIntBits((float) corners[i].z);
            data[i * STRIDE + 3] = 0xFF000000 | (color & 255) << 16 | color & 0xFF00 | color >> 16 & 255; // the game keeps its colours the other way around
            data[i * STRIDE + 4] = Float.floatToRawIntBits(snow.getU(7.5D));
            data[i * STRIDE + 5] = Float.floatToRawIntBits(snow.getV(7.5D));
            data[i * STRIDE + 6] = SHIMMERS << 4; // frost catches a little light even in the dark
        }
        return new BakedQuad(data, -1, direction, snow, shade);
    }

    // ---------------------------------------------------------------- the circles

    /** The circles as they are painted, only brighter: a rim of four pixels and one in the middle, on both sides of the handle. */
    private static List<BakedQuad> circles(double glow) {
        List<BakedQuad> quads = new ArrayList<>();
        int rim = between(RIM, glow);
        int middle = between(MIDDLE, glow);
        int[][] pixels = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (Vec3 circle : CIRCLES) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < pixels.length; i++) {
                    Vec3 place = circle.add(0.5D + pixels[i][0] * PIXEL, 0.5D + pixels[i][1] * PIXEL, 0.5D + side * (CIRCLE_ABOVE + ABOVE));
                    double a = PIXEL * 0.5D * side;
                    double b = PIXEL * 0.5D;
                    quads.add(quad(new Vec3[]{place.add(-a, b, 0.0D), place.add(-a, -b, 0.0D), place.add(a, -b, 0.0D), place.add(a, b, 0.0D)}, i == 0 ? middle : rim, side > 0 ? Direction.SOUTH : Direction.NORTH, false));
                }
            }
        }
        return quads;
    }

    private static int between(int[][] colors, double share) {
        int color = 0;
        for (int i = 0; i < 3; i++) {
            color = color << 8 | Mth.floor(Mth.lerp(share, colors[0][i], colors[1][i]) + 0.5D);
        }
        return color;
    }
}
