package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;

/** How strongly his two glow pictures shine: the edges of his sword always, its runes and a wide light around it when he strikes. */
@OnlyIn(Dist.CLIENT)
final class TravellerGlow {
    private static final double[][] DARK = {{0.0D, 0.0D}};
    /** Seconds from the beginning of a movement, and how strong the light of his attacks is then; straight lines in between. */
    private static final Map<String, double[][]> ATTACK = Map.of(
            BossMove.INTRO, new double[][]{{0.0D, 0.1D}, {3.4D, 0.1D}, {4.2D, 0.8D}, {5.05D, 0.6D}, {5.5D, 1.0D}, {6.0D, 1.0D}, {6.95D, 0.0D}},
            "sweep_attack", swell(0.40D, 1.05D, 1.6D, 2.1D),
            "slam_attack", swell(0.35D, 1.10D, 1.7D, 2.4D),
            "spin_attack", swell(0.35D, 0.95D, 1.6D, 2.0D),
            "charge_attack", swell(0.30D, 0.75D, 1.6D, 2.6D),
            "planted_attack", new double[][]{{0.0D, 0.0D}, {0.5D, 0.2D}, {1.0D, 0.8D}, {1.08D, 1.0D}, {1.5D, 0.75D}, {2.3D, 0.8D}, {2.49D, 1.0D}, {2.9D, 1.0D}, {3.5D, 0.2D}, {3.8D, 0.0D}},
            BossMove.DEATH, new double[][]{{0.0D, 0.0D}, {0.1D, 0.8D}, {1.3D, 0.6D}, {2.3D, 0.0D}});
    private static final double[][] EDGES_IN_DEATH = {{0.0D, 1.0D}, {0.9D, 1.0D}, {1.9D, 0.5D}, {2.4D, 0.0D}};

    private TravellerGlow() {
    }

    private static double[][] swell(double begins, double full, double fades, double over) {
        return new double[][]{{0.0D, 0.0D}, {begins, 0.15D}, {full, 1.0D}, {fades, 1.0D}, {over, 0.0D}};
    }

    /** The edges of his sword. */
    static double edges(Traveller traveller) {
        double seconds = seconds(traveller);
        if (traveller.isDoing(BossMove.DEATH)) {
            return at(EDGES_IN_DEATH, seconds);
        }
        if (traveller.isDoing(BossMove.STAGGER) && seconds >= 0.15D) { // it flickers while he hangs on to it
            double wave = Math.sin(seconds * 5.0D);
            return 0.6D + 0.4D * wave * wave;
        }
        return 1.0D;
    }

    /** Its runes. */
    static double runes(Traveller traveller) {
        BossMove move = traveller.getMove();
        return move == null ? 0.0D : at(ATTACK.getOrDefault(move.getName(), DARK), seconds(traveller));
    }

    /** Seconds since his current movement began. */
    static double seconds(Traveller traveller) {
        return traveller.getMoveTick(Minecraft.getInstance().getFrameTime()) / 20.0D;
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
