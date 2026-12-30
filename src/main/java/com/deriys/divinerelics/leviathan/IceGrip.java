package com.deriys.divinerelics.leviathan;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.bounce.AxeBounce;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.recall.ReturnPath;
import com.deriys.divinerelics.runic.Frozen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The charged axe in a creature that it has frozen solid (LA-16 to LA-19): where it sticks, how long the ice holds, and how that ends. The server decides all of it and tells the
 * clients in one piece of data of the axe. They work out everything else for themselves, for every picture.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class IceGrip {
    /** How the ice goes. */
    public enum End {
        /** The axe is torn out of it. */
        BREAKS,
        /** The creature has died and goes to pieces with it. */
        SHATTERS,
        /** Nobody has called the axe: it falls off by itself. */
        MELTS
    }

    /** So many ticks after the call the ice breaks: the axe only just comes loose then. */
    public static final int BREAKS_AFTER = 2;
    /** What is left at least of whom the charged axe hits: half a heart. */
    private static final float SPARED = 1.0F;
    /** How cold the creature still is when it is free, in ticks. */
    private static final int STILL_COLD = 70;
    /** Clients that see the axe for the first time and hear of the ice later than this, in ticks, join in the middle of it. */
    private static final int LATE = 5;
    /** Whoever hears later than this, in ticks, of legs that were frozen does not get to see it any more. */
    private static final int NEWS = 25;
    /** How the axe is turned when it rests in somebody, see {@link AxeBounce#EDGE_FIRST}. */
    private static final double RESTS = 131.0D;
    /** Degrees per tick in the air. */
    private static final double SPIN = 75.0D;
    /** Whom the ice holds, on the server. */
    private static final Map<LivingEntity, IceGrip> HELD = new IdentityHashMap<>();
    /** The same on the client. In a singleplayer world there are both. */
    private static final Map<LivingEntity, IceGrip> SEEN = new IdentityHashMap<>();

    private final ThrownLeviathanAxe axe;
    private final EntityDataAccessor<CompoundTag> synced;
    @Nullable
    private LivingEntity victim;
    @Nullable
    private End end;
    /** Ticks since the hit. On a client it may begin a little below 0, while the axe is still on its way there. */
    private double age;
    /** Ticks since the call, or -1. */
    private int sinceCall = -1;
    /** Where the edge of the axe has hit, seen from between the creature's feet. */
    private Vec3 wound = Vec3.ZERO;
    private Vec3 movement = Vec3.ZERO;
    private float yaw;
    private boolean flew;
    /** How wide and how large the creature is. That still counts for its ice when it is gone itself. */
    private double wide = 0.6D;
    private double size = 1.0D;
    @Nullable
    private IceDrift drift;

    IceGrip(ThrownLeviathanAxe axe, EntityDataAccessor<CompoundTag> synced) {
        this.axe = axe;
        this.synced = synced;
    }

    // ---------------------------------------------------------------- whom it freezes

    /** Whether the axe would freeze this one if it hit them now. Who is large and heavy is not, and players only at their legs. */
    static boolean canFreeze(LivingEntity victim) {
        return victim.isAlive() && !(victim instanceof Player) && !(victim instanceof ArmorStand) && !BladesTargets.isHeavy(victim) && !victim.hasEffect(DREffects.BIFROST_PROTECTION.get())
                && victim.getType() != EntityType.ENDERMAN; // they vanish before anything thrown can hit them
    }

    /** The charged axe always leaves half a heart, or nobody weak could ever be frozen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof ThrownLeviathanAxe axe && axe.isCharged() && !axe.isReturning() && canFreeze(event.getEntity())) {
            event.setAmount(Math.min(event.getAmount(), Math.max(0.0F, event.getEntity().getHealth() - SPARED)));
        }
    }

    // ---------------------------------------------------------------- the server

    /** From now on the creature is in the ice, and the axe in the creature. @param movement how the axe flew */
    void begin(LivingEntity victim, Vec3 hit, Vec3 movement) {
        IceGrip before = HELD.get(victim);
        if (before != null) {
            before.fallOff();
        }
        this.victim = victim;
        this.end = null;
        this.age = 0.0D;
        this.sinceCall = -1;
        this.wound = hit.subtract(victim.position());
        this.movement = movement;
        this.yaw = (float) (Mth.atan2(movement.x, movement.z) * Mth.RAD_TO_DEG);
        this.flew = !victim.isOnGround();
        this.measure(victim);
        this.drift = new IceDrift(victim, Stance.ahead(this.yaw));
        victim.stopRiding();
        victim.ejectPassengers();
        victim.clearFire();
        if (victim instanceof Mob mob) { // whatever it is doing, for example shooting a beam, would go on otherwise
            mob.goalSelector.getRunningGoals().toList().forEach(WrappedGoal::stop);
        }
        victim.stopUsingItem();
        if (victim instanceof Creeper creeper) {
            CreeperFuse.putOut(creeper);
        }
        victim.setSharedFlagOnFire(false); // usually its next tick would tell the players
        HELD.put(victim, this);
        Frozen.encase(victim, longest() + BREAKS_AFTER);
        CompoundTag tag = new CompoundTag();
        tag.putInt("Who", victim.getId());
        ReturnPath.put(tag, "Wound", this.wound);
        ReturnPath.put(tag, "Movement", movement);
        tag.putBoolean("Flew", this.flew);
        tag.putInt("Lasts", longest());
        tag.putLong("Since", this.axe.level.getGameTime());
        this.axe.getEntityData().set(this.synced, tag);
        this.moveAxe();
    }

    private void measure(LivingEntity creature) {
        this.wide = creature.getBbWidth();
        this.size = size(creature);
    }

    private static int longest() {
        return DivineRelicsCommonConfig.CHARGED_LEVIATHAN_ICE_TIME.get();
    }

    /** Its owner calls it back. */
    void onCalled() {
        if (this.isHolding() && this.sinceCall < 0) {
            this.sinceCall = 0;
            this.axe.spareOnTheWayBack(this.victim); // what the ice does to them is all they get
        }
    }

    /** The player whose legs it has just frozen, for the clients: the number of the entity, or -1. */
    public int whoseLegs() {
        CompoundTag tag = this.axe.getEntityData().get(this.synced);
        return tag.contains("Legs") && this.axe.level.getGameTime() - tag.getLong("Since") < NEWS ? tag.getInt("Legs") : -1;
    }

    /** For how long, in ticks. */
    public int legsFrozenFor() {
        return this.axe.getEntityData().get(this.synced).getInt("Ticks");
    }

    /** Every tick of the axe, on both sides. @return whether it sticks in somebody */
    boolean tick() {
        if (this.axe.level.isClientSide) {
            this.follow();
        } else if (this.isHolding()) {
            this.watch();
        }
        return this.isHolding();
    }

    /** The axe bounces off another player, but their legs freeze to the ground. The clients hear of that with the axe. @return whether they do */
    boolean freezeLegs(Player player) {
        int ticks = IcedLegs.freeze(player);
        if (ticks > 0) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Legs", player.getId());
            tag.putInt("Ticks", ticks);
            tag.putLong("Since", this.axe.level.getGameTime());
            this.axe.getEntityData().set(this.synced, tag);
        }
        return ticks > 0;
    }

    private void watch() {
        this.age++;
        if (this.victim.isDeadOrDying()) {
            this.shatter();
            this.axe.dropOut();
        } else if (this.victim.isRemoved() || this.victim.level != this.axe.level) {
            this.fallOff();
        } else if (this.sinceCall >= 0) {
            if (++this.sinceCall >= BREAKS_AFTER) {
                this.breakOpen();
            }
        } else if (this.age >= longest() || !this.axe.canReachOwner()) {
            this.fallOff();
        } else {
            this.moveAxe();
        }
    }

    /** The axe sticks in the creature and moves with it. */
    private void moveAxe() {
        this.axe.stickIn(this.pose(this.stance(this.victim.position(), this.age, 0.0D), this.age));
    }

    private void breakOpen() {
        LivingEntity freed = this.victim;
        this.release();
        freed.invulnerableTime = 0;
        this.axe.strike(freed, freed, DivineRelicsCommonConfig.CHARGED_LEVIATHAN_ICE_BREAK_DAMAGE.get());
        if (freed.isDeadOrDying()) {
            this.victim = freed;
            this.shatter();
            return;
        }
        this.finish(End.BREAKS);
        // The axe takes them along a little.
        freed.setDeltaMovement(Stance.ahead(this.yaw).scale(-0.12D).add(0.0D, 0.2D, 0.0D));
        freed.hurtMarked = true;
    }

    /** Who dies in the ice does not fall over: they are gone at once, in as many pieces as the ice. What they leave behind already lies there. */
    private void shatter() {
        LivingEntity dead = this.victim;
        this.release();
        this.finish(End.SHATTERS);
        if (!dead.isRemoved()) {
            dead.remove(Entity.RemovalReason.KILLED);
        }
    }

    /** The ice falls off by itself, and the axe with it. */
    private void fallOff() {
        this.letGo();
        this.axe.dropOut();
    }

    /** The axe leaves the world, or is put away with this part of it: the creature is free. Nothing may look at the world here, that would load it again. */
    void letGo() {
        if (this.isHolding()) {
            this.release();
            this.finish(End.MELTS);
        }
    }

    private void release() {
        if (this.victim != null) {
            HELD.remove(this.victim, this);
            Frozen.release(this.victim);
            Frozen.slow(this.victim, STILL_COLD);
        }
        this.victim = null;
        this.drift = null;
    }

    private void finish(End how) {
        this.end = how;
        CompoundTag tag = this.axe.getEntityData().get(this.synced).copy();
        tag.putString("End", how.name());
        this.axe.getEntityData().set(this.synced, tag);
    }

    /** Somebody in the ice does nothing by themselves any more: no thought, no step, no look. Only the ice slides, falls and floats. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity frozen = event.getEntity();
        Map<LivingEntity, IceGrip> all = frozen.level.isClientSide ? SEEN : HELD;
        IceGrip grip = all.isEmpty() ? null : all.get(frozen);
        if (grip == null || frozen.isDeadOrDying()) {
            return;
        }
        if (!frozen.level.isClientSide) {
            event.setCanceled(true);
            grip.drift.tick();
            if (frozen instanceof Creeper creeper) {
                CreeperFuse.putOut(creeper); // somebody may light it in the ice
            }
        } else if (grip.age >= 0.0D) {
            event.setCanceled(true); // no smoke and no sparks come out of the ice either
            grip.drift.follow();
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        HELD.clear();
    }

    /** Whoever leaves a world leaves everybody in the ice behind, or all of it would stay in the memory. */
    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            SEEN.clear();
        }
    }

    // ---------------------------------------------------------------- the clients

    void onSyncedDataChanged() {
        CompoundTag tag = this.axe.getEntityData().get(this.synced);
        if (this.axe.level.isClientSide && tag.contains("End") && this.end == null) {
            this.end = End.valueOf(tag.getString("End"));
            this.forget();
        }
    }

    /** On a client the creature moves by itself again. */
    void forget() {
        if (this.victim != null) {
            SEEN.remove(this.victim, this);
        }
    }

    /** A client follows what the server has said. */
    private void follow() {
        CompoundTag tag = this.axe.getEntityData().get(this.synced);
        if (this.isHolding() && this.victim.isRemoved()) { // out of sight, while the axe is not: when it comes back it is another one
            this.forget();
            this.victim = null;
        }
        if (this.victim == null) {
            if (this.end == null && tag.contains("Who") && this.axe.level.getEntity(tag.getInt("Who")) instanceof LivingEntity found) {
                this.join(found, tag);
            }
        } else if (this.end == null) {
            this.age++;
            if (this.axe.isReturning()) {
                this.sinceCall++;
            }
        }
        if (this.isHolding() && this.axe.returnFlight().path() == null) {
            this.moveAxe();
        }
    }

    private void join(LivingEntity found, CompoundTag tag) {
        this.victim = found;
        SEEN.put(found, this);
        this.wound = ReturnPath.get(tag, "Wound");
        this.movement = ReturnPath.get(tag, "Movement");
        this.yaw = (float) (Mth.atan2(this.movement.x, this.movement.z) * Mth.RAD_TO_DEG);
        this.flew = tag.getBoolean("Flew");
        this.measure(found);
        this.drift = new IceDrift(found, Stance.ahead(this.yaw));
        int elapsed = (int) (this.axe.level.getGameTime() - tag.getLong("Since"));
        if (elapsed > LATE && (this.axe.tickCount <= 1 || elapsed > NEWS)) {
            this.age = elapsed;
        } else {
            // Usually the news is faster than the axe on this screen. It first flies the rest of the way.
            Vec3 left = found.position().add(this.wound).subtract(this.axe.position());
            this.age = -Mth.clamp(left.dot(this.movement) / Math.max(1.0E-6D, this.movement.lengthSqr()), 0.0D, LATE);
        }
    }

    /** A client knows better where the skin is: the hit box of the server is only a box. */
    public void hitsAt(Vec3 wound) {
        this.wound = wound;
    }

    // ---------------------------------------------------------------- what both sides know

    public boolean isHolding() {
        return this.victim != null && this.end == null;
    }

    /** Whom the axe has frozen, or {@code null}. On a client also after the ice has gone. */
    @Nullable
    public LivingEntity victim() {
        return this.victim;
    }

    @Nullable
    public End end() {
        return this.end;
    }

    /** Ticks since the hit, below 0 while the axe is still on its way there. */
    public double age(float partialTick) {
        return this.end == null ? this.age - 1.0D + partialTick : this.age;
    }

    /** Ticks since the call, or -1 while nobody has called the axe. */
    public double sinceCall(float partialTick) {
        return this.sinceCall < 0 ? -1.0D : Math.min(BREAKS_AFTER, this.sinceCall + partialTick);
    }

    public Vec3 wound() {
        return this.wound;
    }

    /** Where the blow went. */
    public Vec3 movement() {
        return this.movement;
    }

    /** How long the ice holds if nobody calls the axe, in ticks. The clients hear that from the server. */
    public int lasts() {
        return this.axe.getEntityData().get(this.synced).getInt("Lasts");
    }

    /** Whether the creature was in the air when it was hit. */
    public boolean flew() {
        return this.flew;
    }

    /** How the creature stands so long after the hit. */
    public Stance stance(Vec3 feet, double age, double sinceCall) {
        double most = this.flew ? 9.0D : 8.0D / Math.max(0.8D, this.wide * 1.25D);
        double lean = most * (1.0D - Math.exp(-Math.max(0.0D, age) / 2.2D)) - 1.2D * Curves.smooth(Math.max(0.0D, sinceCall) / BREAKS_AFTER);
        return Stance.leaning(feet, this.yaw, lean, this.flew ? 0.0D : this.wide * 0.35D);
    }

    /** How the axe sticks in somebody who stands like this: its edge goes in, the handle swings on a little and quivers. Before that it flies there, edge first. */
    public WeaponPose pose(Stance stance, double age) {
        Vec3 edge = stance.at(this.wound);
        if (age < 0.0D) {
            return AxeBounce.withEdgeAt(edge.add(this.movement.scale(age)), this.yaw, (float) (AxeBounce.EDGE_FIRST - SPIN * age));
        }
        double angle = RESTS + (AxeBounce.EDGE_FIRST - RESTS) * Math.exp(-age / 1.1D) - 9.0D * Math.exp(-age / 3.4D) * Math.sin(age * Mth.TWO_PI / 4.4D);
        Vec3 deeper = Stance.ahead(this.yaw).scale(0.9D).add(0.0D, -0.30D, 0.0D).scale((0.27D + 0.08D * this.size) * Curves.smooth(age / 0.7D));
        return AxeBounce.withEdgeAt(edge.add(deeper), this.yaw, (float) (angle - 0.8D * stance.lean()));
    }

    /** How large somebody is, compared with a zombie: from half to one and a half times. */
    public static double size(LivingEntity somebody) {
        return Mth.clamp((somebody.getBbWidth() + somebody.getBbHeight()) / 2.5D, 0.5D, 1.5D);
    }
}
