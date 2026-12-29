package com.deriys.divinerelics.entities.client.boss;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.GreatBoss;
import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossWarning;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.Function;

/** What a client shows of a {@link GreatBoss} besides its model. It announces every blow by itself: with a ring that spreads from the chest, and one on the ground around a marked place. */
@OnlyIn(Dist.CLIENT)
public abstract class GreatBossShow<T extends GreatBoss> extends BossShow<T> {
    /** So many ticks a ring from the chest lasts. It is gone five ticks before the blow: whoever raises the shield then parries. */
    private static final int RING = 12;
    /** How wide it gets, compared with the height of the boss. */
    private static final double WIDEST = 0.48D;
    private static final int RED = BossWarning.Kind.RED.color();
    /** A full circle, and a little more, because a ribbon fades at its ends. */
    protected static final double FULL = Mth.TWO_PI + 0.35D;
    /** So high above the ground its rings lie. */
    private static final double ABOVE = 0.07D;
    /** A mark that jumps so far in a tick belongs to another blow, and does not glide there. */
    private static final double NEW_PLACE = 2.0D;

    private Vec3 markBefore = Vec3.ZERO;
    private Vec3 mark = Vec3.ZERO;
    /** The mark that was drawn last, and in which move. */
    private int drawnMark = Integer.MIN_VALUE;

    protected GreatBossShow(T boss) {
        super(boss);
    }

    @Override
    protected void always() {
        Vec3 now = this.boss.getMark();
        this.markBefore = now.distanceToSqr(this.mark) > NEW_PLACE * NEW_PLACE ? now : this.mark;
        this.mark = now;
        BossMove move = this.boss.getMove();
        for (int i = 0; move != null && i < move.getMarks().size(); i++) {
            int name = this.boss.getMoveStart() * 8 + i;
            if (name != this.drawnMark && move.getMarks().get(i).isOn((int) this.boss.getMoveTick(0.0F))) { // also for whoever comes into sight in the middle of it
                this.drawnMark = name;
                this.mark(move.getMarks().get(i), canvas -> this.markBefore.lerp(this.mark, canvas.partialTick));
            }
        }
    }

    @Override
    protected void announce(BossMove move, int tick) {
        for (BossWarning warning : move.getWarnings()) {
            if (warning.tick() == tick) {
                this.warn(warning.kind().color());
            }
        }
    }

    private void warn(int color) {
        RunicEffects.light(RING, 0.0D, (canvas, age, part) -> {
            if (this.boss.isRemoved()) {
                return;
            }
            Vec3 chest = this.boss.getPosition(canvas.partialTick).add(0.0D, this.boss.getBbHeight() * 0.7D, 0.0D);
            Vec3[] sides = Shapes.across(chest.subtract(canvas.view.eye).normalize());
            double spread = 1.0D - (1.0D - part) * (1.0D - part);
            double strong = Curves.smooth((1.0D - part) * 2.2D);
            for (int k = 0; k < 2; k++) { // a second, thinner one runs behind it
                double radius = this.boss.getBbHeight() * WIDEST * (0.2D + 0.8D * spread) * (1.0D - 0.24D * k);
                Vec3[] points = new Vec3[41];
                for (int i = 0; i < points.length; i++) {
                    double angle = FULL * i / (points.length - 1);
                    points[i] = chest.add(sides[0].scale(Math.cos(angle) * radius)).add(sides[1].scale(Math.sin(angle) * radius));
                }
                canvas.ribbon(points, k == 0 ? 0.055D : 0.03D, color, (k == 0 ? 0.95D : 0.6D) * strong, false);
            }
        });
    }

    /** First a thin, broken ring that runs after its enemy. When the place is fixed it becomes a whole one, and another one closes in it until the blow falls. */
    /** Rings around a marked place, from the moment it is shown until the blow. */
    protected void mark(BossMark mark, Function<Canvas, Vec3> place) {
        int move = this.boss.getMoveStart();
        RunicEffects.light(mark.blow() - mark.shown(), 0.0D, (canvas, age, part) -> {
            double tick = this.boss.getMoveTick(canvas.partialTick);
            if (this.boss.isRemoved() || this.boss.getMoveStart() != move || tick >= mark.blow()) {
                return; // it has been broken off
            }
            boolean stays = tick >= mark.locked();
            Vec3 middle = place.apply(canvas);
            if (!stays) {
                for (int k = 0; k < 5; k++) {
                    ring(canvas, middle, mark.radius(), age * 0.09D + k * Mth.TWO_PI / 5.0D, 0.85D, 0.03D, 0.6D);
                }
                return;
            }
            double closes = (tick - mark.locked()) / (mark.blow() - mark.locked());
            ring(canvas, middle, mark.radius(), 0.0D, FULL, 0.065D, 0.95D);
            ring(canvas, middle, mark.radius() * (1.0D - closes), 0.0D, FULL, 0.035D, 0.7D);
            canvas.glow(middle.add(0.0D, 0.25D, 0.0D), mark.radius() * 0.5D, RED, 0.10D + 0.15D * closes);
        });
    }

    /** A part of a red ring on the ground: from an angle on, and so wide, in radians. {@link #FULL} is all of it. */
    protected static void ring(Canvas canvas, Vec3 middle, double radius, double from, double wide, double width, double strong) {
        Vec3[] points = new Vec3[Math.max(7, (int) (wide * 5.5D))];
        for (int i = 0; i < points.length; i++) {
            Vec3 place = middle.add(Shapes.around(from + wide * i / (points.length - 1)).scale(radius));
            points[i] = canvas.ground(place, middle.y).add(0.0D, ABOVE, 0.0D);
        }
        canvas.ribbon(points, width, RED, strong, false);
    }
}
