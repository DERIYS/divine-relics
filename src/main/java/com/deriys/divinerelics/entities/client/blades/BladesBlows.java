package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.blades.Timing;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/** What one hears of the blows of the Blades of Chaos, and the sparks where they hit somebody. This client works that out by itself and does not wait for the server. */
@OnlyIn(Dist.CLIENT)
final class BladesBlows {
    /** Somebody was struck by one of the five cuts, the first one being number 1. */
    private record Cut(int target, int number) {
    }

    private final BladesFight fight;
    private int age;
    private int lastBlow = -100;
    private final Set<Cut> cutInto = new HashSet<>();
    /** The last cut of this streak that has made its sound. */
    private int heardCut;
    /** The hook finds nobody, and the recording of that is on. */
    private boolean missIsHeard;
    private boolean wasCharged;
    private float lastCharge;

    BladesBlows(BladesFight fight) {
        this.fight = fight;
    }

    /** Ticks since the last blow, or since the last attack began. */
    double sinceLast(float partialTick) {
        return this.age + partialTick - this.lastBlow;
    }

    void tick() {
        this.age++;
    }

    /** Another attack follows right after the second cut. News of it can be a tick ahead of what this client shows of somebody else, and the cut must not get lost by that. */
    void endHook(Player player) {
        BladesFight.Act act = this.fight.act();
        if (act != null && act.isHook() && act.letGo() == 0 && act.time() < Timing.secondCuts(act.kind == BladesFight.Kind.FLY, act.far()) && player.level.getEntity(act.target()) instanceof LivingEntity target) {
            this.secondCut(player, act, target);
        }
    }

    /** Something has just begun: what has been heard and struck up to now belongs to what was before. */
    void begins(BladesAction action) {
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

    /** The blades have become hot, or cold again. */
    void chargeChanges(Player player, float charge, @Nullable BladesFight.Act act) {
        if (this.fight.isCharged() && !this.wasCharged) {
            if (!recorded(player, RelicSound.BLADES_CHARGED)) {
                sound(player, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.45F, 1.5F);
            }
        } else if (charge == 0.0F && this.lastCharge > 0.15F && (act == null || act.kind != BladesFight.Kind.WHEEL)) { // somebody has hit the player: all of it is gone
            if (!recorded(player, RelicSound.BLADES_COOLED)) {
                sound(player, SoundEvents.FIRE_EXTINGUISH, 0.35F, 1.2F);
            }
        }
        this.wasCharged = this.fight.isCharged();
        this.lastCharge = charge;
    }

    /** From the point of view of the player, who has the first blade in the main hand, into the world. */
    private static Vec3 intoTheWorld(Player player, Vec3 v, float yaw) {
        return Turn.y(-yaw).apply(PlayerPose.mirrored(v, player.getMainArm() == HumanoidArm.LEFT));
    }

    private static void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level.playLocalSound(player.getX(), player.getY() + 1.0D, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch * (0.95F + 0.1F * BladesFire.random().nextFloat()), false);
    }

    /** Plays the recording of this event. Returns whether there is one; otherwise Minecraft's sounds stand in for it. */
    private static boolean recorded(Player player, RelicSound sound) {
        return Recordings.play(sound.get(), SoundSource.PLAYERS, player.position().add(0.0D, 1.0D, 0.0D), 1.0D);
    }

    /** Whatever is due in this tick. */
    void strike(Player player, BladesFight.Act act, @Nullable LivingEntity target) {
        switch (act.kind) {
            case CUTS -> this.cut(player, act);
            case PULL, FLY, MISS -> this.hook(player, act, target);
            case GUEST -> {
            }
            case WHEEL -> wheel(player, act);
        }
    }

    private static void wheel(Player player, BladesFight.Act act) {
        if (act.passed(1.0D)) {
            recorded(player, RelicSound.BLADES_WHEEL_START);
        }
        if (act.letGo() == 0) {
            if (Timing.whizzesPast(act.before(), act.time()) && !recorded(player, RelicSound.BLADES_WHEEL_SPIN)) {
                whoosh(player, 0.55F + 0.008F * (float) act.time());
            }
        } else if (act.isStriking()) {
            int strikes = Timing.strikes(act.letGo());
            if (act.passed(Math.max(act.letGo() + 1.0D, strikes - 5.0D))) {
                recorded(player, RelicSound.BLADES_WHEEL_BLOW);
            }
            if (act.passed(strikes - 2.0D) && !Recordings.has(RelicSound.BLADES_WHEEL_BLOW.get())) {
                whoosh(player, 0.6F);
            }
        }
    }

    private static void whoosh(Player player, float pitch) {
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, pitch);
        sound(player, SoundEvents.FIRECHARGE_USE, 0.22F, 0.8F);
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
                sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, last ? 1.0F : 0.7F, last ? 0.65F : 0.85F + 0.07F * cut);
                sound(player, SoundEvents.FIRECHARGE_USE, last ? 0.35F : 0.18F, last ? 0.9F : 1.3F);
            }
        }
        BladesTargets.cuts(player, act, (cut, target) -> {
            boolean isFirst = this.cutInto.stream().noneMatch(before -> before.number == cut);
            if (!this.cutInto.add(new Cut(target.getId(), cut))) {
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
            BladesFire.sparks(place, intoTheWorld(player, new Vec3(aside, cut == 3 || cut == 4 ? 0.6D : -0.2D, 0.5D), player.getYRot()).scale(0.9D), last ? 16 : 10);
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
            sound(player, SoundEvents.TRIDENT_THROW, 0.7F, 0.8F);
            sound(player, SoundEvents.CHAIN_PLACE, 0.9F, 0.8F);
        }
        boolean brokenOff = act.letGo() > 0;
        if (!misses && !brokenOff) {
            if (act.passed(Timing.jerks(fly, act.far())) && !recorded(player, RelicSound.BLADES_HOOK_PULL)) {
                chain(player);
            }
            if (act.passed(Timing.secondCuts(fly, act.far()) - 2.0D)) {
                recorded(player, RelicSound.BLADES_HOOK_SWING);
            }
            if (act.passed(Timing.secondCuts(fly, act.far()))) {
                recorded(player, RelicSound.BLADES_HOOK_BACK);
            }
        } else if (act.passed(misses ? 14.0D : Math.max(Timing.mayLetGo(fly, act.far()) + 1.0D, act.letGo())) && !recorded(player, RelicSound.BLADES_HOOK_BACK)) {
            chain(player);
        }
        if (target == null) {
            return;
        }
        Vec3 place = HookedTarget.stuckAt(player.position(), target, 1.0F);
        Vec3 back = player.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        if (act.passed(Timing.hookCuts(fly, act.far()))) {
            BladesFire.sparks(place, back.scale(0.3D).add(0.0D, 0.1D, 0.0D), 14);
            if (!recorded(player, RelicSound.BLADES_HOOK_HIT)) {
                sound(player, SoundEvents.TRIDENT_HIT, 0.8F, 0.9F);
            }
            this.lastBlow = this.age;
        }
        if (act.letGo() == 0 && act.passed(Timing.secondCuts(fly, act.far()))) {
            this.secondCut(player, act, target);
        }
    }

    private static void chain(Player player) {
        sound(player, SoundEvents.CHAIN_HIT, 0.9F, 0.7F);
        sound(player, SoundEvents.CHAIN_BREAK, 0.6F, 0.75F);
    }

    private void secondCut(Player player, BladesFight.Act act, LivingEntity target) {
        boolean fly = act.kind == BladesFight.Kind.FLY;
        if (target.isAlive() && BladesTargets.hasArrived(player, target)) {
            Vec3 place = HookedTarget.stuckAt(player.position(), target, 1.0F);
            BladesFire.sparks(place, intoTheWorld(player, new Vec3(fly ? -0.8D : -1.0D, 0.1D, fly ? 0.5D : 0.35D), act.yaw()), 16);
            BladesFire.burst(place, fly ? 1.05D : 0.8D);
            if (!recorded(player, RelicSound.BLADES_HOOK_CUT)) {
                sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.7F);
            }
            this.fight.secondHits();
            this.lastBlow = this.age;
        }
    }
}
