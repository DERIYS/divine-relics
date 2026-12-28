package com.deriys.divinerelics.entities.client.miniboss.frostancient;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;

/** How brightly his core shines: it swells before he strikes and nearly goes out when he is spent. */
@OnlyIn(Dist.CLIENT)
final class FrostGlow {
    /** For every move: pairs of seconds and brightness, straight lines between them. 0 is out, 1 is normal, more is a flash. */
    private static final Map<String, double[][]> MOVES = Map.of(
            "intro", new double[][]{{0.0D, 0.1D}, {0.03D, 1.1D}, {0.3D, 0.45D}, {0.8D, 0.0D}, {1.6D, 0.0D}, {1.75D, 0.35D}, {2.0D, 0.5D}, {2.8D, 0.45D}, {2.9D, 1.5D}, {3.1D, 1.3D}, {3.55D, 1.15D}, {4.3D, 0.8D}, {5.1D, 0.88D}},
            "core_burst", new double[][]{{0.0D, 0.88D}, {0.12D, 0.5D}, {0.41D, 1.0D}, {0.74D, 1.0D}, {0.81D, 1.5D}, {0.95D, 0.9D}, {1.12D, 0.12D}, {1.45D, 0.15D}, {1.8D, 0.4D}},
            "beam", new double[][]{{0.0D, 0.88D}, {0.5D, 0.45D}, {0.72D, 0.4D}, {0.8D, 1.1D}, {1.0D, 1.6D}, {1.2D, 1.15D}, {1.75D, 1.25D}, {1.84D, 1.6D}, {2.78D, 1.5D}, {2.9D, 0.9D}, {3.1D, 0.12D}, {3.55D, 0.3D}},
            "ice_missiles", new double[][]{{0.0D, 0.88D}, {0.13D, 1.1D}, {0.5D, 0.85D}, {0.7D, 1.5D}, {0.8D, 1.0D}, {0.88D, 1.5D}, {1.0D, 0.8D}, {1.4D, 0.2D}, {1.95D, 0.4D}},
            "arm_smash", new double[][]{{0.0D, 0.88D}, {0.5D, 0.5D}, {0.67D, 0.7D}, {1.2D, 0.85D}, {1.5D, 1.3D}, {1.56D, 1.6D}, {1.75D, 0.8D}, {2.0D, 0.12D}, {2.55D, 0.35D}},
            "stagger", new double[][]{{0.0D, 1.2D}, {0.05D, 1.6D}, {0.4D, 1.2D}, {1.2D, 1.3D}, {1.9D, 1.1D}, {2.9D, 1.32D}, {3.6D, 1.08D}, {4.5D, 1.3D}, {5.5D, 1.15D}, {6.2D, 0.5D}, {6.7D, 0.7D}},
            "death", new double[][]{{0.0D, 0.8D}, {0.12D, 1.2D}, {0.52D, 1.0D}, {0.6D, 1.5D}, {0.95D, 0.8D}, {1.15D, 0.5D}, {1.28D, 1.0D}, {1.6D, 0.3D}, {2.1D, 0.0D}, {3.6D, 0.0D}});
    /** At rest it swells and sinks a little, in so many ticks. */
    private static final double REST = 0.94D;
    private static final double SWELLS = 0.06D;
    private static final double BREATH = 50.0D;
    /** An attack leaves him dimmer than he is at rest, and the light needs so many ticks to come back. */
    private static final double RECOVERS = 18.0D;
    private static final double JOINS = 4.0D;

    private final FrostAncient ancient;
    private double shown = REST;
    /** What it was when his last move began or ended, and when that was. */
    private double before = REST;
    private double since;
    private int moveStart;
    private boolean moving;

    FrostGlow(FrostAncient ancient) {
        this.ancient = ancient;
    }

    static double at(double[][] keys, double seconds) {
        for (int i = 1; i < keys.length; i++) {
            if (seconds < keys[i][0]) {
                return Mth.lerp(Math.max(0.0D, (seconds - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0])), keys[i - 1][1], keys[i][1]);
            }
        }
        return keys[keys.length - 1][1];
    }

    /** Now, in the middle of a tick. */
    double now() {
        float partialTick = Minecraft.getInstance().getFrameTime();
        double clock = this.ancient.tickCount + partialTick;
        BossMove move = this.ancient.getMove();
        boolean moves = move != null && MOVES.containsKey(move.getName());
        if (moves != this.moving || moves && this.ancient.getMoveStart() != this.moveStart) {
            this.moving = moves;
            this.moveStart = this.ancient.getMoveStart();
            this.before = this.shown;
            this.since = clock;
        }
        if (!moves) {
            this.shown = Mth.lerp(Curves.smooth((clock - this.since) / RECOVERS), this.before, REST + SWELLS * Math.sin(clock / BREATH * Mth.TWO_PI));
        } else {
            double own = at(MOVES.get(move.getName()), Math.max(0.0D, this.ancient.getMoveTick(partialTick)) / 20.0D);
            boolean flashes = own > 1.0D || BossMove.INTRO.equals(move.getName());
            this.shown = flashes ? own : Mth.lerp(Mth.clamp((clock - this.since) / JOINS, 0.0D, 1.0D), this.before, own);
        }
        return this.shown;
    }
}
