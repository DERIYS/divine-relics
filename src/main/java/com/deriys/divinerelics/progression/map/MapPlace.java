package com.deriys.divinerelics.progression.map;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.Bag;
import com.deriys.divinerelics.progression.BossKind;
import com.deriys.divinerelics.progression.Deeds;
import com.deriys.divinerelics.progression.Gathering;
import com.deriys.divinerelics.progression.RingPlace;
import com.deriys.divinerelics.runic.RuneMemory;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** The places to which the dwarves draw maps, and what a player can still get there. The names are those of the structures. */
public enum MapPlace {
    FROST_ANCIENT_RING(boss(BossKind.FROST_ANCIENT, DRItems.LEVIATHAN_AXE, DRItems.FROZEN_FLAME)),
    HATEFUL_HOLE(boss(BossKind.HATEFUL, DRItems.BLADES_OF_CHAOS, DRItems.CHAOS_FLAME)),
    TRAVELLER_RUINS(boss(BossKind.TRAVELLER, DRItems.GUARDIAN_SHIELD, DRItems.TRAVELLER_BREASTPLATE)),
    DREKI_DEN(boss(BossKind.DREKI, DRItems.YGGDRASIL_BRANCH, DRItems.WORLD_TREE_HEARTWOOD)),
    ICE_STATUES(piece(DRItems.LEVIATHAN_HEAD, DRItems.LEVIATHAN_AXE)),
    KRATOS_TEMPLE(piece(DRItems.CHAOS_CHAINS, DRItems.BLADES_OF_CHAOS), ring(RingPlace.TEMPLE)),
    TAVERN(piece(DRItems.CRACKED_SHIELD, DRItems.GUARDIAN_SHIELD), ring(RingPlace.TAVERN)),
    DWARVEN_MINES(piece(DRItems.URD_CLAY, DRItems.YGGDRASIL_BRANCH), ring(RingPlace.MINES)),
    ASGARDIAN_CRATER(new Want(DRItems.BIFROST_CRYSTAL, player -> !hasAny(player, DRItems.HEIMDALL_GAUNTLET) && player.getInventory().countItem(DRItems.BIFROST_CRYSTAL.get()) < MapPlace.CRYSTALS), ring(RingPlace.CRATER)),
    HROLF_GRAVE(new Want(VisitedPlaces.BOSS, player -> Bag.has(player, thing -> Gathering.isWhole(thing, DRItems.SKOFNUNG_HILT.get()))));

    private static final int CRYSTALS = 3;
    /** What lies in one place is not farther apart than so many blocks. */
    private static final int WIDE = 64;

    /**
     * Something that can be got there.
     *
     * @param thing under which name {@link VisitedPlaces} knows it
     */
    private record Want(String thing, Predicate<Player> isLacking) {
        private Want(Supplier<Item> thing, Predicate<Player> isLacking) {
            this(((net.minecraftforge.registries.RegistryObject<Item>) thing).getId().getPath(), isLacking);
        }
    }

    private final List<Want> wants;

    MapPlace(Want... wants) {
        this.wants = List.of(wants);
    }

    @SafeVarargs
    private static boolean hasAny(Player player, Supplier<Item>... things) {
        return Bag.has(player, stack -> Arrays.stream(things).anyMatch(thing -> stack.is(thing.get())));
    }

    private static Want piece(Supplier<Item> piece, Supplier<Item> relic) {
        return new Want(piece, player -> !hasAny(player, piece, relic));
    }

    private static Want ring(RingPlace place) {
        return new Want(DRItems.DRAUPNIR_RINGS, player -> lacksRing(player, place));
    }

    private static boolean lacksRing(Player player, RingPlace place) {
        return !hasAny(player, DRItems.DRAUPNIR_RING, DRItems.DRAUPNIR_SPEAR) && lacksPart(player, DRItems.DRAUPNIR_RINGS.get(), place.ordinal());
    }

    private static boolean lacksPart(Player player, Item thing, int part) {
        return !Bag.has(player, stack -> stack.is(thing) && Gathering.has(stack, part));
    }

    /** A mini boss has more than the heart of its relic: whoever lacks anything of it still has a reason to go there. */
    private static Want boss(BossKind kind, Supplier<Item> relic, Supplier<Item> heart) {
        return new Want(VisitedPlaces.BOSS, player -> !Deeds.isVeteran(player, kind) || !hasAny(player, relic, heart)
                || lacksRing(player, RingPlace.values()[kind.ordinal()])
                || !hasAny(player, kind::trophy, DRItems.DIVINE_MEAD) && needsThor(player)
                || !hasAny(player, DRItems.YGGDRASIL_SEED) && lacksPart(player, DRItems.YGGDRASIL_SEED_PIECE.get(), kind.ordinal())
                || kind == BossKind.TRAVELLER && !hasAny(player, DRItems.SKOFNUNG_HILT, DRItems.BERSERKERS_WRATH)
                || hasAny(player, DRItems.MUTE_FORK) && lacksPart(player, DRItems.MUTE_FORK.get(), kind.ordinal())
                || kind.runes().stream().anyMatch(attack -> RuneMemory.isOpen(player, attack)));
    }

    /** He has more heavy runes than he gives at once. */
    private static boolean needsThor(Player player) {
        return Deeds.beaten(player, Deeds.THOR) == 0 || RunicAttack.Weapon.MJOLNIR.attacks(true).stream().anyMatch(attack -> RuneMemory.isOpen(player, attack));
    }

    /** Where this player still has something to get. */
    public static List<MapPlace> wantedBy(Player player) {
        return Arrays.stream(values()).filter(place -> place.wants.stream().anyMatch(want -> want.isLacking().test(player))).toList();
    }

    /** Where no map of this kind leads this player any more: there they have got everything of it that they still lack, or a map has led them there already. */
    public List<BlockPos> avoidedBy(Player player) {
        List<BlockPos> avoided = new ArrayList<>(VisitedPlaces.of(player, this.ledTo()));
        List<List<BlockPos>> served = this.wants.stream().filter(want -> want.isLacking().test(player)).map(want -> VisitedPlaces.of(player, want.thing())).toList();
        if (!served.isEmpty()) {
            served.get(0).stream().filter(place -> served.stream().allMatch(others -> others.stream().anyMatch(other -> isNear(place, other)))).forEach(avoided::add);
        }
        return avoided;
    }

    private static boolean isNear(BlockPos one, BlockPos other) {
        return Math.abs(one.getX() - other.getX()) <= WIDE && Math.abs(one.getZ() - other.getZ()) <= WIDE;
    }

    /** A map has led this player there. Whatever they find, or do not find any more, the next one leads elsewhere. */
    public void hasLed(Player player, BlockPos place) {
        VisitedPlaces.add(player, this.ledTo(), place);
    }

    private String ledTo() {
        return "map_to_" + this.id();
    }

    @Nullable
    static MapPlace byId(String id) {
        return Arrays.stream(values()).filter(place -> place.id().equals(id)).findFirst().orElse(null);
    }

    String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    ResourceLocation structure() {
        return new ResourceLocation(DivineRelics.MODID, this.id());
    }

    Component title() {
        return Component.translatable("item.divinerelics.dwarven_map.place." + this.id());
    }

    /** The map, still empty: {@link DwarvenMap} draws it. */
    public ItemStack map() {
        ItemStack map = new ItemStack(DRItems.DWARVEN_MAP.get());
        map.getOrCreateTag().putString(DwarvenMap.PLACE, this.id());
        return map;
    }
}
