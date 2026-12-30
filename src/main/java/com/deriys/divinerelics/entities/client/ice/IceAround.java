package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.leviathan.Stance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Matrix4f;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.deriys.divinerelics.entities.client.runic.Shapes.random;

/** The ice around somebody from the first frost on the skin until the last piece has melted, no matter what holds it and what breaks it. It is told what time it is, and draws. */
@OnlyIn(Dist.CLIENT)
final class IceAround {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** How much of the body the ice in front of it hides: the denser one of the versions the user has seen. */
    private static final double COVER = 0.58D;
    private static final double SPIKES_COVER = COVER + 0.34D;
    /** So long after the first cold the ice itself begins to grow. */
    private static final double ICE_AFTER_COLD = 1.2D;
    /** Whoever first looks at somebody in the ice later than this finds all of it there. */
    private static final double SEEN_LATE = 12.0D;
    private static final int WHITE = 0xFFFFFF;
    private static final int SHADE = 0x295C85;
    private static final int LIT = 0xBFF7FF;
    private static final double LINE = 0.0085D;

    /** Where somebody has struck the ice: there it stays cracked. */
    private record Blow(double when, Vec3 place) {
    }

    /** How long the ice needs until all of it is there. */
    private final double grows;
    private final CompletableFuture<IceCast> making;
    @Nullable
    private IceCast cast;
    /** When the cast was ready: with a slow computer the ice comes later, but it never skips its growing. */
    private double readyAt;
    private final List<Blow> blows = new ArrayList<>();
    private List<FlyingIce> flying = List.of();

    IceAround(List<Skin> skin, Vec3 wound, Vec3 blow, IceShape shape, double grows) {
        this.grows = grows;
        this.making = CompletableFuture.supplyAsync(() -> new IceCast(skin, wound, blow, shape), Util.backgroundExecutor()).exceptionally(problem -> {
            LOGGER.error("No ice could be made around somebody", problem);
            return null; // then they are frozen without it
        });
    }

    /** @param age ticks since the cold came @return {@code null} while it is still being made */
    @Nullable
    IceCast cast(double age) {
        if (this.cast == null && this.making.isDone() && this.making.join() != null) {
            this.cast = this.making.join();
            this.readyAt = age;
        }
        return this.cast;
    }

    /** When everything of it is there. */
    double isWholeAt() {
        return this.late() + this.grows + 2.5D;
    }

    private double late() {
        return this.readyAt > SEEN_LATE ? 0.0D : Math.max(0.0D, this.readyAt - 1.0D);
    }

    /** How far the cold has got, from 0 to more than 1. */
    double cold(double age) {
        double grown = (age - this.late()) / this.grows;
        return grown < 0.0D ? -1.0D : 1.25D * (1.0D - Math.pow(1.0D - Math.min(1.0D, grown), 1.7D));
    }

    private double thick(double age) {
        double grown = (age - this.late() - ICE_AFTER_COLD) / (this.grows + 1.5D);
        return grown < 0.0D ? -1.0D : 1.25D * (1.0D - Math.pow(1.0D - Math.min(1.0D, grown), 1.6D));
    }

    /** Somebody strikes it. @return where the ice was hit, seen from between the feet, or {@code null} if there is none yet */
    @Nullable
    IceCast.Face strike(double age, Vec3 from) {
        if (this.cast == null || this.cast.faces.isEmpty()) {
            return null;
        }
        IceCast.Face best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < 60; i++) {
            IceCast.Face face = this.any();
            double far = face.corners()[0].distanceTo(from) + 0.4D * random().nextDouble();
            if (far < least) {
                least = far;
                best = face;
            }
        }
        this.blows.add(new Blow(age, best.corners()[0]));
        return best;
    }

    /** Any one of its faces. Only when there is a cast. */
    IceCast.Face any() {
        return this.cast.faces.get(random().nextInt(this.cast.faces.size()));
    }

    /** From now on its pieces fly. @param withBody whether the body breaks with it */
    void breakUp(Stance stance, FlyingIce.Force force, boolean withBody, Vec3 blow, double body, ClientLevel level) {
        if (this.cast == null) {
            return;
        }
        this.flying = new ArrayList<>();
        for (IceCast.Piece piece : withBody ? this.cast.piecesWithBody : this.cast.pieces) {
            this.flying.add(new FlyingIce(this.cast, piece, null, stance, force, blow, body, level));
        }
        for (IceCast.Spike spike : this.cast.spikes) {
            this.flying.add(new FlyingIce(this.cast, null, spike, stance, force, blow, body, level));
        }
    }

    /** Every tick after it has broken. @return whether something of it is still there */
    boolean tickPieces(double since, double body) {
        this.flying.removeIf(piece -> {
            boolean gone = piece.ends() <= since;
            if (gone) {
                piece.vanish(body);
            }
            return gone;
        });
        return !this.flying.isEmpty();
    }

    // ---------------------------------------------------------------- drawing

    /** @param body whether the cast itself is drawn, or only the spikes around it */
    void draw(IceBrush brush, Stance stance, double age, boolean body) {
        IceCast ice = this.cast(age);
        if (ice == null) {
            return;
        }
        if (body) {
            brush.place(stance.at(Vec3.ZERO), stance.turn(), 1.0D);
            brush.cast(ice, this.cold(age), this.thick(age), COVER);
        }
        double since = age - this.late();
        for (IceCast.Spike spike : ice.spikes) {
            double part = (since - 1.4D - (spike.away() + spike.late()) * this.grows * 0.62D) / 2.6D;
            if (part > 0.0D) {
                double grown = Curves.smooth(part) * (1.0D + 0.14D * Math.max(0.0D, 1.0D - Math.abs(Math.min(part, 1.0D) - 0.85D) / 0.3D));
                brush.place(stance.at(spike.foot()), stance.turn().times(FlyingIce.leaning(spike)), 1.0D);
                brush.spike(spike, grown, 0.0D, SPIKES_COVER);
            }
        }
    }

    void drawPieces(IceBrush brush, Stance stance, double since) {
        for (FlyingIce piece : this.flying) {
            piece.draw(brush, since, stance, COVER);
        }
    }

    /**
     * Thin lines where it will break, white with a dark side, so that one sees them on pale ice as well.
     *
     * @param torn  how far the cracks from the wound have got, from 0 to 1, because the axe is being pulled out
     * @param tired how much of the time is over in which the ice gives way by itself, from 0 to 1
     */
    void drawCracks(MultiBufferSource buffers, Matrix4f pose, Vec3 eye, Stance stance, double age, double torn, double tired, int light) {
        if (this.cast == null || age < this.isWholeAt() - 2.5D || torn <= 0.0D && tired <= 0.0D && this.blows.isEmpty()) {
            return;
        }
        VertexConsumer lines = buffers.getBuffer(FireRenderType.SOFT);
        VertexConsumer lit = torn > 0.0D ? buffers.getBuffer(FireRenderType.LIGHT) : null;
        for (IceCast.Crack crack : this.cast.cracks) {
            double open = tired > 0.0D ? Curves.smooth((tired * 1.2D - crack.away()) * 6.0D) * (0.45D + 0.5D * tired) : 0.0D;
            if (torn > 0.0D && crack.away() < 1.15D * Curves.smooth(torn) + 0.05D) {
                open = 1.0D;
            }
            for (Blow blow : this.blows) {
                double far = crack.from().distanceTo(blow.place);
                open = Math.max(open, Curves.smooth((0.62D * Curves.smooth((age - blow.when + 0.6D) / 2.0D) - far) * 6.0D));
            }
            if (open < 0.05D) {
                continue;
            }
            Vec3 normal = stance.way(crack.normal());
            Vec3 from = stance.at(crack.from()).subtract(eye).add(normal.scale(0.006D));
            if (from.dot(normal) >= 0.0D) {
                continue;
            }
            Vec3 to = stance.at(crack.to()).subtract(eye).add(normal.scale(0.006D));
            Vec3 side = to.subtract(from).cross(normal).normalize().scale(LINE);
            line(lines, pose, from, to, side, 1.0D, 2.4D, SHADE, 0.55D * open, light);
            line(lines, pose, from, to, side, -1.0D, 1.0D, WHITE, 0.95D * open, light);
            if (lit != null) {
                line(lit, pose, from, to, side, -1.6D, 1.6D, LIT, open * torn, LightTexture.FULL_BRIGHT);
            }
        }
    }

    private static void line(VertexConsumer out, Matrix4f pose, Vec3 from, Vec3 to, Vec3 side, double near, double far, int color, double alpha, int light) {
        float u = FireRenderType.WHITE.x() + 2.0F;
        float v = FireRenderType.WHITE.y() + 2.0F;
        float strong = (float) Mth.clamp(alpha, 0.0D, 1.0D);
        FireRenderType.vertex(out, pose, from.add(side.scale(near)), u, v, color, strong, light);
        FireRenderType.vertex(out, pose, from.add(side.scale(far)), u, v, color, strong, light);
        FireRenderType.vertex(out, pose, to.add(side.scale(far)), u, v, color, strong, light);
        FireRenderType.vertex(out, pose, to.add(side.scale(near)), u, v, color, strong, light);
    }
}
