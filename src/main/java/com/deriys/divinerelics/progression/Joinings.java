package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.map.MapPlace;
import com.deriys.divinerelics.runic.RuneStone;
import com.deriys.divinerelics.runic.Runes;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/** What Brok and Sindri make of the parts of a relic. */
public final class Joinings {
    /** Nobody has to wait because somebody else was here before. */
    private static final int ALWAYS = 1_000_000;
    /** How much they learn from it. */
    private static final int HEART = 10;
    private static final int RELIC = 30;

    private Joinings() {
    }

    /** A light rune that Brok happens to have. */
    public static MerchantOffer rune(RunicAttack attack) {
        return new MerchantOffer(new ItemStack(DRItems.HACKSILVER_INGOT.get(), ProgressionSettings.RUNE_PRICE.get()), RuneStone.of(attack), 1, 5, 0.0F);
    }

    /** To places where this customer still has something to get. */
    public static List<MerchantOffer> maps(Player customer) {
        return MapPlace.wantedBy(customer).stream().map(place -> join(new ItemStack(DRItems.HACKSILVER_INGOT.get(), ProgressionSettings.MAP_PRICE.get()), new ItemStack(Items.PAPER), place.map(), 2)).toList();
    }

    /** Whoever brings a rune gets one of the same weight that they lack. They choose which, but not among those of bosses they have not beaten. */
    public static List<MerchantOffer> exchanges(Player customer) {
        List<MerchantOffer> offers = new ArrayList<>();
        for (boolean heavy : new boolean[]{false, true}) {
            if (customer.getInventory().items.stream().anyMatch(stack -> RuneStone.on(stack) != null && RuneStone.isHeavy(stack) == heavy)) {
                Arrays.stream(RunicAttack.values()).filter(attack -> attack.heavy == heavy && RuneStone.lacks(customer, attack) && RuneFinds.isOpenTo(customer, attack))
                        .forEach(attack -> offers.add(join(RuneStone.any(heavy), new ItemStack(DRItems.HACKSILVER_INGOT.get(), ProgressionSettings.EXCHANGE_PRICE.get()), RuneStone.of(attack), 0)));
            }
        }
        return offers;
    }

    public static List<MerchantOffer> ofBrok() {
        return List.of(
                heart(DRItems.FROZEN_FLAME_SHARD, DRItems.FROZEN_FLAME),
                heart(DRItems.TRAVELLER_PLATE, DRItems.TRAVELLER_BREASTPLATE),
                relic(DRItems.FROZEN_FLAME.get(), 1, DRItems.LEVIATHAN_HEAD.get(), 1, DRItems.LEVIATHAN_AXE),
                relic(DRItems.TRAVELLER_BREASTPLATE.get(), 1, DRItems.CRACKED_SHIELD.get(), 1, DRItems.GUARDIAN_SHIELD),
                relic(DRItems.SVARTALFHEIM_STEEL_INGOT.get(), 4, DRItems.HACKSILVER_INGOT.get(), ProgressionSettings.FORK_PRICE.get(), DRItems.MUTE_FORK),
                join(Gathering.whole(DRItems.DRAUPNIR_RINGS.get()), new ItemStack(DRItems.ASGARDIAN_STEEL_INGOT.get(), ProgressionSettings.JOINING_STEEL.get()), new ItemStack(DRItems.DRAUPNIR_RING.get()), RELIC),
                relic(DRItems.MJOLNIR_HANDLE.get(), 1, DRItems.MJOLNIR_HEAD.get(), 1, DRItems.MJOLNIR));
    }

    public static List<MerchantOffer> ofSindri() {
        return List.of(
                heart(DRItems.CHAOS_FLAME_EMBER, DRItems.CHAOS_FLAME),
                heart(DRItems.WORLD_TREE_SPLINTER, DRItems.WORLD_TREE_HEARTWOOD),
                relic(DRItems.CHAOS_FLAME.get(), 1, DRItems.CHAOS_CHAINS.get(), 1, DRItems.BLADES_OF_CHAOS),
                relic(DRItems.WORLD_TREE_HEARTWOOD.get(), 1, DRItems.URD_CLAY.get(), 1, DRItems.YGGDRASIL_BRANCH),
                relic(DRItems.BIFROST_CRYSTAL.get(), 3, DRItems.ASGARDIAN_STEEL_INGOT.get(), 4, DRItems.HEIMDALL_GAUNTLET),
                join(Gathering.whole(DRItems.YGGDRASIL_SEED_PIECE.get()), new ItemStack(DRItems.BIFROST_SPARK.get()), new ItemStack(DRItems.YGGDRASIL_SEED.get()), RELIC),
                relic(DRItems.DRAUPNIR_SPEAR_BASE.get(), 1, DRItems.DRAUPNIR_RING.get(), 1, DRItems.DRAUPNIR_SPEAR));
    }

    /** The steel for the relic goes in here, because a trade has room for two things only. */
    private static MerchantOffer heart(Supplier<Item> shard, Supplier<Item> heart) {
        return join(new ItemStack(shard.get(), ProgressionSettings.SHARDS_NEEDED.get()), new ItemStack(DRItems.ASGARDIAN_STEEL_INGOT.get(), ProgressionSettings.JOINING_STEEL.get()), new ItemStack(heart.get()), HEART);
    }

    private static MerchantOffer relic(ItemLike one, int ones, ItemLike other, int others, Supplier<Item> relic) {
        return join(new ItemStack(one, ones), new ItemStack(other, others), Runes.forged(relic.get()), RELIC);
    }

    private static MerchantOffer join(ItemStack one, ItemStack other, ItemStack whole, int learns) {
        return new MerchantOffer(one, other, whole, ALWAYS, learns, 0.0F);
    }
}
