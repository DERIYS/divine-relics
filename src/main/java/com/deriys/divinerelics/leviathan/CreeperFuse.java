package com.deriys.divinerelics.leviathan;

import com.mojang.logging.LogUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;

import javax.annotation.Nullable;

/** The fuse of a creeper burns before everything that the ice stops. If somebody has lit it, it even lights itself again in every tick, and the game knows no way to put it out. */
final class CreeperFuse {
    private static final Logger LOGGER = LogUtils.getLogger();
    @Nullable
    private static EntityDataAccessor<Boolean> lit;
    private static boolean lookedUp;

    private CreeperFuse() {
    }

    static void putOut(Creeper creeper) {
        creeper.setSwellDir(-1);
        if (creeper.isIgnited() && lit() != null) {
            creeper.getEntityData().set(lit(), false);
        }
    }

    @Nullable
    private static EntityDataAccessor<Boolean> lit() {
        if (!lookedUp) {
            lookedUp = true;
            try {
                lit = ObfuscationReflectionHelper.getPrivateValue(Creeper.class, null, "f_32275_");
            } catch (RuntimeException noAccess) {
                LOGGER.warn("A creeper that was lit by hand will explode in the ice", noAccess);
            }
        }
        return lit;
    }
}
