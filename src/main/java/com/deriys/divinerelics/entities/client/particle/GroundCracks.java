package com.deriys.divinerelics.entities.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Lets others than Thor crack the ground as he does. */
@OnlyIn(Dist.CLIENT)
public final class GroundCracks {
    /** For cracks that stay dark. */
    public static final int NO_GLOW = GroundCracksParticle.NO_GLOW;

    private GroundCracks() {
    }

    /**
     * @param radius how far they reach, in blocks: Thor's have 1.5 to 2.4
     * @param cracks how many begin in the middle: he has 6 to 8
     * @param glow   the colour in which they glow at first, or {@link #NO_GLOW}
     */
    public static void open(Vec3 place, double radius, int cracks, int glow) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            Minecraft.getInstance().particleEngine.add(new GroundCracksParticle(level, place, radius, cracks, glow));
        }
    }
}
