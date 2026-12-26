package com.deriys.divinerelics.items;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.init.DREffects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Random;

import static com.deriys.divinerelics.items.Motosignir.gainMobEffects;

public class HeimdallGauntlet extends Item {

    public static final Random RAND = new Random();
    private final MobEffect[] EFFECTS = {
            DREffects.BIFROST_PROTECTION.get(),
            MobEffects.MOVEMENT_SPEED
    };

    private final int EFFECTS_DURATION = DivineRelicsCommonConfig.HEIMDALL_GAUNTLET_DURATION.get();

    public HeimdallGauntlet(Properties p_41383_) {
        super(p_41383_);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            components.add(Component.literal("The favorite gauntlet of the Aesir god Heimdall, endowed with his Bifrost Power."));
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand interactionHand) {
        if (!level.isClientSide()) {
            gainMobEffects(player, EFFECTS, EFFECTS_DURATION, 0);
            int cooldown = DivineRelicsCommonConfig.HEIMDALL_GAUNTLET_COOLDOWN.get();
            if (interactionHand == InteractionHand.MAIN_HAND) {
                player.getCooldowns().addCooldown(this, cooldown);
            }
            else {
                player.getCooldowns().addCooldown(this, cooldown + 200);
            }
        }
        return InteractionResultHolder.success(player.getItemInHand(interactionHand));
    }
}
