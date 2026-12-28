package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The Traveller's attacks. What he shares with the other mini bosses is in {@link MiniBossTests}. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class TravellerTests {

    /** Lets him do something at a husk so many blocks ahead, and looks at it a second after the blow. He looks south, so his right is west. */
    private static void attack(GameTestHelper helper, String name, double distance, java.util.function.BiConsumer<Arena, Husk> then) {
        Arena arena = Arena.of(helper);
        Traveller traveller = MiniBossTests.still(arena, DREntityTypes.TRAVELLER.get(), 0, -8);
        Husk husk = arena.dummy(0, 0, -8 + distance, 200);
        BossMove move = traveller.findMove(name);
        arena.after(1, () -> traveller.begin(move, husk));
        arena.after(move.getHit(0) - 1, () -> arena.expectNear(husk.getHealth(), 200.0D, 0.01D, "health of the husk just before the blow"));
        arena.after(move.getHit(0) + 25, () -> then.accept(arena, husk));
    }

    /**
     * WHAT: The wide sweep hurts when the blade comes round, and throws to his right.
     * WHY: TR-2, MB-3, MB-5.
     * HOW: A husk stands 2.5 blocks in front of him. It must be unhurt until the blow, then 16 damage and thrown west.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerSweep_throwsToHisRight(GameTestHelper helper) {
        attack(helper, "sweep_attack", 2.5D, (arena, husk) -> {
            arena.expectNear(200.0D - husk.getHealth(), 16.0D, 0.5D, "damage of the wide sweep");
            arena.expect(arena.relative(husk.position()).x < -1.5D, "the wide sweep threw to x " + arena.relative(husk.position()).x + " instead of to his right");
            arena.succeed();
        });
    }

    /**
     * WHAT: The spin goes the other way round and throws to his left.
     * WHY: TR-3, MB-5.
     * HOW: The same with the spin: 12 damage, and the husk must fly east.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerSpin_throwsToHisLeft(GameTestHelper helper) {
        attack(helper, "spin_attack", 2.5D, (arena, husk) -> {
            arena.expectNear(200.0D - husk.getHealth(), 12.0D, 0.5D, "damage of the spin");
            arena.expect(arena.relative(husk.position()).x > 1.0D, "the spin threw to x " + arena.relative(husk.position()).x + " instead of to his left");
            arena.succeed();
        });
    }

    /**
     * WHAT: The leaping slam carries him 3.2 blocks ahead and throws straight back, never aside.
     * WHY: TR-4, MB-5.
     * HOW: The husk stands 5.3 blocks away, out of reach of the sword without the leap.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerSlam_leapsAndThrowsStraightBack(GameTestHelper helper) {
        attack(helper, "slam_attack", 5.3D, (arena, husk) -> {
            Vec3 now = arena.relative(husk.position());
            arena.expectNear(200.0D - husk.getHealth(), 18.0D, 0.5D, "damage of the leaping slam");
            arena.expect(now.z > -8.0D + 5.3D + 1.5D, "the slam threw only to z " + now.z);
            arena.expectNear(now.x, 0.0D, 0.4D, "how far aside the slam throws");
            arena.succeed();
        });
    }
}
