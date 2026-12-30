package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What the glow of all bosses is worked out with. */
@OnlyIn(Dist.CLIENT)
public final class BossGlow {
    private BossGlow() {
    }

    /** Seconds since its current movement began. */
    public static double seconds(MiniBoss boss) {
        return boss.getMoveTick(Minecraft.getInstance().getPartialTick()) / 20.0D;
    }

    /** @param keys pairs of seconds and strength, straight lines in between. Before the first one and after the last one it stays as it is there */
    public static double at(double[][] keys, double seconds) {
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
