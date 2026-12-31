package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.boss.hrolf.ship.BurialShip;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/**
 * What one sees of King Hrolf's ship besides its blocks: the column of light over his grave, the snow that flies off the deck, earth and splinters where the hull breaks out of the ground, the falling ice.
 * It goes by the same clock as {@link BurialShip}.
 */
@OnlyIn(Dist.CLIENT)
public final class ShipShow {
    /** The column over a grave that sleeps: a new one every so often, each fades in and out, so that together they stand still. */
    private static final int COLUMN_EVERY = 40;
    private static final double COLUMN_LASTS = 80.0D;
    private static final double COLUMN_HIGH = 48.0D;

    /** At these ticks something of it begins, and shakes the ground. As in {@link BurialShip}. */
    private static final int DECK = 52;
    private static final int DECK_LASTS = 32;
    private static final int HULL = 64;
    private static final int HULL_LASTS = 27;
    private static final int BEAST = 72;
    private static final int BEAST_LASTS = 68;
    private static final int ICE = 98;
    private static final int ICE_LASTS = 30;
    private static final double BEAST_BEHIND = 18.5D;

    private ShipShow() {
    }

    // ---------------------------------------------------------------- the grave

    static void column(HrolfGraveEntity grave) {
        if ((int) grave.getAge(0.0F) % COLUMN_EVERY != 0) {
            return;
        }
        Vec3 foot = grave.getMiddle().add(0.0D, 1.9D, 0.0D);
        KingShapes.light(COLUMN_LASTS, 0.0D, (brush, age, part) -> {
            if (!grave.isRemoved()) {
                double strong = 0.38D * Math.sin(Math.PI * part);
                brush.line(new Vec3[]{foot, foot.add(0.0D, COLUMN_HIGH * 0.5D, 0.0D), foot.add(0.0D, COLUMN_HIGH, 0.0D)}, 0.34D, at -> strong * (1.0D - at), KingLight.KING, 0.7D);
            }
        });
    }

    /** The hilt is in: snow trickles off the ribs that stand out of the ground, and shows where the hull will come. */
    static void trembles(HrolfGraveEntity grave, int tick) {
        List<BlockPos> foot = BurialShip.looking(grave.getFacing()).foot();
        for (int i = 0; i < 1 + tick / 12; i++) {
            Shapes.stones(at(grave.getMiddle(), foot), 1, 0.05D);
            Shapes.puffs(at(grave.getMiddle(), foot), 1, 0.04D);
        }
    }

    private static Vec3 at(Vec3 middle, List<BlockPos> places) {
        BlockPos place = places.get((int) (some() * places.size()) % places.size());
        return middle.add(place.getX() + 0.5D * both(), 0.1D, place.getZ() + 0.5D * both());
    }

    // ---------------------------------------------------------------- the change

    /** @param way 0: it rises, 1: it sinks, 2: he has fallen, and the ice breaks */
    public static void begins(BlockPos at, Direction looks, int way, int tick) {
        Vec3 middle = Vec3.atBottomCenterOf(at);
        if (!RunicEffects.isNear(middle)) {
            return;
        }
        BurialShip ship = BurialShip.looking(looks);
        Direction.Axis along = looks.getAxis();
        List<BlockPos> foot = ship.foot();
        Vec3 beast = middle.add(Vec3.atLowerCornerOf(looks.getOpposite().getNormal()).scale(BEAST_BEHIND));
        switch (way) {
            case 0 -> RunicEffects.every(BurialShip.WHOLE - tick, age -> rises(middle, beast, foot, along, tick + age));
            case 1 -> RunicEffects.every(tick / 2, age -> sinks(middle, foot, age));
            default -> RunicEffects.every(BurialShip.MELTS, age -> melts(middle, foot, age));
        }
    }

    private static void rises(Vec3 middle, Vec3 beast, List<BlockPos> foot, Direction.Axis along, int tick) {
        if (tick == HULL || tick == BEAST) {
            RunicEffects.shake(middle, 0.45D);
        } else if (tick > HULL && tick < BEAST + BEAST_LASTS && tick % 8 == 0) {
            RunicEffects.shake(middle, 0.16D);
        }
        if (tick >= DECK && tick < DECK + DECK_LASTS) { // the edge of the snow runs outwards
            double far = 21.0D * (tick - DECK) / DECK_LASTS;
            for (int i = 0; i < 4 + far * 0.6D; i++) {
                Vec3 out = Shapes.around(some() * Mth.TWO_PI);
                Vec3 place = middle.add(out.scale(far)).add(0.0D, 0.2D, 0.0D);
                Shapes.mist(place, out.scale(0.22D + 0.12D * some()).add(0.0D, 0.05D, 0.0D), 0.4D + 0.2D * some());
                Shapes.flake(place, out.scale(0.2D).add(0.0D, 0.1D * some(), 0.0D));
            }
        }
        for (BlockPos place : foot) { // where the hull is moving at this moment
            double begins = HULL + BurialShip.wave(place.get(along));
            if (tick >= begins && tick < begins + HULL_LASTS && some() < 0.10D) {
                Vec3 there = middle.add(place.getX(), 0.1D, place.getZ());
                Shapes.stones(there, 2, 0.12D);
                Shapes.mist(there, new Vec3(0.03D * both(), 0.05D, 0.03D * both()), 0.35D);
                if (tick < begins + 2.0D) {
                    Shapes.rubble(there, 1, 0.24D, 0.28D, 0.12D);
                }
            }
        }
        if (tick >= BEAST && tick < BEAST + BEAST_LASTS) {
            Vec3 there = beast.add(2.4D * both(), 0.1D, 2.4D * both());
            Shapes.stones(there, 3, 0.14D);
            Shapes.puffs(there, 2, 0.10D);
            if (tick % 6 == 0) {
                Shapes.rubble(there, 2, 0.3D, 0.32D, 0.14D);
            }
        }
        if (tick >= ICE && tick < ICE + ICE_LASTS) {
            for (int i = 0; i < 3; i++) {
                Vec3 there = at(middle, foot).add(0.0D, (tick - ICE) * 0.35D * some(), 0.0D);
                Shapes.flake(there, new Vec3(0.03D * both(), 0.03D, 0.03D * both()));
                Shapes.shard(there, new Vec3(0.05D * both(), 0.08D, 0.05D * both()));
            }
        }
    }

    private static void sinks(Vec3 middle, List<BlockPos> foot, int age) {
        if (age % 8 == 1) {
            RunicEffects.shake(middle, 0.16D);
        }
        for (int i = 0; i < 5; i++) {
            Vec3 there = at(middle, foot);
            Shapes.stones(there, 2, 0.08D);
            Shapes.puffs(there, 1, 0.08D);
        }
    }

    private static void melts(Vec3 middle, List<BlockPos> foot, int age) {
        if (age == 1) {
            RunicEffects.shake(middle, 0.5D);
        }
        double high = 11.0D * (1.0D - (double) age / BurialShip.MELTS);
        for (int i = 0; i < 2; i++) {
            Shapes.iceBurst(at(middle, foot).add(0.0D, high * (0.6D + 0.4D * some()), 0.0D), 0.6D, 1);
        }
    }
}
