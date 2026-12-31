package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.entities.entity.LightningStrike;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.items.Mjolnir;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingFallEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

/** Coming down with Mjölnir: how fast the player was, and the lightning where they land. */
public final class HammerDive {
    /** From this height on a dive does its full damage, in blocks. */
    private static final float DEEP_FALL = 20.0F;
    /** Whoever does not fall deeper than this does not get hurt anyway. */
    private static final float HARMLESS = 3.0F;
    /** Where players flying with Mjölnir were at the start of the last few ticks, newest last. Only touched on the server thread. */
    private static final Map<Player, Deque<Vec3>> FLIGHT_PATHS = new WeakHashMap<>();
    private static final int FLIGHT_PATH_LENGTH = 4;

    private HammerDive() {
    }

    /** At the start of every tick of a player, on the server. */
    public static void track(Player player) {
        ItemStack weapon = player.getMainHandItem();
        if (weapon.getItem() instanceof Mjolnir mjolnir && mjolnir.isRiptideFlying(weapon)) {
            Deque<Vec3> path = FLIGHT_PATHS.computeIfAbsent(player, key -> new ArrayDeque<>());
            path.addLast(player.position());
            if (path.size() > FLIGHT_PATH_LENGTH) {
                path.removeFirst();
            }
        } else if (!FLIGHT_PATHS.isEmpty()) {
            FLIGHT_PATHS.remove(player);
        }
    }

    /**
     * How fast the player came down with Mjölnir, in blocks per tick: the average of the last few whole ticks. The way covered in the
     * landing tick itself says nothing, it is just what was left to the ground.
     */
    private static double speed(Player player) {
        Deque<Vec3> path = FLIGHT_PATHS.get(player);
        return path == null || path.size() < 2 ? 0.0D : path.getFirst().distanceTo(path.getLast()) / (path.size() - 1);
    }

    /** The player touches the ground, after a flight or an ordinary fall. */
    public static void land(ServerPlayer player, LivingFallEvent event) {
        if (HammerFlight.isPulledSomewhere(player)) {
            breakTheFall(player, event); // they bump into the ground on the way to the hammer
            return;
        }
        ItemStack itemStack = player.getMainHandItem();
        boolean landedWithMjolnir = itemStack.getItem() instanceof Mjolnir hammer && hammer.isRiptideFlying(itemStack);
        boolean smashed = HammerFlight.land(player, true); // before the dive strikes: that asks how long the hammer has to rest
        if (landedWithMjolnir && itemStack.getItem() instanceof Mjolnir mjolnir) {
            strike(player, mjolnir, itemStack, event, smashed);
            mjolnir.setRiptideFlying(itemStack, false);
        }
        // Also with Mjölnir in the other hand, as long as this was an ordinary fall.
        if (!landedWithMjolnir && GuardianShield.isHeldAgainstTheGround(player)) {
            breakTheFall(player, event);
            if (event.getDistance() > HARMLESS) {
                player.level.playSound(null, player, RelicSound.GUARDIAN_SHIELD_LAND.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
    }

    private static void strike(Player player, Mjolnir mjolnir, ItemStack itemStack, LivingFallEvent event, boolean smashed) {
        if (smashed || event.getDistance() > DEEP_FALL) {
            callDownLightning(player, mjolnir, itemStack, event.getDistance());
        }
        breakTheFall(player, event);
    }

    private static void callDownLightning(Player player, Mjolnir mjolnir, ItemStack itemStack, float distance) {
        double velocity = speed(player);
        // From low down it strikes as well, but only as hard as the player really came down.
        float damage = (float) Mth.clamp(5.0D * velocity, distance > DEEP_FALL ? 10.0D : 0.0D, 40.0D);
        float force = (float) (1 + velocity / (velocity + 0.5));
        DamageSource damageSource = DamageSource.trident(new ThrownMjolnir(player.getLevel(), player, itemStack), player);

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 2));
        LightningStrike.strike(player.getLevel(), player, player.getOnPos(), player, damageSource, damage, force, 5);
        player.level.playSound(null, player, RelicSound.MJOLNIR_BOLTS.get(), SoundSource.PLAYERS, 1.0F, 1.0F);

        if (!HammerFlight.isResting(player)) { // that pause is longer
            player.getCooldowns().addCooldown(mjolnir, 70);
        }
    }

    /** No damage from the fall, and a spin attack ends. */
    private static void breakTheFall(Player player, LivingFallEvent event) {
        if (player.isAutoSpinAttack()) {
            player.startAutoSpinAttack(1);
        }
        event.setCanceled(true);
    }
}
