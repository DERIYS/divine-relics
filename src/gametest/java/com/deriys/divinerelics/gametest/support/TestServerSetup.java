package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.peaks.ValkyriePeaks;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import net.minecraft.Util;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.ForgeGameTestHooks;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;

/**
 * Only for the headless test server ({@code gradlew runGameTestServer}), never in your own worlds: keeps nature out of the
 * tests, and lets the world run as fast as the computer can instead of 20 ticks per second.
 */
@Mod.EventBusSubscriber(modid = "divinerelics")
public final class TestServerSetup {
    private TestServerSetup() {
    }

    /**
     * The test server only knows the worlds of Minecraft itself, not those that a mod adds with a file as every other server does. So Sigrun's world is put in by hand, out of the same files. Only its biome is
     * another one, because that would have to be registered as well.
     */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (!ForgeGameTestHooks.isGametestServer()) {
            return;
        }
        MinecraftServer server = event.getServer();
        ResourceLocation name = ValkyriePeaks.WORLD.location();
        DimensionType type = DimensionType.DIRECT_CODEC.parse(JsonOps.INSTANCE, read(server, name, "dimension_type")).getOrThrow(false, System.err::println);
        MappedRegistry<DimensionType> types = (MappedRegistry<DimensionType>) server.registryAccess().registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY);
        types.unfreeze();
        types.register(ResourceKey.create(Registry.DIMENSION_TYPE_REGISTRY, name), type, Lifecycle.stable());
        types.freeze();
        JsonObject stem = read(server, name, "dimension");
        stem.getAsJsonObject("generator").getAsJsonObject("settings").addProperty("biome", "minecraft:plains");
        WorldGenSettings settings = server.getWorldData().worldGenSettings();
        MappedRegistry<LevelStem> worlds = new MappedRegistry<>(Registry.LEVEL_STEM_REGISTRY, Lifecycle.experimental(), null);
        settings.dimensions().entrySet().forEach(entry -> worlds.register(entry.getKey(), entry.getValue(), Lifecycle.stable()));
        worlds.register(ResourceKey.create(Registry.LEVEL_STEM_REGISTRY, name), LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), stem).getOrThrow(false, System.err::println), Lifecycle.stable());
        Arena.Reflect.set(settings, WorldGenSettings.class, "dimensions", worlds.freeze());
    }

    private static JsonObject read(MinecraftServer server, ResourceLocation name, String folder) {
        try (Reader reader = server.getResourceManager().openAsReader(new ResourceLocation(name.getNamespace(), folder + "/" + name.getPath() + ".json"))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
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
