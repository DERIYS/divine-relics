package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.leviathan.Stance;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Everything that is drawn of a creature in one pose, corner by corner. Its own renderer draws it once, into here instead of onto the screen, so this works for the creatures of the
 * game, for those with GeckoLib models and for those of other mods, with everything they wear and hold. After that it can be drawn in that pose as often as one likes: whoever is in
 * the ice does not move any more, whatever their animations do.
 */
@OnlyIn(Dist.CLIENT)
final class CapturedBody {
    /** The shadow on the ground has the same kind of corners as a body, but is none. */
    private static final RenderType SHADOW = RenderType.entityShadow(new ResourceLocation("textures/misc/shadow.png"));
    /** The creature is drawn once with this light. Whatever has it will get the light of the place, everything else glows by itself. */
    private static final int ORDINARY_LIGHT = LightTexture.pack(6, 9);
    /** Position, colour, place in the picture, normal. */
    private static final int NUMBERS = 12;
    /** A picture has a name in the description of how something is drawn, and nowhere else that one could ask. */
    private static final Pattern PICTURE = Pattern.compile("texture\\[Optional\\[([^\\]]+)\\]");
    /** How far something they hold or wear may stick out of the box in which they stand, in blocks. */
    private static final double BELONGS = 2.0D;
    /** Pixels fainter than that are not drawn. */
    private static final int FAINTEST = 26;

    private final Map<RenderType, Corners> layers;

    private CapturedBody(Map<RenderType, Corners> layers) {
        this.layers = layers;
    }

    /** Takes down everything that is drawn. Whoever draws may say everything about a corner at once, or one thing after the other. */
    private static final class Corners implements VertexConsumer {
        private float[] numbers = new float[NUMBERS * 256];
        private int[] lights = new int[512];
        private int count;

        @Override
        public @NotNull VertexConsumer vertex(double x, double y, double z) {
            if (this.count * 2 + 2 > this.lights.length) {
                this.numbers = Arrays.copyOf(this.numbers, this.numbers.length * 2);
                this.lights = Arrays.copyOf(this.lights, this.lights.length * 2);
            }
            this.set(0, (float) x, (float) y, (float) z);
            this.set(3, 1.0F, 1.0F, 1.0F);
            this.set(6, 1.0F);
            this.lights[this.count * 2] = OverlayTexture.NO_OVERLAY;
            this.lights[this.count * 2 + 1] = ORDINARY_LIGHT;
            return this;
        }

        private void set(int from, float... values) {
            System.arraycopy(values, 0, this.numbers, this.count * NUMBERS + from, values.length);
        }

        @Override
        public @NotNull VertexConsumer color(int red, int green, int blue, int alpha) {
            this.set(3, red / 255.0F, green / 255.0F, blue / 255.0F, alpha / 255.0F);
            return this;
        }

        @Override
        public @NotNull VertexConsumer uv(float u, float v) {
            this.set(7, u, v);
            return this;
        }

        @Override
        public @NotNull VertexConsumer overlayCoords(int u, int v) {
            this.lights[this.count * 2] = u & 0xFFFF | v << 16;
            return this;
        }

        @Override
        public @NotNull VertexConsumer uv2(int u, int v) {
            this.lights[this.count * 2 + 1] = u & 0xFFFF | v << 16;
            return this;
        }

        @Override
        public @NotNull VertexConsumer normal(float x, float y, float z) {
            this.set(9, x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            this.count++;
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }

        /** Whatever reaches farther than this is no part of the body: the beam of a guardian, for example. */
        private void keepOnly(AABB near) {
            int kept = 0;
            for (int i = 0; i + 3 < this.count; i += 4) {
                if (near.contains(this.place(i)) && near.contains(this.place(i + 1)) && near.contains(this.place(i + 2)) && near.contains(this.place(i + 3))) {
                    System.arraycopy(this.numbers, i * NUMBERS, this.numbers, kept * NUMBERS, 4 * NUMBERS);
                    System.arraycopy(this.lights, i * 2, this.lights, kept * 2, 8);
                    kept += 4;
                }
            }
            this.count = kept;
        }

        private Vec3 place(int corner) {
            return new Vec3(this.numbers[corner * NUMBERS], this.numbers[corner * NUMBERS + 1], this.numbers[corner * NUMBERS + 2]);
        }

        private Vec3 normal(int corner) {
            return new Vec3(this.numbers[corner * NUMBERS + 9], this.numbers[corner * NUMBERS + 10], this.numbers[corner * NUMBERS + 11]);
        }
    }

    /** Whether it belongs to a body: not the shadow, a name, a leash or the shimmer of something enchanted. */
    static boolean isBody(RenderType type) {
        return type.format() == DefaultVertexFormat.NEW_ENTITY && type != SHADOW;
    }

    /** What is drawn into these buffers is not seen, unless it is no part of the body: then it goes to the game. */
    static MultiBufferSource withoutBody(MultiBufferSource game) {
        Corners nowhere = new Corners();
        return type -> {
            nowhere.count = 0;
            return isBody(type) ? nowhere : game.getBuffer(type);
        };
    }

    static CapturedBody of(LivingEntity creature, StillPose pose) {
        Map<RenderType, Corners> layers = new LinkedHashMap<>();
        Corners nowhere = new Corners();
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(creature);
        pose.during(creature, () -> {
            PoseStack poseStack = new PoseStack();
            Vec3 offset = renderer.getRenderOffset(creature, 1.0F);
            poseStack.translate(offset.x, offset.y, offset.z);
            renderer.render(creature, creature.getYRot(), 1.0F, poseStack, type -> isBody(type) ? layers.computeIfAbsent(type, key -> new Corners()) : nowhere, ORDINARY_LIGHT);
        });
        AABB near = creature.getBoundingBox().move(creature.position().reverse()).inflate(BELONGS + creature.getBbWidth());
        layers.values().forEach(corners -> corners.keepOnly(near));
        layers.values().removeIf(corners -> corners.count < 4);
        return new CapturedBody(layers);
    }

    /** All faces that one can see. Of somebody invisible only the box they stand in. */
    List<Skin> skin(LivingEntity creature) {
        List<Skin> skin = new ArrayList<>();
        this.layers.forEach((type, corners) -> {
            Picture picture = Picture.of(type);
            for (int i = 0; i + 3 < corners.count; i += 4) {
                Skin face = new Skin(new Vec3[]{corners.place(i), corners.place(i + 1), corners.place(i + 2), corners.place(i + 3)}, corners.normal(i));
                if (picture == null || picture.isVisible(corners.numbers, i)) {
                    skin.add(face);
                }
            }
        });
        return skin.isEmpty() ? box(creature) : skin;
    }

    private static List<Skin> box(LivingEntity creature) {
        AABB box = creature.getBoundingBox().move(creature.position().reverse());
        List<Skin> skin = new ArrayList<>();
        for (int side = 0; side < 6; side++) {
            Vec3[] corners = new Vec3[4];
            for (int i = 0; i < 4; i++) {
                int[] corner = IceGrid.CORNERS[side][i];
                corners[i] = new Vec3(corner[0] == 0 ? box.minX : box.maxX, corner[1] == 0 ? box.minY : box.maxY, corner[2] == 0 ? box.minZ : box.maxZ);
            }
            skin.add(new Skin(corners, IceCast.normal(side)));
        }
        return skin;
    }

    /**
     * @param stance how the figure stands in the world
     * @param cold   how pale and dark it is, from 0 to 1
     */
    void draw(MultiBufferSource buffers, Matrix4f pose, Vec3 eye, Stance stance, int light, int overlay, double cold) {
        float[] view = new float[16];
        pose.store(java.nio.FloatBuffer.wrap(view));
        float red = (float) Mth.lerp(cold, 1.0D, 0.75D);
        float green = (float) Mth.lerp(cold, 1.0D, 0.81D);
        float blue = (float) Mth.lerp(cold, 1.0D, 0.87D);
        this.layers.forEach((type, corners) -> {
            VertexConsumer out = buffers.getBuffer(type);
            float[] n = corners.numbers;
            for (int i = 0; i < corners.count; i++) {
                int at = i * NUMBERS;
                Vec3 place = stance.at(corners.place(i)).subtract(eye);
                Vec3 normal = stance.way(corners.normal(i));
                int itsLight = corners.lights[i * 2 + 1];
                int itsOverlay = corners.lights[i * 2];
                out.vertex(turned(view, 0, place) + view[12], turned(view, 1, place) + view[13], turned(view, 2, place) + view[14], n[at + 3] * red, n[at + 4] * green, n[at + 5] * blue, n[at + 6], n[at + 7], n[at + 8],
                        itsOverlay == OverlayTexture.NO_OVERLAY ? overlay : itsOverlay, itsLight == ORDINARY_LIGHT ? light : itsLight, turned(view, 0, normal), turned(view, 1, normal), turned(view, 2, normal));
            }
        });
    }

    private static float turned(float[] view, int row, Vec3 v) {
        return (float) (view[row] * v.x + view[4 + row] * v.y + view[8 + row] * v.z);
    }

    /** The picture on a body, only to know where it is empty: hats, cloth and fur are often painted on faces much larger than themselves, and would make the ice much too wide. */
    private static final class Picture {
        private static final Map<ResourceLocation, Picture> KNOWN = new HashMap<>();
        private final int width;
        private final boolean[] visible;

        private Picture(NativeImage image) {
            this.width = image.getWidth();
            this.visible = new boolean[image.getWidth() * image.getHeight()];
            for (int i = 0; i < this.visible.length; i++) {
                this.visible[i] = (image.getPixelRGBA(i % this.width, i / this.width) >>> 24) >= FAINTEST;
            }
        }

        /** {@code null} if it is no file, for example if many pictures have been put together into one. Then everything counts as visible. */
        @Nullable
        private static Picture of(RenderType type) {
            Matcher found = PICTURE.matcher(type.toString());
            ResourceLocation name = found.find() ? ResourceLocation.tryParse(found.group(1)) : null;
            return name == null ? null : KNOWN.computeIfAbsent(name, Picture::read);
        }

        @Nullable
        private static Picture read(ResourceLocation name) {
            try (InputStream file = Minecraft.getInstance().getResourceManager().getResourceOrThrow(name).open(); NativeImage image = NativeImage.read(file)) {
                return new Picture(image);
            } catch (IOException notThere) {
                return null;
            }
        }

        private boolean isVisible(float[] numbers, int first) {
            float left = Float.MAX_VALUE;
            float top = Float.MAX_VALUE;
            float right = -Float.MAX_VALUE;
            float bottom = -Float.MAX_VALUE;
            for (int i = first; i < first + 4; i++) {
                float u = numbers[i * NUMBERS + 7];
                float v = numbers[i * NUMBERS + 8];
                left = Math.min(left, u);
                right = Math.max(right, u);
                top = Math.min(top, v);
                bottom = Math.max(bottom, v);
            }
            int height = this.visible.length / this.width;
            for (int y = Mth.floor(top * height + 0.01F); y < Math.max(bottom * height - 0.01F, top * height + 0.02F); y++) {
                for (int x = Mth.floor(left * this.width + 0.01F); x < Math.max(right * this.width - 0.01F, left * this.width + 0.02F); x++) {
                    if (this.visible[Math.floorMod(y, height) * this.width + Math.floorMod(x, this.width)]) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /** Pictures may look different after another resource pack has been chosen. */
    static void forgetPictures() {
        Picture.KNOWN.clear();
    }
}
