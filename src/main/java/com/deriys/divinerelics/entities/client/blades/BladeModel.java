package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Draws one of the Blades of Chaos with its runes and its glowing edge, and the links of its chain. Everything is one picture, so it only takes two batches. */
@OnlyIn(Dist.CLIENT)
public final class BladeModel {
    public static final ResourceLocation LOCATION = new ResourceLocation(DivineRelics.MODID, "item/blades_of_chaos/blade");
    private static final ResourceLocation PICTURE = new ResourceLocation(DivineRelics.MODID, "item/blades_of_chaos");
    /** How large an item is in the hand of a player, and where the fist closes around the grip in the model. */
    private static final float SIZE = 0.9F * 0.9375F;
    private static final double GRIP_X = 7.25D / 16.0D;
    private static final double GRIP_Y = 10.5D / 16.0D;
    /** From this number on a tint belongs to the edge and not to a rune. */
    private static final int EDGE = 300;
    private static final double LINK_WIDTH = 0.105D;
    private static final double LINK_LENGTH = 0.15D;
    private static final double LINK_THICKNESS = 0.026D;
    private static final double LINK_GAP = 0.112D;
    private static final int MOST_LINKS = 140;
    /** Where the iron, the links around the forearm and pure white are in the picture, in sixteenths of it. */
    private static final float IRON = 10.0F;
    private static final float WRAP_U = 4.0F;
    private static final float WHITE = 10.5F;

    /** The model that these parts come from: after a reload there is another one. */
    @Nullable
    private static BakedModel source;
    private static Part[] metal = {};
    private static Part[] runes = {};
    private static Part[] glowingEdge = {};
    private static final int CORNER = DefaultVertexFormat.BLOCK.getIntegerSize();

    /**
     * One face, as plain numbers: that is several times as fast as the way the game draws the faces of an item, and there are a few hundred of them on each blade.
     *
     * @param corners x, y, z, u and v of each corner
     */
    private record Part(int tint, float[] corners, float normalX, float normalY, float normalZ) {
        private static Part of(BakedQuad quad) {
            int[] data = quad.getVertices();
            float[] corners = new float[20];
            for (int i = 0; i < 4; i++) {
                for (int j = 0; j < 5; j++) { // the place, then the colour, then the picture
                    corners[i * 5 + j] = Float.intBitsToFloat(data[i * CORNER + (j < 3 ? j : j + 1)]);
                }
            }
            Vec3i normal = quad.getDirection().getNormal();
            return new Part(quad.getTintIndex(), corners, normal.getX(), normal.getY(), normal.getZ());
        }
    }

    /** The numbers of a pose, taken out once for all faces. */
    private record Place(float[] pose, float[] normal) {
        private static Place of(PoseStack.Pose pose) {
            Vector4f x = new Vector4f(1.0F, 0.0F, 0.0F, 0.0F);
            Vector4f y = new Vector4f(0.0F, 1.0F, 0.0F, 0.0F);
            Vector4f z = new Vector4f(0.0F, 0.0F, 1.0F, 0.0F);
            Vector4f middle = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
            for (Vector4f each : new Vector4f[]{x, y, z, middle}) {
                each.transform(pose.pose());
            }
            Vector3f a = new Vector3f(1.0F, 0.0F, 0.0F);
            Vector3f b = new Vector3f(0.0F, 1.0F, 0.0F);
            Vector3f c = new Vector3f(0.0F, 0.0F, 1.0F);
            for (Vector3f each : new Vector3f[]{a, b, c}) {
                each.transform(pose.normal());
                each.normalize();
            }
            return new Place(new float[]{x.x(), y.x(), z.x(), middle.x(), x.y(), y.y(), z.y(), middle.y(), x.z(), y.z(), z.z(), middle.z()}, new float[]{a.x(), b.x(), c.x(), a.y(), b.y(), c.y(), a.z(), b.z(), c.z()});
        }

        private void draw(VertexConsumer buffer, Part part, int color, int light) {
            float[] p = this.pose;
            float[] n = this.normal;
            float normalX = n[0] * part.normalX + n[1] * part.normalY + n[2] * part.normalZ;
            float normalY = n[3] * part.normalX + n[4] * part.normalY + n[5] * part.normalZ;
            float normalZ = n[6] * part.normalX + n[7] * part.normalY + n[8] * part.normalZ;
            float red = (color >> 16 & 255) / 255.0F;
            float green = (color >> 8 & 255) / 255.0F;
            float blue = (color & 255) / 255.0F;
            float[] c = part.corners;
            for (int i = 0; i < 20; i += 5) {
                buffer.vertex(p[0] * c[i] + p[1] * c[i + 1] + p[2] * c[i + 2] + p[3], p[4] * c[i] + p[5] * c[i + 1] + p[6] * c[i + 2] + p[7], p[8] * c[i] + p[9] * c[i + 1] + p[10] * c[i + 2] + p[11],
                        red, green, blue, 1.0F, c[i + 3], c[i + 4], OverlayTexture.NO_OVERLAY, light, normalX, normalY, normalZ);
            }
        }
    }

    private BladeModel() {
    }

    private static void sortParts() {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(LOCATION);
        if (model == source) {
            return;
        }
        source = model;
        List<BakedQuad> all = new ArrayList<>();
        RandomSource random = RandomSource.create(42L);
        for (int side = 0; side <= Direction.values().length; side++) {
            all.addAll(model.getQuads(null, side == 0 ? null : Direction.values()[side - 1], random));
        }
        metal = parts(all, Integer.MIN_VALUE, 0);
        runes = parts(all, 0, EDGE);
        glowingEdge = parts(all, EDGE, Integer.MAX_VALUE);
    }

    /** Sorted by their tint: front and back of a rune have the same one, so its colour has to be worked out only once. */
    private static Part[] parts(List<BakedQuad> all, int from, int to) {
        return all.stream().filter(quad -> quad.getTintIndex() >= from && quad.getTintIndex() < to).map(Part::of).sorted(Comparator.comparingInt(Part::tint)).toArray(Part[]::new);
    }

    /** In the inventory and on the ground the runes only glow evenly. */
    public static int colorInMenus(ItemStack stack, int tint) {
        return tint < 0 ? 0xFFFFFF : tint < EDGE ? FireColors.ember(0.72D - tint / 8 * 0.008D) : FireColors.ember(0.0D);
    }

    private static TextureAtlasSprite picture() {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(PICTURE);
    }

    /**
     * @param grip where the fist would be
     * @param tip  the direction in which the tip points
     * @param edge the direction in which the cutting edge faces
     */
    static void blade(PoseStack poseStack, MultiBufferSource buffers, Vec3 grip, Vec3 tip, Vec3 edge, FireColors.Glow glow, int light) {
        sortParts();
        Vec3 face = edge.cross(tip);
        poseStack.pushPose();
        poseStack.translate(grip.x, grip.y, grip.z);
        turn(poseStack, new Turn(edge.x, tip.x, face.x, edge.y, tip.y, face.y, edge.z, tip.z, face.z));
        poseStack.scale(SIZE, SIZE, SIZE);
        poseStack.translate(-GRIP_X, -GRIP_Y, -0.5D);
        Place place = Place.of(poseStack.last());
        poseStack.popPose();
        VertexConsumer solid = buffers.getBuffer(Sheets.cutoutBlockSheet());
        for (Part part : metal) {
            place.draw(solid, part, 0xFFFFFF, light);
        }
        VertexConsumer glowing = buffers.getBuffer(UnshadedRenderType.ITEM);
        int tint = -1;
        int color = 0;
        for (Part part : runes) {
            if (part.tint != tint) {
                tint = part.tint;
                color = FireColors.rune(tint, glow);
            }
            place.draw(glowing, part, color, LightTexture.FULL_BRIGHT);
        }
        if (glow.heat() <= 0.0D) {
            return;
        }
        for (Part part : glowingEdge) {
            if (part.tint != tint) {
                tint = part.tint;
                color = FireColors.edge(tint - EDGE, glow);
            }
            if (color < 0) {
                return; // the ones after it are farther away from the guard
            }
            place.draw(glowing, part, color, LightTexture.FULL_BRIGHT);
        }
    }

    static void turn(PoseStack poseStack, Turn turn) {
        Matrix4f pose = new Matrix4f(new float[]{(float) turn.a(), (float) turn.b(), (float) turn.c(), 0.0F, (float) turn.d(), (float) turn.e(), (float) turn.f(), 0.0F,
                (float) turn.g(), (float) turn.h(), (float) turn.i(), 0.0F, 0.0F, 0.0F, 0.0F, 1.0F});
        poseStack.last().pose().multiply(pose);
        poseStack.last().normal().mul(new Matrix3f(pose));
    }

    // ---------------------------------------------------------------- the chain

    /**
     * Links from the arm to the blade, every second one turned by a quarter.
     *
     * @param points where the chain runs, from the arm on
     * @param heat   how hot the last link is; the glow fades towards the arm
     */
    static void chain(PoseStack poseStack, MultiBufferSource buffers, Vec3[] points, double heat, int light) {
        int last = points.length - 1;
        double[] upTo = new double[points.length];
        for (int i = 1; i <= last; i++) {
            upTo[i] = upTo[i - 1] + points[i].distanceTo(points[i - 1]);
        }
        TextureAtlasSprite picture = picture();
        PoseStack.Pose pose = poseStack.last();
        int part = last;
        int glowing = 0;
        for (int pass = 0; pass < 2; pass++) { // first the cold ones, then the glowing ones, so that it is one batch each
            VertexConsumer buffer = buffers.getBuffer(pass == 0 ? Sheets.cutoutBlockSheet() : UnshadedRenderType.ITEM);
            part = last;
            double along = upTo[last] - 0.05D;
            for (int i = 0; along > 0.02D && i < MOST_LINKS; i++, along -= LINK_GAP) {
                double hot = heat - (upTo[last] - along) * 0.34D - 0.05D * (i % 2);
                boolean glows = hot > 0.08D;
                if (glows) {
                    glowing++;
                }
                if (glows != (pass == 1)) {
                    continue;
                }
                while (part > 1 && upTo[part - 1] > along) {
                    part--;
                }
                Vec3 way = points[part].subtract(points[part - 1]);
                double length = Math.max(1.0E-6D, upTo[part] - upTo[part - 1]);
                Vec3 up = way.scale(1.0D / length);
                Vec3 side = up.cross(new Vec3(0.31D, 0.21D, 0.93D)).normalize();
                Vec3 front = side.cross(up);
                Vec3 middle = points[part - 1].add(way.scale((along - upTo[part - 1]) / length));
                link(buffer, pose, picture, middle, i % 2 == 0 ? front : side, up, i % 2 == 0 ? side.scale(-1.0D) : front, glows ? FireColors.ember(0.18D + Math.min(1.0D, hot) * 0.8D) : -1, light);
            }
            if (glowing == 0) {
                return;
            }
        }
    }

    /** Four thin bars around a hole. Faces that nobody can see are left out. */
    private static void link(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite picture, Vec3 middle, Vec3 right, Vec3 up, Vec3 front, int color, int light) {
        double w = LINK_WIDTH / 2.0D;
        double h = LINK_LENGTH / 2.0D;
        double t = LINK_THICKNESS;
        for (int sign = -1; sign <= 1; sign += 2) {
            bar(buffer, pose, picture, middle.add(right.scale(sign * (w - t / 2.0D))), right.scale(t / 2.0D), up.scale(h), front.scale(t / 2.0D), color, light, true);
            bar(buffer, pose, picture, middle.add(up.scale(sign * (h - t / 2.0D))), up.scale(t / 2.0D), right.scale(w - t), front.scale(t / 2.0D), color, light, false);
        }
    }

    /** @param ends whether its ends can be seen */
    private static void bar(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite picture, Vec3 middle, Vec3 side, Vec3 along, Vec3 front, int color, int light, boolean ends) {
        face(buffer, pose, picture, middle.add(front), side, along, front, color, light);
        face(buffer, pose, picture, middle.subtract(front), side.scale(-1.0D), along, front.scale(-1.0D), color, light);
        face(buffer, pose, picture, middle.add(side), front.scale(-1.0D), along, side, color, light);
        face(buffer, pose, picture, middle.subtract(side), front, along, side.scale(-1.0D), color, light);
        if (ends) {
            face(buffer, pose, picture, middle.add(along), side, front.scale(-1.0D), along, color, light);
            face(buffer, pose, picture, middle.subtract(along), side, front, along.scale(-1.0D), color, light);
        }
    }

    private static void face(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite picture, Vec3 middle, Vec3 right, Vec3 up, Vec3 normal, int color, int light) {
        boolean glows = color >= 0;
        float u0 = glows ? WHITE : 0.0F;
        float v0 = glows ? IRON + 0.5F : IRON;
        float size = glows ? 0.1F : 1.0F;
        Vec3 n = normal.normalize();
        corner(buffer, pose, picture, middle.subtract(right).add(up), n, u0, v0, color, light);
        corner(buffer, pose, picture, middle.subtract(right).subtract(up), n, u0, v0 + 2.0F * size, color, light);
        corner(buffer, pose, picture, middle.add(right).subtract(up), n, u0 + size, v0 + 2.0F * size, color, light);
        corner(buffer, pose, picture, middle.add(right).add(up), n, u0 + size, v0, color, light);
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite picture, Vec3 place, Vec3 normal, float u, float v, int color, int light) {
        int tint = color < 0 ? 0xFFFFFF : color;
        buffer.vertex(pose.pose(), (float) place.x, (float) place.y, (float) place.z).color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, 255).uv(picture.getU(u), picture.getV(v))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(color < 0 ? light : LightTexture.FULL_BRIGHT).normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
    }

    /**
     * The part of the chain that lies around the forearm. It runs off, one turn after the other, when the blade flies out.
     *
     * @param length how far the blade is out
     * @param arm    from the shoulder to the fist
     * @param scale  how large the arm is, compared with other players' arms
     */
    static void wraps(PoseStack poseStack, MultiBufferSource buffers, Vec3 shoulder, Vec3 arm, double length, double scale, boolean slim, int light) {
        int turns = length < 0.9D ? 3 : length < 2.4D ? 2 : length < 5.0D ? 1 : 0;
        if (turns == 0) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        TextureAtlasSprite picture = picture();
        PoseStack.Pose pose = poseStack.last();
        Turn frame = Turn.between(new Vec3(0.0D, 1.0D, 0.0D), arm.scale(-1.0D));
        double pixel = Motion.PIXEL * scale;
        double wide = (slim ? 1.9D : 2.4D) * pixel;
        double deep = 2.4D * pixel;
        double high = 0.5D * pixel;
        for (int turn = 0; turn < turns; turn++) {
            Vec3 middle = shoulder.add(arm.scale((6.6D - 1.8D * turn) * pixel));
            Vec3 x = frame.apply(wide, 0.0D, 0.0D);
            Vec3 y = frame.apply(0.0D, high, 0.0D);
            Vec3 z = frame.apply(0.0D, 0.0D, deep);
            band(buffer, pose, picture, middle.add(z), x, y, z, light);
            band(buffer, pose, picture, middle.subtract(z), x.scale(-1.0D), y, z.scale(-1.0D), light);
            band(buffer, pose, picture, middle.add(x), z.scale(-1.0D), y, x, light);
            band(buffer, pose, picture, middle.subtract(x), z, y, x.scale(-1.0D), light);
            band(buffer, pose, picture, middle.add(y), x, z.scale(-1.0D), y, light);
            band(buffer, pose, picture, middle.subtract(y), x, z, y.scale(-1.0D), light);
        }
    }

    private static void band(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite picture, Vec3 middle, Vec3 right, Vec3 up, Vec3 normal, int light) {
        Vec3 n = normal.normalize();
        corner(buffer, pose, picture, middle.subtract(right).add(up), n, WRAP_U, IRON, -1, light);
        corner(buffer, pose, picture, middle.subtract(right).subtract(up), n, WRAP_U, IRON + 0.25F, -1, light);
        corner(buffer, pose, picture, middle.add(right).subtract(up), n, WRAP_U + 1.0F, IRON + 0.25F, -1, light);
        corner(buffer, pose, picture, middle.add(right).add(up), n, WRAP_U + 1.0F, IRON, -1, light);
    }
}
