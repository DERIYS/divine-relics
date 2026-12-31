package com.deriys.divinerelics.peaks;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;

/**
 * The land of {@link ValkyriePeaks Sigrun's world}, as somebody has built it by hand. It lies finished in the mod, in the same files in which Minecraft saves its worlds, also with its light: to work that out
 * would take half a minute on the first visit. Before the world is loaded they are copied into its folder, once. Land that is there already is never touched.
 */
public final class PeaksLand {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FROM = "/data/divinerelics/land/valkyrie_peaks/";
    private static final String[] FILES = {"r.-1.-1.mca", "r.-1.0.mca", "r.0.-1.mca", "r.0.0.mca"};
    /** A file of Minecraft begins with so many bytes that only say where the chunks in it are. */
    private static final long EMPTY = 8192L;

    private PeaksLand() {
    }

    private static Path folder(MinecraftServer server) {
        return DimensionType.getStorageFolder(ValkyriePeaks.WORLD, server.getWorldPath(LevelResource.ROOT)).resolve("region");
    }

    /** Whether the land lies in the world's folder. Minecraft makes the folder and even the files itself as soon as something there is read, but then nothing is in them. */
    public static boolean isThere(MinecraftServer server) {
        Path folder = folder(server);
        return Arrays.stream(FILES).allMatch(file -> hasLand(folder.resolve(file)));
    }

    private static boolean hasLand(Path file) {
        try {
            return Files.exists(file) && Files.size(file) > EMPTY;
        } catch (IOException exception) {
            return false;
        }
    }

    static void bring(MinecraftServer server) {
        try {
            bring(folder(server));
        } catch (IOException exception) {
            LOGGER.error("Cannot bring the land of the Valkyrie Peaks into this world, so its gateways stay closed", exception);
        }
    }

    /** Puts every file there that is missing. One that has any land in it is never touched. */
    static void bring(Path folder) throws IOException {
        List<String> missing = Arrays.stream(FILES).filter(file -> !hasLand(folder.resolve(file))).toList();
        if (missing.isEmpty()) {
            return;
        }
        Path unfinished = folder.resolveSibling("region_unfinished"); // if the game is stopped in the middle, it begins anew next time
        Files.createDirectories(folder);
        Files.createDirectories(unfinished);
        for (String file : missing) {
            try (InputStream stream = PeaksLand.class.getResourceAsStream(FROM + file)) {
                if (stream == null) {
                    throw new IOException(FROM + file + " is missing in the mod");
                }
                Files.copy(stream, unfinished.resolve(file), StandardCopyOption.REPLACE_EXISTING);
            }
            try (FileChannel written = FileChannel.open(unfinished.resolve(file), StandardOpenOption.WRITE)) {
                written.force(true); // or a power cut could leave a file with the right name and nothing in it
            }
        }
        for (String file : missing) {
            Files.move(unfinished.resolve(file), folder.resolve(file), StandardCopyOption.REPLACE_EXISTING);
        }
        for (String file : FILES) { // of a start that was broken off
            Files.deleteIfExists(unfinished.resolve(file));
        }
        Files.deleteIfExists(unfinished);
    }
}
