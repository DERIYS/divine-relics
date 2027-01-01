package com.deriys.divinerelics.progression;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** WR-5: what a player has earned while they were not there is saved with the world, and handed over once. */
class OwedTest {
    private static final UUID SOMEBODY = new UUID(1L, 2L);
    private static final UUID OTHER = new UUID(3L, 4L);

    @Test
    void isSavedWithTheWorldAndGivenOnce() {
        Owed before = new Owed();
        before.add(SOMEBODY, "dreki");
        before.add(SOMEBODY, "hateful");
        assertTrue(before.isDirty());
        Owed after = Owed.load(before.save(new CompoundTag()));
        assertEquals(List.of(), after.take(OTHER));
        assertEquals(List.of("dreki", "hateful"), after.take(SOMEBODY));
        assertEquals(List.of(), after.take(SOMEBODY));
        assertEquals(List.of(), Owed.load(after.save(new CompoundTag())).take(SOMEBODY));
    }

    @Test
    void whoHasLeftTheFightIsForgotten() {
        Fighters fighters = new Fighters();
        fighters.fights(SOMEBODY, 1000L);
        fighters.fights(OTHER, 2000L);
        Fighters loaded = new Fighters();
        loaded.load(fighters.save());
        assertEquals(List.of(SOMEBODY, OTHER), loaded.lately(1000L + Fighters.FORGETS));
        assertEquals(List.of(OTHER), loaded.lately(1001L + Fighters.FORGETS));
    }

    @Test
    void afterTheEndNoTimePasses() {
        Fighters fighters = new Fighters();
        fighters.fights(SOMEBODY, 1000L);
        fighters.ends(1200L);
        Fighters loaded = new Fighters();
        loaded.load(fighters.save());
        assertEquals(List.of(SOMEBODY), loaded.lately(1_000_000L));
    }
}
