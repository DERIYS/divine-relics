package com.deriys.divinerelics.effects;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.leviathan.IcedLegs;
import com.deriys.divinerelics.runic.Frozen;
import net.minecraft.client.player.Input;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

/** Whoever has this effect is full of lightning and cannot walk, jump, swim or fly. They can still look around, fight and be pushed. */
public class Zapped extends MobEffect {
    private static final int TICKS_BETWEEN_SPARKS = 2;
    private static final int SPARKS = 4;

    public Zapped(MobEffectCategory category, int color) {
        super(category, color);
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, "5c0f0a52-6e0b-4b0e-9d0c-0c8b9f6f4d11", -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(Attributes.FLYING_SPEED, "d1f4a1f7-2f6f-4a0e-8a59-3f5b8d0f7c22", -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % TICKS_BETWEEN_SPARKS == 0;
    }

    /** Small bolts run over the body. Everybody nearby sees them. */
    @Override
    public void applyEffectTick(@NotNull LivingEntity victim, int amplifier) {
        if (victim.level instanceof ServerLevel level) {
            RandomSource random = victim.getRandom();
            for (int i = 0; i < SPARKS; i++) {
                double angle = random.nextDouble() * Math.PI * 2.0D;
                double distance = victim.getBbWidth() * 0.6D;
                double height = victim.getBbHeight() * random.nextDouble();
                // With a count of 0 the numbers after it are the "speed", which is the way to the other end of the bolt.
                level.sendParticles(DRParticles.LIGHTNING_ARC.get(), victim.getX() + Math.cos(angle) * distance, victim.getY() + height, victim.getZ() + Math.sin(angle) * distance,
                        0, 1.1D * (random.nextDouble() - 0.5D), 1.3D * (random.nextDouble() - 0.5D), 1.1D * (random.nextDouble() - 0.5D), 1.0D);
            }
        }
    }

    public static boolean holds(LivingEntity entity) {
        return entity.hasEffect(DREffects.ZAPPED.get());
    }

    @Mod.EventBusSubscriber(modid = DivineRelics.MODID)
    public static final class ZappedJumps {
        private ZappedJumps() {
        }

        /** Without this one could still hop away, also out of the ice of a runic attack or of a charged axe. */
        @SubscribeEvent
        public static void onJump(LivingEvent.LivingJumpEvent event) {
            LivingEntity entity = event.getEntity();
            if (holds(entity) || Frozen.isFrozen(entity) || IcedLegs.hold(entity)) {
                Vec3 motion = entity.getDeltaMovement();
                entity.setDeltaMovement(motion.x, Math.min(0.0D, motion.y), motion.z);
            }
        }
    }

    /** Swimming, flying and steering boats do not depend on the walking speed. Here the player's keys simply do nothing. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
    public static final class ZappedKeys {
        private ZappedKeys() {
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onInput(MovementInputUpdateEvent event) {
            if (holds(event.getEntity())) {
                letGo(event.getInput());
            }
        }

        /** As if the player did not press anything. */
        public static void letGo(Input input) {
            input.forwardImpulse = 0.0F;
            input.leftImpulse = 0.0F;
            input.up = false;
            input.down = false;
            input.left = false;
            input.right = false;
            input.jumping = false;
            input.shiftKeyDown = false;
        }
    }
}
