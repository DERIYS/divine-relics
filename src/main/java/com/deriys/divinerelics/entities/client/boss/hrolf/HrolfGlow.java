package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.Map;

/** How strongly he glows: he blazes in his big blows, his fire goes out before he falls, and the runes on him glow on until nothing of him is left. */
@OnlyIn(Dist.CLIENT)
final class HrolfGlow {
    /**
     * How much he blazes in one of his movements, and the ground round him as well.
     *
     * @param radius of the light on the ground, in blocks
     * @param keys   seconds from its beginning, and how strong it is then; straight lines in between
     */
    record Blaze(double radius, double[][] keys) {
    }

    private static final Map<String, Blaze> BLAZE = Map.ofEntries(
            Map.entry(BossMove.INTRO, new Blaze(7.0D, new double[][]{{0.0D, 0.8D}, {0.02D, 1.0D}, {0.70D, 0.35D}, {2.0D, 0.12D}, {2.4D, 0.4D}, {3.5D, 0.35D}, {4.0D, 0.55D}, {5.0D, 0.0D}})),
            Map.entry("smoke_fall", new Blaze(7.5D, new double[][]{{0.20D, 0.0D}, {0.36D, 0.3D}, {1.25D, 0.35D}, {1.36D, 0.55D}, {1.70D, 0.6D}, {1.93D, 0.95D}, {1.98D, 1.0D}, {2.12D, 0.9D}, {2.40D, 0.35D}, {2.80D, 0.0D}})),
            Map.entry("leap_fist", new Blaze(6.5D, new double[][]{{0.36D, 0.0D}, {0.67D, 0.5D}, {0.90D, 1.0D}, {1.05D, 0.95D}, {1.22D, 0.7D}, {1.32D, 1.0D}, {1.5D, 0.5D}, {1.9D, 0.0D}})),
            Map.entry("sword_leap", new Blaze(5.5D, new double[][]{{0.42D, 0.0D}, {0.85D, 0.55D}, {1.1D, 0.45D}, {1.36D, 0.8D}, {1.41D, 0.9D}, {1.75D, 0.35D}, {2.15D, 0.55D}, {2.28D, 0.9D}, {2.7D, 0.2D}, {3.1D, 0.0D}})),
            Map.entry("maul_spin", new Blaze(5.5D, new double[][]{{0.1D, 0.0D}, {0.6D, 0.35D}, {1.02D, 0.5D}, {1.34D, 0.85D}, {1.75D, 0.5D}, {2.34D, 0.9D}, {2.75D, 0.45D}, {3.15D, 0.65D}, {3.36D, 1.0D}, {3.8D, 0.5D}, {4.3D, 0.0D}})),
            Map.entry("poison_slam", new Blaze(12.0D, new double[][]{{0.4D, 0.0D}, {0.62D, 0.5D}, {1.2D, 0.35D}, {2.4D, 0.6D}, {2.86D, 0.9D}, {3.0D, 1.0D}, {3.3D, 0.7D}, {3.9D, 0.0D}})),
            Map.entry("mace_clap", new Blaze(7.0D, new double[][]{{0.25D, 0.0D}, {0.55D, 0.45D}, {1.1D, 0.55D}, {2.6D, 0.9D}, {2.88D, 1.0D}, {2.95D, 1.0D}, {3.3D, 0.45D}, {3.8D, 0.0D}})),
            Map.entry("storm", new Blaze(3.0D, new double[][]{{0.2D, 0.0D}, {0.36D, 0.35D}, {0.72D, 0.4D}, {1.0D, 0.12D}, {6.5D, 0.12D}, {6.8D, 0.4D}, {7.1D, 0.4D}, {7.5D, 0.0D}})),
            Map.entry("fire_orbs", new Blaze(2.0D, new double[][]{{0.1D, 0.0D}, {0.5D, 0.2D}, {1.9D, 0.1D}, {2.6D, 0.0D}})),
            Map.entry("bifrost", new Blaze(3.0D, new double[][]{{0.2D, 0.0D}, {0.36D, 0.35D}, {0.72D, 0.4D}, {1.0D, 0.1D}, {2.9D, 0.1D}, {3.6D, 0.5D}, {4.2D, 0.0D}})),
            Map.entry("wrath", new Blaze(8.0D, new double[][]{{0.3D, 0.0D}, {1.1D, 0.55D}, {1.24D, 0.8D}, {1.31D, 1.0D}, {2.2D, 0.75D}, {2.8D, 0.3D}, {4.0D, 0.12D}})),
            Map.entry(BossMove.DEATH, new Blaze(4.5D, new double[][]{{2.05D, 0.0D}, {2.35D, 0.45D}, {2.7D, 0.0D}, {4.3D, 0.0D}, {5.1D, 0.45D}, {6.0D, 0.3D}, {6.5D, 0.0D}})));
    /** With his strength his fire goes out. */
    private static final double[][] FIRE_IN_DEATH = {{0.0D, 1.0D}, {2.3D, 1.0D}, {2.6D, 0.55D}, {3.1D, 0.0D}};
    /** When he strikes the ground, and from when on only his runes still glow. */
    private static final double FALLS = 3.3D;
    private static final double FIRE_IS_OUT = 3.0D;

    private HrolfGlow() {
    }

    /** Seconds since his current movement began. */
    static double seconds(Hrolf hrolf) {
        return hrolf.getMoveTick(Minecraft.getInstance().getFrameTime()) / 20.0D;
    }

    /** Whether he looks as he does after his wrath. In the wrath itself he changes in the moment in which he bursts open. */
    static boolean isLate(Hrolf hrolf) {
        return hrolf.getPhase() >= Hrolf.LATE || hrolf.getMove() == HrolfMoves.WRATH && hrolf.getMoveTick(Minecraft.getInstance().getFrameTime()) >= HrolfMoves.WRATH.getHit(0);
    }

    /** What his current movement does with the light on the ground, or nothing. */
    @Nullable
    static Blaze blazeOf(Hrolf hrolf) {
        BossMove move = hrolf.getMove();
        return move == null ? null : BLAZE.get(move.getName());
    }

    static double at(Blaze blaze, double seconds) {
        return at(blaze.keys, seconds);
    }

    /** His cape, antlers and chest in the big blows. */
    static double blaze(Hrolf hrolf) {
        Blaze blaze = blazeOf(hrolf);
        double seconds = seconds(hrolf);
        return blaze == null || hrolf.isDoing(BossMove.DEATH) && seconds >= FIRE_IS_OUT || seconds * 20.0D >= hrolf.getMove().getDuration() ? 0.0D : at(blaze.keys, seconds);
    }

    /** All his fire. */
    static double fire(Hrolf hrolf) {
        return hrolf.isDoing(BossMove.DEATH) ? at(FIRE_IN_DEATH, seconds(hrolf)) : 1.0D;
    }

    /** The runes on him and on his sword. */
    static double runes(Hrolf hrolf) {
        double seconds = seconds(hrolf);
        return hrolf.isDoing(BossMove.DEATH) && seconds >= FALLS ? 0.85D + 0.15D * Math.sin(seconds * 5.0D) : 1.0D;
    }

    static double at(double[][] keys, double seconds) {
        if (seconds <= keys[0][0]) {
            return keys[0][1];
        }
        for (int i = 1; i < keys.length; i++) {
            if (seconds < keys[i][0]) {
                return Mth.lerp((seconds - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]), keys[i - 1][1], keys[i][1]);
            }
        }
        return keys[keys.length - 1][1];
    }
}
