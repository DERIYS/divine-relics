package com.deriys.divinerelics.progression.find;

import com.deriys.divinerelics.init.DRBlockEntities;
import com.deriys.divinerelics.progression.Bag;
import com.deriys.divinerelics.progression.map.VisitedPlaces;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** What lies in a {@link Find}, and who has taken theirs. The file of a structure says what it is: {@code Thing} is an item as in a chest. */
public class FindEntity extends BlockEntity {
    private ItemStack thing = ItemStack.EMPTY;
    private final Set<UUID> takers = new HashSet<>();

    public FindEntity(BlockPos pos, BlockState state) {
        super(DRBlockEntities.FIND.get(), pos, state);
    }

    public ItemStack getThing() {
        return this.thing;
    }

    /** Also if there is nothing in it. */
    public boolean isTakenBy(Player player) {
        return this.thing.isEmpty() || this.takers.contains(player.getUUID());
    }

    void giveTo(Player player) {
        if (player instanceof ServerPlayer finder && this.takers.add(player.getUUID())) {
            this.setChanged();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
            this.level.playSound(null, this.worldPosition, this.getBlockState().getValue(Find.PLACE) == FindPlace.FROZEN ? SoundEvents.GLASS_BREAK : SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 0.9F);
            if (this.level.dimension() == Level.OVERWORLD) {
                VisitedPlaces.add(finder, ForgeRegistries.ITEMS.getKey(this.thing.getItem()).getPath(), this.worldPosition);
            }
            Bag.give(finder, this.thing.copy());
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Thing", this.thing.save(new CompoundTag()));
        ListTag takers = new ListTag();
        this.takers.forEach(taker -> takers.add(NbtUtils.createUUID(taker)));
        tag.put("Takers", takers);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        this.thing = ItemStack.of(tag.getCompound("Thing"));
        this.takers.clear();
        tag.getList("Takers", Tag.TAG_INT_ARRAY).forEach(taker -> this.takers.add(NbtUtils.loadUUID(taker)));
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
