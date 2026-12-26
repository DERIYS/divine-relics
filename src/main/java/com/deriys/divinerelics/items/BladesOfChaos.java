package com.deriys.divinerelics.items;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.runic.RunicTooltip;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Two blades on chains, but one item: the second one is in the other hand as long as the first one is held. All attacks are in the package {@code blades}; the game's
 * own way of hitting with an item is switched off.
 */
public class BladesOfChaos extends SwordItem {
    private final Multimap<Attribute, AttributeModifier> defaultModifiers;
    /** Whether the player at this computer has just clicked with the right button, and not at a chest or a door. Only touched by their own client. */
    private static boolean used;

    public BladesOfChaos(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
        this.defaultModifiers = ImmutableMultimap.of(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", DivineRelicsCommonConfig.BLADES_OF_CHAOS_DAMAGE.get(), AttributeModifier.Operation.ADDITION));
    }

    /** Whether a player holds the blades and has the other hand free for the second one: a raised shield needs it. */
    public static boolean isReadyIn(Player player) {
        return isHeldBy(player) && !(player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND);
    }

    public static boolean isHeldBy(Player player) {
        return player.getMainHandItem().getItem() instanceof BladesOfChaos;
    }

    /** Next to the blades, in whichever hand they are, only the Guardian Shield can be raised: it lies on the forearm and leaves the hand free. */
    public static boolean allows(Player player, ItemStack shield) {
        return !(player.getMainHandItem().getItem() instanceof BladesOfChaos || player.getOffhandItem().getItem() instanceof BladesOfChaos)
                || !ShieldReactions.isShield(shield) || shield.getItem() instanceof GuardianShield;
    }

    /** Whether the player wears the Guardian Shield on the arm of the second blade. */
    public static boolean isWithShield(Player player) {
        return isHeldBy(player) && player.getOffhandItem().getItem() instanceof GuardianShield;
    }

    /** The game calls this again and again while the button is held, but not if the click opened a chest, for example. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide && player.isLocalPlayer()) {
            used = true;
        }
        return InteractionResultHolder.consume(stack);
    }

    /** @return whether there was a click since the last time somebody asked */
    public static boolean wasUsed() {
        boolean clicked = used;
        used = false;
        return clicked;
    }

    /** No ordinary blows. */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        return true;
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        return true;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? this.defaultModifiers : ImmutableMultimap.of();
    }

    @Override
    public int getEnchantmentValue() {
        return 1;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    /** They come into the hands once, and not again whenever something about them changes. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !(newStack.getItem() instanceof BladesOfChaos);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            components.add(Component.literal("Forged in the depths of Hades and chained to the flesh of their bearer. Kratos had buried them, together with the man he was. The fire in them has never gone out."));
            components.add(Component.literal(""));
            components.add(Component.literal("Click: five cuts").withStyle(ChatFormatting.GRAY));
            components.add(Component.literal("Hold right click: hook and pull").withStyle(ChatFormatting.GRAY));
            components.add(Component.literal("Sneak + hold right click: fire wheel").withStyle(ChatFormatting.GRAY));
            RunicTooltip.add(stack, components);
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
        }
    }
}
