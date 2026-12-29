package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/** See-through pictures of him where he has just been: only light, brightest where he turns away from the eye. They are drawn before himself, so they never lie over him. */
@OnlyIn(Dist.CLIENT)
final class AfterImages implements VertexConsumer {
    private static final int CORNERS = 4;
    /** Three numbers for each corner, and then where the face points. */
    private static final int FACE = CORNERS * 3 + 3;
    /** Smaller faces are weapons he does not hold at the moment. */
    private static final double SMALLEST = 1.0E-6D;

    private float[] faces = new float[FACE * 1024];
    private int count;
    private int corner;

    /** Draws what it has been given, for so many ticks. */
    void shines(Vec3 place, double life, double strong) {
        float[] all = Arrays.copyOf(this.faces, this.count * FACE);
        RunicEffects.solid(life, 0.0D, (canvas, age, part) -> {
            KingBrush brush = new KingBrush(canvas);
            if (canvas.view.firstPerson && place.add(0.0D, 1.5D, 0.0D).distanceTo(canvas.view.eye) < 2.5D) {
                return; // or one would stand right in it
            }
            double now = strong * Math.pow(1.0D - part, 1.4D);
            Vec3 eye = canvas.view.eye.subtract(place);
            for (int face = 0; face < all.length; face += FACE) {
                double x = eye.x - all[face];
                double y = eye.y - all[face + 1];
                double z = eye.z - all[face + 2];
                double facing = (x * all[face + 12] + y * all[face + 13] + z * all[face + 14]) / Math.sqrt(x * x + y * y + z * z);
                if (facing > 0.0D) {
                    double turned = Math.floor((1.0D - facing) * 4.0D + 0.5D) / 4.0D;
                    double alpha = now * (0.10D + 0.75D * turned);
                    if (alpha > 0.03D) {
                        brush.face(corner(all, face, place), corner(all, face + 3, place), corner(all, face + 6, place), corner(all, face + 9, place), turned > 0.5D ? KingLight.KING.bright() : KingLight.KING.deep(),
                                alpha, alpha, alpha, alpha);
                    }
                }
            }
        });
    }

    private static Vec3 corner(float[] all, int at, Vec3 place) {
        return place.add(all[at], all[at + 1], all[at + 2]);
    }

    // ---------------------------------------------------------------- what the model draws into it

    @Override
    public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
        int face = this.count * FACE;
        if (face + FACE > this.faces.length) {
            this.faces = Arrays.copyOf(this.faces, this.faces.length * 2);
        }
        int at = face + this.corner * 3;
        this.faces[at] = x;
        this.faces[at + 1] = y;
        this.faces[at + 2] = z;
        if (++this.corner == CORNERS) {
            this.corner = 0;
            this.faces[face + 12] = normalX;
            this.faces[face + 13] = normalY;
            this.faces[face + 14] = normalZ;
            this.count += this.isLargeEnough(face) ? 1 : 0;
        }
    }

    private boolean isLargeEnough(int face) {
        double wide = Mth.lengthSquared(this.faces[face] - this.faces[face + 3], this.faces[face + 1] - this.faces[face + 4], this.faces[face + 2] - this.faces[face + 5]);
        double high = Mth.lengthSquared(this.faces[face] - this.faces[face + 9], this.faces[face + 1] - this.faces[face + 10], this.faces[face + 2] - this.faces[face + 11]);
        return wide > SMALLEST && high > SMALLEST;
    }

    @Override
    public @NotNull VertexConsumer vertex(double x, double y, double z) {
        throw new UnsupportedOperationException("The model gives all numbers of a corner at once");
    }

    @Override
    public @NotNull VertexConsumer color(int red, int green, int blue, int alpha) {
        return this;
    }

    @Override
    public @NotNull VertexConsumer uv(float u, float v) {
        return this;
    }

    @Override
    public @NotNull VertexConsumer overlayCoords(int u, int v) {
        return this;
    }

    @Override
    public @NotNull VertexConsumer uv2(int u, int v) {
        return this;
    }

    @Override
    public @NotNull VertexConsumer normal(float x, float y, float z) {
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
