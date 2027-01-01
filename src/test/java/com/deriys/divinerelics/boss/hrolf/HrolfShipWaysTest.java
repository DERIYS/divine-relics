package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.ship.BurialShip;
import com.deriys.divinerelics.boss.hrolf.ship.WayOut;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wherever somebody stands when King Hrolf's ship has risen round them, they can walk away (KH-22). */
class HrolfShipWaysTest {
    private static final Vec3 MIDDLE = new Vec3(0.5D, 0.0D, 0.5D);

    @BeforeAll
    static void startRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static VoxelShape shape(Map<BlockPos, BlockState> ship, BlockPos place) {
        BlockState state = ship.get(place);
        return place.getY() < 0 ? Shapes.block() : state == null ? Shapes.empty() : state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    @Test
    void everybodyHasAWayOut() {
        Map<BlockPos, BlockState> whole = BurialShip.looking(Direction.NORTH).at(BurialShip.WHOLE, BurialShip.HEIGHT);
        int shut = 0;
        List<String> stay = new ArrayList<>();
        for (int x = -21; x <= 21; x++) {
            for (int z = -20; z <= 23; z++) {
                for (int high = 0; high <= 2; high++) { // on the ground, or on one of the stubs
                    for (double aside : new double[]{0.5D, 0.25D, 0.75D}) {
                        Vec3 at = new Vec3(x + aside, high, z + aside);
                        AABB body = new AABB(at.x - 0.3D, at.y, at.z - 0.3D, at.x + 0.3D, at.y + 1.8D, at.z + 0.3D);
                        Map<BlockPos, BlockState> ship = new HashMap<>(whole); // no block comes to where they are
                        ship.keySet().removeIf(place -> new AABB(place).intersects(body.deflate(1.0E-3D)));
                        if (WayOut.isShutIn(body, place -> shape(ship, place))) {
                            shut++;
                            List<AABB> way = WayOut.toTheDeck(body, MIDDLE);
                            ship.keySet().removeIf(place -> place.getY() >= 0 && way.stream().anyMatch(new AABB(place)::intersects));
                            if (WayOut.isShutIn(body, place -> shape(ship, place))) {
                                stay.add(at.toString());
                            }
                        }
                    }
                }
            }
        }
        assertTrue(shut > 10, "only " + shut + " places are shut in without a way: then this test does not find them");
        assertEquals(List.of(), stay, "these are still shut in when their way is open");
    }

    @Test
    void whoeverStandsOnTheDeckIsFree() {
        Map<BlockPos, BlockState> whole = BurialShip.looking(Direction.NORTH).at(BurialShip.WHOLE, BurialShip.HEIGHT);
        assertTrue(!WayOut.isShutIn(new AABB(3.2D, 0.0D, 4.2D, 3.8D, 1.8D, 4.8D), place -> shape(whole, place)));
    }
}
