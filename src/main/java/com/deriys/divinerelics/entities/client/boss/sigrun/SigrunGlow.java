package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;

/** How strongly the burning edges of her blades shine: from her fury on always, before that only when she strikes with them. And how far she has turned to ash. */
@OnlyIn(Dist.CLIENT)
final class SigrunGlow {
    /** Seconds from the beginning of a movement, and how strong they are then; straight lines in between. */
    private static final Map<String, double[][]> EDGES = Map.of(
            "wing_combo", new double[][]{{0.0D, 0.0D}, {0.60D, 0.0D}, {0.86D, 1.0D}, {1.10D, 1.0D}, {1.35D, 0.0D}, {1.85D, 0.0D}, {2.0D, 1.0D}, {2.5D, 1.0D}, {2.7D, 0.0D}},
            "wing_spear", hot(0.55D, 1.2D),
            "lunge", hot(0.95D, 1.35D),
            "fury", new double[][]{{0.0D, 0.0D}, {0.85D, 0.0D}, {1.55D, 1.0D}});
    /** In her death they go out, and all other light of her as well, while she turns grey. */
    private static final double[][] GOES_OUT = {{0.0D, 1.0D}, {2.9D, 1.0D}, {3.6D, 0.0D}};
    private static final double[][] TURNS_GREY = {{0.0D, 0.0D}, {3.0D, 0.0D}, {3.7D, 1.0D}};
    private static final double[][] NONE = {{0.0D, 0.0D}};

    private SigrunGlow() {
    }

    private static double[][] hot(double from, double to) {
        return new double[][]{{0.0D, 0.0D}, {from - 0.25D, 0.0D}, {from - 0.05D, 1.0D}, {to, 1.0D}, {to + 0.25D, 0.0D}};
    }

    /** Her eyes, her runes and her weapons. */
    static double calm(Sigrun sigrun) {
        return sigrun.isDoing(BossMove.DEATH) ? at(GOES_OUT, seconds(sigrun)) : 1.0D;
    }

    static double edges(Sigrun sigrun) {
        if (sigrun.getPhase() > 0) {
            return calm(sigrun);
        }
        BossMove move = sigrun.getMove();
        return move == null ? 0.0D : at(EDGES.getOrDefault(move.getName(), NONE), seconds(sigrun));
    }

    static double ash(Sigrun sigrun) {
        return sigrun.isDoing(BossMove.DEATH) ? at(TURNS_GREY, seconds(sigrun)) : 0.0D;
    }

    private static double seconds(Sigrun sigrun) {
        return sigrun.getMoveTick(Minecraft.getInstance().getFrameTime()) / 20.0D;
    }

    private static double at(double[][] keys, double seconds) {
        for (int i = 1; i < keys.length; i++) {
            if (seconds < keys[i][0]) {
                return Mth.lerp(Math.max(0.0D, seconds - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]), keys[i - 1][1], keys[i][1]);
            }
        }
        return keys[keys.length - 1][1];
    }
}
