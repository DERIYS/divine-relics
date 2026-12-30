package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.nio.FloatBuffer;

/**
 * Draws ice in one picture: whole casts, spikes and pieces. Where one looks along the outline of the body, one looks through much ice: there it is dense. In front of the body it is
 * clearer. A cast has up to four thousand faces, so this works with plain numbers.
 */
@OnlyIn(Dist.CLIENT)
final class IceBrush {
    /** How much denser it is along the outline. */
    private static final double OUTLINE = 0.55D;
    private static final double PIECE_OUTLINE = 0.30D;
    /** How much the little edges stand out. */
    private static final double EDGES = 0.045D;
    /** From what part of its height to what part each of the three blocks of a spike goes, and how thick it is. */
    private static final double[][] SPIKE = {{-0.12D, 0.46D, 1.0D}, {0.40D, 0.78D, 0.70D}, {0.72D, 1.0D, 0.40D}};
    /** How white the light out of the wound makes the ice. */
    private static final double LIT = 0.35D;

    private final VertexConsumer out;
    private final Vec3 eye;
    private final float[] view = new float[16];
    /** Where each side of a block looks, in the world and on the screen. */
    private final Vec3[] sides = new Vec3[6];
    private final float[][] normals = new float[6][3];
    private int light;
    /** Cold light that comes out of the wound. */
    private double glow;
    private Vec3 at = Vec3.ZERO;
    private Turn turn = Turn.NONE;
    private double size = 1.0D;

    IceBrush(VertexConsumer out, Matrix4f pose, Vec3 eye) {
        this.out = out;
        this.eye = eye;
        pose.store(FloatBuffer.wrap(this.view));
    }

    /** From now on everything is lit like this. */
    void lit(int light, double glow) {
        this.light = light;
        this.glow = glow;
    }

    /** From now on everything is seen from this place, turned and sized like this. */
    void place(Vec3 at, Turn turn, double size) {
        this.at = at.subtract(this.eye);
        this.turn = turn;
        this.size = size;
        for (int side = 0; side < 6; side++) {
            this.sides[side] = turn.apply(IceCast.normal(side));
            // Ice throws no hard shadows: every side looks up a little.
            Vec3 normal = this.sides[side].scale(0.6D).add(0.0D, 0.7D, 0.0D).normalize();
            for (int i = 0; i < 3; i++) {
                this.normals[side][i] = (float) (this.view[i] * normal.x + this.view[4 + i] * normal.y + this.view[8 + i] * normal.z);
            }
        }
    }

    /** @param white how much snow there is, from 0 to 1 */
    private void corner(double x, double y, double z, float[] normal, double u, double v, float light, double white, double alpha) {
        float shade = Math.min(1.0F, light);
        this.out.vertex((float) (this.view[0] * x + this.view[4] * y + this.view[8] * z + this.view[12]), (float) (this.view[1] * x + this.view[5] * y + this.view[9] * z + this.view[13]),
                (float) (this.view[2] * x + this.view[6] * y + this.view[10] * z + this.view[14]), shade, shade, shade, (float) Mth.clamp(alpha, 0.0D, 1.0D), (float) u, (float) v,
                OverlayTexture.pack(OverlayTexture.u((float) Mth.clamp(white, 0.0D, 1.0D)), OverlayTexture.v(false)), this.light, normal[0], normal[1], normal[2]);
    }

    /**
     * The whole cast.
     *
     * @param cold  how far the cold has got, as a thin skin
     * @param grown how far the ice behind it is as thick as it gets
     * @param cover how much of what is behind it the ice hides in front of the body
     */
    void cast(IceCast cast, double cold, double grown, double cover) {
        Turn t = this.turn;
        double[] x = new double[4];
        double[] y = new double[4];
        double[] z = new double[4];
        double[] whites = new double[4];
        double[] alphas = new double[4];
        for (IceCast.Face face : cast.faces) {
            float[] away = face.away();
            // Its blocks are as large as pixels, so each of them is either there or not.
            double ahead = Math.max(cold, grown) - (away[0] + away[2]) * 0.5D + (face.chance() - 0.5D) * 0.12D;
            if (ahead < 0.0D) {
                continue;
            }
            double front = cold > 1.2D ? 0.0D : 1.0D - Curves.smooth(ahead / 0.10D);
            Vec3 turned = this.sides[face.side()];
            for (int i = 0; i < 4; i++) {
                Vec3 corner = face.corners()[i];
                double left = 1.0D - Curves.smooth((grown - away[i]) * 3.2D);
                Vec3 inwards = face.inwards()[i];
                double px = corner.x + inwards.x * left;
                double py = corner.y + inwards.y * left;
                double pz = corner.z + inwards.z * left;
                x[i] = this.at.x + t.a() * px + t.b() * py + t.c() * pz;
                y[i] = this.at.y + t.d() * px + t.e() * py + t.f() * pz;
                z[i] = this.at.z + t.g() * px + t.h() * py + t.i() * pz;
                Vec3 round = face.round()[i];
                double rx = t.a() * round.x + t.b() * round.y + t.c() * round.z;
                double ry = t.d() * round.x + t.e() * round.y + t.f() * round.z;
                double rz = t.g() * round.x + t.h() * round.y + t.i() * round.z;
                double far = Math.sqrt(x[i] * x[i] + y[i] * y[i] + z[i] * z[i]);
                double facing = Math.min(1.0D, Math.abs(rx * x[i] + ry * y[i] + rz * z[i]) / Math.max(1.0E-4D, far));
                double lit = this.glow * face.lit()[i];
                alphas[i] = cover + OUTLINE * (1.0D - facing) * Math.sqrt(1.0D - facing) + 0.3D * front + 0.15D * lit;
                whites[i] = face.snow() + 0.8D * front + EDGES * face.edges() + LIT * lit;
            }
            if (turned.x * x[0] + turned.y * y[0] + turned.z * z[0] >= 0.0D) {
                continue; // it looks away
            }
            for (int i = 0; i < 4; i++) {
                Vec3 corner = face.corners()[i];
                this.corner(x[i], y[i], z[i], this.normals[face.side()], across(corner, face.side()), up(corner, face.side()), face.light(), whites[i], alphas[i]);
            }
        }
    }

    /** Sixteen pixels to a block, as everywhere. */
    private static double across(Vec3 corner, int side) {
        return side < 2 ? corner.z : corner.x;
    }

    private static double up(Vec3 corner, int side) {
        return side == IceGrid.UP || side == IceGrid.DOWN ? corner.z : corner.y;
    }

    private void face(Vec3[] corners, int side, float light, double snow, double away, double alpha) {
        double white = snow + LIT * this.glow * IceCast.lit(away);
        Vec3 normal = this.sides[side];
        Vec3 first = this.at.add(this.turn.apply(corners[0]).scale(this.size));
        if (normal.dot(first) >= 0.0D) {
            return;
        }
        for (Vec3 corner : corners) {
            Vec3 place = this.at.add(this.turn.apply(corner).scale(this.size));
            double facing = Math.min(1.0D, Math.abs(normal.dot(place)) / Math.max(1.0E-4D, place.length()));
            this.corner(place.x, place.y, place.z, this.normals[side], across(corner, side), up(corner, side), light, white, alpha + PIECE_OUTLINE * (1.0D - facing) * (1.0D - facing));
        }
    }

    /** A piece that has broken off, seen from its middle. */
    void piece(IceCast.Piece piece, double alpha) {
        for (IceCast.PieceFace face : piece.faces()) {
            this.face(face.corners(), face.side(), face.light(), face.snow(), piece.away(), alpha);
        }
    }

    /** A spike, seen from its foot and as if it stood upright. @param from how far below its foot everything is, for one that flies around its middle */
    void spike(IceCast.Spike spike, double grown, double from, double alpha) {
        double height = spike.height() * grown;
        if (height < 0.03D) {
            return;
        }
        for (double[] part : SPIKE) {
            double half = spike.width() * part[2] * 0.5D;
            double low = height * part[0] - from;
            double high = height * part[1] - from;
            for (int side = 0; side < 6; side++) {
                Vec3[] corners = new Vec3[4];
                for (int i = 0; i < 4; i++) {
                    int[] corner = IceGrid.CORNERS[side][i];
                    corners[i] = new Vec3(corner[0] == 0 ? -half : half, corner[1] == 0 ? low : high, corner[2] == 0 ? -half : half);
                }
                this.face(corners, side, 0.98F + 0.05F * (float) part[2], side == IceGrid.UP ? 0.5D : 0.0D, spike.away(), alpha);
            }
        }
    }
}
