package com.deriys.divinerelics.items;

import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.SpearExplosionParticleS2CPacket;
import com.deriys.divinerelics.core.networking.packets.SpearStrikeS2CPacket;
import com.deriys.divinerelics.core.networking.packets.StuckSpearsS2CPacket;
import com.deriys.divinerelics.entities.client.render.DraupnirSpearItemRenderer;
import com.deriys.divinerelics.entities.client.spear.SpearClient;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.runic.RunicTooltip;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.util.AreaDamage;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

public class DraupnirSpear extends SwordItem {
    public static final int THROW_THRESHOLD_TIME = DivineRelicsCommonConfig.DRAUPNIR_SPEAR_THROW_THRESHOLD.get();
    public static final double BASE_DAMAGE = DivineRelicsCommonConfig.DRAUPNIR_SPEAR_DAMAGE.get();
    public static final double BASE_ATTACK_SPEED = DivineRelicsCommonConfig.DRAUPNIR_SPEAR_ATTACK_SPEED.get();
    public static final double SHOOT_POWER = DivineRelicsCommonConfig.DRAUPNIR_SPEAR_SHOOT_POWER.get();

    public static final Random RAND = new Random();
    private static final double EXPLOSION_RADIUS = DivineRelicsCommonConfig.DRAUPNIR_SPEAR_EXPLOSION_RADIUS.get();
    private static final double EXPLOSION_DAMAGE = DivineRelicsCommonConfig.DRAUPNIR_SPEAR_EXPLOSION_DAMAGE.get();
    private static final int THROWN_SPEARS_THRESHOLD = DivineRelicsCommonConfig.DRAUPNIR_SPEARS_COUNT.get();
    private final Multimap<Attribute, AttributeModifier> defaultModifiers;

    public DraupnirSpear(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
        this.defaultModifiers = ImmutableMultimap.of(
                Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Tool modifier", BASE_DAMAGE, AttributeModifier.Operation.ADDITION),
                Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Tool modifier", BASE_ATTACK_SPEED, AttributeModifier.Operation.ADDITION));
    }

    /** The item draws itself, because its cloth moves. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return DraupnirSpearItemRenderer.instance();
            }
        });
    }

    public static float getRandomPitch() {
        return RAND.nextFloat() * 0.1F + 0.95F;
    }

    public boolean canAttackBlock(BlockState blockState, Level level, BlockPos blockPos, Player player) {
        return !player.isCreative();
    }

    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    public int getThrownCount(ItemStack stack) {
        return stack.getOrCreateTag().getInt("ThrownCount");
    }

    public void setThrownCount(ItemStack stack, int count) {
        stack.getOrCreateTag().putInt("ThrownCount", count);
    }

    public int getDelayTicks(ItemStack stack) {
        return stack.getOrCreateTag().getInt("DelayTicks");
    }

    public void setDelayTicks(ItemStack stack, int count) {
        stack.getOrCreateTag().putInt("DelayTicks", count);
    }

    public boolean getExplosionState(ItemStack stack) {
        return stack.getOrCreateTag().getBoolean("ExplosionState");
    }

    public void setExplosionState(ItemStack stack, boolean state) { stack.getOrCreateTag().putBoolean("ExplosionState", state); }

    public void addThrownSpear(ItemStack stack, UUID uuid) {
        CompoundTag tag = stack.getOrCreateTag();
        ListTag spearsTag = tag.getList("ThrownSpears", Tag.TAG_STRING);
        spearsTag.add(StringTag.valueOf(uuid.toString()));
        tag.put("ThrownSpears", spearsTag);
    }

    public void setThrownSpears(ItemStack stack, List<UUID> list) {
        CompoundTag tag = stack.getOrCreateTag();
        ListTag spearsTag = new ListTag();
        for (UUID uuid: list) {
            spearsTag.add(StringTag.valueOf(uuid.toString()));
        }
        tag.put("ThrownSpears", spearsTag);
    }

    /** Number of stored spear targets, without parsing the UUID strings. */
    private int getThrownSpearsCount(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getList("ThrownSpears", Tag.TAG_STRING).size();
    }

    public List<UUID> getThrownSpears(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        ListTag spearsTag = tag.getList("ThrownSpears", Tag.TAG_STRING);
        List<UUID> uuids = new ArrayList<>();
        for (int i = 0; i < spearsTag.size(); i++) {
            uuids.add(UUID.fromString(spearsTag.getString(i)));
        }
        return uuids;
    }

    public void resetNBT(ItemStack itemStack) {
        setDelayTicks(itemStack, 0);
        setThrownCount(itemStack, 0);
        setExplosionState(itemStack, false);
    }

    public boolean isNBTReset(ItemStack stack) {
        return !getExplosionState(stack) && getThrownCount(stack) == 0 && getDelayTicks(stack) == 0 && getThrownSpearsCount(stack) == 0;
    }

    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand interactionHand) {
        ItemStack itemStack = player.getItemInHand(interactionHand);

        int thrownCount = getThrownCount(itemStack);
        int delayTicks = getDelayTicks(itemStack);
        boolean isShiftDown = player.isShiftKeyDown();

        if (thrownCount < THROWN_SPEARS_THRESHOLD && delayTicks == 0 && !isShiftDown){
            player.startUsingItem(interactionHand);
            if (thrownCount == THROWN_SPEARS_THRESHOLD - 1) { setDelayTicks(itemStack, 15); }
            return InteractionResultHolder.pass(itemStack);
        } else if (delayTicks == 0 || isShiftDown){
            setDelayTicks(itemStack, 10);
            setExplosionState(itemStack, true);
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SpearClient.strikes(player));
            } else {
                DRMessages.sendToTrackingEntity(new SpearStrikeS2CPacket(player.getId()), player);
            }
            player.getCooldowns().addCooldown(this, 40 * (Math.max(thrownCount, getThrownSpearsCount(itemStack)) + 1));
            return InteractionResultHolder.consume(itemStack);
        }
        return InteractionResultHolder.fail(itemStack);
    }

    /** Shows the effect to everybody nearby, see {@link SpearExplosionParticleS2CPacket}. */
    public static void showExplosion(Level level, SpearExplosionParticleS2CPacket.Kind kind, Vec3 place, Vec3 direction) {
        DRMessages.sendToChunk(new SpearExplosionParticleS2CPacket(kind, place, direction), level.getChunkAt(new BlockPos(place)));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 36000;
    }

    /** Once its spears have been told to explode they do so one after the other, the oldest first, a few ticks apart. */
    @Override
    public void inventoryTick(ItemStack itemStack, Level level, Entity entity, int slot, boolean isSelected) {
        WeaponOwner.bindIfFree(level, entity, itemStack);
        int delayTicks = getDelayTicks(itemStack); // before it is reset: this tick still counts
        if (getThrownSpearsCount(itemStack) == 0 && !isNBTReset(itemStack)) {
            resetNBT(itemStack);
        }
        if (delayTicks > 1) {
            setDelayTicks(itemStack, delayTicks - 1);
        } else if (delayTicks == 1 && !getExplosionState(itemStack)) {
            setDelayTicks(itemStack, 0);
        } else if (delayTicks == 1 && level instanceof ServerLevel serverLevel) {
            explodeNext(itemStack, serverLevel, entity);
        }
        super.inventoryTick(itemStack, level, entity, slot, isSelected);
    }

    /** The oldest spear explodes. If it is not there any more, the next one follows at once. */
    private void explodeNext(ItemStack itemStack, ServerLevel level, Entity holder) {
        List<UUID> thrownSpears = getThrownSpears(itemStack);
        Entity spearOrVictim = level.getEntity(thrownSpears.get(0));
        boolean canExplode = spearOrVictim instanceof ThrownDraupnirSpear || spearOrVictim instanceof LivingEntity;
        if (canExplode && holder instanceof Player player) {
            boolean isLast = thrownSpears.size() == 1 && getThrownCount(itemStack) > 1;
            destroySpear(level, spearOrVictim, player, DamageSource.trident(new ThrownDraupnirSpear(level, player, itemStack), player), isLast);
        }
        thrownSpears.remove(0);
        setThrownSpears(itemStack, thrownSpears);
        if (spearOrVictim != null) {
            takeOut(spearOrVictim);
            if (spearOrVictim instanceof LivingEntity) {
                spearOrVictim.invulnerableTime = 1;
            }
            setDelayTicks(itemStack, RAND.nextInt(2, 6));
        }
    }

    /** A spear that is stuck in the ground vanishes, or the oldest one in somebody's body. */
    public static void takeOut(Entity spearOrVictim) {
        if (spearOrVictim instanceof ThrownDraupnirSpear) {
            spearOrVictim.discard();
            return;
        }
        spearOrVictim.getCapability(StuckSpearsProvider.STUCK_SPEARS).ifPresent(stuckSpears -> {
            stuckSpears.removeSpear();
            DRMessages.sendToTrackingEntityAndSelf(new StuckSpearsS2CPacket(spearOrVictim.getId(), stuckSpears.getSpears()), spearOrVictim);
        });
    }

    /** @param isLast whether it is the last one of several, and sounds like it */
    private void destroySpear(Level level, Entity spear, Player player, DamageSource damageSource, boolean isLast) {
        double spearX = spear.getX();
        double spearY = spear.getY();
        double spearZ = spear.getZ();

        List<LivingEntity> entitiesInArea =
                AreaDamage.getEntitiesInArea(level, spearX, spearY, spearZ, EXPLOSION_RADIUS);

        AreaDamage.hurtAndKnockbackEntities(entitiesInArea, player, spear, damageSource, EXPLOSION_DAMAGE, 0.2f);

        SoundEvent sound = isLast ? RelicSound.DRAUPNIR_SPEAR_EXPLODE_LAST.get() : spear instanceof LivingEntity ? RelicSound.DRAUPNIR_SPEAR_EXPLODE_ENEMY.get() : DRSounds.DRAUPNIR_SPEAR_EXPLOSION.get();
        level.playSound(null, spear.getOnPos(), sound, SoundSource.PLAYERS, 2.0F, getRandomPitch());

        showExplosion(level, SpearExplosionParticleS2CPacket.Kind.BLAST, blastCentre(spear), Vec3.ZERO);
    }

    /** The middle of the blast: the part of the spear that sticks out of its target. */
    private static Vec3 blastCentre(Entity spear) {
        if (spear instanceof ThrownDraupnirSpear thrown) {
            return thrown.position().subtract(thrown.flightDirection().scale(0.3D));
        }
        Vec3 body = spear.position().add(0.0D, spear.getBbHeight() * 0.6D, 0.0D);
        return spear.getCapability(StuckSpearsProvider.STUCK_SPEARS).filter(stuck -> !stuck.getSpears().isEmpty() && spear instanceof LivingEntity)
                .map(stuck -> StuckSpear.bodyToWorld(StuckSpear.whenFallen(stuck.getSpears().get(0).pointFromTip(StuckSpear.LENGTH * 0.6D), StuckSpear.fallen((LivingEntity) spear, 1.0F)), spear.position(), ((LivingEntity) spear).yBodyRot))
                .orElse(body);
    }

    @Override
    public void releaseUsing(ItemStack itemStack, Level level, LivingEntity livingEntity, int timeLeft) {
        if (livingEntity instanceof Player player) {
            int i = this.getUseDuration(itemStack) - timeLeft;
            if (i >= THROW_THRESHOLD_TIME) {
                if (!level.isClientSide) {
                    int thrownCount = getThrownCount(itemStack);
                    ThrownDraupnirSpear thrownSpear = new ThrownDraupnirSpear(level, player, itemStack);
                    thrownSpear.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, (float) SHOOT_POWER, 1.0F);
                    thrownSpear.pickup = AbstractArrow.Pickup.DISALLOWED;

                    thrownSpear.setThrowerPos(player.position());

                    addThrownSpear(itemStack, thrownSpear.getUUID());
                    setThrownCount(itemStack, ++thrownCount);

                    level.addFreshEntity(thrownSpear);
                    level.playSound(null, thrownSpear, DRSounds.DRAUPNIR_SPEAR_THROWING.get(), SoundSource.PLAYERS, 1.0F, getRandomPitch());
                    level.playSound(null, player, RelicSound.DRAUPNIR_SPEAR_REGEN.get(), SoundSource.PLAYERS, 1.0F, getRandomPitch());
                }
            }
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        if (!slotChanged && oldStack.getItem() == newStack.getItem()) {
            return false;
        }
        return super.shouldCauseReequipAnimation(oldStack, newStack, slotChanged);
    }

    /** A thrust into the air. Whoever digs or builds with it does not thrust. */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity holder) {
        if (holder instanceof ServerPlayer player && player.getMainHandItem() == stack && !player.isUsingItem() && !hits(player)) {
            player.level.playSound(null, player, RelicSound.DRAUPNIR_SPEAR_STAB.get(), SoundSource.PLAYERS, 1.0F, getRandomPitch());
        }
        return false;
    }

    private static boolean hits(Player player) {
        if (player.pick(player.getReachDistance(), 1.0F, false).getType() != HitResult.Type.MISS) {
            return true;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 way = player.getLookAngle().scale(player.getAttackRange());
        return ProjectileUtil.getEntityHitResult(player.level, player, eye, eye.add(way), player.getBoundingBox().expandTowards(way).inflate(1.0D), target -> !target.isSpectator() && target.isPickable()) != null;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        Vec3 lookVec = player.getLookAngle();
        double length = (entity.position().subtract(player.position())).length();
        double distanceModification = (length > 3F) ? 1.0F: length / 3.5F;
        double speed = 0.7F * distanceModification;
        player.getLevel().playSound(null, player.getOnPos(), DRSounds.DRAUPNIR_SPEAR_HIT.get(), SoundSource.PLAYERS, 1.0f, getRandomPitch());
        player.setDeltaMovement(new Vec3(lookVec.x * speed, 0, lookVec.z * speed));
        entity.invulnerableTime = 9;
        return false;
    }

    public boolean hurtEnemy(ItemStack itemStack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    public boolean mineBlock(ItemStack itemStack, Level level, BlockState blockState, BlockPos blockPos, LivingEntity livingEntity) {
        if ((double)blockState.getDestroySpeed(level, blockPos) != 0.0) {
            itemStack.hurtAndBreak(2, livingEntity, (breaker) -> {
                breaker.broadcastBreakEvent(EquipmentSlot.MAINHAND);
            });
        }
        return true;
    }

    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot equipmentSlot) {
        return equipmentSlot == EquipmentSlot.MAINHAND ? this.defaultModifiers : super.getDefaultAttributeModifiers(equipmentSlot);
    }

    public int getEnchantmentValue() {
        return 1;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if(Screen.hasShiftDown()) {
            components.add(Component.literal("May this weapon strike true; may it be wielded with wisdom; may it be put down when its job is done."));
            components.add(Component.literal(""));
            RunicTooltip.add(stack, components);
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
            WeaponOwner.addTooltip(stack, components);
        }
    }
}
