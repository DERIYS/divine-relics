package com.deriys.divinerelics.effects;

import com.deriys.divinerelics.gauntlet.Walking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class BifrostProtection extends MobEffect {
    public BifrostProtection(MobEffectCategory mobEffectCategory, int color) {
        super(mobEffectCategory, color);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity livingEntity, int pAmplifier) {
        super.applyEffectTick(livingEntity, pAmplifier);
        if (!livingEntity.getLevel().isClientSide) {
            Walking.watch(livingEntity);
        }
    }

    /**
     * On the server, whenever the effect begins or changes. The game only tells the one who has it, and whoever comes into sight later. The others have to know it too, because they
     * see the light of the Bifrost.
     */
    @Override
    public void addAttributeModifiers(@NotNull LivingEntity livingEntity, @NotNull AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(livingEntity, attributes, amplifier);
        MobEffectInstance effect = livingEntity.getEffect(this);
        if (effect != null) {
            tellOthers(livingEntity, new ClientboundUpdateMobEffectPacket(livingEntity.getId(), effect));
        }
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity livingEntity, @NotNull AttributeMap attributes, int amplifier) {
        super.removeAttributeModifiers(livingEntity, attributes, amplifier);
        Walking.forget(livingEntity);
        tellOthers(livingEntity, new ClientboundRemoveMobEffectPacket(livingEntity.getId(), this));
    }

    private static void tellOthers(LivingEntity livingEntity, Packet<?> packet) {
        if (livingEntity.getLevel() instanceof ServerLevel level) {
            level.getChunkSource().broadcast(livingEntity, packet);
        }
    }

    /** Whether the whole body fits there, not just its middle, without touching a wall, lava or fire. */
    public static boolean hasRoomFor(LivingEntity entity, Vec3 spot) {
        Level level = entity.getLevel();
        AABB body = entity.getBoundingBox().move(spot.subtract(entity.position()));
        if (!level.noCollision(entity, body)) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(body.minX, body.minY, body.minZ), new BlockPos(body.maxX, body.maxY, body.maxZ))) {
            if (level.getFluidState(pos).is(FluidTags.LAVA) || level.getBlockState(pos).is(BlockTags.FIRE)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }
}
