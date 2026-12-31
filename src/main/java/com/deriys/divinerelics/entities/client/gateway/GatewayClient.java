package com.deriys.divinerelics.entities.client.gateway;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What a gateway does on the screen of the player who has touched it. */
@OnlyIn(Dist.CLIENT)
public final class GatewayClient {
    private GatewayClient() {
    }

    public static void openMenu(BlockPos gateway) {
        Minecraft.getInstance().setScreen(new GatewayScreen(gateway));
    }
}
