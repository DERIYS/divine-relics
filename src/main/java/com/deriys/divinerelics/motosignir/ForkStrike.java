package com.deriys.divinerelics.motosignir;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.MotosignirStrikeS2CPacket;
import com.deriys.divinerelics.core.networking.packets.MotosignirStunS2CPacket;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.items.Motosignir;
import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.Wielder;
import com.deriys.divinerelics.util.AreaDamage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * One use of Motosignir on the server: the fork is struck a moment after the click, and its wave hurts everybody when it reaches them. What the user does meanwhile, taking something else
 * into the hand or running on, changes nothing about it. Only if they die before the strike there is none.
 */
public final class ForkStrike {
    /** The recording needs so many ticks until the blow can be heard. */
    private static final int SOUND_LEADS = 1;
    private static final MobEffect[] NO_EFFECTS = {};

    private final ServerPlayer user;
    /** What was in the main hand with the click. Its enchantments count. */
    private final ItemStack weapon;
    private final SoundWave wave = new SoundWave(DivineRelicsCommonConfig.MOTOSIGNIR_RANGE.get());
    private final Set<LivingEntity> reached = new HashSet<>();
    private Vec3 middle = Vec3.ZERO;
    private int age;

    private ForkStrike(ServerPlayer user) {
        this.user = user;
        this.weapon = user.getMainHandItem().copy();
    }

    /** @param cooldown until the fork is ready again, in ticks */
    public static void begin(ServerPlayer user, InteractionHand hand, int cooldown) {
        ForkStrike strike = new ForkStrike(user);
        DRMessages.sendToTrackingEntityAndSelf(new MotosignirStrikeS2CPacket(user.getId(), hand == InteractionHand.OFF_HAND, (float) strike.wave.radius(), cooldown), user);
        Lasting.start(new Wielder(user), strike::tick);
    }

    private boolean tick() {
        this.age++;
        int since = this.age - SoundWave.STRIKES;
        if (since < 0 && !this.user.isAlive()) {
            return false;
        }
        if (this.age == SoundWave.STRIKES - SOUND_LEADS) {
            this.user.level.playSound(null, this.user.getOnPos(), DRSounds.MOTOSIGNIR_SOUND_WAVE.get(), SoundSource.PLAYERS, 3.0F, 1.0F);
        }
        if (since < 0) {
            return true;
        }
        if (since == 0) {
            this.middle = this.user.position();
        }
        this.reach(this.wave.front(since));
        return since < this.wave.lasts();
    }

    private void reach(double far) {
        for (LivingEntity target : AreaDamage.getEntitiesInArea(this.user.level, this.middle.x, this.middle.y, this.middle.z, far)) {
            if (target.isAlive() && this.reached.add(target)) {
                if (target instanceof ServerPlayer player) {
                    this.reachPlayer(player);
                } else if (this.strike(target, Motosignir.STUN_EFFECTS) && !(target instanceof ArmorStand)) {
                    tell(target, Motosignir.EFFECTS_DURATION);
                }
            }
        }
    }

    /** Players stagger instead of being stunned, unless they hold the Guardian Shield against the wave. */
    private void reachPlayer(ServerPlayer player) {
        boolean isShielded = GuardianShield.isBetween(player, DamageSource.playerAttack(this.user)); // before the blow, which may break their guard
        if (this.strike(player, isShielded ? NO_EFFECTS : Motosignir.STAGGER_EFFECTS) && !isShielded) {
            int ticks = Stagger.begin(player);
            if (ticks > 0) {
                tell(player, ticks);
            }
        }
    }

    /** @return whether the effects have got hold of them */
    private boolean strike(LivingEntity target, MobEffect[] effects) {
        return AreaDamage.hurtAndKnockback(target, this.user, this.middle, this.weapon, effects, DivineRelicsCommonConfig.MOTOSIGNIR_DAMAGE.get(), DivineRelicsCommonConfig.MOTOSIGNIR_FORCE.get(),
                Motosignir.AMPLIFIER, Motosignir.EFFECTS_DURATION);
    }

    private static void tell(LivingEntity target, int ticks) {
        DRMessages.sendToTrackingEntityAndSelf(new MotosignirStunS2CPacket(target.getId(), ticks), target);
    }
}
