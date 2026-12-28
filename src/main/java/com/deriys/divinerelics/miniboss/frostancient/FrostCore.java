package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The cold core in his chest, the only place where he can really be hurt. The stones in front of it open when he uses it, and hang open as long as he
 * staggers. Whoever strikes him anywhere else strikes stone.
 */
final class FrostCore {
    /** The first tick at which the stones are open in the animation, and the first at which they are closed again. */
    private static final Map<BossMove, int[]> OPEN = Map.of(FrostAncientMoves.CORE_BURST, new int[]{6, 22}, FrostAncientMoves.BEAM, new int[]{15, 61},
            FrostAncientMoves.ICE_MISSILES, new int[]{2, 25}, FrostAncientMoves.ARM_SMASH, new int[]{25, 38}, FrostAncientMoves.STAGGER, new int[]{1, 120});
    /** Only a blow from in front reaches it: from at most so far aside, as the cosine of the angle. */
    private static final double FROM_THE_SIDE = -0.2D;

    private final FrostAncient ancient;
    /** How much health it has lost since he staggered last. */
    private double wounds;

    FrostCore(FrostAncient ancient) {
        this.ancient = ancient;
    }

    /** Whether the stones are open at this tick of a move. */
    static boolean isOpen(@Nullable BossMove move, double tick) {
        int[] open = move == null ? null : OPEN.get(move);
        return open != null && tick >= open[0] && tick < open[1];
    }

    /** Whether a blow lands in the open core and not on stone. */
    boolean isMetBy(DamageSource source) {
        if (source.getDirectEntity() instanceof IceMissile missile && missile.isReturnedTo(this.ancient)) {
            return true; // his own ice breaks through
        }
        Vec3 from = source.getSourcePosition();
        if (from == null || !isOpen(this.ancient.getMove(), this.ancient.getMoveTick())) {
            return false;
        }
        Vec3 way = from.subtract(this.ancient.position()).multiply(1.0D, 0.0D, 1.0D);
        return way.lengthSqr() < 0.01D || way.normalize().dot(this.ancient.forward()) > FROM_THE_SIDE;
    }

    /** @return whether it was so much by now that he staggers. While he does, nothing is counted. */
    boolean loses(double health) {
        if (this.ancient.isDoing(BossMove.STAGGER)) {
            return false;
        }
        this.wounds += health;
        if (this.wounds < FrostAncientSettings.STAGGERS_AFTER.get()) {
            return false;
        }
        this.wounds = 0.0D;
        return true;
    }

    double getWounds() {
        return this.wounds;
    }

    void setWounds(double wounds) {
        this.wounds = wounds;
    }
}
