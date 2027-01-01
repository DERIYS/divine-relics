package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.deriys.divinerelics.gateway.Realm;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A player has chosen a realm in the menu of a Mystic Gateway. The gateway decides whether they may. */
public class GatewayChoiceC2SPacket {
    private final BlockPos gateway;
    private final Realm realm;

    public GatewayChoiceC2SPacket(BlockPos gateway, Realm realm) {
        this.gateway = gateway;
        this.realm = realm;
    }

    public GatewayChoiceC2SPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readEnum(Realm.class));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.gateway);
        buf.writeEnum(this.realm);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null && player.level.isLoaded(this.gateway) && player.level.getBlockEntity(this.gateway) instanceof MysticGatewayEntity gateway) {
                gateway.choose(player, this.realm);
            }
        });
        return true;
    }
}
