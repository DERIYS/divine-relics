package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.blades.Curves;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;

/** The fire that a blade leaves behind in the air. It is eaten away from the end and from the back of the blade, in little squares like everything in this world. */
@OnlyIn(Dist.CLIENT)
public final class BurningPath {
    private static final int ROWS = 12;
    private static final int COLUMNS_PER_TICK = 7;
    private static final double LONGEST_JUMP = 2.5D;
    private static final double SHEET = 0.9D;

    private BurningPath() {
    }

    /**
     * Where a blade was at a moment.
     *
     * @param back  the inner end of the burning edge
     * @param tip   the outer end
     * @param power how bright it burns, 0 for a blade that does not cut
     */
    public record Mark(double when, Vec3 back, Vec3 tip, double power, boolean isOnChain, @Nullable Vec3 link) {
        public Mark(double when, Vec3 back, Vec3 tip, double power) {
            this(when, back, tip, power, false, null);
        }

        /** The same for a blade on its chain. If a link of it is given, the air between them burns as well. */
        Mark onChain(@Nullable Vec3 link) {
            return new Mark(this.when, this.back, this.tip, this.power, true, link);
        }

        static Mark of(double when, Vec3 grip, Vec3 blade, Vec3 edge, double power, double heat) {
            return new Mark(when, grip.add(blade.scale(0.30D)).add(edge.scale(0.06D)), grip.add(blade.scale(0.98D + 0.10D * heat)).subtract(edge.scale(0.10D)), power);
        }

        private static Mark between(Mark a, Mark b, double when) {
            double part = b.when - a.when < 1.0E-6D ? 1.0D : Mth.clamp((when - a.when) / (b.when - a.when), 0.0D, 1.0D);
            return new Mark(when, a.back.lerp(b.back, part), a.tip.lerp(b.tip, part), Mth.lerp(part, a.power, b.power));
        }
    }

    public static double power(double speed, double from, double over, double cutting, double heat) {
        return Curves.smooth((speed - from) / over) * cutting * (0.8D + 0.45D * heat);
    }

    /**
     * @param marks  the way of the blade, the oldest first
     * @param origin what counts as 0 in the pose, for example the eye
     * @param life   how many ticks it burns
     * @param seed   another one for every blade, or both would burn the same way
     */
    static void draw(VertexConsumer buffer, Matrix4f pose, List<Mark> marks, Vec3 origin, double now, double life, int seed) {
        draw(buffer, pose, marks, origin, now, life, seed, FireColors.FIRE);
    }

    /** The burning air between the chains and the blades, for the marks that know a link of the chain. */
    static void drawSheet(VertexConsumer buffer, Matrix4f pose, List<Mark> marks, Vec3 origin, double now, double life, int seed) {
        List<Mark> sheet = marks.stream().filter(mark -> mark.link != null).map(mark -> new Mark(mark.when, mark.link, mark.back.lerp(mark.tip, 0.2D), mark.power * SHEET)).toList();
        draw(buffer, pose, sheet, origin, now, life, seed, FireColors.FIRE);
    }

    /** @param palette frost and air are drawn like fire, only in other colours */
    public static void draw(VertexConsumer buffer, Matrix4f pose, List<Mark> marks, Vec3 origin, double now, double life, int seed, FireColors.Palette palette) {
        if (marks.size() < 2) {
            return;
        }
        int[] colors = new int[ROWS];
        int next = 1;
        int last = marks.size() - 1;
        for (int column = (int) Math.floor(Math.max(marks.get(0).when, now - life) * COLUMNS_PER_TICK); column <= now * COLUMNS_PER_TICK; column++) {
            double from = Math.max((double) column / COLUMNS_PER_TICK, marks.get(0).when);
            double to = Math.min((column + 1.0D) / COLUMNS_PER_TICK, Math.min(now, marks.get(last).when));
            if (to - from < 1.0E-4D) {
                continue;
            }
            while (next < last && marks.get(next).when < from) {
                next++;
            }
            Mark a = Mark.between(marks.get(next - 1), marks.get(next), from);
            int end = next;
            while (end < last && marks.get(end).when < to) {
                end++;
            }
            Mark b = Mark.between(marks.get(end - 1), marks.get(end), to);
            if (Math.max(a.power, b.power) < 0.02D || a.tip.distanceTo(b.tip) > LONGEST_JUMP) {
                continue;
            }
            double age = Mth.clamp((now - (from + to) * 0.5D) / life, 0.0D, 1.0D);
            double shift = column % 679 / (double) COLUMNS_PER_TICK;
            for (int row = 0; row < ROWS; row++) {
                double y = (double) row / ROWS;
                double noise = FireColors.noise(shift * 2.4D + seed * 9.0D, y * 5.0D) * 0.7D + FireColors.noise(shift * 6.0D + seed * 5.0D, y * 11.0D) * 0.3D;
                double value = (1.0D - age) * (1.0D - age) * (0.35D + 0.75D * y) * (a.power + b.power) * 0.5D + (noise - 0.62D) * palette.ragged() * (0.35D + age * 1.1D);
                colors[row] = value < 0.10D ? -1 : palette.pick(value * 1.25D);
            }
            for (int row = 0; row < ROWS; ) { // squares of the same colour become one
                int until = row + 1;
                while (until < ROWS && colors[until] == colors[row]) {
                    until++;
                }
                if (colors[row] >= 0) {
                    double low = (double) row / ROWS;
                    double high = (double) until / ROWS;
                    FireRenderType.plain(buffer, pose, a.back.lerp(a.tip, high).subtract(origin), a.back.lerp(a.tip, low).subtract(origin), b.back.lerp(b.tip, low).subtract(origin), b.back.lerp(b.tip, high).subtract(origin), colors[row]);
                }
                row = until;
            }
        }
    }
}
