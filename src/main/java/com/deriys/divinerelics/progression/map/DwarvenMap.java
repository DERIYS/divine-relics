package com.deriys.divinerelics.progression.map;

import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.Bag;
import com.deriys.divinerelics.progression.ProgressionSettings;
import com.deriys.divinerelics.structures.StructureLocator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A map on which the ink is still wet: while its owner carries it, the nearest place of its kind is searched beside the game, and then it becomes an ordinary map with a cross. If there is none, the price comes back. */
public class DwarvenMap extends Item {
    static final String PLACE = "Place";
    private static final String SEARCH = "Search";
    private static final int LOOKS = 10;
    /** One pixel of the map is four blocks wide. */
    private static final byte SCALE = 2;

    public DwarvenMap(Properties properties) {
        super(properties);
    }

    @Nullable
    private static MapPlace placeOf(ItemStack stack) {
        return stack.getTag() == null ? null : MapPlace.byId(stack.getTag().getString(PLACE));
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity holder, int slot, boolean isSelected) {
        MapPlace place = placeOf(stack);
        if (!(level instanceof ServerLevel world) || !(holder instanceof ServerPlayer player) || holder.tickCount % LOOKS != 0 || place == null) {
            return;
        }
        ServerLevel land = world.getServer().overworld();
        CompoundTag tag = stack.getOrCreateTag();
        StructureLocator.Result result = StructureLocator.poll(tag.getLong(SEARCH));
        switch (result.status()) {
            case PENDING -> {
            }
            case UNKNOWN -> { // it has just been bought, or the server was started again meanwhile
                BlockPos from = world == land ? player.blockPosition() : BlockPos.ZERO;
                tag.putLong(SEARCH, StructureLocator.submit(land, place.structure(), from, StructureLocator.DEFAULT_SEARCH_RADIUS, place.avoidedBy(player)));
            }
            case FOUND -> {
                if (place.avoidedBy(player).stream().anyMatch(known -> StructureLocator.isSamePlace(known, result.pos()))) {
                    tag.remove(SEARCH); // another map of theirs was faster, and this one looks for the next place
                    return;
                }
                place.hasLed(player, result.pos());
                this.becomes(player, stack, draw(land, place, result.pos()), true);
            }
            case NOT_FOUND -> this.becomes(player, stack, new ItemStack(DRItems.HACKSILVER_INGOT.get(), ProgressionSettings.MAP_PRICE.get()), false);
        }
    }

    /**
     * The map that somebody gets in the end. Minecraft's own maps lie in a grid, and a cross in the outermost row of one is not drawn at all. So this one has its place in the middle.
     */
    public static ItemStack draw(ServerLevel land, MapPlace place, BlockPos pos) {
        CompoundTag paper = new CompoundTag();
        paper.putString("dimension", land.dimension().location().toString());
        paper.putInt("xCenter", pos.getX());
        paper.putInt("zCenter", pos.getZ());
        paper.putByte("scale", SCALE);
        paper.putBoolean("trackingPosition", true);
        paper.putBoolean("unlimitedTracking", true);
        int id = land.getFreeMapId();
        land.setMapData(MapItem.makeKey(id), MapItemSavedData.load(paper));
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        map.getOrCreateTag().putInt("map", id);
        MapItemSavedData.addTargetDecoration(map, pos, "+", MapDecoration.Type.RED_X);
        map.setHoverName(Component.translatable("item.divinerelics.dwarven_map.to", place.title()).withStyle(style -> style.withItalic(false)));
        return map;
    }

    private void becomes(ServerPlayer player, ItemStack stack, ItemStack other, boolean found) {
        stack.shrink(1);
        Bag.give(player, other);
        player.displayClientMessage(Component.translatable("item.divinerelics.dwarven_map." + (found ? "drawn" : "nowhere")), found);
        player.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (!found) {
            Bag.give(player, new ItemStack(Items.PAPER));
        }
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        MapPlace place = placeOf(stack);
        return place == null ? super.getName(stack) : Component.translatable("item.divinerelics.dwarven_map.to", place.title());
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> lines, @NotNull TooltipFlag flag) {
        lines.add(Component.translatable("item.divinerelics.dwarven_map.about").withStyle(ChatFormatting.GRAY));
    }
}
