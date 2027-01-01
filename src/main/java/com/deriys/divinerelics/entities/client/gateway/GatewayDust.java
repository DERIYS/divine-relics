package com.deriys.divinerelics.entities.client.gateway;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/**
 * Dust, crumbs and sparks around a Mystic Gateway. Every one of them flies on a formula of the time alone, so everybody sees the same, and nothing has to be remembered. Units and seconds as in
 * {@link GatewayTimes}.
 */
@OnlyIn(Dist.CLIENT)
final class GatewayDust {
    private static final int[] SKY = {0x8FC4FF, 0x4F8EF0, 0xE4F2FF};
    private static final int[] DUST = {0x8E8D89, 0x7A7A79, 0x66686D, 0xA2A19C};
    private static final int[] SOIL = {0x4A3A2A, 0x5F4B35, 0x4B6233, 0x66803F};
    private static final int[] EMBER = {0xFFD070, 0xFFF0B8, 0xEDA037, 0xC0701F};
    private static final double LONGEST = 1.8D;
    /** The ring in the door: how high its middle is, its radius, and in front of what it lies. */
    private static final double RING_HIGH = 23.5D;
    private static final double RING_WIDE = 9.5D;
    private static final double RING_AHEAD = -4.2D;
    private static final int RING_SPARKS = 130;
    private static final int TRAIL = 4;
    private static final int SWIRL = 150;

    private GatewayDust() {
    }

    private static double chance(double n) {
        return Mth.frac(Math.sin(n * 127.1D + 311.7D) * 43758.5453D);
    }

    private static int darker(int color, double bright) {
        return (int) ((color >> 16 & 255) * bright) << 16 | (int) ((color >> 8 & 255) * bright) << 8 | (int) ((color & 255) * bright);
    }

    private static void bursts(VertexConsumer buffer, GatewayPlace place, List<GatewayTimes.Event> events, double t, double bright) {
        int number = 0;
        for (GatewayTimes.Event event : events) {
            double age = t - event.t;
            if (age >= 0.0D && age <= LONGEST) {
                burst(buffer, place, event, number, age, bright);
            }
            number++;
        }
    }

    /** Crumbs where a stone breaks loose, and a cloud where it comes down. */
    static void falling(VertexConsumer buffer, GatewayPlace place, double t, double bright) {
        bursts(buffer, place, GatewayTimes.TIMES.falls, t, bright);
    }

    static void assembling(VertexConsumer buffer, GatewayPlace place, double t, double bright) {
        bursts(buffer, place, GatewayTimes.TIMES.events, t, bright);
        ring(buffer, place, t);
        for (var stone : GatewayTimes.TIMES.stones.values()) {
            if (stone.path != null) {
                trail(buffer, place, stone, t);
            }
        }
    }

    /** How many specks fly up. */
    private static double count(GatewayTimes.Event event) {
        double most = switch (event.kind) {
            case "lock" -> 11.0D;
            case "blow" -> 20.0D;
            case "crumble" -> 7.0D;
            case "catch" -> 5.0D;
            case "open" -> 24.0D;
            case "burn" -> 30.0D;
            default -> 0.0D;
        };
        return most * (0.35D + event.force * 0.65D);
    }

    /** One stone falls onto another, soil crumbles away, or something catches fire. */
    private static void burst(VertexConsumer buffer, GatewayPlace place, GatewayTimes.Event event, int number, double age, double bright) {
        double[] lo = event.lo;
        double[] hi = event.hi;
        double middleX = (lo[0] + hi[0]) / 2.0D;
        double middleZ = (lo[2] + hi[2]) / 2.0D;
        double count = count(event);
        for (int i = 0; i < count; i++) {
            double k = number * 97.0D + i;
            double a = chance(k);
            double b = chance(k + 0.3D);
            double c = chance(k + 0.6D);
            boolean isBlow = event.kind.equals("blow");
            double u = age / ((isBlow ? 0.5D : 0.32D) + b * (event.kind.equals("crumble") ? 0.7D : 0.6D));
            if (u > 1.0D) {
                continue;
            }
            switch (event.kind) {
                case "lock", "blow" -> {
                    double[] rim = rim(lo, hi, chance(k + 0.9D));
                    double inside = 0.55D + 0.6D * chance(k + 0.4D);
                    double dx = (rim[0] - middleX) * inside;
                    double dz = (rim[1] - middleZ) * inside;
                    double far = Math.max(1.0E-3D, Math.sqrt(dx * dx + dz * dz));
                    double out = 1.0D + (7.0D + 15.0D * a) * (1.0D - Math.exp(-age * 5.0D)) * event.force / far;
                    double y = lo[1] + (chance(k + 0.7D) - 0.35D) * 5.0D + (c * 7.0D + 2.0D) * (1.0D - Math.exp(-age * 3.0D)) - (isBlow ? 0.0D : age * age * 14.0D); // on the ground the dust stays in the air
                    place.speck(buffer, middleX + dx * out, Math.max(0.6D, y), middleZ + dz * out, (0.45D + a * 0.55D) * Math.min(1.0D, age * 14.0D + 0.15D) * (1.0D - u * u * 0.75D), darker(DUST[i % DUST.length], bright));
                }
                case "crumble" -> place.speck(buffer, lo[0] + a * (hi[0] - lo[0]), Math.max(0.4D, lo[1] + c * 4.0D + (hi[1] - lo[1]) * 0.3D * b + 6.0D * age - 130.0D * age * age), lo[2] + b * (hi[2] - lo[2]),
                        0.5D + c * 0.5D, darker(SOIL[i % SOIL.length], bright));
                default -> {
                    double angle = a * Mth.TWO_PI;
                    double out = (5.0D + 14.0D * b) * (1.0D - Math.exp(-age * 4.0D)) * event.force;
                    int color = event.kind.equals("open") ? SKY[i % SKY.length] : EMBER[i % EMBER.length];
                    place.speck(buffer, middleX + Math.cos(angle) * out, (lo[1] + hi[1]) / 2.0D + Math.sin(angle) * out * 0.8D - age * age * 8.0D, lo[2] - 1.0D - c * 5.0D * age,
                            (event.kind.equals("catch") ? 0.4D : 0.6D) * (1.0D - u), color);
                }
            }
        }
    }

    /** A place on the lower edge of a box, all the way round for r from 0 to 1. */
    private static double[] rim(double[] lo, double[] hi, double r) {
        double wide = hi[0] - lo[0];
        double deep = hi[2] - lo[2];
        double u = r * 2.0D * (wide + deep);
        if (u < wide) {
            return new double[]{lo[0] + u, lo[2]};
        } else if (u < wide + deep) {
            return new double[]{hi[0], lo[2] + u - wide};
        } else if (u < 2.0D * wide + deep) {
            return new double[]{hi[0] - u + wide + deep, hi[2]};
        }
        return new double[]{lo[0], hi[2] - u + 2.0D * wide + deep};
    }

    /** Golden sparks run round the ring while it burns in, and rise from the glowing wood. */
    private static void ring(VertexConsumer buffer, GatewayPlace place, double t) {
        if (t < GatewayTimes.RING - 0.15D || t > GatewayTimes.COLD) {
            return;
        }
        for (int i = 0; i < RING_SPARKS; i++) {
            double born = GatewayTimes.RING - 0.1D + (GatewayTimes.COOLS + 0.3D - GatewayTimes.RING) * Math.pow(chance(i + 0.11D), 1.5D);
            double age = t - born;
            double life = 0.45D + chance(i + 0.2D) * 0.7D;
            if (age < 0.0D || age > life) {
                continue;
            }
            double turned = Math.min(1.0D, (born - GatewayTimes.RING + 0.1D) / (GatewayTimes.RING_CLOSED - GatewayTimes.RING));
            boolean isRunning = turned < 1.0D;
            double angle = isRunning ? turned * Mth.TWO_PI + (chance(i + 0.3D) - 0.7D) * 0.5D + age * 1.1D : chance(i + 0.4D) * Mth.TWO_PI;
            double radius = RING_WIDE * (isRunning ? 1.0D + (chance(i + 0.5D) - 0.5D) * 0.35D + age * 0.25D : 0.95D + chance(i + 0.5D) * 0.15D);
            place.speck(buffer, -Math.sin(angle) * radius + Math.sin(i + t * 3.0D) * 0.6D, RING_HIGH + Math.cos(angle) * radius + (isRunning ? 0.0D : age * age * 9.0D + age * 4.0D),
                    RING_AHEAD - age * (1.0D + chance(i + 0.6D) * 5.0D), (0.28D + chance(i + 0.7D) * 0.4D) * (1.0D - age / life), EMBER[i % EMBER.length]);
        }
    }

    /** Sparks of blue light behind a flying stone. */
    private static void trail(VertexConsumer buffer, GatewayPlace place, GatewayTimes.Piece stone, double t) {
        for (int k = 1; k <= TRAIL; k++) {
            double before = t - k * 0.028D;
            if (before < stone.lift || before > stone.lock) {
                continue;
            }
            Vec3 at = stone.place(before);
            double seed = k * 7.0D + stone.at[0] * 3.0D + stone.at[1];
            for (int half = 0; half < 2; half++) {
                double m = seed + half * 0.5D;
                place.speck(buffer, at.x + (chance(m) - 0.5D) * 5.0D, at.y + (chance(m + 0.2D) - 0.5D) * 5.0D, at.z + (chance(m + 0.4D) - 0.5D) * 5.0D, 0.62D - k * 0.1D, SKY[(k + 1 - half) % SKY.length]);
            }
        }
    }

    /** Light whirls into the middle of the door when a realm begins to open. */
    static void opening(VertexConsumer buffer, GatewayPlace place, double t) {
        for (int i = 0; i < SWIRL; i++) {
            double age = t - chance(i + 0.1D) * 0.8D;
            double life = 0.5D + chance(i + 0.2D) * 0.6D;
            if (age >= 0.0D && age <= life) {
                double angle = chance(i + 0.3D) * Mth.TWO_PI + age * 5.0D;
                double radius = RING_WIDE * (1.35D - age / life * 0.7D) * (0.6D + chance(i + 0.4D) * 0.7D);
                place.speck(buffer, -Math.sin(angle) * radius, RING_HIGH + Math.cos(angle) * radius, RING_AHEAD - 1.0D - chance(i + 0.5D) * 4.0D, (0.4D + chance(i + 0.7D) * 0.8D) * (1.0D - age / life), SKY[i % SKY.length]);
            }
        }
    }
}
