package com.deriys.divinerelics.items;

import com.deriys.divinerelics.capabilities.leviathan.LeviathanBindingProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.leviathan.AxeSounds;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.runic.RunicTooltip;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class LeviathanAxe extends AxeItem {
    public static final int THROW_THRESHOLD_TIME = DivineRelicsCommonConfig.LEVIATHAN_AXE_THROW_THRESHOLD.get();
    public static final double BASE_DAMAGE = DivineRelicsCommonConfig.LEVIATHAN_AXE_DAMAGE.get();
    public static final double BASE_ATTACK_SPEED = DivineRelicsCommonConfig.LEVIATHAN_AXE_ATTACK_SPEED.get();
    public static final double SHOOT_POWER = DivineRelicsCommonConfig.LEVIATHAN_AXE_SHOOT_POWER.get();
    /**
     * Minecraft thaws twice as fast as it freezes: outside of powder snow it takes away 2 of its "frozen ticks" in every tick. To keep
     * somebody frozen for the time from the settings, twice that number is needed.
     */
    public static final int FROZEN_TICKS_PER_TICK = 2;
    public static final int FREEZE_TIME = DivineRelicsCommonConfig.LEVIATHAN_AXE_FREEZE_TIME_HIT.get() * FROZEN_TICKS_PER_TICK;
    private final Multimap<Attribute, AttributeModifier> defaultModifiers;

    public LeviathanAxe(Tier p_40521_, float p_40522_, float p_40523_, Properties p_40524_) {
        super(p_40521_, p_40522_, p_40523_, p_40524_);
        ImmutableMultimap.Builder<Attribute, AttributeModifier> $$1 = ImmutableMultimap.builder();
        $$1.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Tool modifier", BASE_DAMAGE, AttributeModifier.Operation.ADDITION));
        $$1.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Tool modifier", BASE_ATTACK_SPEED, AttributeModifier.Operation.ADDITION));
        this.defaultModifiers = $$1.build();
    }

    public boolean canAttackBlock(BlockState p_43409_, Level p_43410_, BlockPos p_43411_, Player p_43412_) {
        return !p_43412_.isCreative();
    }

    public UseAnim getUseAnimation(ItemStack p_43417_) {
        return UseAnim.SPEAR;
    }

    public int getUseDuration(ItemStack p_43419_) {
        return 72000;
    }

    public void releaseUsing(ItemStack itemStack, Level level, LivingEntity livingEntity, int use_ticks) {
        if (livingEntity instanceof Player player) {
            int ticks = this.getUseDuration(itemStack) - use_ticks;
            if (ticks >= THROW_THRESHOLD_TIME) {
                if (!level.isClientSide) {
                    ThrownLeviathanAxe thrownLeviathanAxe = new ThrownLeviathanAxe(level, player, itemStack);
                    thrownLeviathanAxe.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, (float) SHOOT_POWER, 1.0F);

                    if (player.getAbilities().instabuild) {
                        thrownLeviathanAxe.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                    }

                    level.addFreshEntity(thrownLeviathanAxe);

                    player.getCapability(LeviathanBindingProvider.LEVIATHAN_BINDING).ifPresent(binding -> {
                        binding.addLeviathan(thrownLeviathanAxe.getUUID().toString());
                    });

                    AxeSounds.play((ServerLevel) level, thrownLeviathanAxe.position(), DRSounds.LEVIATHAN_AXE_THROW.get(), SoundSource.PLAYERS, 1.0F, 1.0F);

                    if (!player.getAbilities().instabuild) {
                        player.getInventory().removeItem(itemStack);
                    }
                }
            }
        }
    }

    @Override
    public void inventoryTick(ItemStack itemStack, Level level, Entity entity, int p_41407_, boolean p_41408_) {
        // Binding is server state; doing it on the client only produced a temporary NBT desync.
        if (!level.isClientSide && WeaponOwner.of(itemStack).isEmpty()) {
            WeaponOwner.bind(entity, itemStack);
        }
        super.inventoryTick(itemStack, level, entity, p_41407_, p_41408_);
    }

    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(itemStack);
    }

    /**
     * Every melee hit freezes its target a bit longer, players and mobs alike.
     * <p>
     * The game only calls this once a hit has really landed. Hits that were blocked or dodged, and targets that cannot be
     * hurt (creative players, Brok and Sindri), never get here, so they do not freeze either.
     */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.setTicksFrozen(target.getTicksFrozen() + FREEZE_TIME);
        return true;
    }

    public boolean mineBlock(ItemStack p_43399_, Level p_43400_, BlockState p_43401_, BlockPos p_43402_, LivingEntity p_43403_) {
        return true;
    }

    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot p_43383_) {
        return p_43383_ == EquipmentSlot.MAINHAND ? this.defaultModifiers : super.getDefaultAttributeModifiers(p_43383_);
    }

    public int getEnchantmentValue() {
        return 1;
    }

    @Override
    public boolean isFoil(ItemStack p_41453_) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            components.add(Component.literal("Once wielded by Kratos’ wife, this axe embodies icy vengeance. Its enchanted blade cleaves through foes, always returning to its wielder’s grasp."));
            components.add(Component.literal(""));
            RunicTooltip.add(stack, components);
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
            String ownerName = stack.hasTag() ? stack.getTag().getString("OwnerNickname") : "";
            if (!ownerName.isEmpty()) {
                components.add(Component.literal(""));
                components.add(Component.literal("Loyal to: " + ownerName));
            }
        }
    }
}
