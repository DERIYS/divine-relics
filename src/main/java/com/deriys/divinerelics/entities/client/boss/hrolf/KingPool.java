package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.hrolf.PoisonPool;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Colour that lies on the ground in small squares, like the pixels of a block, and seethes. Whoever sees it knows how far they have to run. */
@OnlyIn(Dist.CLIENT)
final class KingPool {
    static final int[] POISON = {0x053317, 0x084D1F, 0x0D6B2B, 0x1F9440};
    static final int[] BLOOD = {0x6B0A0D, 0x8C0F12, 0xAD1A1A};
    static final int[] DUSK = {0x0F0D4D, 0x1A1775, 0x302BA3};
    static final int[] WRATH = {0x0D3321, 0x12452B, 0x1A5738};
    private static final double SQUARE = 0.25D;
    /** So high above the ground it lies, and its edge. */
    private static final double ABOVE = 0.035D;
    private static final double EDGE_ABOVE = 0.06D;

    private final Vec3 middle;
    private final List<Cell> cells = new ArrayList<>();

    /**
     * One square.
     *
     * @param far  from the middle
     * @param seed always the same for the same place
     */
    private record Cell(Vec3 place, double far, double seed) {
    }

    private KingPool(Vec3 place, double radius) {
        this.middle = new Vec3(Math.round(place.x / SQUARE) * SQUARE, place.y, Math.round(place.z / SQUARE) * SQUARE);
        ClientLevel level = Minecraft.getInstance().level;
        int count = Mth.ceil(radius / SQUARE);
        for (int i = -count; level != null && i < count; i++) {
            for (int j = -count; j < count; j++) {
                double far = Math.hypot((i + 0.5D) * SQUARE, (j + 0.5D) * SQUARE);
                double x = this.middle.x + i * SQUARE;
                double z = this.middle.z + j * SQUARE;
                double ground = far > radius ? GroundSurface.NONE : GroundSurface.nearest(level, x + SQUARE / 2.0D, z + SQUARE / 2.0D, place.y, 1, 3);
                if (!Double.isInfinite(ground)) {
                    this.cells.add(new Cell(new Vec3(x, ground + ABOVE, z), far, Shapes.chance(i * 7.3D + 0.1D, j * 3.7D + 0.2D)));
                }
            }
        }
    }

    private void draw(KingBrush brush, double radius, int[] colors, double strong) {
        double now = brush.canvas().now();
        for (Cell cell : this.cells) {
            if (cell.far <= radius) {
                double wave = 0.5D + 0.5D * Math.sin(cell.far * 2.4D - now * 0.22D + cell.seed * 2.2D);
                int color = colors[Math.min(colors.length - 1, (int) ((0.35D * cell.seed + 0.65D * wave) * colors.length))];
                double alpha = strong * (cell.far > radius - 0.5D ? 1.0D : 0.86D);
                brush.face(cell.place, cell.place.add(0.0D, 0.0D, SQUARE), cell.place.add(SQUARE, 0.0D, SQUARE), cell.place.add(SQUARE, 0.0D, 0.0D), color, alpha, alpha, alpha, alpha);
            }
        }
    }

    private void edge(KingBrush brush, double radius, KingLight light, double strong) {
        brush.line(brush.circle(this.middle, radius, radius > 4.0D ? 96 : 48, EDGE_ABOVE), radius > 8.0D ? 0.065D : 0.05D, strong, light);
    }

    /**
     * It says where a blow will fall. Its edge is there at full size from the first moment, only the colour runs out to it.
     *
     * @param lasts until the blow
     * @param edge  whether it draws an edge of its own
     */
    static void warns(Vec3 place, double radius, double lasts, int[] colors, double strong, boolean edge, Supplier<Boolean> alive) {
        KingPool pool = new KingPool(place, radius);
        KingShapes.light(lasts, 0.0D, (brush, age, part) -> {
            if (alive.get()) {
                pool.draw(brush, radius * Curves.smooth(age / (radius > 4.0D ? 5.0D : 2.6D)), colors, strong * (0.75D + 0.25D * part));
                if (edge) {
                    pool.edge(brush, radius, KingLight.RED, 0.95D);
                }
            }
        });
    }

    /** The poison that stays after the slam and dries up from its edge. */
    static void dries(Vec3 place, double lasts, Supplier<Boolean> alive) {
        KingPool pool = new KingPool(place, PoisonPool.radius(0.0D));
        KingShapes.light(lasts, 0.0D, (brush, age, part) -> {
            if (alive.get()) {
                double radius = PoisonPool.radius(part);
                pool.draw(brush, radius, POISON, 0.66D * Math.pow(1.0D - part, 0.6D) * Curves.smooth((age + 3.0D) / 5.0D));
                pool.edge(brush, radius, KingLight.KING, 0.55D * (1.0D - part));
            }
        });
    }
}
