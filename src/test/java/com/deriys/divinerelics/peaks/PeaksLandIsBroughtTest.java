package com.deriys.divinerelics.peaks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** VP-1: how the land comes into the folder of a world, and that nothing there is ever lost. */
class PeaksLandIsBroughtTest {
    private static final List<String> FILES = List.of("r.-1.-1.mca", "r.-1.0.mca", "r.0.-1.mca", "r.0.0.mca");

    @TempDir
    Path world;
    private Path region;

    @BeforeEach
    void findTheFolder() {
        this.region = this.world.resolve("dimensions/divinerelics/valkyrie_peaks/region");
    }

    private static byte[] inTheMod(String file) throws IOException {
        try (InputStream stream = PeaksLandIsBroughtTest.class.getResourceAsStream("/data/divinerelics/land/valkyrie_peaks/" + file)) {
            return stream.readAllBytes();
        }
    }

    private void expectAll() throws IOException {
        for (String file : FILES) {
            assertArrayEquals(inTheMod(file), Files.readAllBytes(this.region.resolve(file)), file);
        }
        try (Stream<Path> beside = Files.list(this.region.getParent())) {
            assertEquals(List.of("region"), beside.map(path -> path.getFileName().toString()).toList());
        }
    }

    @Test
    void theFirstStartBringsAllOfIt() throws IOException {
        PeaksLand.bring(this.region);
        this.expectAll();
    }

    /** Somebody in creative mode has built there. */
    @Test
    void theSecondStartTouchesNothing() throws IOException {
        PeaksLand.bring(this.region);
        byte[] changed = inTheMod(FILES.get(0));
        changed[changed.length / 2]++;
        Files.write(this.region.resolve(FILES.get(3)), changed);
        PeaksLand.bring(this.region);
        assertArrayEquals(changed, Files.readAllBytes(this.region.resolve(FILES.get(3))));
    }

    /** The game was stopped while the files were being written. */
    @Test
    void aStartThatWasBrokenOffIsMadeUpFor() throws IOException {
        Path unfinished = Files.createDirectories(this.region.resolveSibling("region_unfinished"));
        Files.write(unfinished.resolve(FILES.get(0)), new byte[]{1, 2, 3});
        PeaksLand.bring(this.region);
        this.expectAll();
    }

    /** The game was stopped while the files were being moved. */
    @Test
    void whatIsMissingIsBrought() throws IOException {
        PeaksLand.bring(this.region);
        Files.delete(this.region.resolve(FILES.get(1)));
        PeaksLand.bring(this.region);
        this.expectAll();
    }

    /** Minecraft makes the folder itself as soon as anything there is read, and files without a single chunk. */
    @Test
    void anEmptyFolderOrEmptyFilesAreNoLand() throws IOException {
        Files.createDirectories(this.region);
        Files.write(this.region.resolve(FILES.get(0)), new byte[0]);
        Files.write(this.region.resolve(FILES.get(1)), new byte[8192]);
        PeaksLand.bring(this.region);
        this.expectAll();
    }

    /** Land of others beside ours, for instance far away from the court, stays. */
    @Test
    void otherLandStays() throws IOException {
        Files.createDirectories(this.region);
        byte[] other = inTheMod(FILES.get(0));
        Files.write(this.region.resolve("r.5.5.mca"), other);
        PeaksLand.bring(this.region);
        assertArrayEquals(other, Files.readAllBytes(this.region.resolve("r.5.5.mca")));
        assertFalse(Files.exists(this.region.resolveSibling("region_unfinished")));
        for (String file : FILES) {
            assertArrayEquals(inTheMod(file), Files.readAllBytes(this.region.resolve(file)), file);
        }
    }
}
