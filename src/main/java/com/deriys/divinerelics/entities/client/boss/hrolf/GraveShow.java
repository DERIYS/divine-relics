package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.grave.GraveState;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.entities.client.miniboss.BossGlow;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/**
 * What one sees of King Hrolf's grave besides the stone: the key turns, the runes light up, a beam rises, and the ground trembles more and more. What happens when it bursts belongs to him. In the end its pieces
 * crumble to dust.
 */
@OnlyIn(Dist.CLIENT)
public final class GraveShow {
    /** How bright its runes are in each state: seconds from its beginning, and how strong they are then. */
    private static final double[][] ASLEEP = {{0.0D, 0.10D}, {2.0D, 0.26D}, {4.0D, 0.10D}};
    private static final double[][] WAKES = {{0.0D, 0.18D}, {0.5D, 0.2D}, {0.62D, 0.75D}, {0.9D, 0.45D}, {1.6D, 0.8D}, {2.3D, 1.0D}, {2.6D, 1.0D}};
    private static final double[][] BURSTS = {{0.0D, 1.0D}, {0.25D, 0.8D}, {1.1D, 0.0D}};
    /** Where the key goes in: above the ground, and in front of the middle. */
    private static final double SLOT = 1.32D;
    private static final double SLOT_AHEAD = 0.26D;
    private static final double[] SOULS = {1.5D, 1.85D, 2.1D, 2.3D};

    /** Where its pieces lie after the burst, in blocks to its right and behind it, and the tick at which each of them begins to crumble. As in its animation. */
    private static final double[][] PIECES = {{-3.41D, 2.17D, 4}, {3.71D, 1.85D, 8}, {-6.88D, -2.41D, 4}, {6.46D, -1.70D, 3}, {-2.86D, 4.54D, 12}, {2.13D, 5.33D, 6}, {-3.83D, -6.79D, 9}, {3.89D, -8.00D, 4},
            {-2.02D, 0.45D, 9}, {2.15D, 0.31D, 11}, {-1.35D, 0.07D, 12}, {0.25D, 1.38D, 8}, {1.44D, 0.05D, 6}};
    private static final int CRUMBLES = 13;

    private static final int LONGEST_GAP = 5;
    /** Up to which tick of waking or crumbling the effects of each grave have been shown. */
    private static final Map<HrolfGraveEntity, Integer> SHOWN = new WeakHashMap<>();

    private GraveShow() {
    }

    /** How bright its runes are now. */
    static double glow(HrolfGraveEntity grave, float partialTick) {
        double seconds = grave.getAge(partialTick) / 20.0D;
        return switch (grave.getState()) {
            case ASLEEP -> BossGlow.at(ASLEEP, seconds % 4.0D);
            case WAKE -> BossGlow.at(WAKES, seconds);
            case BURST -> BossGlow.at(BURSTS, seconds);
            case BROKEN -> 0.0D;
        };
    }

    /** Every tick of one of them on the client. */
    public static void tick(HrolfGraveEntity grave) {
        boolean wakes = grave.getState() == GraveState.WAKE;
        if (grave.hasShip() && grave.getState() == GraveState.ASLEEP && RunicEffects.isNear(grave.getMiddle())) {
            ShipShow.column(grave);
        }
        if (!wakes && grave.getState() != GraveState.BROKEN || !RunicEffects.isNear(grave.getMiddle())) {
            SHOWN.remove(grave);
            return;
        }
        int tick = (int) grave.getAge(0.0F);
        int shown = SHOWN.getOrDefault(grave, tick <= LONGEST_GAP ? -1 : tick - 1); // what happened before it could be seen is not made up for
        while (shown < tick) { // the clock of a client sometimes jumps by a tick
            shown++;
            if (wakes) {
                wakes(grave, shown);
            } else {
                crumbles(grave, shown);
            }
        }
        SHOWN.put(grave, shown);
    }

    private static void wakes(HrolfGraveEntity grave, int tick) {
        Vec3 ground = grave.getMiddle();
        Vec3 ahead = Vec3.atLowerCornerOf(grave.getFacing().getNormal());
        Vec3 slot = ground.add(0.0D, SLOT, 0.0D).add(ahead.scale(SLOT_AHEAD));
        double lasts = GraveState.WAKE.getTicks();
        if (grave.hasShip()) {
            ShipShow.trembles(grave, tick);
        }
        Supplier<Boolean> alive = () -> !grave.isRemoved() && grave.getState() == GraveState.WAKE;
        if (tick < 9) {
            KingShapes.glint(slot.add(ahead.scale(0.5D)), 1, 0.14D, 0.02D);
        }
        if (BossMove.isAt(tick, 0.60D)) { // it turns
            KingShapes.flash(slot, 0.9D, 1.0D, 7.0D);
            KingShapes.pushRings(slot, ahead, 0.8D, 0.9D, KingLight.KING, 2);
            Shapes.dust(ground, 0.8D);
            RunicEffects.shake(ground, 0.35D);
            KingShapes.light(lasts - tick, 0.0D, (brush, age, part) -> {
                if (!alive.get()) {
                    return;
                }
                double strong = 0.25D + 0.75D * part;
                double high = 1.2D + 6.5D * Curves.smooth(part * 1.4D);
                Vec3 foot = ground.add(0.0D, 1.9D, 0.0D);
                brush.haze(slot, 0.45D + 0.35D * part, 0.7D * strong, KingLight.KING);
                brush.line(new Vec3[]{foot, foot.add(0.0D, high * 0.5D, 0.0D), foot.add(0.0D, high, 0.0D)}, 0.10D + 0.14D * part, at -> strong * (1.0D - 0.8D * at), KingLight.KING, 0.6D);
                brush.field(ground, 2.2D + 3.0D * part, 0.5D * part, KingLight.KING);
            });
        }
        if (BossMove.isAt(tick, 1.15D)) {
            KingShapes.seal(() -> ground, 2.3D, lasts - tick, 14.0D, 0.9D, alive);
        }
        for (int i = 0; i < SOULS.length; i++) {
            if (BossMove.isAt(tick, SOULS[i])) {
                double angle = i * 2.3D + 0.6D;
                KingShapes.soul(ground.add(Math.sin(angle) * 0.8D, 0.1D, Math.cos(angle) * 0.6D), new Vec3(Math.sin(angle) * 0.02D, 0.085D, Math.cos(angle) * 0.02D), 20.0D, 0.8D, 0.0D);
            }
        }
        if (tick >= 24) {
            double part = Mth.clamp((tick - 24.0D) / (lasts - 24.0D), 0.0D, 1.0D);
            RunicEffects.shake(ground, 0.10D * part * part);
            if (some() < 0.3D + 0.6D * part) {
                KingShapes.drawIn(ground.add(0.0D, 1.2D, 0.0D), KingLight.KING, 1, 2.4D);
            }
            if (some() < 0.6D * part) {
                Shapes.stones(ground.add(1.1D * both(), 0.0D, 0.8D * both()), 2, 0.05D);
            }
        }
    }

    /** Dust and little stones run out of every piece until nothing is left of it. */
    private static void crumbles(HrolfGraveEntity grave, int tick) {
        Vec3 behind = Vec3.atLowerCornerOf(grave.getFacing().getOpposite().getNormal());
        Vec3 right = Vec3.atLowerCornerOf(grave.getFacing().getClockWise().getNormal());
        for (double[] piece : PIECES) {
            Vec3 place = grave.getMiddle().add(right.scale(piece[0])).add(behind.scale(piece[1]));
            if (tick == (int) piece[2]) {
                Shapes.dust(place, 0.35D);
            } else if (tick > piece[2] && tick < piece[2] + CRUMBLES && some() < 0.6D) {
                Shapes.stones(place.add(0.3D * both(), 0.1D, 0.3D * both()), 2, 0.05D);
            }
        }
    }

    /** He goes back into it. */
    public static void leaves(Hrolf hrolf) {
        if (hrolf.getShow() instanceof HrolfShow show) {
            show.leaves();
        }
    }
}
