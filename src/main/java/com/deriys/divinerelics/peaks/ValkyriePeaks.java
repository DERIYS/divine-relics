package com.deriys.divinerelics.peaks;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Sigrun's world: a round court among snowy peaks, and nothing around it. Rock and invisible walls close it on all sides, with an invisible lid on top, see {@link PeaksLand}. Nobody can change
 * anything in it who is not in creative mode, see {@link PeaksRules}.
 */
public final class ValkyriePeaks {
    public static final ResourceKey<Level> WORLD = ResourceKey.create(Registry.DIMENSION_REGISTRY, new ResourceLocation(DivineRelics.MODID, "valkyrie_peaks"));
    /** Where one comes out of the gateway, looking to the court. */
    public static final Vec3 ARRIVAL = new Vec3(0.5D, 64.0D, 90.5D);
    /** The way back stands behind whoever arrives. */
    public static final BlockPos WAY_BACK = new BlockPos(0, 64, 94);
    /** Whoever gets out all the same is set down here, under the great gate. */
    public static final Vec3 GATE = new Vec3(0.5D, 64.0D, 39.5D);
    public static final float TO_THE_COURT = 180.0F;

    /** The walls of the court and of the way to it: how far one can go from the middle. */
    private static final double WIDE = 84.0D;
    private static final double WAY_WIDE = 28.0D;
    private static final double WAY_LONG = 116.0D;
    private static final double LOWEST = 50.0D;
    private static final double HIGHEST = 161.0D;
    private static final int FLOATS_DOWN = 40;

    private ValkyriePeaks() {
    }

    public static boolean isIn(Level level) {
        return level.dimension() == WORLD;
    }

    /** Whether nobody may break or place anything there. */
    public static boolean isProtected(Level level, Entity somebody) {
        return isIn(level) && !(somebody instanceof Player player && player.getAbilities().instabuild);
    }

    /** Whether a place lies between its walls. */
    public static boolean isInside(Vec3 place) {
        double x = place.x - 0.5D;
        double z = place.z - 0.5D;
        boolean isCourt = Math.abs(x) <= WIDE + 0.5D && Math.abs(z) <= WIDE + 0.5D;
        boolean isWay = Math.abs(x) <= WAY_WIDE + 0.5D && z > 0.0D && place.z <= WAY_LONG;
        return (isCourt || isWay) && place.y >= LOWEST && place.y <= HIGHEST;
    }

    /** Sets somebody down under the great gate, as gently as a feather. */
    static void setBack(ServerPlayer player) {
        player.stopRiding();
        player.stopFallFlying();
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FLOATS_DOWN, 0, true, false));
        player.connection.teleport(GATE.x, GATE.y, GATE.z, TO_THE_COURT, 0.0F);
    }
}
