package com.deriys.divinerelics.items;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.client.gauntlet.GauntletClient;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public class HeimdallGauntlet extends Item {

    public static final Random RAND = new Random();
    /** So many ticks more it has to rest when it was used in the other hand. */
    private static final int LONGER_IN_THE_OFF_HAND = 200;
    private final MobEffect[] EFFECTS = {
            DREffects.BIFROST_PROTECTION.get(),
            MobEffects.MOVEMENT_SPEED
    };

    private final int EFFECTS_DURATION = DivineRelicsCommonConfig.HEIMDALL_GAUNTLET_DURATION.get();

    public HeimdallGauntlet(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            components.add(Component.literal("The favorite gauntlet of the Aesir god Heimdall, endowed with his Bifrost Power."));
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
        }
    }

    /** It is worn: the arm hangs down as if the hand was empty. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return HumanoidModel.ArmPose.EMPTY;
            }
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand interactionHand) {
        if (!level.isClientSide()) {
            for (MobEffect effect : EFFECTS) {
                player.addEffect(new MobEffectInstance(effect, EFFECTS_DURATION, 0, false, false, true)); // without potion bubbles, but with its picture in the corner
            }
            level.playSound(null, player, RelicSound.HEIMDALL_GAUNTLET_SWITCH_ON.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            int cooldown = DivineRelicsCommonConfig.HEIMDALL_GAUNTLET_COOLDOWN.get();
            player.getCooldowns().addCooldown(this, interactionHand == InteractionHand.MAIN_HAND ? cooldown : cooldown + LONGER_IN_THE_OFF_HAND);
        } else {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GauntletClient.switchesOn(player, interactionHand)); // at once, and not when the server has answered
        }
        return InteractionResultHolder.consume(player.getItemInHand(interactionHand)); // drawing the light is a movement of its own, instead of the game's swing
    }
}
