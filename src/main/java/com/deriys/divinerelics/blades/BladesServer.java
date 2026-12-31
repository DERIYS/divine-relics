package com.deriys.divinerelics.blades;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.BladesActionS2CPacket;
import com.deriys.divinerelics.core.networking.packets.BladesChargeS2CPacket;
import com.deriys.divinerelics.items.BladesOfChaos;
import com.deriys.divinerelics.runic.Whirlwind;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

/** The server's side of the Blades of Chaos: it checks what the players' clients say, moves whoever is pulled, and does the damage. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class BladesServer {
    /** The messages of a client do not come at an even pace. This many ticks early is all right. */
    private static final int LEEWAY = 6;
    private static final double REACH_LEEWAY = 4.0D;
    /** The second blade can wait a moment for a target that is held up on the way, but not for ever. */
    private static final int SECOND_WAITS = 10;
    private static final double NEAR = 4.5D;
    private static final int BURNING_SECONDS = 2;
    private static final Map<Player, BladesServer> PLAYERS = new WeakHashMap<>();
    private static final List<FireWheel> WHEELS = new ArrayList<>();

    private final BladesFight fight = new BladesFight(true);
    private float toldCharge;
    private boolean toldFull;
    /** Where the target of a hook was when it stuck. */
    private Vec3 pulledFrom = Vec3.ZERO;
    /** Whether the second blade still has to hit. */
    private boolean secondIsDue;
    /** A hook whose second blade is due while the player is at the next attack already: their own game is a moment ahead of the server. */
    @Nullable
    private BladesFight.Act late;
    /** Whom each of the five cuts has hit already: the cut and the entity in one number. */
    private final List<Long> cutInto = new ArrayList<>();

    private BladesServer() {
    }

    /** What the blades of a player are doing, or {@code null} if they never used them. */
    @Nullable
    public static BladesFight of(Player player) {
        BladesServer blades = PLAYERS.get(player);
        return blades == null ? null : blades.fight;
    }

    /** A runic attack begins. If the player holds the blades, they are what performs it. */
    public static void perform(ServerPlayer player, BladesFight.Guest guest) {
        if (BladesOfChaos.isHeldBy(player)) {
            BladesServer blades = PLAYERS.computeIfAbsent(player, key -> new BladesServer());
            blades.keepSecond();
            blades.fight.perform(guest);
        }
    }

    /** Something new begins. A second blade that is still on its way hits all the same. */
    private void keepSecond() {
        BladesFight.Act act = this.fight.act();
        this.late = this.secondIsDue && act != null && act.isHook() && act.letGo() == 0 ? act : null;
    }

    // ---------------------------------------------------------------- what the players' clients say

    public static void handle(ServerPlayer player, BladesAction action) {
        BladesServer blades = PLAYERS.computeIfAbsent(player, key -> new BladesServer());
        BladesAction allowed = player.isAlive() && !player.isSpectator() && BladesOfChaos.isReadyIn(player) ? blades.allowed(player, action) : null;
        if (allowed == null) {
            blades.cancel();
            DRMessages.sendToTrackingEntityAndSelf(new BladesActionS2CPacket(player.getId(), BladesAction.of(BladesAction.Type.RESET)), player);
            return;
        }
        if (allowed.type() == BladesAction.Type.CUTS || allowed.type() == BladesAction.Type.WHEEL) {
            blades.keepSecond();
        }
        blades.fight.follow(allowed);
        if (allowed.type() == BladesAction.Type.CUTS) {
            blades.cutInto.clear();
        }
        blades.secondIsDue = allowed.type() == BladesAction.Type.PULL || allowed.type() == BladesAction.Type.FLY || blades.secondIsDue && allowed.type() != BladesAction.Type.LET_GO;
        BladesActionS2CPacket message = new BladesActionS2CPacket(player.getId(), allowed);
        if (allowed.type() == action.type()) {
            DRMessages.sendToTrackingEntity(message, player); // their own client has begun already
        } else {
            DRMessages.sendToTrackingEntityAndSelf(message, player);
        }
    }

    private void cancel() {
        this.fight.cancel();
        this.late = null;
    }

    /** The same action, perhaps corrected, or {@code null} if it can not be. */
    @Nullable
    private BladesAction allowed(ServerPlayer player, BladesAction action) {
        BladesFight.Act act = this.fight.act();
        return switch (action.type()) {
            case CUTS -> this.becomesReady() ? action : null;
            case CUT -> act != null && act.kind == BladesFight.Kind.CUTS && act.cut() < Timing.CUTS && act.time() >= Timing.cutEnd(act.cut()) - LEEWAY ? action : null;
            case BACK -> act != null && act.kind == BladesFight.Kind.CUTS ? action : null;
            case PULL, FLY -> this.becomesReady() && this.fight.mayHook(LEEWAY) ? this.checkedHook(player, action) : null;
            case MISS -> this.becomesReady() && this.fight.mayHook(LEEWAY) ? action : null;
            case LET_GO -> act != null && act.isHook() && act.letGo() == 0 ? letGo(act, action.tick()) : null;
            case WHEEL -> this.becomesReady() && this.fight.wheelWait() <= LEEWAY ? action : null;
            case STRIKE -> this.isTurning() && action.tick() >= Timing.SHORTEST_SPIN && act.time() >= action.tick() - LEEWAY
                    && action.place().distanceToSqr(player.position()) < REACH_LEEWAY * REACH_LEEWAY ? action : null;
            case STOP -> this.isTurning() ? action : null;
            case SECOND, RESET -> null;
        };
    }

    /** Whether the wheel turns, and its button is still held. */
    private boolean isTurning() {
        BladesFight.Act act = this.fight.act();
        return act != null && act.kind == BladesFight.Kind.WHEEL && act.letGo() == 0;
    }

    /** Whether something new may begin. What has only a moment left is over then: on the client it began that moment earlier. */
    private boolean becomesReady() {
        BladesFight.Act act = this.fight.act();
        if (act != null && act.time() >= act.duration() - LEEWAY) {
            this.fight.finish();
        }
        return this.fight.isReady(LEEWAY);
    }

    private BladesAction checkedHook(ServerPlayer player, BladesAction action) {
        Entity target = player.getLevel().getEntity(action.target());
        if (!(target instanceof LivingEntity living) || !BladesTargets.canHit(player, living) || player.distanceTo(target) - target.getBbWidth() / 2.0D > BladesFight.REACH + REACH_LEEWAY) {
            return new BladesAction(BladesAction.Type.MISS, 0, -1, 0.0D, player.position(), player.getYRot());
        }
        double far = BladesTargets.farAway(player, target);
        BladesAction.Type type = BladesTargets.isHeavy(living) ? BladesAction.Type.FLY : BladesAction.Type.PULL;
        return new BladesAction(type, 0, action.target(), Math.abs(far - action.far()) < REACH_LEEWAY ? action.far() : far, action.place(), action.yaw());
    }

    // ---------------------------------------------------------------- every tick

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player.isUsingItem() && !BladesOfChaos.allows(event.player, event.player.getUseItem())) {
            event.player.stopUsingItem(); // the blades came into the hand while the shield was up
        }
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            BladesServer blades = PLAYERS.get(player);
            if (blades != null) {
                blades.tick(player);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !WHEELS.isEmpty()) {
            for (Iterator<FireWheel> wheels = WHEELS.iterator(); wheels.hasNext(); ) {
                if (!wheels.next().tick()) {
                    wheels.remove();
                }
            }
        }
    }

    private void tick(ServerPlayer player) {
        if (this.fight.act() != null && (!BladesOfChaos.isReadyIn(player) || !player.isAlive())) {
            this.cancel();
            DRMessages.sendToTrackingEntityAndSelf(new BladesActionS2CPacket(player.getId(), BladesAction.of(BladesAction.Type.RESET)), player);
        }
        if (this.late != null) {
            this.comesLate(player);
        }
        BladesFight.Act act = this.fight.act(); // it may be over after this tick, but its last moments still count
        this.fight.tick();
        if (act != null) {
            switch (act.kind) {
                case CUTS -> this.cut(player, act);
                case PULL, FLY -> this.hook(player, act);
                case WHEEL -> this.strike(player, act);
                case MISS, GUEST -> {
                }
            }
        }
        this.tellCharge(player);
    }

    private void tellCharge(ServerPlayer player) {
        float charge = this.fight.charge();
        boolean full = this.fight.isCharged();
        if (charge != this.toldCharge || full != this.toldFull) {
            this.toldCharge = charge;
            this.toldFull = full;
            DRMessages.sendToTrackingEntityAndSelf(new BladesChargeS2CPacket(player.getId(), charge, full), player);
        }
    }

    /** Whoever comes into view later has to know how hot the blades are. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        BladesServer blades = event.getTarget() instanceof Player other ? PLAYERS.get(other) : null;
        if (blades != null && blades.toldCharge > 0.0F && event.getEntity() instanceof ServerPlayer viewer) {
            DRMessages.sendToPlayer(new BladesChargeS2CPacket(event.getTarget().getId(), blades.toldCharge, blades.toldFull), viewer);
        }
    }

    /** Somebody hits the player: whatever the blades had gathered is gone. Hunger, a fall or a cactus do not count. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        BladesServer blades = event.getEntity() instanceof ServerPlayer player ? PLAYERS.get(player) : null;
        Entity attacker = event.getSource().getEntity();
        if (blades != null && event.getAmount() > 0.0F && attacker != null && attacker != event.getEntity()) {
            blades.fight.loseCharge();
        }
    }

    /** On both sides, or the player's own game would raise the shield for a moment. */
    @SubscribeEvent
    public static void onRaiseShield(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && !BladesOfChaos.allows(player, event.getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        PLAYERS.remove(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        WHEELS.clear();
    }

    // ---------------------------------------------------------------- the attacks

    private void cut(ServerPlayer player, BladesFight.Act act) {
        BladesTargets.cuts(player, act, (cut, target) -> {
            long key = (long) target.getId() << 3 | cut;
            if (this.cutInto.contains(key)) {
                return;
            }
            this.cutInto.add(key);
            boolean last = cut == Timing.CUTS;
            Vec3 away = away(player, target);
            Vec3 push = last ? away.scale(0.4D).add(0.0D, 0.36D, 0.0D) : away.scale(0.05D).add(0.0D, 0.05D, 0.0D);
            if (this.hit(player, target, player.getAttributeValue(Attributes.ATTACK_DAMAGE) * (last ? DivineRelicsCommonConfig.BLADES_OF_CHAOS_LAST_CUT.get() : 1.0D), push)) {
                this.fight.cutHits(cut);
            }
        });
    }

    /** From the player to somebody, over the ground. */
    private static Vec3 away(ServerPlayer player, LivingEntity target) {
        return target.position().subtract(player.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
    }

    @Nullable
    private static LivingEntity target(ServerPlayer player, BladesFight.Act act) {
        return player.getLevel().getEntity(act.target()) instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    /** Only the end of a hook, while the player does something else already. */
    private void comesLate(ServerPlayer player) {
        LivingEntity target = target(player, this.late);
        this.late.tick();
        if (target != null && this.late.kind == BladesFight.Kind.PULL) {
            this.drag(player, this.late, target);
        }
        if (target != null) {
            this.secondCuts(player, this.late, target);
        }
        if (target == null || !this.secondIsDue || this.late.time() >= Timing.secondCuts(this.late.kind == BladesFight.Kind.FLY, this.late.far()) + secondWaits(target)) {
            this.late = null;
        }
    }

    private void hook(ServerPlayer player, BladesFight.Act act) {
        boolean fly = act.kind == BladesFight.Kind.FLY;
        LivingEntity target = target(player, act);
        if (target == null) {
            if (act.letGo() == 0 && act.time() < Timing.tooLateToLetGo(fly, act.far())) {
                this.letGo(player, act);
            }
            return;
        }
        act.face(player.position(), target.position());
        if (act.passed(Timing.hookCuts(fly, act.far()))) {
            this.pulledFrom = target.position();
            if (this.hit(player, target, DivineRelicsCommonConfig.BLADES_OF_CHAOS_HOOK_DAMAGE.get() + this.strengthOf(player), Vec3.ZERO)) {
                this.fight.hookHits();
                Whirlwind.letGo(target);
                if (!fly) {
                    target.stopRiding();
                }
            } else {
                this.letGo(player, act); // a shield, or somebody who can not be hurt: the blade does not hold on
                return;
            }
        }
        if (fly) {
            if (act.letGo() == 0 && act.time() < act.duration()) {
                player.resetFallDistance();
            }
        } else if (act.letGo() == 0) {
            this.drag(player, act, target);
        }
        this.secondCuts(player, act, target);
    }

    /** A player arrives in their own game first, and the server hears of it later. */
    private static int secondWaits(LivingEntity target) {
        return target instanceof Player ? HookedPlayer.WAITS : SECOND_WAITS;
    }

    private void secondCuts(ServerPlayer player, BladesFight.Act act, LivingEntity target) {
        boolean fly = act.kind == BladesFight.Kind.FLY;
        double second = Timing.secondCuts(fly, act.far());
        if (this.secondIsDue && act.letGo() == 0 && act.time() >= second && act.time() < second + secondWaits(target) && BladesTargets.hasArrived(player, target)) {
            this.secondIsDue = false;
            Vec3 push = fly ? away(player, target).scale(0.2D).add(0.0D, 0.1D, 0.0D) : BladesTargets.kick(player, target);
            if (!fly) {
                target.setDeltaMovement(Vec3.ZERO); // what is left of the pull would take all the force out of the kick
            }
            boolean hurts = this.hit(player, target, DivineRelicsCommonConfig.BLADES_OF_CHAOS_SECOND_BLADE_DAMAGE.get() + this.strengthOf(player), push);
            if (!fly) {
                DRMessages.sendToTrackingEntityAndSelf(new BladesActionS2CPacket(player.getId(), BladesAction.at(BladesAction.Type.SECOND, hurts ? 1 : 0)), player);
                tellPush(target);
            }
            if (hurts) {
                target.setSecondsOnFire(BURNING_SECONDS);
                this.fight.secondHits();
            }
        }
    }

    /** A player's own game hears of the push at once, as it does of Minecraft's own blows: in the next tick the ground may have taken half of it already. */
    private static void tellPush(LivingEntity target) {
        if (target instanceof ServerPlayer player && player.hurtMarked) {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.hurtMarked = false;
        }
    }

    /** The chain can not be let go of before the blade has really stuck. */
    private static BladesAction letGo(BladesFight.Act act, double tick) {
        return BladesAction.at(BladesAction.Type.LET_GO, (int) Math.max(tick, Timing.mayLetGo(act.kind == BladesFight.Kind.FLY, act.far())));
    }

    private void letGo(ServerPlayer player, BladesFight.Act act) {
        BladesAction action = letGo(act, act.time());
        this.fight.follow(action);
        DRMessages.sendToTrackingEntityAndSelf(new BladesActionS2CPacket(player.getId(), action), player);
    }

    /** Holds the target, then pulls it here. It moves by the game's own rules, so walls still stop it. A player's own game does that itself, see {@link HookedPlayer}. */
    private void drag(ServerPlayer player, BladesFight.Act act, LivingEntity target) {
        int until = Timing.dragUntil(act.far());
        if (act.time() < Timing.hookCuts(false, act.far()) || act.time() >= until && (!this.secondIsDue || act.time() >= until + secondWaits(target) || BladesTargets.hasArrived(player, target))) {
            return;
        }
        target.resetFallDistance();
        if (target instanceof Player) {
            return;
        }
        double next = act.time() + 1.0D;
        target.setDeltaMovement(next <= Timing.dragFrom(act.far()) ? new Vec3(0.0D, target.getDeltaMovement().y, 0.0D)
                : BladesTargets.dragged(BladesTargets.onTheChain(player, target, this.pulledFrom, act.far(), next).subtract(target.position())));
        target.hasImpulse = true;
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
        }
    }

    private void strike(ServerPlayer player, BladesFight.Act act) {
        if (!act.isStriking() || !act.passed(Timing.strikes(act.letGo()))) {
            return;
        }
        boolean charged = this.fight.isCharged();
        LivingEntity near = act.target() >= 0 && player.getLevel().getEntity(act.target()) instanceof LivingEntity living && living.isAlive()
                && BladesTargets.canHit(player, living) && living.distanceTo(player) < NEAR ? living : null;
        WHEELS.add(FireWheel.strike(player, act, near, charged));
        if (charged) {
            this.fight.loseCharge();
        }
    }

    // ---------------------------------------------------------------- damage

    private double power() {
        return this.fight.isCharged() ? DivineRelicsCommonConfig.BLADES_OF_CHAOS_CHARGED_FACTOR.get() : 1.0D;
    }

    /** What potions and the like add to every blow. */
    private double strengthOf(ServerPlayer player) {
        return player.getAttributeValue(Attributes.ATTACK_DAMAGE) - player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) - DivineRelicsCommonConfig.BLADES_OF_CHAOS_DAMAGE.get();
    }

    /** @return whether it really hurt */
    private boolean hit(ServerPlayer player, LivingEntity target, double damage, Vec3 push) {
        double whole = Math.max(0.0D, damage) * this.power() + EnchantmentHelper.getDamageBonus(player.getMainHandItem(), target.getMobType());
        if (!hurt(player, target, DamageSource.playerAttack(player), whole, push)) {
            return false;
        }
        EnchantmentHelper.doPostHurtEffects(target, player);
        EnchantmentHelper.doPostDamageEffects(player, target);
        player.setLastHurtMob(target);
        player.causeFoodExhaustion(0.1F);
        return true;
    }

    /** Fire hurts creatures of ice more, and every blow with it keeps the charge of the blades alive. */
    public static boolean hurt(ServerPlayer player, LivingEntity target, DamageSource source, double damage, Vec3 push) {
        double whole = BladesTargets.isIcy(target) ? damage * DivineRelicsCommonConfig.BLADES_OF_CHAOS_ICE_FACTOR.get() : damage;
        if (!BladesTargets.hurt(target, source, whole, push)) {
            return false;
        }
        BladesFight fight = of(player);
        if (fight != null) {
            fight.hurtSomebody();
        }
        return true;
    }
}
