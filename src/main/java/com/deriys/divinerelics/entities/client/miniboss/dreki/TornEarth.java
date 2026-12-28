package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/**
 * Ground that is torn open where the Dreki digs through it and breaks out: a furrow, then a dark ragged patch with clods round its edge. It is only a picture,
 * no block changes. Its pieces are a quarter of a block wide, so that it looks like the game's own ground.
 */
@OnlyIn(Dist.CLIENT)
final class TornEarth {
    private static final double PIECE = 0.25D;
    /** So long it stays, and so long it takes to sink back into the ground, in ticks. */
    private static final double LASTS = 130.0D;
    private static final double SINKS = 14.0D;
    /** Half the width of the patch and half its length. */
    private static final double WIDE = 1.35D;
    private static final double LONG = 2.15D;
    private static final int CLODS = 30;

    private final Map<Long, Piece> pieces = new HashMap<>();
    private final ResourceLocation block;
    /** The tick of the introduction in which it began to be drawn. */
    private final int since;

    /** @param deep from 0 in the middle, where it is darkest, to 1 at the edge */
    private record Piece(Vec3 place, double born, double deep, double chance) {
    }

    TornEarth(Vec3 place, int since) {
        this.block = earthAt(place);
        this.since = since;
        RunicEffects.solid(LASTS, 0.0D, (canvas, age, part) -> {
            TextureAtlasSprite picture = Canvas.sprite(this.block);
            double left = Curves.smooth((LASTS - age) / SINKS);
            for (Piece piece : this.pieces.values()) {
                double grown = Mth.clamp((age - piece.born) / 1.2D, 0.0D, 1.0D) * left;
                if (grown > 0.02D) {
                    int shade = (int) (255.0D * Mth.clamp(0.28D + 0.32D * piece.deep + 0.12D * (piece.chance - 0.5D), 0.0D, 1.0D));
                    double height = 0.02D + 0.05D * piece.chance * grown;
                    canvas.box(piece.place.add(0.0D, height / 2.0D, 0.0D), Turn.NONE, new Vec3(PIECE, height, PIECE), picture, shade << 16 | shade << 8 | shade, canvas.lightAt(piece.place.add(0.0D, 0.3D, 0.0D)), piece.chance);
                }
            }
        });
    }

    /** @param tick of the introduction */
    private void dig(Vec3 place, double tick, double deep) {
        long x = Math.round(place.x / PIECE - 0.5D);
        long z = Math.round(place.z / PIECE - 0.5D);
        this.pieces.computeIfAbsent(x << 32 ^ z & 0xFFFFFFFFL, key -> {
            double middleX = (x + 0.5D) * PIECE;
            double middleZ = (z + 0.5D) * PIECE;
            double height = GroundSurface.nearest(Minecraft.getInstance().level, middleX, middleZ, place.y, 1, 2);
            return new Piece(new Vec3(middleX, Double.isInfinite(height) ? place.y : height, middleZ), tick - this.since, Mth.clamp(deep, 0.0D, 1.0D), some());
        });
    }

    /** The furrow behind the fin, from one place to the next. */
    void furrow(Vec3 from, Vec3 to, int tick) {
        Vec3 way = to.subtract(from);
        Vec3 side = way.lengthSqr() < 1.0E-6D ? Vec3.ZERO : way.cross(UP).normalize().scale(PIECE);
        int steps = Math.max(1, Mth.ceil(way.length() / 0.12D));
        for (int i = 1; i <= steps; i++) {
            Vec3 place = from.lerp(to, (double) i / steps);
            this.dig(place, tick, 0.1D);
            for (int sign = -1; sign <= 1; sign += 2) {
                if (some() < 0.4D) {
                    this.dig(place.add(side.scale(sign)), tick, 0.7D);
                }
            }
        }
    }

    /** The place where it breaks out: a patch that spreads from its middle, with clods round it. */
    void breaksOpen(Vec3 middle, Vec3 ahead, int tick) {
        Vec3 right = new Vec3(-ahead.z, 0.0D, ahead.x);
        for (double x = -2.0D; x <= 2.0D; x += PIECE / 2.0D) {
            for (double z = -2.9D; z <= 2.9D; z += PIECE / 2.0D) {
                double far = Math.hypot(x / WIDE, z / LONG);
                double edge = far + 0.34D * (some() - 0.5D);
                if (edge < 1.0D) {
                    this.dig(middle.add(right.scale(x)).add(ahead.scale(z)), tick + 1.6D * far, edge * edge * edge);
                }
            }
        }
        for (int i = 0; i < many(CLODS); i++) {
            double angle = Mth.TWO_PI * some();
            double far = 0.95D + 0.4D * some();
            double seed = some();
            double size = 0.12D + 0.24D * seed * seed;
            Vec3 flat = middle.add(right.scale(WIDE * far * Math.cos(angle))).add(ahead.scale(LONG * far * Math.sin(angle)));
            double height = GroundSurface.nearest(Minecraft.getInstance().level, flat.x, flat.z, flat.y, 1, 2);
            Vec3 place = new Vec3(flat.x, (Double.isInfinite(height) ? flat.y : height) + size * 0.2D, flat.z);
            double stays = LASTS - tick + this.since;
            RunicEffects.solid(stays - 4.0D, 4.0D * some() + 3.0D, (canvas, clock, part) ->
                    Shapes.lump(canvas, place, size * Curves.smooth((1.0D - part) * stays / SINKS), 0.0D, seed, this.block));
        }
    }
}
