package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Feet;
import com.deriys.divinerelics.blades.FireWheel;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Motions;
import com.deriys.divinerelics.blades.Timing;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.items.BladesOfChaos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What one player with the Blades of Chaos looks like: the pose of the body, arms, chains and blades for everybody else, and the hands and blades in front of their own
 * eyes. Places are seen from the feet of the player as if they looked along +z, with the right hand as the main one; {@link #side} turns that around for left-handers.
 */
@OnlyIn(Dist.CLIENT)
final class BladesView {
    /** How long one movement needs to go over into another one. */
    private static final double FADE = 3.5D;
    private static final double BURNS = 4.6D;
    private static final double BURNS_IN_OWN_VIEW = 3.9D;
    private static final int REMEMBERED = 6;
    private static final int SERVER_IS_BEHIND = 4;
    /** For so many ticks after the second cut the target is moved here. By then it has landed on the server as well. */
    private static final int KICK_LASTS = 10;
    private static final int FLAMES = 6;
    private static final double PIXEL = Motion.PIXEL;
    /** How high Minecraft puts the feet of a model above the ground, in pixels from the neck. */
    private static final double GROUND = 24.016D;
    /** How large one's own arms are, compared with those of others. */
    private static final double OWN_ARM = 0.74D;

    final BladesFight fight = new BladesFight(false);
    private Motion motion = Motions.calm();
    @Nullable
    private BladesFight.Act act;
    private double time;
    private double oldTime;
    private Motion fadesFrom = this.motion;
    private double fadeTime;
    private boolean fadeGoesOn;
    private int fadeAge = 100;
    /** How much the attack decides about the pose, and not the usual walking. The arms always hold the blades. */
    private float share;
    private float oldShare;
    /** How far the legs walk by themselves again, although the blades are still on their way back. */
    private float walks;
    private float oldWalks;
    private final Feet feet = new Feet();
    private final Feet oldFeet = new Feet();
    private final Feet shownFeet = new Feet();
    private float glow;
    private float oldGlow;
    private double flow;
    private double oldFlow;
    private int age;
    /** For how long the blades have been in the hands. */
    private int held;
    /** How far the second blade is on its way to the back, to make room for the raised Guardian Shield: 1 when it is there. */
    private float away;
    private float oldAway;
    private int lastBlow = -100;
    private boolean wasCharged;
    /** Where the target was when the chain began to pull it. */
    @Nullable
    private Vec3 pulledFrom;
    /** The push of the second cut, as soon as it has landed. */
    @Nullable
    private Vec3 kick;
    private int kickedFor;
    private float lastCharge;
    private final List<Deque<BurningPath.Mark>> marks = List.of(new ArrayDeque<>(), new ArrayDeque<>());
    private final Set<Long> cutInto = new HashSet<>();

    // ---------------------------------------------------------------- once per tick

    /** Before the player moves: the attack goes on. */
    void hear(Player player, BladesAction action) {
        this.fight.follow(action);
        this.begins(player, action);
    }

    /** Sounds and signs of something that has just begun. */
    void begins(Player player, BladesAction action) {
        switch (action.type()) {
            case CUTS, WHEEL -> {
                this.cutInto.clear();
                this.lastBlow = this.age;
            }
            case CUT, PULL, FLY, MISS, STRIKE -> this.lastBlow = this.age;
            default -> {
            }
        }
    }

    /** @return whether there is anything to draw */
    boolean tick(Player player) {
        this.age++;
        this.held = BladesOfChaos.isHeldBy(player) ? this.held + 1 : 0;
        this.oldAway = this.away;
        this.away = Mth.clamp(this.away + (BladesOfChaos.isHeldBy(player) && !BladesOfChaos.isReadyIn(player) ? 0.5F : -0.3F), 0.0F, 1.0F);
        this.follow();
        this.oldShare = this.share;
        boolean attacks = this.act != null && this.act.duration() - this.act.time() > 4.0D;
        this.share = Mth.clamp(this.share + (attacks ? 0.34F : -0.3F), 0.0F, 1.0F);
        this.oldWalks = this.walks;
        this.walks = Mth.clamp(this.walks + (this.act != null && this.act.isFree() ? 0.25F : this.act != null ? -0.34F : 0.0F), 0.0F, 1.0F);
        this.oldGlow = this.glow;
        float charge = this.fight.charge();
        this.glow += (charge - this.glow) * (charge < this.glow ? 0.4F : 0.3F);
        if (Math.abs(charge - this.glow) < 0.004F) {
            this.glow = charge;
        }
        this.oldFlow = this.flow;
        this.flow += (2.2D + 2.4D * this.heat(this.time, 1.0F)) / 20.0D;
        LivingEntity target = this.target(player);
        if (this.act != null) {
            if (this.act.isHook() && target != null) {
                this.act.face(player.position(), target.position());
            }
            player.yBodyRot = Mth.rotLerp(0.6F, player.yBodyRot, this.yaw(player));
        }
        this.step(player);
        if (this.act != null) {
            this.strike(player, this.act, target);
        }
        this.burn(player);
        if (this.fight.isCharged() && !this.wasCharged) {
            this.sound(player, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.45F, 1.5F);
        } else if (charge == 0.0F && this.lastCharge > 0.15F && (this.act == null || this.act.kind != BladesFight.Kind.WHEEL)) {
            this.sound(player, SoundEvents.FIRE_EXTINGUISH, 0.35F, 1.2F); // somebody has hit the player: all of it is gone
        }
        this.wasCharged = this.fight.isCharged();
        this.lastCharge = charge;
        return BladesOfChaos.isHeldBy(player) || this.act != null || this.fight.charge() > 0.0F;
    }

    /**
     * How far the hands still have to come up after the player has taken the blades: from 1 to 0. The game has a number for this as well, but it begins anew with every
     * click of the right button.
     */
    double comingUp(float partialTick) {
        return 1.0D - Curves.smooth((this.held + partialTick) / 7.0D);
    }

    /**
     * Before the target of a hook moves in this tick. The game shows others a few ticks late, so the second blade would cut while the target is still on its way.
     * Instead it is pulled and kicked away right here, in the same way as on the server, and goes back to what the server says a moment later.
     */
    void drag(Player player) {
        BladesFight.Act act = this.fight.act();
        LivingEntity target = act != null && act.kind == BladesFight.Kind.PULL && player.level.getEntity(act.target()) instanceof LivingEntity living ? living : null;
        if (target == null || act.letGo() > 0 || !target.isAlive() && this.kick == null || target instanceof LocalPlayer) {
            this.pulledFrom = null;
            this.kick = null;
            return;
        }
        int from = Timing.dragFrom(act.far());
        int until = Timing.dragUntil(act.far());
        double next = act.time() + 1.0D;
        if (this.kick == null && this.pulledFrom != null && act.time() >= Timing.secondCuts(false, act.far()) && BladesTargets.hasArrived(player, target)) {
            this.kick = BladesTargets.kick(player, target).scale(BladesTargets.gives(target));
            this.pulledFrom = target.position();
            this.kickedFor = 0;
        }
        if (this.kick != null) {
            if (this.pulledFrom != null && this.kickedFor < KICK_LASTS) {
                this.kickedFor++;
                this.move(target, this.pulledFrom.add(BladesTargets.flown(this.kick, this.kickedFor)));
            }
            return;
        }
        if (next < from || next > until + SERVER_IS_BEHIND) {
            return;
        }
        if (this.pulledFrom == null) {
            if (next > from + 2.0D) {
                return; // it did not hold on, or a wall is in the way
            }
            this.pulledFrom = target.position();
        }
        this.move(target, this.pulledFrom.lerp(BladesTargets.pulledTo(player.position(), target.position(), target), Motions.dragged(next, from, until)).add(0.0D, Motions.hop(next, from, until), 0.0D));
    }

    /** From here on only the server knows where the target is, if something is in its way. */
    private void move(LivingEntity target, Vec3 there) {
        if (target.level.noCollision(target, target.getBoundingBox().move(there.subtract(target.position())).deflate(0.05D))) {
            target.lerpTo(there.x, there.y, there.z, target.getYRot(), target.getXRot(), 1, false);
        } else {
            this.pulledFrom = null;
        }
    }

    /** Finds the movement that belongs to what the blades are doing now. */
    private void follow() {
        BladesFight.Act now = this.fight.act();
        Motion next = now == null ? Motions.calm() : now.motion();
        this.oldTime = this.time;
        if (next != this.motion || now != this.act) {
            this.fadeGoesOn = now != null && now == this.act;
            this.fadesFrom = this.motion;
            this.fadeTime = this.time;
            this.fadeAge = 0;
            this.motion = next;
            if (!this.fadeGoesOn) {
                this.oldTime = now == null ? 0.0D : now.before();
            }
            this.act = now;
        } else {
            this.fadeAge++;
        }
        if (now != null) {
            this.time = now.time();
        } else {
            this.time = this.oldTime + 1.0D;
            if (this.time > this.motion.duration()) {
                this.oldTime = 0.0D;
                this.time = 1.0D;
            }
        }
    }

    /** Where the attack goes, as a yaw. */
    private float yaw(Player player) {
        return this.act != null && this.act.place() != null && !this.act.isFree() ? this.act.yaw() : player.getYRot();
    }

    @Nullable
    private LivingEntity target(Player player) {
        return this.act != null && this.act.target() >= 0 && player.level.getEntity(this.act.target()) instanceof LivingEntity living ? living : null;
    }

    /** The feet stand on the ground and take steps when the body has moved on. */
    private void step(Player player) {
        this.oldFeet.copy(this.feet);
        if (this.act == null || !player.isOnGround() && this.act.kind != BladesFight.Kind.FLY) {
            this.feet.stand(player.getX(), player.getZ(), -player.yBodyRot);
            return;
        }
        if (this.act.time() <= 1.0D) {
            this.feet.stand(player.xo, player.zo, -player.yBodyRotO);
        }
        for (int i = 1; i <= Curves.STEPS; i++) {
            double part = (double) i / Curves.STEPS;
            double yaw = -Mth.rotLerp((float) part, player.yBodyRotO, player.yBodyRot);
            double tick = Mth.lerp(part, this.oldTime, this.time);
            Vec3 ahead = Turn.direction(yaw, 0.0D).scale(this.leaning(tick));
            this.feet.follow(Mth.lerp(part, player.xo, player.getX()) + ahead.x, Mth.lerp(part, player.zo, player.getZ()) + ahead.z, yaw, this.motion.stance(tick), Curves.STEP);
        }
    }

    /** How far the body leans out ahead of where the player stands. In the five cuts and the flight the player really goes there. */
    private double leaning(double tick) {
        if (this.act == null || this.act.kind == BladesFight.Kind.CUTS || this.act.kind == BladesFight.Kind.FLY) {
            return 0.0D;
        }
        return this.motion.ahead(tick) * (1.0D - Curves.smooth((tick - this.motion.duration() + 16.0D) / 12.0D));
    }

    // ---------------------------------------------------------------- blows

    private void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level.playLocalSound(player.getX(), player.getY() + 1.0D, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch * (0.95F + 0.1F * BladesFire.random().nextFloat()), false);
    }

    private void strike(Player player, BladesFight.Act act, @Nullable LivingEntity target) {
        switch (act.kind) {
            case CUTS -> this.cut(player, act);
            case PULL, FLY, MISS -> this.hook(player, act, target);
            case WHEEL -> {
                if (act.letGo() == 0 ? act.time() > 2.0D && (int) act.time() % 6 == 3 : act.isStriking() && act.passed(Timing.strikes(act.letGo()) - 2.0D)) {
                    this.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, act.letGo() == 0 ? 0.55F + 0.008F * (float) act.time() : 0.6F);
                    this.sound(player, SoundEvents.FIRECHARGE_USE, 0.22F, 0.8F);
                }
            }
        }
    }

    private void cut(Player player, BladesFight.Act act) {
        for (int cut = 1; cut <= act.cut(); cut++) {
            boolean last = cut == Timing.CUTS;
            if (act.passed(Timing.cutMiddle(cut) - 1.0D)) {
                this.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, last ? 1.0F : 0.7F, last ? 0.65F : 0.85F + 0.07F * cut);
                this.sound(player, SoundEvents.FIRECHARGE_USE, last ? 0.35F : 0.18F, last ? 0.9F : 1.3F);
            }
        }
        BladesTargets.cuts(player, act, (cut, target) -> {
            if (!this.cutInto.add((long) target.getId() << 3 | cut)) {
                return;
            }
            this.fight.cutHits(cut);
            this.lastBlow = this.age;
            boolean last = cut == Timing.CUTS;
            Vec3 middle = target.position().add(0.0D, target.getBbHeight() * 0.58D, 0.0D);
            Vec3 way = player.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
            Vec3 place = middle.add(way.scale(target.getBbWidth() * 0.5D));
            double aside = last ? 0.0D : cut == 1 || cut == 3 ? 1.0D : -1.0D; // the first and the third one go to the left
            BladesFire.sparks(place, this.turned(player, new Vec3(this.side(player, aside), cut == 3 || cut == 4 ? 0.6D : -0.2D, 0.5D), player.getYRot()).scale(0.9D), last ? 16 : 10);
            if (last) {
                BladesFire.burst(place.lerp(middle, 0.5D), 0.65D);
            }
        });
    }

    private void hook(Player player, BladesFight.Act act, @Nullable LivingEntity target) {
        boolean fly = act.kind == BladesFight.Kind.FLY;
        if (act.passed(5.0D)) {
            this.sound(player, SoundEvents.TRIDENT_THROW, 0.7F, 0.8F);
            this.sound(player, SoundEvents.CHAIN_PLACE, 0.9F, 0.8F);
        }
        if (act.passed(act.kind == BladesFight.Kind.MISS ? 14.0D : Math.max(Timing.mayLetGo(fly, act.far()) + 1.0D, act.letGo()))) {
            this.sound(player, SoundEvents.CHAIN_HIT, 0.9F, 0.7F);
            this.sound(player, SoundEvents.CHAIN_BREAK, 0.6F, 0.75F);
        }
        if (target == null) {
            return;
        }
        Vec3 place = this.hookedAt(player, target);
        Vec3 back = player.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        if (act.passed(Timing.hookCuts(fly, act.far()))) {
            BladesFire.sparks(place, back.scale(0.3D).add(0.0D, 0.1D, 0.0D), 14);
            this.sound(player, SoundEvents.TRIDENT_HIT, 0.8F, 0.9F);
            this.lastBlow = this.age;
        }
        if (act.letGo() == 0 && act.passed(Timing.secondCuts(fly, act.far())) && target.isAlive() && BladesTargets.hasArrived(player, target)) {
            BladesFire.sparks(place, this.turned(player, new Vec3(this.side(player, fly ? -0.8D : -1.0D), 0.1D, fly ? 0.5D : 0.35D), act.yaw()), 16);
            BladesFire.burst(place, fly ? 1.05D : 0.8D);
            this.sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.7F);
            this.fight.secondHits();
            this.lastBlow = this.age;
        }
    }

    // ---------------------------------------------------------------- blades that burn

    /** Remembers where the blades were, for the fire behind them, and lets them drop sparks. */
    private void burn(Player player) {
        RandomSource random = BladesFire.random();
        double now = BladesFire.now();
        for (int i = 0; i < 2; i++) {
            Deque<BurningPath.Mark> path = this.marks.get(i);
            while (!path.isEmpty() && path.getFirst().when() < now - REMEMBERED) {
                path.removeFirst();
            }
            if (this.act == null || this.time == this.oldTime) {
                continue;
            }
            boolean right = i == 0;
            Vec3 lastGrip = null;
            for (int step = 0; step <= Curves.STEPS; step++) {
                double part = (double) step / Curves.STEPS;
                double tick = Mth.lerp(part, this.oldTime, this.time);
                float yaw = Mth.rotLerp((float) part, player.yBodyRotO, player.yBodyRot);
                Vec3 place = new Vec3(Mth.lerp(part, player.xo, player.getX()), Mth.lerp(part, player.yo, player.getY()), Mth.lerp(part, player.zo, player.getZ()));
                Motion.Hand hand = this.hand(right, tick, this.body(tick, this.feet).shoulder(right), this.stick(player, place, yaw, 1.0F), 1.0F);
                double heat = this.heat(tick, 1.0F);
                Vec3 grip = this.turned(player, this.mirrored(player, hand.grip), yaw).add(place);
                Vec3 blade = this.turned(player, this.mirrored(player, hand.blade), yaw);
                Vec3 edge = this.turned(player, this.mirrored(player, hand.edge), yaw);
                if (step > 0) { // the first one is the last one of the tick before
                    double power = BurningPath.power(hand.speed, 0.36D, 0.95D, hand.cutting, heat);
                    path.addLast(BurningPath.Mark.of(now + part, grip, blade, edge, power, heat));
                    if (random.nextDouble() < Curves.smooth((hand.speed - 0.5D) / 1.6D) * hand.cutting * (0.3D + 0.35D * heat) * BladesFire.amount()) {
                        Vec3 drift = lastGrip == null ? Vec3.ZERO : grip.subtract(lastGrip).scale(0.9D);
                        BladesFire.spark(now + part, grip.add(blade.scale(0.25D + 0.72D * random.nextDouble())).add(edge.scale(0.12D * random.nextDouble())),
                                drift.add(BladesFire.both() * 0.03D, 0.02D + 0.03D * random.nextDouble(), BladesFire.both() * 0.03D), 6.0D + 10.0D * random.nextDouble(), -0.004D, 0.035D + 0.03D * random.nextDouble());
                    }
                }
                lastGrip = grip;
            }
        }
        if (this.fight.isCharged() && this.age % 2 == 0 && BladesOfChaos.isHeldBy(player)) {
            for (boolean right : new boolean[]{true, false}) {
                Motion.Hand hand = this.hand(right, this.time, this.body(this.time, this.feet).shoulder(right), this.stick(player, player.position(), player.yBodyRot, 1.0F), 1.0F);
                Vec3 place = hand.grip.add(hand.blade.scale(0.3D + 0.65D * random.nextDouble())).add(hand.edge.scale(0.12D));
                BladesFire.spark(now, this.turned(player, this.mirrored(player, place), player.yBodyRot).add(player.position()), new Vec3(BladesFire.both() * 0.015D, 0.03D + 0.03D * random.nextDouble(), BladesFire.both() * 0.015D),
                        9.0D + 8.0D * random.nextDouble(), -0.004D, 0.035D + 0.03D * random.nextDouble());
            }
        }
    }

    // ---------------------------------------------------------------- the pose

    private double side(Player player, double x) {
        return player.getMainArm() == HumanoidArm.LEFT ? -x : x;
    }

    private Vec3 mirrored(Player player, Vec3 v) {
        return player.getMainArm() == HumanoidArm.LEFT ? new Vec3(-v.x, v.y, v.z) : v;
    }

    /** From the player's point of view into the world. */
    private Vec3 turned(Player player, Vec3 v, float yaw) {
        return Turn.y(-yaw).apply(v);
    }

    private double tick(float partialTick) {
        return Mth.lerp(partialTick, this.oldTime, this.time);
    }

    /** How much of the new movement there is already. */
    private double fade(float partialTick) {
        return Curves.smooth((this.fadeAge + partialTick) / FADE);
    }

    private double fadeTick(double tick) {
        return this.fadeGoesOn ? tick : this.fadeTime;
    }

    private double heat(double tick, float partialTick) {
        return Math.max(Mth.lerp(partialTick, this.oldGlow, this.glow), this.act == null ? 0.0D : this.motion.heat(tick));
    }

    private Motion.Body body(double tick, Feet standing) {
        double sink = standing.sink();
        return this.motion.body(tick, this.motion.dropAt(tick, sink), this.leaning(tick));
    }

    private Motion.Hand hand(boolean right, double tick, Vec3 shoulder, @Nullable Vec3 stick, float partialTick) {
        double fade = this.fade(partialTick);
        double floor = 0.0D;
        if (fade >= 1.0D) {
            return this.motion.hand(right, tick, shoulder, stick, floor);
        }
        return this.motion.hand(right, tick, shoulder, stick, floor, this.fadesFrom.hand(right, this.fadeTick(tick), shoulder, stick, floor), fade);
    }

    /** Where the hook sticks in somebody: in the upper half of the body, on the side of the player. */
    private Vec3 hookedAt(Player player, LivingEntity target) {
        return this.hookedAt(player.position(), target, 1.0F);
    }

    private Vec3 hookedAt(Vec3 player, LivingEntity target, float partialTick) {
        Vec3 place = target.getPosition(partialTick);
        Vec3 back = player.subtract(place).multiply(1.0D, 0.0D, 1.0D);
        return place.add(0.0D, target.getBbHeight() * 0.6D, 0.0D).add(back.lengthSqr() < 0.01D ? Vec3.ZERO : back.normalize().scale(target.getBbWidth() * 0.35D));
    }

    /** The place in the world in which the right blade is stuck or wants to go, seen from the player. */
    @Nullable
    private Vec3 stick(Player player, Vec3 place, float yaw, float partialTick) {
        if (this.act == null) {
            return null;
        }
        Vec3 there = null;
        LivingEntity target = this.target(player);
        if (this.act.isHook()) {
            there = target == null ? null : this.hookedAt(place, target, partialTick);
        } else if (this.act.isStriking() && this.act.place() != null) {
            there = this.act.place().add(Vec3.directionFromRotation(0.0F, this.act.yaw()).scale(FireWheel.AHEAD)).add(0.0D, 0.12D, 0.0D);
        }
        return there == null ? null : this.mirrored(player, Turn.y(yaw).apply(there.subtract(place)));
    }

    private FireColors.Glow glow(double tick, float partialTick) {
        double seconds = (this.age + partialTick) / 20.0D;
        double since = this.age + partialTick - this.lastBlow;
        double wave;
        double height;
        if (since < 16.0D) {
            wave = since * 2.3D;
            height = Mth.clamp((16.0D - since) / 6.0D, 0.0D, 1.0D);
        } else { // now and then by itself, never in an even rhythm
            int round = this.age / 58;
            since = this.age + partialTick - round * 58 - 24.0D * FireColors.noise(round * 1.7D, 3.0D);
            wave = since > 0.0D && since < 30.0D ? since * 1.15D : -9.0D;
            height = since > 0.0D ? 0.62D * Mth.clamp((30.0D - since) / 9.0D, 0.0D, 1.0D) : 0.0D;
        }
        return new FireColors.Glow(this.heat(tick, partialTick), seconds, Mth.lerp(partialTick, this.oldFlow, this.flow), wave, height);
    }

    // ---------------------------------------------------------------- seen by others

    /** What {@link #pose} finds out about the shoulders, for {@link #drawBlades}. */
    private Vec3 rightShoulder = Vec3.ZERO;
    private Vec3 leftShoulder = Vec3.ZERO;
    private Vec3 neck = Vec3.ZERO;
    private Turn chest = Turn.NONE;

    private static Turn turn(ModelPart part) {
        return Turn.z(part.zRot * Mth.RAD_TO_DEG).times(Turn.y(part.yRot * Mth.RAD_TO_DEG)).times(Turn.x(part.xRot * Mth.RAD_TO_DEG)).mirrored(); // the model stands on its head
    }

    private static Vec3 place(ModelPart part) {
        return new Vec3(part.x * PIXEL, (GROUND - part.y) * PIXEL, -part.z * PIXEL);
    }

    private static void set(ModelPart part, Vec3 place, Turn turn) {
        part.setPos((float) (place.x / PIXEL), (float) (GROUND - place.y / PIXEL), (float) (-place.z / PIXEL));
        part.yRot = (float) Math.asin(Mth.clamp(turn.g(), -1.0D, 1.0D));
        part.xRot = (float) Math.atan2(turn.h(), turn.i());
        part.zRot = (float) Math.atan2(-turn.d(), turn.a());
    }

    private static void towards(ModelPart part, Vec3 place, Turn turn, double share) {
        set(part, place(part).lerp(place, share), turn(part).towards(turn, share));
    }

    /** Poses the model, right after the game has done it in its own way. */
    void pose(PlayerModel<?> model, Player player, float partialTick, boolean slim) {
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        double tick = this.tick(partialTick);
        double part = Mth.lerp(partialTick, this.oldShare, this.share);
        double swing = model.rightLeg.xRot * Mth.RAD_TO_DEG * 0.12D * (1.0D - part);
        Motion.Body body = null;
        if (part > 0.0D) {
            this.shownFeet.between(this.oldFeet, this.feet, partialTick);
            body = this.body(tick, this.shownFeet);
            double fade = this.fade(partialTick);
            if (fade < 1.0D) {
                double sink = this.shownFeet.sink();
                body = this.fadesFrom.body(this.fadeTick(tick), this.fadesFrom.dropAt(this.fadeTick(tick), sink), this.leaning(tick)).towards(body, fade);
            }
            double air = this.motion.air(tick);
            double sink = this.shownFeet.sink();
            double stands = part * (1.0D - Mth.lerp(partialTick, this.oldWalks, this.walks));
            Turn head = turn(model.head);
            towards(model.head, this.mirrored(player, body.neck()), (leftHanded ? body.head().mirrored() : body.head()).towards(head, 0.45D), part);
            towards(model.body, this.mirrored(player, body.neck()), leftHanded ? body.chest().mirrored() : body.chest(), part);
            for (boolean right : new boolean[]{true, false}) {
                Feet.Foot foot = right ? this.shownFeet.right : this.shownFeet.left;
                Turn leg = foot.turn().towards(this.motion.legInAir(right, tick), air);
                Vec3 hip = body.hip().add((right ? -1.98D : 1.98D) * PIXEL, this.shownFeet.raise(foot, sink) * (1.0D - air), 0.0D);
                towards(right != leftHanded ? model.rightLeg : model.leftLeg, this.mirrored(player, hip), leftHanded ? leg.mirrored() : leg, stands);
            }
        }
        for (boolean right : new boolean[]{true, false}) {
            boolean rightArm = right != leftHanded;
            ModelPart arm = rightArm ? model.rightArm : model.leftArm;
            Vec3 middle = new Vec3((rightArm ? -1.0D : 1.0D) * (slim ? 0.5D : 1.0D) * PIXEL, 0.0D, 0.0D);
            Vec3 shoulder = this.mirrored(player, place(arm).add(middle));
            if (body != null) {
                shoulder = shoulder.lerp(body.shoulder(right), part);
            }
            if (right) {
                this.rightShoulder = shoulder;
            } else {
                this.leftShoulder = shoulder;
            }
            Vec3 pointing = this.hand(right, tick, shoulder, null, partialTick).arm;
            pointing = Turn.x(right ? swing : -swing).apply(pointing);
            Turn turn = Turn.between(new Vec3(0.0D, 1.0D, 0.0D), this.mirrored(player, pointing).scale(-1.0D));
            double ours = right ? 1.0D : 1.0D - this.away(partialTick); // the other arm belongs to a raised shield
            towards(arm, this.mirrored(player, shoulder).subtract(turn.apply(middle)), turn, ours);
        }
        this.neck = this.mirrored(player, place(model.body));
        this.chest = leftHanded ? turn(model.body).mirrored() : turn(model.body);
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /** Other players use the same model, and the game does not set everything anew. */
    static void restore(PlayerModel<?> model) {
        for (ModelPart part : new ModelPart[]{model.head, model.hat, model.body, model.jacket}) {
            part.setPos(0.0F, 0.0F, 0.0F);
            part.zRot = 0.0F;
        }
        model.rightLeg.x = model.rightPants.x = -1.9F;
        model.leftLeg.x = model.leftPants.x = 1.9F;
    }

    private double away(float partialTick) {
        return Curves.smooth(Mth.lerp(partialTick, this.oldAway, this.away));
    }

    /** Where a blade is: its grip, the direction of the tip and the one of the edge. */
    private record Held(Vec3 grip, Vec3 blade, Vec3 edge) {
        /** On the way to another place it swings around beside the player and not through them. */
        private Held towards(Held other, Vec3 beside, double share) {
            Vec3 place = this.grip.scale((1.0D - share) * (1.0D - share)).add(beside.scale(2.0D * share * (1.0D - share))).add(other.grip.scale(share * share));
            Turn from = turn(this.blade, this.edge);
            Turn to = from.towards(turn(other.blade, other.edge), share);
            return new Held(place, to.apply(0.0D, 1.0D, 0.0D), to.apply(1.0D, 0.0D, 0.0D));
        }

        private static Turn turn(Vec3 blade, Vec3 edge) {
            Vec3 face = edge.cross(blade);
            return new Turn(edge.x, blade.x, face.x, edge.y, blade.y, face.y, edge.z, blade.z, face.z);
        }
    }

    /** The place for the second blade on the back, flat and across, with the tip down on the other side. A cape or armor needs a little more room. */
    private Held onTheBack(AbstractClientPlayer player) {
        boolean covered = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() || player.isCapeLoaded() && player.isModelPartShown(PlayerModelPart.CAPE);
        Vec3 grip = this.neck.add(this.chest.apply(0.27D, -0.10D, covered ? -0.27D : -0.20D));
        Vec3 tip = new Vec3(-0.57D, -0.82D, 0.0D).normalize();
        return new Held(grip, this.chest.apply(tip), this.chest.apply(new Vec3(tip.y, -tip.x, 0.0D)));
    }

    /** Draws both blades with their chains. The pose is the one of the player's feet, looking along +z. */
    void drawBlades(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, float partialTick, int light, boolean slim, boolean flames) {
        double tick = this.tick(partialTick);
        FireColors.Glow glow = this.glow(tick, partialTick);
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        Vec3 stick = this.stick(player, player.getPosition(partialTick), yaw, partialTick);
        double away = this.away(partialTick);
        boolean shield = BladesOfChaos.isWithShield(player);
        for (int i = 0; i < 2; i++) {
            boolean right = i == 0;
            Motion.Hand hand = this.hand(right, tick, right ? this.rightShoulder : this.leftShoulder, right ? stick : null, partialTick);
            Vec3[] chain = new Vec3[Motion.LINKS + 1];
            for (int j = 0; j < chain.length; j++) {
                chain[j] = this.mirrored(player, hand.link(j));
            }
            Held held = new Held(hand.grip, hand.blade, hand.edge);
            if (!right && away > 0.0D) {
                held = held.towards(this.onTheBack(player), this.neck.add(0.75D, -0.45D, -0.45D), away);
            }
            Vec3 grip = this.mirrored(player, held.grip);
            Vec3 blade = this.mirrored(player, held.blade);
            Vec3 edge = this.mirrored(player, held.edge);
            if (right || !shield && away <= 0.0D) {
                BladeModel.wraps(poseStack, buffers, this.mirrored(player, hand.shoulder), this.mirrored(player, hand.arm), hand.length, 1.0D, slim, light);
                BladeModel.chain(poseStack, buffers, chain, hand.out * (0.62D * Curves.smooth((hand.speed - 0.3D) / 1.6D) + 0.5D * glow.heat()), light);
            } else if (away <= 0.0D) { // the shield lies where the chain would, so that one comes out below it
                Vec3 end = grip.subtract(blade.scale(Motion.GRIP));
                BladeModel.chain(poseStack, buffers, hanging(this.mirrored(player, hand.fist.subtract(hand.arm.scale(0.6D * PIXEL))), end, 0.05D), 0.0D, light);
            }
            BladeModel.blade(poseStack, buffers, grip, blade, edge, glow, light);
            if (flames && (right || away < 0.5D)) {
                this.flames(poseStack, buffers, grip, blade, edge, partialTick, right, 1.0D, 1.0D);
            }
        }
    }

    /** Flames that lick from the edge of a charged blade: the first at the guard, one more with every blow, until they reach the tip. */
    private void flames(PoseStack poseStack, MultiBufferSource buffers, Vec3 grip, Vec3 blade, Vec3 edge, float partialTick, boolean right, double wide, double high) {
        double charge = Mth.lerp(partialTick, this.oldGlow, this.glow);
        if (charge <= 0.0D) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(FireRenderType.FIRE);
        float pitch = Minecraft.getInstance().gameRenderer.getMainCamera().getXRot() * Mth.DEG_TO_RAD;
        Vec3 up = new Vec3(0.0D, Mth.cos(pitch), Mth.sin(pitch));
        Vec3 left = new Vec3(-1.0D, 0.0D, 0.0D);
        Matrix4f none = new Matrix4f();
        none.setIdentity();
        for (int i = 0; i < FLAMES; i++) {
            double on = Mth.clamp(charge * FLAMES - i, 0.0D, 1.0D);
            if (on > 0.02D) {
                Vec3 foot = grip.add(blade.scale(0.27D + i * 0.125D)).add(edge.scale(0.03D + 0.05D * Math.sin(i * 2.4D)));
                Vector4f seen = new Vector4f((float) foot.x, (float) foot.y, (float) foot.z, 1.0F);
                seen.transform(poseStack.last().pose());
                double height = (0.20D + 0.20D * on) * (0.8D + 0.35D * FireColors.noise(i * 3.3D, right ? 1.0D : 6.0D));
                BladesFire.flame(buffer, none, new Vec3(seen.x(), seen.y(), seen.z()), left, up, (0.15D + 0.05D * on) * wide, height * high, 0.35D + 0.6D * on, i * 7 + (right ? 0 : 11));
            }
        }
    }

    /** The fire behind the blades of somebody, in the world. */
    void drawPaths(BladesFire.View view, VertexConsumer buffer, boolean onlyOnChain) {
        for (int i = 0; i < 2; i++) {
            if (!this.marks.get(i).isEmpty() && (!onlyOnChain || i == 0 && this.act != null && this.act.kind != BladesFight.Kind.CUTS)) {
                BurningPath.draw(buffer, view.pose, List.copyOf(this.marks.get(i)), view.eye, view.now, BURNS, i + 1);
            }
        }
    }

    // ---------------------------------------------------------------- through one's own eyes

    /** One's own hand and blade: to the right, up, and towards the eyes, as the game sees it. */
    private record OwnSide(Vec3 fist, Vec3 blade, Vec3 edge, Vec3 arm, double out) {
    }

    private Vec3 inView(Player player, Vec3 v) {
        return new Vec3(this.side(player, v.x), v.y, -v.z);
    }

    private OwnSide own(Player player, boolean right, float partialTick) {
        double tick = this.tick(partialTick);
        Motion.OwnHand hand = this.motion.ownHand(right, tick);
        Vec3 fist = hand.fist();
        Vec3 blade = hand.blade();
        Vec3 edge = hand.edge();
        double fade = this.fade(partialTick);
        if (fade < 1.0D) {
            Motion.OwnHand before = this.fadesFrom.ownHand(right, this.fadeTick(tick));
            fist = before.fist().lerp(fist, fade);
            blade = before.blade().lerp(blade, fade).normalize();
            edge = before.edge().lerp(edge, fade);
        }
        edge = edge.subtract(blade.scale(edge.dot(blade))).normalize();
        double breath = this.age + partialTick;
        fist = fist.add(0.0D, Math.sin(breath * 0.105D) * 0.006D + Math.sin(breath * 0.043D + 2.0D) * 0.004D, 0.0D);
        if (!right) { // it goes down out of the picture to make room for the raised shield
            fist = fist.subtract(0.0D, 0.95D * this.away(partialTick), 0.0D);
        }
        Vec3 arm = fist.subtract(right ? 0.74D : -0.74D, -1.12D - (right ? 0.0D : 0.95D * this.away(partialTick)), -0.02D).normalize();
        double length = this.act == null ? 0.0D : this.hand(right, tick, Vec3.ZERO, null, partialTick).length;
        return new OwnSide(this.inView(player, fist), this.inView(player, blade), this.inView(player, edge), this.inView(player, arm), Curves.smooth(length / 0.6D));
    }

    /** How far a raised shield still has to stay below the picture: the second blade goes first. */
    double shieldWaits(float partialTick) {
        return 1.0D - this.away(partialTick);
    }

    /** The arms, and the blades as long as they are in the hands. A blade on its chain belongs into the world, see {@link #drawOwnInWorld}. */
    void drawOwn(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, float partialTick, int light) {
        boolean slim = "slim".equals(player.getModelName());
        double tick = this.tick(partialTick);
        FireColors.Glow glow = this.glow(tick, partialTick);
        boolean shield = BladesOfChaos.isWithShield(player);
        for (boolean right : new boolean[]{true, false}) {
            if (!right && this.away >= 1.0F && this.oldAway >= 1.0F) {
                continue;
            }
            OwnSide own = this.own(player, right, partialTick);
            Vec3 shoulder = own.fist.subtract(own.arm.scale(Motion.HAND * OWN_ARM));
            boolean covered = !right && shield;
            this.drawArm(poseStack, buffers, player, shoulder, own.arm, right == (player.getMainArm() == HumanoidArm.RIGHT), slim, covered && BladesOfChaos.isReadyIn(player) ? player.getOffhandItem() : ItemStack.EMPTY, light);
            if (!covered) {
                BladeModel.wraps(poseStack, buffers, shoulder, own.arm, this.act == null ? 0.0D : this.hand(right, tick, Vec3.ZERO, null, partialTick).length, OWN_ARM, slim, light);
            }
            if (own.out <= 0.0D) {
                Vec3 wrist = own.fist.subtract(own.arm.scale((covered ? 0.5D : 2.6D) * PIXEL));
                BladeModel.chain(poseStack, buffers, hanging(wrist, own.fist.subtract(own.blade.scale(Motion.GRIP)), 0.07D), 0.0D, light);
                BladeModel.blade(poseStack, buffers, own.fist, own.blade, own.edge, glow, light);
                this.flames(poseStack, buffers, own.fist, own.blade, own.edge, partialTick, right, 0.8D, 0.42D);
            }
            if (this.act != null && this.motion.hasOwnView()) {
                this.drawOwnPath(poseStack, buffers, player, right, tick, glow.heat());
            }
        }
    }

    private static Vec3[] hanging(Vec3 from, Vec3 to, double sag) {
        Vec3[] chain = new Vec3[7];
        for (int i = 0; i < chain.length; i++) {
            double part = i / (chain.length - 1.0D);
            chain[i] = from.lerp(to, part).subtract(0.0D, sag * 4.0D * part * (1.0D - part), 0.0D);
        }
        return chain;
    }

    /** The burning path hangs in the picture, wide and near, because that is what a swing is felt by. */
    private void drawOwnPath(PoseStack poseStack, MultiBufferSource buffers, Player player, boolean right, double tick, double heat) {
        List<BurningPath.Mark> path = new ArrayList<>();
        for (int i = (int) Math.ceil(Math.max(0.0D, tick - BURNS_IN_OWN_VIEW) * Curves.STEPS); i <= tick * Curves.STEPS + 1; i++) {
            double when = Math.min(tick, i * Curves.STEP);
            if (this.motion.hand(right, when, Vec3.ZERO, null, 0.0D).out > 0.3D) {
                path.clear();
                continue;
            }
            Motion.OwnHand hand = this.motion.ownHand(right, when);
            double power = BurningPath.power((hand.speed() - 0.22D) * 2.6D, 0.0D, 1.3D, hand.cutting(), heat);
            path.add(BurningPath.Mark.of(when, this.inView(player, hand.fist()), this.inView(player, hand.blade()), this.inView(player, hand.edge()), power, heat));
        }
        if (path.stream().anyMatch(mark -> mark.power() > 0.02D)) {
            BurningPath.draw(buffers.getBuffer(FireRenderType.FIRE), poseStack.last().pose(), path, Vec3.ZERO, tick, BURNS_IN_OWN_VIEW, right ? 1 : 2);
        }
    }

    private void drawArm(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, Vec3 shoulder, Vec3 arm, boolean rightArm, boolean slim, ItemStack shield, int light) {
        PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player)).getModel();
        ModelPart part = rightArm ? model.rightArm : model.leftArm;
        ModelPart sleeve = rightArm ? model.rightSleeve : model.leftSleeve;
        float scale = (float) (0.9375D * OWN_ARM);
        poseStack.pushPose();
        poseStack.translate(shoulder.x, shoulder.y, shoulder.z);
        BladeModel.turn(poseStack, Turn.between(new Vec3(0.0D, 1.0D, 0.0D), arm.scale(-1.0D)));
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(Vector3f.XP.rotationDegrees(180.0F));
        poseStack.translate((rightArm ? 1.0D : -1.0D) * (slim ? 0.5D : 1.0D) / 16.0D, 0.0D, 0.0D);
        boolean shown = player.isModelPartShown(rightArm ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
        for (ModelPart each : new ModelPart[]{part, sleeve}) {
            each.setPos(0.0F, 0.0F, 0.0F);
            each.setRotation(0.0F, 0.0F, 0.0F);
        }
        part.visible = true;
        VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation()));
        part.render(poseStack, skin, light, OverlayTexture.NO_OVERLAY);
        this.lengthen(poseStack, skin, rightArm, slim, 0.0F, rightArm ? 40 : 32, rightArm ? 16 : 48, light);
        if (shown) {
            sleeve.visible = true;
            sleeve.render(poseStack, skin, light, OverlayTexture.NO_OVERLAY);
            this.lengthen(poseStack, skin, rightArm, slim, 0.25F, rightArm ? 40 : 48, rightArm ? 32 : 48, light);
        }
        if (!shield.isEmpty()) { // exactly where everybody else sees it on the arm
            float side = rightArm ? 1.0F : -1.0F;
            poseStack.translate(slim ? 0.5D * side / 16.0D : 0.0D, 0.0D, 0.0D);
            poseStack.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Vector3f.YP.rotationDegrees(180.0F));
            poseStack.translate(side / 16.0D, 0.125D, -0.625D);
            Minecraft.getInstance().getItemRenderer().renderStatic(player, shield, rightArm ? TransformType.THIRD_PERSON_RIGHT_HAND : TransformType.THIRD_PERSON_LEFT_HAND, !rightArm, poseStack, buffers, player.level, light,
                    OverlayTexture.NO_OVERLAY, player.getId());
        }
        poseStack.popPose();
    }

    /** One's own arm comes into the picture from below, so it has to be longer than the arm of the model: the upper end of the sleeve once more, three times. */
    private void lengthen(PoseStack poseStack, VertexConsumer buffer, boolean rightArm, boolean slim, float grow, int textureX, int textureY, int light) {
        PoseStack.Pose pose = poseStack.last();
        float width = slim ? 3.0F : 4.0F;
        float x0 = (rightArm ? slim ? -2.0F : -3.0F : -1.0F) - grow;
        float x1 = x0 + width + 2.0F * grow;
        float z0 = -2.0F - grow;
        float z1 = 2.0F + grow;
        float[][] sides = {{x0, z1, x0, z0, 0.0F, 4.0F, -1.0F, 0.0F}, {x0, z0, x1, z0, 4.0F, width, 0.0F, -1.0F}, {x1, z0, x1, z1, 4.0F + width, 4.0F, 1.0F, 0.0F}, {x1, z1, x0, z1, 8.0F + width, width, 0.0F, 1.0F}};
        for (int i = 0; i < 3; i++) {
            float y1 = -2.0F - 4.0F * i;
            float y0 = y1 - 4.0F;
            for (float[] side : sides) {
                float u0 = (textureX + side[4]) / 64.0F;
                float u1 = (textureX + side[4] + side[5]) / 64.0F;
                float v0 = (textureY + 4.0F) / 64.0F;
                float v1 = (textureY + 8.0F) / 64.0F;
                corner(buffer, pose, side[2], y0, side[3], u1, v0, side, light);
                corner(buffer, pose, side[0], y0, side[1], u0, v0, side, light);
                corner(buffer, pose, side[0], y1, side[1], u0, v1, side, light);
                corner(buffer, pose, side[2], y1, side[3], u1, v1, side, light);
            }
        }
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, float[] side, int light) {
        buffer.vertex(pose.pose(), x / 16.0F, y / 16.0F, z / 16.0F).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), side[6], 0.0F, side[7]).endVertex();
    }

    /**
     * One's own blade on its chain. It begins at the hand in the picture and ends where the blade really is.
     *
     * @param wider the hands are always drawn with the same field of view, the world is not: how much farther outside a place in the picture lies there
     */
    void drawOwnInWorld(BladesFire.View view, MultiBufferSource buffers, AbstractClientPlayer player, float partialTick, double wider) {
        if (this.act == null) {
            return;
        }
        OwnSide own = this.own(player, true, partialTick);
        if (own.out <= 0.0D) {
            return;
        }
        double tick = this.tick(partialTick);
        FireColors.Glow glow = this.glow(tick, partialTick);
        Vec3 place = player.getPosition(partialTick);
        float yaw = this.act.place() == null ? player.getViewYRot(partialTick) : this.act.yaw();
        this.shownFeet.between(this.oldFeet, this.feet, partialTick);
        Motion.Hand hand = this.hand(true, tick, this.body(tick, this.shownFeet).shoulder(true), this.stick(player, place, yaw, partialTick), partialTick);
        Vec3 fist = this.fromPicture(view, own.fist, wider);
        Vec3 arm = this.fromPicture(view, own.arm, 1.0D);
        Vec3 wrist = fist.subtract(arm.scale(2.6D * PIXEL));
        Vec3 realFist = this.turned(player, this.mirrored(player, hand.fist), yaw).add(place).subtract(view.eye);
        Vec3 realGrip = this.turned(player, this.mirrored(player, hand.grip), yaw).add(place).subtract(view.eye);
        Vec3 realBlade = this.turned(player, this.mirrored(player, hand.blade), yaw);
        Vec3 realEdge = this.turned(player, this.mirrored(player, hand.edge), yaw);
        Vec3 blade = this.fromPicture(view, own.blade, 1.0D).lerp(realBlade, own.out).normalize();
        Vec3 grip = fist.lerp(realGrip, own.out);
        Vec3 edge = this.fromPicture(view, own.edge, 1.0D).lerp(realEdge, own.out);
        edge = edge.subtract(blade.scale(edge.dot(blade))).normalize();
        Vec3 end = grip.subtract(blade.scale(Motion.GRIP));
        Vec3 shift = fist.subtract(realFist);
        Vec3[] chain = new Vec3[Motion.LINKS + 1];
        for (int i = 0; i < chain.length; i++) {
            double part = (double) i / Motion.LINKS;
            Vec3 real = this.turned(player, this.mirrored(player, hand.link(i)), yaw).add(place).subtract(view.eye).add(shift.scale(Math.pow(1.0D - part, 1.4D)));
            chain[i] = wrist.lerp(end, part).subtract(0.0D, 0.28D * part * (1.0D - part), 0.0D).lerp(real, own.out);
        }
        int light = LevelRenderer.getLightColor(player.level, new BlockPos(player.getEyePosition(partialTick)));
        BladeModel.chain(view.poseStack, buffers, chain, hand.out * (0.62D * Curves.smooth((hand.speed - 0.3D) / 1.6D) + 0.5D * glow.heat()), light);
        BladeModel.blade(view.poseStack, buffers, grip, blade, edge, glow, light);
        double near = Curves.smooth((grip.length() - 1.6D) / 2.6D);
        this.flames(view.poseStack, buffers, grip, blade, edge, partialTick, true, Mth.lerp(near, 0.8D, 1.0D), Mth.lerp(near, 0.42D, 1.0D));
    }

    private Vec3 fromPicture(BladesFire.View view, Vec3 v, double wider) {
        return view.left.scale(-v.x * wider).add(view.up.scale(v.y * wider)).add(view.ahead.scale(-v.z));
    }

}
