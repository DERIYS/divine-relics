package com.deriys.divinerelics.entities.client.gauntlet;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What a player looked like at a moment: the corners of everything that was drawn of their body and armor. {@link LightFigures} draws them again, out of light.
 *
 * @param origin all corners are seen from there
 */
@OnlyIn(Dist.CLIENT)
record Figure(Vec3 origin, List<Part> parts) {
    /** Three for the place, two for the picture. */
    static final int NUMBERS = 5;

    /** @param picture the number under which the graphics card knows the picture on it */
    record Part(int picture, float[] corners) {
    }

    /** What it looked like in between. */
    Figure towards(Figure other, double share) {
        if (share <= 0.0D || !this.isLike(other)) {
            return this;
        }
        Vec3 apart = other.origin.subtract(this.origin);
        float[] aside = {(float) apart.x, (float) apart.y, (float) apart.z};
        List<Part> between = new ArrayList<>();
        for (int i = 0; i < this.parts.size(); i++) {
            float[] from = this.parts.get(i).corners;
            float[] to = other.parts.get(i).corners;
            float[] corners = from.clone();
            for (int j = 0; j < corners.length; j++) {
                int number = j % NUMBERS;
                if (number < 3) {
                    corners[j] = Mth.lerp((float) share, from[j], to[j] + aside[number]);
                }
            }
            between.add(new Part(this.parts.get(i).picture, corners));
        }
        return new Figure(this.origin, between);
    }

    /** Whether it is made of the same parts: nobody has put on some armor in the meantime. */
    private boolean isLike(Figure other) {
        if (this.parts.size() != other.parts.size()) {
            return false;
        }
        for (int i = 0; i < this.parts.size(); i++) {
            if (this.parts.get(i).picture != other.parts.get(i).picture || this.parts.get(i).corners.length != other.parts.get(i).corners.length) {
                return false;
            }
        }
        return true;
    }

    /** Takes down what is drawn into it. */
    static final class Recorder implements MultiBufferSource {
        private final Vec3 origin;
        private final Matrix3f toWorld;
        private final List<Page> pages = new ArrayList<>();

        /** @param toWorld turns what is drawn back into the world, if it is drawn as somebody sees it */
        Recorder(Vec3 origin, Matrix3f toWorld) {
            this.origin = origin;
            this.toWorld = toWorld;
        }

        /** Only what has a picture of its own counts, not the shimmer of enchanted armor. */
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            if (type.format() != DefaultVertexFormat.NEW_ENTITY) {
                return new Nothing();
            }
            type.setupRenderState();
            int picture = RenderSystem.getShaderTexture(0);
            type.clearRenderState();
            for (Page page : this.pages) {
                if (page.picture == picture) {
                    return page;
                }
            }
            Page page = new Page(picture);
            this.pages.add(page);
            return page;
        }

        Vec3 place(float x, float y, float z) {
            Vector3f place = new Vector3f(x, y, z);
            place.transform(this.toWorld);
            return this.origin.add(place.x(), place.y(), place.z());
        }

        Figure figure() {
            return new Figure(this.origin, this.pages.stream().map(page -> new Part(page.picture, Arrays.copyOf(page.corners, page.count))).toList());
        }

        private final class Page extends Nothing {
            private final int picture;
            private float[] corners = new float[24 * 4 * NUMBERS];
            private int count;

            private Page(int picture) {
                this.picture = picture;
            }

            @Override
            public VertexConsumer vertex(double x, double y, double z) {
                if (this.count + NUMBERS > this.corners.length) {
                    this.corners = Arrays.copyOf(this.corners, this.corners.length * 2);
                }
                Vector3f place = new Vector3f((float) x, (float) y, (float) z);
                place.transform(Recorder.this.toWorld);
                this.corners[this.count] = place.x();
                this.corners[this.count + 1] = place.y();
                this.corners[this.count + 2] = place.z();
                return this;
            }

            @Override
            public VertexConsumer uv(float u, float v) {
                this.corners[this.count + 3] = u;
                this.corners[this.count + 4] = v;
                return this;
            }

            @Override
            public void endVertex() {
                this.count += NUMBERS;
            }
        }
    }

    /** Whatever is drawn into it is not drawn at all. Always a new one, because the game refuses to draw something enchanted into the same buffer twice. */
    static class Nothing implements VertexConsumer {
        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }
    }
}
