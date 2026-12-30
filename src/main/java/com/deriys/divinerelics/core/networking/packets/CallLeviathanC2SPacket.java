package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.capabilities.leviathan.LeviathanBindingProvider;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** A player calls the axes they have thrown. */
public class CallLeviathanC2SPacket {
    public CallLeviathanC2SPacket() {
    }

    public CallLeviathanC2SPacket(FriendlyByteBuf buf) {
    }

    public void toBytes(FriendlyByteBuf buf) {
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            ServerLevel serverLevel = player.getLevel();

            player.getCapability(LeviathanBindingProvider.LEVIATHAN_BINDING).ifPresent(binding -> {
                for (String id : List.copyOf(binding.getAll())) {
                    if (serverLevel.getEntity(UUID.fromString(id)) instanceof ThrownLeviathanAxe axe) {
                        if (!axe.isReturning()) {
                            serverLevel.playSound(null, player, RelicSound.LEVIATHAN_CALL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                        }
                        axe.setReturning(true);
                        axe.relaxed = false;
                    }
                }
            });
        });
        return true;
    }
}
