package com.deriys.divinerelics.boss.hrolf.ship;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** All ships of a world that are out of the ground while a king is out of his grave. They are saved with the world. As long as one is, nobody but creative players can take a block out of it. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public class RisenShips extends SavedData {
    /** Under this name they are saved. */
    public static final String NAME = "divinerelics_risen_ships";

    private final List<RisenShip> ships = new ArrayList<>();

    private static RisenShips of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(RisenShips::load, RisenShips::new, NAME);
    }

    /**
     * His grave has burst.
     *
     * @param middle where the grave of this ship has stood at first
     * @param grave  where the one has stood that has burst now
     * @param tick   how many ticks ago somebody has put the hilt into it
     */
    public static void rise(ServerLevel level, BlockPos middle, BlockPos grave, Direction looks, int tick) {
        RisenShips all = of(level);
        RisenShip ship = all.ships.stream().filter(some -> some.isAt(middle)).findFirst().orElse(null);
        if (ship == null) {
            ship = new RisenShip(middle, grave, looks, tick);
            ship.remember(level);
            all.ships.add(ship);
        }
        ship.rises(grave, tick);
        ship.tellEverybody(level);
        all.write(level);
    }

    /**
     * He goes back into his grave, and the ship into the ground.
     *
     * @return where the first grave of his ship has stood, or null if he came without a ship
     */
    @Nullable
    public static BlockPos sink(ServerLevel level, BlockPos grave) {
        return leave(level, grave, RisenShip.Way.SINKS);
    }

    /** He has fallen. The wreck stays. */
    public static void melt(ServerLevel level, BlockPos grave) {
        leave(level, grave, RisenShip.Way.MELTS);
    }

    @Nullable
    private static BlockPos leave(ServerLevel level, BlockPos grave, RisenShip.Way way) {
        RisenShips all = of(level);
        for (RisenShip ship : all.ships) {
            if (ship.isOf(grave)) {
                ship.goes(level, way);
                all.setDirty();
                return ship.middle();
            }
        }
        return null;
    }

    /** Whether this block belongs to a ship whose king is out of his grave. */
    public static boolean holds(LevelAccessor level, BlockPos place) {
        return level instanceof ServerLevel world && of(world).ships.stream().anyMatch(ship -> ship.holds(world, place));
    }

    // ---------------------------------------------------------------- events

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            RisenShips all = of(level);
            if (!all.ships.isEmpty()) {
                boolean writes = false;
                for (RisenShip ship : List.copyOf(all.ships)) {
                    RisenShip.After after = ship.tick(level);
                    writes |= after == RisenShip.After.SAVE;
                    if (after == RisenShip.After.FORGET) {
                        all.ships.remove(ship);
                        writes = true;
                    }
                }
                all.setDirty();
                if (writes) {
                    all.write(level);
                }
            }
        }
    }

    /** Mjölnir, the axe and the runic attacks ask with this event as well. */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.getPlayer().getAbilities().instabuild && holds(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** An axe strips no bark off it. */
    @SubscribeEvent
    public static void onToolUse(BlockEvent.BlockToolModificationEvent event) {
        if (holds(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(place -> holds(event.getLevel(), place));
    }

    @SubscribeEvent
    public static void onMobBreaks(LivingDestroyBlockEvent event) {
        if (holds(event.getEntity().level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPiston(PistonEvent.Pre event) {
        PistonStructureResolver moved = event.getStructureHelper();
        if (moved != null && moved.resolve() && Stream.concat(moved.getToPush().stream(), moved.getToDestroy().stream()).anyMatch(place -> holds(event.getLevel(), place))) {
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- saving

    /** Minecraft writes blocks every few seconds, but this only every five minutes. After a crash nobody would know any more what was there before the ship. */
    private void write(ServerLevel level) {
        this.setDirty();
        level.getDataStorage().save();
    }

    public static RisenShips load(CompoundTag tag) {
        RisenShips all = new RisenShips();
        ListTag list = tag.getList("Ships", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            all.ships.add(RisenShip.load(list.getCompound(i)));
        }
        return all;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        ListTag list = new ListTag();
        this.ships.forEach(ship -> list.add(ship.save()));
        tag.put("Ships", list);
        return tag;
    }
}
