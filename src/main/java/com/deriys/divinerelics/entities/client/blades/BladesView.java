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
import com.deriys.divinerelics.entities.client.Lying;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.shield.ShieldClient;
import com.deriys.divinerelics.entities.client.sound.HeldSound;
import com.deriys.divinerelics.entities.client.sound.LoopTrack;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.items.BladesOfChaos;
import com.deriys.divinerelics.sound.RelicSound;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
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
    /** In a runic attack the air also burns between the blade and this link of its chain. */
    private static final int SHEET_FROM = 8;
    private static final double PIXEL = Motion.PIXEL;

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
    private final LoopTrack wheelFire = new LoopTrack();
    /** Where the target was when the chain began to pull it. */
    @Nullable
    private Vec3 pulledFrom;
    /** Whom the second cut has kicked away, and with what push. They fly on, whatever the player does next. */
    @Nullable
    private LivingEntity kicked;
    private Vec3 kick = Vec3.ZERO;
    private int kickedFor;
    private float lastCharge;
    private final List<Deque<BurningPath.Mark>> marks = List.of(new ArrayDeque<>(), new ArrayDeque<>());
    private final Set<Long> cutInto = new HashSet<>();
    /** The last cut of this streak that has made its sound. */
    private int heardCut;
    /** The hook finds nobody, and the recording of that is on. */
    private boolean missIsHeard;

    // ---------------------------------------------------------------- once per tick

    /** Before the player moves: the attack goes on. */
    void hear(Player player, BladesAction action) {
        if (action.type() == BladesAction.Type.CUTS || action.type() == BladesAction.Type.WHEEL) {
            this.endHook(player);
        }
        this.fight.follow(action);
        this.begins(player, action);
    }

    /** A runic attack begins, and the blades perform it. */
    void perform(Player player, BladesFight.Guest guest) {
        this.endHook(player);
        this.fight.perform(guest);
    }

    /** Another attack follows right after the second cut. News of it can be a tick ahead of what this client shows of somebody else, and the cut must not get lost by that. */
    private void endHook(Player player) {
        BladesFight.Act act = this.fight.act();
        if (act != null && act.isHook() && act.letGo() == 0 && act.time() < Timing.secondCuts(act.kind == BladesFight.Kind.FLY, act.far()) && player.level.getEntity(act.target()) instanceof LivingEntity target) {
            this.secondCut(player, act, target);
        }
    }

    /** Sounds and signs of something that has just begun. */
    void begins(Player player, BladesAction action) {
        switch (action.type()) {
            case CUTS, WHEEL -> {
                this.cutInto.clear();
                this.heardCut = 0;
                this.lastBlow = this.age;
            }
            case PULL, FLY -> {
                this.missIsHeard = false;
                this.lastBlow = this.age;
            }
            case CUT, MISS, STRIKE -> this.lastBlow = this.age;
            default -> {
            }
        }
    }

    /** @return whether there is anything to draw */
    boolean tick(Player player) {
        this.age++;
        this.held = BladesOfChaos.isHeldBy(player) ? this.held + 1 : 0;
        this.oldAway = this.away;
        this.away = Mth.clamp(this.away + (this.leavesRoom(player) ? 0.5F : -0.3F), 0.0F, 1.0F);
        this.follow();
        this.oldShare = this.share;
        boolean attacks = this.act != null && this.act.duration() - this.act.time() > 4.0D;
        this.share = Mth.clamp(this.share + (attacks ? 0.34F : -0.3F), 0.0F, 1.0F);
        this.oldWalks = this.walks;
        if (this.act != null) {
            this.walks = PlayerPose.walks(this.walks, this.act.isFree(), player);
        }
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
        this.wheelFire.play(this.wheelBurns() ? RelicSound.BLADES_WHEEL_LOOP.get() : null, event -> HeldSound.loop(event, SoundSource.PLAYERS, () -> !player.isRemoved() && this.wheelBurns())
                .at(() -> player.position().add(0.0D, 1.0D, 0.0D)).loud(() -> Math.min(1.0D, this.time / 20.0D)));
        this.burn(player);
        if (this.fight.isCharged() && !this.wasCharged) {
            if (!recorded(player, RelicSound.BLADES_CHARGED)) {
                this.sound(player, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.45F, 1.5F);
            }
        } else if (charge == 0.0F && this.lastCharge > 0.15F && (this.act == null || this.act.kind != BladesFight.Kind.WHEEL)) { // somebody has hit the player: all of it is gone
            if (!recorded(player, RelicSound.BLADES_COOLED)) {
                this.sound(player, SoundEvents.FIRE_EXTINGUISH, 0.35F, 1.2F);
            }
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
        if (this.kicked != null) {
            this.flyAway();
            return;
        }
        BladesFight.Act act = this.fight.act();
        LivingEntity target = act != null && act.kind == BladesFight.Kind.PULL && player.level.getEntity(act.target()) instanceof LivingEntity living ? living : null;
        if (target == null || act.letGo() > 0 || !target.isAlive() || target instanceof LocalPlayer) {
            this.pulledFrom = null;
            return;
        }
        int from = Timing.dragFrom(act.far());
        int until = Timing.dragUntil(act.far());
        double next = act.time() + 1.0D;
        if (this.pulledFrom != null && act.time() >= Timing.secondCuts(false, act.far()) && BladesTargets.hasArrived(player, target)) {
            this.kick = BladesTargets.kick(player, target).scale(BladesTargets.gives(target));
            this.pulledFrom = target.position();
            this.kicked = target;
            this.kickedFor = 0;
            this.flyAway();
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

    private void flyAway() {
        if (this.pulledFrom != null && this.kickedFor < KICK_LASTS) {
            this.kickedFor++;
            this.move(this.kicked, this.pulledFrom.add(BladesTargets.flown(this.kick, this.kickedFor)));
        } else {
            this.pulledFrom = null;
            this.kicked = null;
        }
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

    /** Whether the blades perform something they do not decide about, a runic attack. */
    private boolean isGuest() {
        return this.act != null && this.act.kind == BladesFight.Kind.GUEST;
    }

    /** Where the attack goes, as a yaw. */
    private float yaw(Player player) {
        return this.act != null && !this.act.isFree() && (this.act.place() != null || this.isGuest()) ? this.act.yaw() : player.getYRot();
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
        if (this.act == null || this.isGuest() || this.act.kind == BladesFight.Kind.CUTS || this.act.kind == BladesFight.Kind.FLY) {
            return 0.0D;
        }
        return this.motion.ahead(tick) * (1.0D - Curves.smooth((tick - this.motion.duration() + 16.0D) / 12.0D));
    }

    // ---------------------------------------------------------------- blows

    private void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level.playLocalSound(player.getX(), player.getY() + 1.0D, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch * (0.95F + 0.1F * BladesFire.random().nextFloat()), false);
    }

    /** Plays the recording of this event. Returns whether there is one; otherwise Minecraft's sounds stand in for it. */
    private static boolean recorded(Player player, RelicSound sound) {
        return Recordings.play(sound.get(), SoundSource.PLAYERS, player.position().add(0.0D, 1.0D, 0.0D), 1.0D);
    }

    private void strike(Player player, BladesFight.Act act, @Nullable LivingEntity target) {
        switch (act.kind) {
            case CUTS -> this.cut(player, act);
            case PULL, FLY, MISS -> this.hook(player, act, target);
            case GUEST -> {
            }
            case WHEEL -> this.wheel(player, act);
        }
    }

    private void wheel(Player player, BladesFight.Act act) {
        if (act.passed(1.0D)) {
            recorded(player, RelicSound.BLADES_WHEEL_START);
        }
        if (act.letGo() == 0) {
            if (Timing.whizzesPast(act.before(), act.time()) && !recorded(player, RelicSound.BLADES_WHEEL_SPIN)) {
                this.whoosh(player, 0.55F + 0.008F * (float) act.time());
            }
        } else if (act.isStriking()) {
            int strikes = Timing.strikes(act.letGo());
            if (act.passed(Math.max(act.letGo() + 1.0D, strikes - 5.0D))) {
                recorded(player, RelicSound.BLADES_WHEEL_BLOW);
            }
            if (act.passed(strikes - 2.0D) && !Recordings.has(RelicSound.BLADES_WHEEL_BLOW.get())) {
                this.whoosh(player, 0.6F);
            }
        }
    }

    private void whoosh(Player player, float pitch) {
        this.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, pitch);
        this.sound(player, SoundEvents.FIRECHARGE_USE, 0.22F, 0.8F);
    }

    /** The blade of the wheel burns until it strikes the ground, the faster it turns the louder. */
    private boolean wheelBurns() {
        return this.act != null && this.act.kind == BladesFight.Kind.WHEEL && (this.act.letGo() == 0 || this.act.isStriking() && this.act.time() < Timing.strikes(this.act.letGo()));
    }

    private void cut(Player player, BladesFight.Act act) {
        for (int cut = 1; cut <= act.cut(); cut++) {
            boolean last = cut == Timing.CUTS;
            RelicSound sound = last || Recordings.has(RelicSound.ofCut(cut).get()) ? RelicSound.ofCut(cut) : RelicSound.BLADES_CUT;
            boolean isDue = cut > this.heardCut && Timing.cutIsHeard(cut, act.time(), Recordings.has(sound.get()) ? Timing.WHOOSH_COMES : 1.0D);
            if (isDue) {
                this.heardCut = cut;
            }
            if (isDue && !recorded(player, sound)) {
                this.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, last ? 1.0F : 0.7F, last ? 0.65F : 0.85F + 0.07F * cut);
                this.sound(player, SoundEvents.FIRECHARGE_USE, last ? 0.35F : 0.18F, last ? 0.9F : 1.3F);
            }
        }
        BladesTargets.cuts(player, act, (cut, target) -> {
            boolean isFirst = this.cutInto.stream().noneMatch(before -> (before & 7) == cut);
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
            if (isFirst) {
                Recordings.play(RelicSound.BLADES_CUT_HIT.get(), SoundSource.PLAYERS, place, 1.0D);
            }
            BladesFire.sparks(place, this.turned(player, new Vec3(this.side(player, aside), cut == 3 || cut == 4 ? 0.6D : -0.2D, 0.5D), player.getYRot()).scale(0.9D), last ? 16 : 10);
            if (last) {
                BladesFire.burst(place.lerp(middle, 0.5D), 0.65D);
            }
        });
    }

    private void hook(Player player, BladesFight.Act act, @Nullable LivingEntity target) {
        boolean fly = act.kind == BladesFight.Kind.FLY;
        boolean misses = act.kind == BladesFight.Kind.MISS;
        if (misses && act.passed(1.0D)) {
            this.missIsHeard = recorded(player, RelicSound.BLADES_HOOK_MISS); // always takes equally long, so it is one recording
        }
        if (misses && this.missIsHeard) {
            return; // but if the server only says later that it is a miss, the parts are heard
        }
        if (act.passed(Recordings.has(RelicSound.BLADES_HOOK_THROW.get()) ? 4.0D : 5.0D) && !recorded(player, RelicSound.BLADES_HOOK_THROW)) {
            this.sound(player, SoundEvents.TRIDENT_THROW, 0.7F, 0.8F);
            this.sound(player, SoundEvents.CHAIN_PLACE, 0.9F, 0.8F);
        }
        boolean brokenOff = act.letGo() > 0;
        if (!misses && !brokenOff) {
            if (act.passed(Timing.jerks(fly, act.far())) && !recorded(player, RelicSound.BLADES_HOOK_PULL)) {
                this.chain(player);
            }
            if (act.passed(Timing.secondCuts(fly, act.far()) - 2.0D)) {
                recorded(player, RelicSound.BLADES_HOOK_SWING);
            }
            if (act.passed(Timing.secondCuts(fly, act.far()))) {
                recorded(player, RelicSound.BLADES_HOOK_BACK);
            }
        } else if (act.passed(misses ? 14.0D : Math.max(Timing.mayLetGo(fly, act.far()) + 1.0D, act.letGo())) && !recorded(player, RelicSound.BLADES_HOOK_BACK)) {
            this.chain(player);
        }
        if (target == null) {
            return;
        }
        Vec3 place = this.hookedAt(player, target);
        Vec3 back = player.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        if (act.passed(Timing.hookCuts(fly, act.far()))) {
            BladesFire.sparks(place, back.scale(0.3D).add(0.0D, 0.1D, 0.0D), 14);
            if (!recorded(player, RelicSound.BLADES_HOOK_HIT)) {
                this.sound(player, SoundEvents.TRIDENT_HIT, 0.8F, 0.9F);
            }
            this.lastBlow = this.age;
        }
        if (act.letGo() == 0 && act.passed(Timing.secondCuts(fly, act.far()))) {
            this.secondCut(player, act, target);
        }
    }

    private void chain(Player player) {
        this.sound(player, SoundEvents.CHAIN_HIT, 0.9F, 0.7F);
        this.sound(player, SoundEvents.CHAIN_BREAK, 0.6F, 0.75F);
    }

    private void secondCut(Player player, BladesFight.Act act, LivingEntity target) {
        boolean fly = act.kind == BladesFight.Kind.FLY;
        if (target.isAlive() && BladesTargets.hasArrived(player, target)) {
            Vec3 place = this.hookedAt(player, target);
            BladesFire.sparks(place, this.turned(player, new Vec3(this.side(player, fly ? -0.8D : -1.0D), 0.1D, fly ? 0.5D : 0.35D), act.yaw()), 16);
            BladesFire.burst(place, fly ? 1.05D : 0.8D);
            if (!recorded(player, RelicSound.BLADES_HOOK_CUT)) {
                this.sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.7F);
            }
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
                Motion.Hand hand = this.hand(right, tick, this.body(tick, this.feet, (float) part).shoulder(right), this.stick(player, place, yaw, 1.0F, right), 1.0F);
                double heat = this.heat(tick, 1.0F);
                Lying lying = Lying.of(player, (float) part);
                Vec3 grip = this.turned(player, lying.place(this.mirrored(player, hand.grip)), yaw).add(place);
                Vec3 blade = this.turned(player, lying.direction(this.mirrored(player, hand.blade)), yaw);
                Vec3 edge = this.turned(player, lying.direction(this.mirrored(player, hand.edge)), yaw);
                if (step > 0) { // the first one is the last one of the tick before
                    double power = BurningPath.power(hand.speed, 0.36D, 0.95D, hand.cutting, heat);
                    BurningPath.Mark mark = BurningPath.Mark.of(now + part, grip, blade, edge, power, heat);
                    path.addLast(hand.out > 0.5D ? mark.onChain(this.isGuest() ? this.turned(player, lying.place(this.mirrored(player, hand.link(SHEET_FROM))), yaw).add(place) : null) : mark);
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
                Motion.Hand hand = this.hand(right, this.time, this.body(this.time, this.feet, 1.0F).shoulder(right), this.stick(player, player.position(), player.yBodyRot, 1.0F, right), 1.0F);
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
        return Math.max(Mth.lerp(partialTick, this.oldGlow, this.glow), this.act == null ? 0.0D : Math.max(this.motion.heat(tick), this.motion.flames(tick)));
    }

    private Motion.Body body(double tick, Feet standing, float partialTick) {
        return this.motion.body(tick, this.motion.dropAt(tick, standing.sink()), this.leaning(tick)).upright(this.comesUp(tick, partialTick));
    }

    double share(float partialTick) {
        return Mth.lerp(partialTick, this.oldShare, this.share);
    }

    private double walks(float partialTick) {
        return Curves.smooth(Mth.lerp(partialTick, this.oldWalks, this.walks));
    }

    /** How far somebody who walks off has come up out of their crouch. In the air the legs decide how high the hips are. */
    private double comesUp(double tick, float partialTick) {
        return this.walks(partialTick) * (1.0D - this.motion.air(tick));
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

    /** The place in the world in which a blade is stuck or wants to go, seen from the player. */
    @Nullable
    private Vec3 stick(Player player, Vec3 place, float yaw, float partialTick, boolean right) {
        if (this.act == null || this.isGuest()) {
            return this.motion.stuckAt(right);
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

    /** In a runic attack the chains glow almost up to the hands. */
    private double cooler(FireColors.Glow glow) {
        return this.isGuest() ? BladeModel.COOLER * (1.0D - 0.6D * glow.heat()) : BladeModel.COOLER;
    }

    // ---------------------------------------------------------------- seen by others

    /** What {@link #pose} finds out about the shoulders, for {@link #drawBlades}. */
    private Vec3 rightShoulder = Vec3.ZERO;
    private Vec3 leftShoulder = Vec3.ZERO;
    private Vec3 neck = Vec3.ZERO;
    private Turn chest = Turn.NONE;

    /** Poses the model, right after the game has done it in its own way. */
    void pose(PlayerModel<?> model, Player player, float partialTick, boolean slim) {
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        double tick = this.tick(partialTick);
        double part = this.share(partialTick);
        double swing = model.rightLeg.xRot * Mth.RAD_TO_DEG * 0.12D * (1.0D - part);
        Motion.Body body = null;
        if (part > 0.0D) {
            this.shownFeet.between(this.oldFeet, this.feet, partialTick);
            body = this.body(tick, this.shownFeet, partialTick);
            double fade = this.fade(partialTick);
            if (fade < 1.0D) {
                body = this.fadesFrom.body(this.fadeTick(tick), this.fadesFrom.dropAt(this.fadeTick(tick), this.shownFeet.sink()), this.leaning(tick)).upright(this.comesUp(tick, partialTick)).towards(body, fade);
            }
            Turn head = PlayerPose.turn(model.head);
            PlayerPose.towards(model.head, this.mirrored(player, body.neck()), (leftHanded ? body.head().mirrored() : body.head()).towards(head, 0.45D), part);
            PlayerPose.towards(model.body, this.mirrored(player, body.neck()), leftHanded ? body.chest().mirrored() : body.chest(), part);
            PlayerPose.legs(model, body, this.shownFeet, this.motion, tick, leftHanded, part, part * (1.0D - this.walks(partialTick)));
        }
        for (boolean right : new boolean[]{true, false}) {
            boolean rightArm = right != leftHanded;
            ModelPart arm = rightArm ? model.rightArm : model.leftArm;
            Vec3 middle = new Vec3((rightArm ? -1.0D : 1.0D) * (slim ? 0.5D : 1.0D) * PIXEL, 0.0D, 0.0D);
            Vec3 shoulder = this.mirrored(player, PlayerPose.place(arm).add(middle));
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
            Turn turn = PlayerPose.arm(this.mirrored(player, pointing), PlayerPose.AHEAD);
            double ours = right ? 1.0D : 1.0D - this.away(partialTick); // the other arm belongs to a raised shield
            PlayerPose.towards(arm, this.mirrored(player, shoulder).subtract(turn.apply(middle)), turn, ours);
        }
        this.neck = this.mirrored(player, PlayerPose.place(model.body));
        this.chest = leftHanded ? PlayerPose.turn(model.body).mirrored() : PlayerPose.turn(model.body);
        PlayerPose.dress(model);
    }

    /** The second blade stays on the back until the shield has folded, unless it is needed for an attack. */
    private boolean leavesRoom(Player player) {
        return BladesOfChaos.isHeldBy(player) && (!BladesOfChaos.isReadyIn(player) || this.fight.act() == null && ShieldClient.isOpen(player));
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
        double away = this.away(partialTick);
        boolean shield = BladesOfChaos.isWithShield(player);
        for (int i = 0; i < 2; i++) {
            boolean right = i == 0;
            Vec3 stick = right || this.isGuest() ? this.stick(player, player.getPosition(partialTick), yaw, partialTick, right) : null;
            Motion.Hand hand = this.hand(right, tick, right ? this.rightShoulder : this.leftShoulder, stick, partialTick);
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
                BladeModel.wraps(poseStack, buffers, this.mirrored(player, hand.shoulder), this.mirrored(player, hand.arm), PlayerPose.AHEAD, hand.length, 1.0D, slim, light);
                BladeModel.chain(poseStack, buffers, chain, hand.out * (0.62D * Curves.smooth((hand.speed - 0.3D) / 1.6D) + 0.5D * glow.heat()), this.cooler(glow), light);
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
        double charge = Math.max(Mth.lerp(partialTick, this.oldGlow, this.glow), this.act == null ? 0.0D : this.motion.flames(this.tick(partialTick)));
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
            List<BurningPath.Mark> path = List.copyOf(this.marks.get(i));
            if (!path.isEmpty() && (!onlyOnChain || (i == 0 || this.isGuest()) && this.act != null && this.act.kind != BladesFight.Kind.CUTS)) {
                boolean whole = !onlyOnChain || !this.isGuest(); // what the hands do can be seen in the picture itself
                BurningPath.draw(buffer, view.pose, whole ? path : path.stream().filter(BurningPath.Mark::isOnChain).toList(), view.eye, view.now, BURNS, i + 1);
                BurningPath.drawSheet(buffer, view.pose, path, view.eye, view.now, BURNS, i + 4);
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
        Vec3 arm = fist.subtract(PlayerPose.ownShoulder(right, this.isGuest() ? fist.y : -1.0D)).add(0.0D, right ? 0.0D : 0.95D * this.away(partialTick), 0.0D).normalize();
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
            Vec3 shoulder = own.fist.subtract(own.arm.scale(Motion.HAND * PlayerPose.OWN_ARM));
            boolean covered = !right && shield;
            PlayerPose.drawOwnArm(poseStack, buffers, player, shoulder, own.arm, right == (player.getMainArm() == HumanoidArm.RIGHT), slim, covered && BladesOfChaos.isReadyIn(player) ? player.getOffhandItem() : ItemStack.EMPTY, light);
            if (!covered) {
                BladeModel.wraps(poseStack, buffers, shoulder, own.arm, PlayerPose.AHEAD_IN_VIEW, this.act == null ? 0.0D : this.hand(right, tick, Vec3.ZERO, null, partialTick).length, PlayerPose.OWN_ARM, slim, light);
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

    /**
     * One's own blade on its chain. It begins at the hand in the picture and ends where the blade really is.
     *
     * @param wider the hands are always drawn with the same field of view, the world is not: how much farther outside a place in the picture lies there
     */
    void drawOwnInWorld(BladesFire.View view, MultiBufferSource buffers, AbstractClientPlayer player, float partialTick, double wider) {
        if (this.act != null) {
            this.drawOwnInWorld(view, buffers, player, partialTick, wider, true);
            if (this.isGuest()) {
                this.drawOwnInWorld(view, buffers, player, partialTick, wider, false);
            }
        }
    }

    private void drawOwnInWorld(BladesFire.View view, MultiBufferSource buffers, AbstractClientPlayer player, float partialTick, double wider, boolean right) {
        OwnSide own = this.own(player, right, partialTick);
        if (own.out <= 0.0D) {
            return;
        }
        double tick = this.tick(partialTick);
        FireColors.Glow glow = this.glow(tick, partialTick);
        Vec3 place = player.getPosition(partialTick);
        float yaw = this.act.place() == null && !this.isGuest() ? player.getViewYRot(partialTick) : this.act.yaw(partialTick);
        this.shownFeet.between(this.oldFeet, this.feet, partialTick);
        Motion.Hand hand = this.hand(right, tick, this.body(tick, this.shownFeet, partialTick).shoulder(right), this.stick(player, place, yaw, partialTick, right), partialTick);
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
        BladeModel.chain(view.poseStack, buffers, chain, hand.out * (0.62D * Curves.smooth((hand.speed - 0.3D) / 1.6D) + 0.5D * glow.heat()), this.cooler(glow), light);
        BladeModel.blade(view.poseStack, buffers, grip, blade, edge, glow, light);
        double near = Curves.smooth((grip.length() - 1.6D) / 2.6D);
        this.flames(view.poseStack, buffers, grip, blade, edge, partialTick, right, Mth.lerp(near, 0.8D, 1.0D), Mth.lerp(near, 0.42D, 1.0D));
    }

    private Vec3 fromPicture(BladesFire.View view, Vec3 v, double wider) {
        return view.left.scale(-v.x * wider).add(view.up.scale(v.y * wider)).add(view.ahead.scale(-v.z));
    }

}
