package com.deriys.divinerelics.gateway;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.List;

/** The stone that the Mystic Gateways answer to. It is not used up, and it stays with its owner when they die: without it nobody could go back to what they have lost behind a gateway. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public class YggdrasilSeed extends Item {
    private static final String KEPT = "divinerelics_kept_seeds";
    /** The stones of a broken gateway lie so far around it. */
    private static final int LIES_AROUND = 3;

    public YggdrasilSeed(Properties properties) {
        super(properties);
    }

    public static boolean isInHand(Player player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).is(DRItems.YGGDRASIL_SEED.get());
    }

    /** Whoever touches the ground between the stones of a broken gateway means the gateway. */
    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Level level = context.getLevel();
        if (context.getHand() != InteractionHand.MAIN_HAND || context.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        BlockPos clicked = context.getClickedPos();
        for (BlockPos pos : BlockPos.withinManhattan(clicked, LIES_AROUND, 1, LIES_AROUND)) { // the nearest one first
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof MysticGateway && state.getValue(MysticGateway.STATE) == GatewayState.BROKEN) {
                return MysticGateway.touch(level, MysticGateway.middle(state, pos), context.getPlayer());
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> lines, @NotNull TooltipFlag flag) {
        lines.add(Component.translatable("item.divinerelics.yggdrasil_seed.about").withStyle(ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- it stays with its owner

    private static CompoundTag remembered(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return data.getCompound(Player.PERSISTED_NBT_TAG); // Forge hands this one on to the player who comes back
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player player && !player.level.isClientSide) {
            ListTag kept = new ListTag();
            event.getDrops().removeIf(drop -> {
                boolean isSeed = drop.getItem().is(DRItems.YGGDRASIL_SEED.get());
                if (isSeed) {
                    kept.add(drop.getItem().save(new CompoundTag()));
                }
                return isSeed;
            });
            if (!kept.isEmpty()) {
                remembered(player).put(KEPT, kept);
            }
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        CompoundTag data = remembered(event.getEntity());
        for (Tag seed : data.getList(KEPT, Tag.TAG_COMPOUND)) {
            event.getEntity().getInventory().placeItemBackInInventory(ItemStack.of((CompoundTag) seed));
        }
        data.remove(KEPT);
    }
}
