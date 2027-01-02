package com.deriys.divinerelics.items;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.client.motosignir.ForkItemRenderer;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.motosignir.ForkStrike;
import com.deriys.divinerelics.motosignir.SoundWave;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public class Motosignir extends Item {
    public static final MobEffect[] STUN_EFFECTS = {
            MobEffects.CONFUSION,
            MobEffects.MOVEMENT_SLOWDOWN,
            MobEffects.WEAKNESS
    };
    /** Players stagger on top of this, see {@link com.deriys.divinerelics.motosignir.Stagger}. Nausea would wobble against that, and slowness would end all at once. */
    public static final MobEffect[] STAGGER_EFFECTS = {
            MobEffects.WEAKNESS
    };

    public static final int EFFECTS_DURATION = DivineRelicsCommonConfig.MOTOSIGNIR_EFFECTS_DURATION.get();
    public static final int AMPLIFIER = 2;

    public Motosignir(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if(Screen.hasShiftDown()) {
            components.add(Component.literal("Sindri's tuning fork. Somehow it survived Ragnarok..."));
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
        }
    }

    /** The item draws itself, because its prongs tremble. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return ForkItemRenderer.instance();
            }
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack); // nothing at all, or the arm would wave as long as the button is held
        }
        if (player instanceof ServerPlayer user) {
            int cooldown = Math.max(SoundWave.STRIKES + 1, DivineRelicsCommonConfig.MOTOSIGNIR_COOLDOWN.get() * (hand == InteractionHand.MAIN_HAND ? 1 : 2)); // one strike has to be over before the next one
            user.getCooldowns().addCooldown(this, cooldown);
            ForkStrike.begin(user, hand, cooldown);
        } else if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MotosignirClient.strikes(player, hand)); // at once, and not when the server has answered
        }
        return InteractionResultHolder.consume(stack); // the strike is a movement of its own, instead of the game's swing
    }
}
