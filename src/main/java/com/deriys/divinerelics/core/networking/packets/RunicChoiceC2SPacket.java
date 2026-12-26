package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A player wants another runic attack in the weapon they hold. */
public class RunicChoiceC2SPacket {
    private final RunicAttack attack;

    public RunicChoiceC2SPacket(RunicAttack attack) {
        this.attack = attack;
    }

    public RunicChoiceC2SPacket(FriendlyByteBuf buf) {
        this(buf.readEnum(RunicAttack.class));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeEnum(this.attack);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                RunicServer.choose(player, this.attack);
            }
        });
        return true;
    }
}
