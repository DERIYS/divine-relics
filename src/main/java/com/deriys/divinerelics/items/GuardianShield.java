package com.deriys.divinerelics.items;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.client.shield.ShieldClient;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

import static com.deriys.divinerelics.items.DraupnirSpear.RAND;

public class GuardianShield extends ShieldItem {
    /** Attackers who shoot or cast from further away than this many blocks are not hurt by a parry. */
    public static final double PARRY_REACH = 6.0D;
    /** Whoever looks down more steeply than this (almost 60 degrees) falls onto the raised shield. */
    private static final double STEEPEST_LOOK_THAT_HURTS = -0.85D;

    public GuardianShield(Properties p_41383_) {
        super(p_41383_);
        DispenserBlock.registerBehavior(this, ArmorItem.DISPENSE_ITEM_BEHAVIOR);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ToolAction toolAction) {
        return ToolActions.DEFAULT_SHIELD_ACTIONS.contains(toolAction) || super.canPerformAction(stack, toolAction);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Nullable
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity holder, InteractionHand hand, ItemStack stack) {
                return ShieldClient.armPose(holder, hand);
            }
        });
    }

    @Override
    public UseAnim getUseAnimation(ItemStack p_43105_) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack p_43107_) {
        return 72000;
    }

    public InteractionResultHolder<ItemStack> use(Level p_43099_, Player player, InteractionHand p_43101_) {
        ItemStack itemstack = player.getItemInHand(p_43101_);
        player.startUsingItem(p_43101_);
        if (player.isUsingItem() && player.getUseItem() == itemstack) {
            player.getLevel().playSound(null, player.getOnPos(), DRSounds.GUARDIAN_SHIELD_OPEN.get(), SoundSource.PLAYERS, 1.0f, RAND.nextFloat() * 0.1F + 0.95F);
        }
        return InteractionResultHolder.consume(itemstack);
    }

    @Override
    public boolean isValidRepairItem(ItemStack p_43091_, ItemStack p_43092_) {
        return p_43092_.is(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get());
    }

    /** Whether the player raised the Guardian Shield recently enough that an attack hitting it now is parried. */
    public static boolean isParrying(Player player) {
        return isRaised(player) && player.getTicksUsingItem() <= DivineRelicsCommonConfig.GUARDIAN_SHIELD_PARRY_WINDOW.get();
    }

    /** Whether the player parries this attack: the shield was raised just in time, and the attack comes from the front. */
    public static boolean isParrying(Player player, DamageSource attack) {
        return isParrying(player) && comesFromFront(player, attack);
    }

    /**
     * Whether the attacker feels the parry. Whoever strikes the shield does, but arrows, potions and spells are often sent from far
     * away: those are simply stopped, unless the attacker stands close to the player.
     */
    public static boolean parryReachesAttacker(Player player, LivingEntity attacker, DamageSource attack) {
        boolean fromAfar = attack.getDirectEntity() != attacker || attack.isProjectile() || attack.isBypassArmor();
        return !fromAfar || player.distanceTo(attacker) <= PARRY_REACH;
    }

    /**
     * Whether the raised Guardian Shield stops this attack although it is magic (potions, evoker fangs, the warden's sonic boom...).
     * Magic goes through armor and through every ordinary shield; Minecraft would let it through here as well.
     */
    public static boolean stopsMagic(Player player, DamageSource attack) {
        return attack.isBypassArmor() && isRaised(player) && comesFromFront(player, attack);
    }

    /** The same for the bad effects of a splash potion that breaks in front of the shield or was thrown from there. */
    public static boolean stopsSplash(Player player, ThrownPotion potion) {
        Entity thrower = potion.getOwner();
        return isRaised(player) && (isInFront(player, potion.position()) || thrower != null && isInFront(player, thrower.position()));
    }

    /** Whether the player holds the Guardian Shield up. It needs a moment until it protects, see {@link #isRaised}. */
    public static boolean isHeldUp(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof GuardianShield;
    }

    /** Whether the player holds the Guardian Shield towards the ground: then it takes the damage of a fall. */
    public static boolean isHeldAgainstTheGround(Player player) {
        return isHeldUp(player) && player.getLookAngle().y < STEEPEST_LOOK_THAT_HURTS;
    }

    private static boolean isRaised(Player player) {
        return player.isBlocking() && player.getUseItem().getItem() instanceof GuardianShield;
    }

    static boolean comesFromFront(Player player, DamageSource attack) {
        Vec3 attackPosition = attack.getSourcePosition();
        if (attackPosition != null && isInFront(player, attackPosition)) {
            return true;
        }
        // A spell often appears right at the feet of its victim. What counts then is where it was cast.
        Entity caster = attack.isBypassArmor() ? attack.getEntity() : null;
        return caster != null && isInFront(player, caster.position());
    }

    /** The same "in front of the player" check (ignoring height) that Minecraft uses for blocking with a shield. */
    private static boolean isInFront(Player player, Vec3 position) {
        Vec3 toPlayer = position.vectorTo(player.position()).normalize();
        return new Vec3(toPlayer.x, 0.0D, toPlayer.z).dot(player.getViewVector(1.0F)) < 0.0D;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            components.add(Component.literal("The legendary Kratos's shield, provides unyielding protection against the fiercest of foes. With precise timing, it can parry incoming attacks, turning the enemy’s strength against them."));
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
        }
    }
}
