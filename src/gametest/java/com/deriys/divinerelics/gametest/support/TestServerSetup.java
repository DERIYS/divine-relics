package com.deriys.divinerelics.gametest.support;

import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.ForgeGameTestHooks;

/**
 * Only for the headless test server ({@code gradlew runGameTestServer}), never in your own worlds: keeps nature out of the
 * tests, and lets the world run as fast as the computer can instead of 20 ticks per second.
 */
@Mod.EventBusSubscriber(modid = "divinerelics")
public final class TestServerSetup {
    private TestServerSetup() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (ForgeGameTestHooks.isGametestServer()) {
            MinecraftServer server = event.getServer();
            GameRules rules = server.getGameRules();
            // The same rules as in functions/gametest/prepare.mcfunction, which is for testing inside the game.
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            rules.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, server);
            rules.getRule(GameRules.RULE_DOINSOMNIA).set(false, server);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, server);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ForgeGameTestHooks.isGametestServer()) {
            Arena.Reflect.set(event.getServer(), MinecraftServer.class, "nextTickTime", Util.getMillis());
        }
    }
}
