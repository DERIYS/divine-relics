package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.Joinings;
import com.deriys.divinerelics.progression.RuneFinds;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class BrokEntity extends DwarfMerchantEntity {
    private static final Int2ObjectMap<VillagerTrades.ItemListing[]> TRADES = new Int2ObjectOpenHashMap<>();

    static {
        TRADES.put(1, new VillagerTrades.ItemListing[]{
                (trader, rand) -> new MerchantOffer(
                        new ItemStack(DRItems.HACKSILVER.get(), 9),
                        new ItemStack(DRItems.COMPRESSED_HACKSILVER.get(), 4), 5, 2, 0.0F),
                (trader, rand) -> new MerchantOffer(
                        new ItemStack(DRItems.HACKSILVER_INGOT.get(), 16),
                        new ItemStack(DRBlocks.HACKSILVER_BLOCK.get(), 2), 2, 2, 0.0F)});
        TRADES.put(2, new VillagerTrades.ItemListing[]{
                (trader, rand) -> new MerchantOffer(
                        new ItemStack(DRItems.HACKSILVER_INGOT.get(), 8),
                        new ItemStack(DRItems.SVARTALFHEIM_STEEL_NUGGET.get(), 2), 4, 9, 0.02F),
                (trader, rand) -> new MerchantOffer(
                        new ItemStack(DRItems.SVARTALFHEIM_STEEL_NUGGET.get(), 18),
                        new ItemStack(DRItems.RAW_SVARTALFHEIM_STEEL.get(), 3), 4, 9, 0.02F)});
        TRADES.put(3, new VillagerTrades.ItemListing[]{
                (trader, rand) -> new MerchantOffer(
                        new ItemStack(DRItems.ASGARDIAN_STEEL_NUGGET.get(), 18),
                        new ItemStack(DRItems.RAW_ASGARDIAN_STEEL.get(), 3), 4, 14, 0.02F),
                (trader, rand) -> new MerchantOffer(
                        new ItemStack(DRItems.RAW_ASGARDIAN_STEEL.get(), 2),
                        new ItemStack(DRItems.HACKSILVER_INGOT.get(), 32),
                        new ItemStack(DRItems.ASGARDIAN_STEEL_INGOT.get(), 2), 2, 16, 0.02F)});
    }

    /** Which one of the runes he sells he has right now. */
    private int rune = this.random.nextInt(RuneFinds.LIGHT.size());

    public BrokEntity(EntityType<? extends BrokEntity> entityType, Level level) {
        super(entityType, level, "animation.brok.walk", "animation.brok.idle", "animation.brok.attack");
    }

    @Override
    protected Int2ObjectMap<VillagerTrades.ItemListing[]> getTradesByLevel() {
        return TRADES;
    }

    /** With every delivery he has another rune. His maps lead where the customer still has something to get. */
    @Override
    protected List<MerchantOffer> getSpecials(@Nullable Player customer) {
        List<MerchantOffer> offers = new ArrayList<>(List.of(Joinings.rune(RuneFinds.LIGHT.get(this.rune))));
        if (customer != null) {
            offers.addAll(Joinings.maps(customer));
        }
        return offers;
    }

    @Override
    protected void whenRestocked() {
        this.rune = this.random.nextInt(RuneFinds.LIGHT.size());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("Rune", this.rune);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        if (compound.contains("Rune")) { // first, because the offers are made of it. The one in the file of the shop has none yet
            this.rune = Mth.clamp(compound.getInt("Rune"), 0, RuneFinds.LIGHT.size() - 1);
        }
        super.readAdditionalSaveData(compound);
    }

    @Override
    protected List<MerchantOffer> getJoinings() {
        return Joinings.ofBrok();
    }
}
