package com.deriys.divinerelics.peaks;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * The land of {@link ValkyriePeaks Sigrun's world}, as somebody has built it by hand. It lies finished in the mod, in the same files in which Minecraft saves its worlds, also with its light: to work that out
 * would take half a minute on the first visit. Before the world is loaded they are copied into its folder, once. If there is anything already, nothing is touched.
 */
public final class PeaksLand {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FROM = "/data/divinerelics/land/valkyrie_peaks/";
    private static final String[] FILES = {"r.-1.-1.mca", "r.-1.0.mca", "r.0.-1.mca", "r.0.0.mca"};

    private PeaksLand() {
    }

    private static Path folder(MinecraftServer server) {
        return DimensionType.getStorageFolder(ValkyriePeaks.WORLD, server.getWorldPath(LevelResource.ROOT)).resolve("region");
    }

    /** Whether there is any land in this world, or only the void. */
    public static boolean isThere(MinecraftServer server) {
        return Files.exists(folder(server));
    }

    static void bring(MinecraftServer server) {
        Path folder = folder(server);
        if (Files.exists(folder)) {
            return;
        }
        Path unfinished = folder.resolveSibling("region_unfinished"); // if the game is stopped in the middle, it begins anew next time
        try {
            Files.createDirectories(unfinished);
            for (String file : FILES) {
                try (InputStream stream = PeaksLand.class.getResourceAsStream(FROM + file)) {
                    if (stream == null) {
                        throw new IOException(FROM + file + " is missing in the mod");
                    }
                    Files.copy(stream, unfinished.resolve(file), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            Files.move(unfinished, folder);
        } catch (IOException exception) {
            LOGGER.error("Cannot bring the land of the Valkyrie Peaks into this world, so its gateways stay closed", exception);
        }
    }
}
