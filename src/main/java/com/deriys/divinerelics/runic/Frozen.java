package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.RunicEventS2CPacket;
import com.deriys.divinerelics.items.LeviathanAxe;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Who is frozen solid by runic frost, on the server: they can neither walk nor hit until the ice breaks. Whoever is too large and heavy for that is only slowed down, with the
 * cold that the game itself knows.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Frozen {
    private static final UUID STANDS_STILL = UUID.fromString("5b9f1c0e-7a43-4d52-9d6e-2f3c8a1b7e60");
    /** Just below the number from which on Minecraft's own cold hurts. */
    private static final int COLDEST = 138;
    private static final Goal.Flag[] MOVING = {Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP};
    private static final Map<LivingEntity, Frozen> ALL = new HashMap<>();

    private int until;
    /** Until when somebody hangs in the air instead of falling. */
    private int hangsUntil;

    private Frozen() {
    }

    public static boolean isFrozen(LivingEntity target) {
        return ticksLeft(target) > 0;
    }

    /** For how many ticks somebody is still frozen solid. */
    public static int ticksLeft(LivingEntity target) {
        if (target.level.isClientSide) {
            return 0; // only the server knows, see RunicEvent.Kind.FROZEN
        }
        Frozen frozen = ALL.get(target);
        return frozen == null ? 0 : Math.max(0, frozen.until - now(target));
    }

    private static int now(LivingEntity target) {
        return target.level.getServer() == null ? 0 : target.level.getServer().getTickCount();
    }

    /** Cold that only slows down, as after a hit with the Leviathan Axe. */
    public static void slow(LivingEntity target, int ticks) {
        if (target.isAlive() && target.canFreeze()) {
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), Math.min(COLDEST, ticks * LeviathanAxe.FROZEN_TICKS_PER_TICK)));
        }
    }

    /** Frozen solid for at least so many ticks from now on. */
    static void freeze(Wielder wielder, LivingEntity target, int ticks) {
        set(wielder::tell, target, Math.max(ticksLeft(target), ticks));
    }

    /** Frozen solid for so many ticks more, but never for longer than the settings allow. */
    static void freezeMore(Wielder wielder, LivingEntity target, int ticks) {
        set(wielder::tell, target, Math.min(RunicSettings.LONGEST_FREEZE.get(), ticksLeft(target) + ticks));
    }

    /** Frozen solid for at least so many ticks from now on, by something that is no player's doing. */
    public static void freeze(LivingEntity target, int ticks) {
        set(event -> DRMessages.sendToTrackingEntityAndSelf(new RunicEventS2CPacket(RunicEvent.NOBODY, event), target), target, Math.max(ticksLeft(target), ticks));
    }

    /** Frozen solid in ice that somebody else looks after: they draw it themselves, and say with {@link #release} when it breaks. */
    public static void encase(LivingEntity target, int ticks) {
        Frozen frozen = ALL.computeIfAbsent(target, key -> new Frozen());
        frozen.until = Math.max(frozen.until, now(target) + ticks);
        hold(target, true);
    }

    /** Free again at once. */
    public static void release(LivingEntity target) {
        if (ALL.remove(target) != null) {
            hold(target, false);
        }
    }

    private static void set(Consumer<RunicEvent> tell, LivingEntity target, int ticks) {
        slow(target, ticks);
        if (!target.isAlive() || ticks <= 0 || BladesTargets.isHeavy(target)) {
            return;
        }
        Frozen frozen = ALL.computeIfAbsent(target, key -> new Frozen());
        frozen.until = now(target) + ticks;
        hold(target, true);
        tell.accept(new RunicEvent(RunicEvent.Kind.FROZEN, target.getId(), target.position(), Vec3.ZERO, ticks));
    }

    /** The ice breaks at the latest in so many ticks, and nobody hangs in the air any more. */
    static void breakSoon(Wielder wielder, LivingEntity target, int ticks) {
        Frozen frozen = ALL.get(target);
        if (frozen != null) {
            frozen.hangsUntil = 0;
            if (ticksLeft(target) > ticks) {
                frozen.until = now(target) + ticks;
                wielder.tell(new RunicEvent(RunicEvent.Kind.FROZEN, target.getId(), target.position(), Vec3.ZERO, ticks));
            }
        }
    }

    /** Whoever is frozen and flung up comes down only after so many ticks. */
    static void hang(LivingEntity target, int ticks) {
        Frozen frozen = ALL.get(target);
        if (frozen != null) {
            frozen.hangsUntil = now(target) + ticks;
        }
    }

    private static void hold(LivingEntity target, boolean stands) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(STANDS_STILL);
            if (stands) {
                speed.addTransientModifier(new AttributeModifier(STANDS_STILL, "Frozen solid", -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
        if (target instanceof Mob mob) {
            for (Goal.Flag flag : MOVING) {
                mob.goalSelector.setControlFlag(flag, !stands);
            }
            if (stands) {
                mob.getNavigation().stop();
            }
        }
    }

    /** @return whether this one is still frozen */
    private boolean tick(LivingEntity target) {
        int now = now(target);
        if (target.isRemoved() || !target.isAlive() || now >= this.until) {
            hold(target, false);
            return false;
        }
        if (target instanceof Mob mob) { // the game sets these again whenever it thinks about riding
            for (Goal.Flag flag : MOVING) {
                mob.goalSelector.setControlFlag(flag, false);
            }
        }
        Vec3 movement = target.getDeltaMovement();
        if (now < this.hangsUntil && !target.isOnGround() && movement.y < 0.12D) {
            target.setDeltaMovement(movement.x * 0.8D, movement.y * 0.7D + 0.05D, movement.z * 0.8D);
            target.resetFallDistance();
        }
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START && !ALL.isEmpty()) {
            for (Iterator<Map.Entry<LivingEntity, Frozen>> all = ALL.entrySet().iterator(); all.hasNext(); ) {
                Map.Entry<LivingEntity, Frozen> one = all.next();
                if (!one.getValue().tick(one.getKey())) {
                    all.remove();
                }
            }
        }
    }

    /** Somebody made of ice does not hit anybody. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (!ALL.isEmpty() && event.getSource().getDirectEntity() instanceof LivingEntity attacker && isFrozen(attacker)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ALL.clear();
    }
}
