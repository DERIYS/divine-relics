package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import com.deriys.divinerelics.runic.strikes.CycloneOfChaos;
import com.deriys.divinerelics.runic.strikes.HeliosFlare;
import com.deriys.divinerelics.runic.strikes.MeteoricSlam;
import com.deriys.divinerelics.runic.strikes.NemeanCrush;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Fire: the runic attacks of the Blades of Chaos. */
@OnlyIn(Dist.CLIENT)
final class BladesEffects implements AttackEffects {
    static final BladesEffects INSTANCE = new BladesEffects();
    static final ResourceLocation BURNT = new ResourceLocation("block/blackstone");
    private static final boolean[] BOTH = {true, false};

    /** What a flare that has bitten into somebody burns in. */
    private static final class Bite {
        private Vec3 place;
        private boolean over;
    }

    /** So many ticks before a burning piece lands one hears it rush down. The recording is loudest right before that. */
    private static final int PIECE_RUSHES = 10;

    private final MeteorStones stones = new MeteorStones();
    private final Map<Player, Bite> bites = new WeakHashMap<>();
    private final Map<Player, boolean[]> flying = new WeakHashMap<>();

    @Override
    public void tick(Performer performer, RunicAttack attack, int time) {
        switch (attack) {
            case CYCLONE_OF_CHAOS -> cyclone(performer, time);
            case HELIOS_FLARE -> helios(performer, time);
            case NEMEAN_CRUSH -> nemean(performer, time);
            case METEORIC_SLAM -> meteoric(performer, time);
            default -> {
            }
        }
    }

    /** Sparks and small flames that break out of the blades while they are being heated. */
    private static void kindle(Performer performer, double strong, int count) {
        for (boolean right : BOTH) {
            Performer.Held blade = performer.weapon(right);
            for (int i = 0; i < many(count); i++) {
                Vec3 place = blade.along(0.25D + 0.7D * some()).add(blade.edge().scale(0.08D));
                ember(place, new Vec3(both() * 0.03D, 0.03D + 0.05D * some(), both() * 0.03D), 7.0D + 8.0D * some(), 0.04D + 0.04D * some());
                if (some() < 0.6D * strong) {
                    dash(place, new Vec3(both() * 0.14D, 0.06D + 0.16D * some(), both() * 0.14D), Tone.FIRE.color(i), 8.0D + 6.0D * some(), 0.018D, 1.5D);
                }
            }
            flare(blade.along(0.6D), 0.55D + 0.35D * strong, FIRE, 3.0D, 0.3D + 0.45D * strong);
        }
    }

    private static void impact(Vec3 place, boolean large) {
        FireWheelEffects.burn(RunicEffects.level(), place, large);
        BladesFire.sparks(place.add(0.0D, 0.1D, 0.0D), new Vec3(0.0D, 0.5D, 0.0D), 14);
        stones(place, 10, 0.14D);
        RunicEffects.sound(place, SoundEvents.ANVIL_LAND, 0.4D, 0.55D);
    }

    // ---------------------------------------------------------------- Cyclone of Chaos

    private static void cyclone(Performer performer, int time) {
        Vec3 feet = performer.feet();
        double far = CycloneOfChaos.FAR;
        if (time > 1 && time < 16) {
            kindle(performer, time / 15.0D, 2);
            if (time % 3 == 0) {
                lights(feet, 1.6D + 0.12D * time, FIRE, 8.0D, 0.3D + 0.02D * time);
                puffs(feet, 1, 0.06D);
            }
        }
        if (time == 4) {
            RunicEffects.sound(feet, SoundEvents.CHAIN_PLACE, 1.0D, 0.7D);
        }
        if (time == 16) {
            puffs(feet, 12, 0.16D);
            stones(feet, 6, 0.14D);
            lights(feet, 5.0D, FIRE, 14.0D, 0.8D);
            RunicEffects.sound(feet, SoundEvents.FIRECHARGE_USE, 0.8D, 0.6D);
        }
        if (time < CycloneOfChaos.BEGINS || time > CycloneOfChaos.ENDS) {
            return;
        }
        double pace = Curves.smooth((time - 17.0D) / 12.0D) * Curves.smooth((62.0D - time) / 6.0D);
        if (time % 4 == 0) {
            lights(feet, far + 2.2D, FIRE, 8.0D, 0.55D * pace);
        }
        if (time % 4 == 1) {
            RunicEffects.sound(feet, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5D + 0.3D * pace, 0.55D + 0.35D * pace);
            RunicEffects.sound(feet, SoundEvents.CHAIN_HIT, 0.4D, 0.8D + 0.4D * pace);
        }
        double yaw = performer.act().yaw();
        double side = CycloneOfChaos.side(performer.player());
        for (int blade = 0; blade < 2; blade++) {
            double angle = (side * (CycloneOfChaos.angle(time - 1.2D) + blade * 180.0D) - yaw) * Mth.DEG_TO_RAD;
            Vec3 out = new Vec3(Math.sin(angle), 0.0D, Math.cos(angle));
            Vec3 along = Wielder.left(out).scale(side);
            for (int i = 0; i < 2; i++) {
                double behind = angle - side * i * 17.0D * some() * Mth.DEG_TO_RAD;
                Vec3 place = RunicEffects.onGround(feet.add(new Vec3(Math.sin(behind), 0.0D, Math.cos(behind)).scale(far + 0.15D + 0.4D * both())).add(both() * 0.1D, 0.0D, both() * 0.1D));
                flame(place, 5.0D + 4.0D * some(), (0.85D + 0.6D * some()) * (0.5D + 0.5D * pace), 0.66D);
            }
            for (int i = 0; i < many(4.0D); i++) {
                Vec3 place = feet.add(out.scale(far * (0.55D + 0.65D * some()))).add(0.0D, 0.6D + 0.7D * some(), 0.0D);
                dash(place, along.scale(0.30D + 0.22D * some()).add(out.scale(0.10D * some())).add(0.0D, 0.03D + 0.10D * some(), 0.0D), Tone.FIRE.color(i), 8.0D + 7.0D * some(), 0.012D, 1.9D);
            }
            ember(feet.add(out.scale(far * (0.4D + 0.7D * some()))).add(0.0D, 0.7D + 0.6D * some(), 0.0D), along.scale(0.12D).add(0.0D, 0.03D, 0.0D), 9.0D + 6.0D * some(), 0.06D + 0.04D * some());
            flare(feet.add(out.scale(far + 0.3D)).add(0.0D, 0.95D, 0.0D), 0.95D, FIRE, 3.0D, 0.55D * pace);
        }
        if (time == CycloneOfChaos.LAST_TURN) { // the last turn lets the fire go
            RunicEffects.shake(feet, 0.4D);
            RunicEffects.sound(feet, SoundEvents.GENERIC_EXPLODE, 0.6D, 1.2D);
            RunicEffects.sound(feet, SoundEvents.FIRECHARGE_USE, 1.0D, 0.5D);
            wave(feet, performer.ahead(), CycloneOfChaos.FIRE, Tone.FIRE, 0.9D, 0.0D, 1.0D, 1.0D, 7);
            crown(feet.add(0.0D, 0.2D, 0.0D), Tone.FIRE, 60, 4.4D, 0.25D, far * 0.7D, 0.045D, 1.1D, 11.0D);
        }
    }

    // ---------------------------------------------------------------- Helios Flare

    /** Between both hands, a little ahead. */
    private static Vec3 between(Performer performer) {
        return performer.weapon(true).grip().add(performer.weapon(false).grip()).scale(0.5D).add(performer.look().scale(0.34D));
    }

    private static void helios(Performer performer, int time) {
        Vec3 feet = performer.feet();
        Vec3 look = performer.look();
        if (time <= 1 || time >= HeliosFlare.FIRES) {
            return;
        }
        Vec3 middle = between(performer);
        if (time < HeliosFlare.BANGS) {
            kindle(performer, 0.35D + 0.5D * time / HeliosFlare.BANGS, 1);
        } else if (time == HeliosFlare.BANGS) { // the blades are banged together
            RunicEffects.shake(feet, 0.4D);
            RunicEffects.sound(feet, SoundEvents.ANVIL_PLACE, 0.7D, 1.3D);
            RunicEffects.sound(feet, SoundEvents.FIRECHARGE_USE, 1.0D, 0.9D);
            flare(middle, 2.3D, HOT, 6.0D, 1.0D);
            flare(middle, 1.2D, PURE, 3.0D, 1.0D);
            sparkBall(middle, 1.8D, 70, Tone.FIRE, look.scale(0.4D), 10.0D);
            wheel(middle, look, 1.2D, Tone.FIRE, 6.0D, 26);
            lights(feet, 3.6D, FIRE, 12.0D, 1.0D);
            for (int i = 0; i < many(44.0D); i++) {
                dash(middle, new Vec3(both(), both() * 0.8D + 0.25D, both()).normalize().scale(0.22D + 0.42D * some()), Tone.FIRE.color(i), 12.0D + 12.0D * some(), 0.034D, 1.9D);
            }
            BladesFire.sparks(middle, look.scale(0.5D), 20);
        } else if (time <= 24) { // they press on each other, and the fire grows
            double strong = Curves.smooth((time - HeliosFlare.BANGS) / 11.0D);
            for (int i = 0; i < many(4.0D + 4.0D * strong); i++) {
                Vec3 out = around(some() * Mth.TWO_PI);
                dash(middle.add(out.scale(0.08D)), out.scale(0.05D + 0.13D * some()).add(0.0D, -0.02D - 0.10D * some(), 0.0D), Tone.FIRE.color(i), 10.0D + 8.0D * some(), 0.020D, 1.7D);
            }
            dash(middle, new Vec3(both() * 0.12D, 0.14D + 0.16D * some(), both() * 0.12D), Tone.FIRE.color(time), 9.0D + 7.0D * some(), 0.03D, 1.5D);
            gather(middle, Tone.FIRE, 2, 0.8D);
            if (time % 2 == 1) {
                lights(feet, 1.8D + 1.6D * strong, FIRE, 6.0D, 0.35D + 0.35D * strong);
            }
            if (time % 4 == 0) {
                RunicEffects.sound(feet, SoundEvents.FIRE_AMBIENT, 1.0D, 0.8D + 0.5D * strong);
                RunicEffects.sound(feet, SoundEvents.GRINDSTONE_USE, 0.25D, 1.5D);
            }
        } else {
            gather(middle, Tone.FIRE, 3, 1.1D);
            if (time == 29) {
                flare(feet.add(0.0D, 1.0D, 0.0D), 1.5D, HOT, 4.0D, 0.8D);
            }
        }
    }

    private void fly(Player player, Vec3 from, Vec3 to) {
        Vec3 whole = to.subtract(from);
        double far = whole.length();
        Vec3 way = whole.normalize();
        double fast = HeliosFlare.SPEED;
        boolean[] arrived = {false};
        this.flying.put(player, arrived);
        RunicEffects.shake(from, 0.45D);
        RunicEffects.sound(from, SoundEvents.FIRECHARGE_USE, 1.4D, 0.7D);
        RunicEffects.sound(from, SoundEvents.GENERIC_EXPLODE, 0.4D, 1.5D);
        BladesFire.sparks(from, way.scale(0.6D), 18);
        sparkBall(from.add(way.scale(0.3D)), 1.5D, 46, Tone.FIRE, way.scale(0.9D), 8.0D);
        flare(from.add(way.scale(0.3D)), 2.0D, FIRE, 7.0D, 1.0D);
        wheel(from.add(way.scale(0.4D)), way, 1.3D, Tone.FIRE, 7.0D, 24);
        puffs(player.position(), 8, 0.14D);
        lights(player.position(), 3.2D, FIRE, 12.0D, 0.9D);
        double seed = some() * 50.0D;
        int life = (int) Math.ceil(far / fast) + 1;
        RunicEffects.solid(life, 0.0D, (canvas, age, part) -> {
            double done = age * fast;
            if (!arrived[0] && done < far) {
                Vec3[] tail = new Vec3[9];
                for (int i = 0; i < tail.length; i++) {
                    tail[i] = from.add(way.scale(Math.max(0.0D, done - i * 0.55D) - i * 1.0E-3D));
                }
                canvas.band(tail, u -> 0.30D * (1.0D - 0.8D * u), u -> 1.0D - u, seed, FireColors.FIRE, 16.0D);
                canvas.fireBall(tail[0], 0.36D, age, true);
            }
        });
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            if (!arrived[0] && age * fast < far) {
                canvas.glow(from.add(way.scale(age * fast)), 1.5D, FIRE, 1.0D);
            }
        });
        RunicEffects.every(life - 1, age -> {
            for (int i = 0; !arrived[0] && i < many(5.0D); i++) {
                Vec3 place = from.add(way.scale(Math.min(far, fast * (age - some()))));
                ember(place.add(any(0.14D)), way.scale(0.1D).add(any(0.03D)), 7.0D + 8.0D * some(), 0.05D + 0.05D * some());
                if (i % 2 == 0) {
                    dash(place, way.scale(-0.1D).add(any(0.12D)), Tone.FIRE.color(i), 8.0D, 0.02D, 1.5D);
                }
            }
        });
    }

    /** It bites into somebody, burns there and throws sparks. */
    private void bite(Player player, LivingEntity target, Vec3 place, Vec3 way) {
        boolean[] arrived = this.flying.get(player);
        if (arrived != null) {
            arrived[0] = true;
        }
        Bite bite = new Bite();
        bite.place = place;
        this.bites.put(player, bite);
        Vec3 inside = target == null ? Vec3.ZERO : place.subtract(target.position());
        FireWheelEffects.blast(RunicEffects.level(), player, place, 0.9D, 0.7D, way);
        sparkBall(place, 2.0D, 60, Tone.FIRE, way.scale(-0.5D), 10.0D);
        flare(place, 2.2D, FIRE, 8.0D, 1.0D);
        lights(place, 3.0D, FIRE, 16.0D, 0.9D);
        RunicEffects.shake(place, 0.45D);
        RunicEffects.sound(place, SoundEvents.FIRECHARGE_USE, 1.2D, 0.6D);
        int fuse = HeliosFlare.FUSE;
        RunicEffects.solid(fuse, 0.0D, (canvas, age, part) -> {
            if (!bite.over) {
                canvas.fireBall(target == null || !target.isAlive() ? bite.place : target.getPosition(canvas.partialTick).add(inside), 0.24D + 0.05D * Math.sin(canvas.now() * 2.2D) + 0.012D * age, age, false);
            }
        });
        RunicEffects.light(fuse, 0.0D, (canvas, age, part) -> {
            if (!bite.over) {
                canvas.glow(target == null || !target.isAlive() ? bite.place : target.getPosition(canvas.partialTick).add(inside), 1.25D + 0.05D * age, FIRE, 0.9D);
            }
        });
        RunicEffects.every(fuse - 1, age -> {
            if (target != null && target.isAlive()) {
                bite.place = target.position().add(inside);
            }
            for (int i = 0; !bite.over && i < many(5.0D); i++) {
                Vec3 out = any(1.0D).add(0.0D, 0.3D, 0.0D).normalize();
                dash(bite.place.add(out.scale(0.2D)), out.scale(0.16D + 0.22D * some()), Tone.FIRE.color(i), 8.0D + 8.0D * some(), 0.028D, 1.6D);
            }
            if (age % 5 == 3) {
                BladesFire.burst(bite.place.add(any(0.6D)), 0.5D);
                RunicEffects.sound(bite.place, SoundEvents.FIRE_AMBIENT, 1.2D, 1.4D);
            }
        });
    }

    // ---------------------------------------------------------------- Nemean Crush

    private static void nemean(Performer performer, int time) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        Vec3 left = Wielder.left(ahead);
        if (time > 1 && time < 9) {
            kindle(performer, time / 8.0D, 2);
        }
        if (time == 9) {
            RunicEffects.sound(feet, SoundEvents.TRIDENT_THROW, 0.9D, 0.7D);
            RunicEffects.sound(feet, SoundEvents.CHAIN_PLACE, 1.0D, 0.7D);
        }
        if (time == NemeanCrush.SPREAD) {
            for (boolean right : BOTH) {
                Vec3 place = RunicEffects.onGround(performer.weapon(right).along(0.5D));
                BladesFire.sparks(place, new Vec3(0.0D, 0.5D, 0.0D), 14);
                stones(place, 8, 0.12D);
                crown(place, Tone.FIRE, 20, 1.6D, 0.7D, 0.15D, 0.03D, 0.6D, 8.0D);
                lights(place, 2.0D, FIRE, 12.0D, 0.8D);
            }
        }
        if (time > 12 && time < 30) { // the chains are taut and glow hotter and hotter, the ground under them begins to smoke
            double strong = (time - 12.0D) / 18.0D;
            for (boolean right : BOTH) {
                Performer.Held blade = performer.weapon(right);
                for (int i = 0; i < many(1.0D + 2.0D * strong); i++) {
                    Vec3 place = blade.chain().apply(some());
                    ember(place, new Vec3(both() * 0.03D, 0.05D * some(), both() * 0.03D), 7.0D + 6.0D * some(), 0.045D);
                    if (some() < strong) {
                        dash(place, new Vec3(both() * 0.10D, 0.08D + 0.12D * some(), both() * 0.10D), Tone.FIRE.color(i), 8.0D, 0.018D, 1.5D);
                    }
                }
                if (time % 4 == 0) {
                    lights(feet.add(left.scale(right ? -4.0D : 4.0D)), 2.4D, FIRE, 8.0D, 0.18D + 0.4D * strong);
                }
            }
            if (time % 3 == 0) {
                puffs(feet, 1, 0.05D);
                lights(feet, 1.5D + 1.5D * strong, FIRE, 7.0D, 0.2D + 0.3D * strong);
            }
            if (time % 5 == 0) {
                RunicEffects.sound(feet, SoundEvents.CHAIN_STEP, 1.0D, 0.6D + 0.4D * strong);
            }
        }
        if (time > 28 && time < NemeanCrush.CRUSHES) {
            for (boolean right : BOTH) {
                Performer.Held blade = performer.weapon(right);
                for (int i = 0; i < many(4.0D); i++) {
                    dash(blade.along(0.8D * some()), new Vec3(both() * 0.2D, 0.06D + 0.12D * some(), both() * 0.2D), Tone.FIRE.color(i), 9.0D + 6.0D * some(), 0.018D, 1.5D);
                }
                flare(blade.along(0.5D), 1.3D, FIRE, 4.0D, 0.8D);
                flame(blade.grip().add(0.0D, -0.3D, 0.0D), 7.0D, 0.9D, 0.6D);
            }
        }
        if (time == NemeanCrush.CRUSHES) {
            Vec3 place = RunicEffects.onGround(feet.add(ahead.scale(NemeanCrush.AHEAD)));
            double size = 2.9D;
            impact(place, true);
            inferno(performer.player(), place, size, 1.0D, 1.05D, ahead);
            crown(place.add(0.0D, 0.1D, 0.0D), Tone.FIRE, 50, 5.6D, 0.10D, 1.0D, 0.055D, 1.6D, 10.0D);
            wave(place, ahead, new Wave.Shape(0.8D, 4.6D, 1.1D, 180.0D, 2.4D), Tone.FIRE, 1.0D, 0.0D, 1.0D, 1.0D, 6);
            lumps(place, 12, 0.30D, 0.5D, 0.2D, 0.6D, BURNT);
            RunicEffects.shake(place, 1.2D);
            RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 1.8D, 0.6D);
            RunicEffects.sound(place, SoundEvents.ANVIL_LAND, 0.6D, 0.5D);
        }
    }

    /** It is heard also if the attack has a recording, which can not know when it comes down. */
    private static void piece(Player player, Vec3 from, Vec3 to, int flies) {
        streamer(from.add(0.0D, 0.9D, 0.0D), to, flies, 0.20D, 9.0D);
        RunicEffects.after(flies - PIECE_RUSHES, () -> Recordings.play(RelicSound.RUNIC_NEMEAN_CRUSH_PIECE_FALL.get(), SoundSource.PLAYERS, to, 1.0D));
        RunicEffects.after(flies, () -> {
            inferno(player, to, 0.85D, 0.7D, 0.95D, UP);
            FireWheelEffects.burn(RunicEffects.level(), to, false);
            RunicEffects.shake(to, 0.2D);
            Recordings.playAnyway(RelicSound.RUNIC_NEMEAN_CRUSH_PIECE_LAND.get(), SoundSource.PLAYERS, to, 1.0D);
        });
    }

    // ---------------------------------------------------------------- Meteoric Slam

    private void meteoric(Performer performer, int time) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        if (time > 1 && time < 9) {
            kindle(performer, time / 8.0D, 3);
            if (time % 3 == 0) {
                lights(feet, 1.6D + 0.15D * time, FIRE, 8.0D, 0.3D + 0.03D * time);
            }
        }
        if (time == 10) {
            RunicEffects.sound(feet, SoundEvents.TRIDENT_THROW, 0.9D, 0.6D);
            RunicEffects.sound(feet, SoundEvents.CHAIN_PLACE, 1.0D, 0.7D);
        }
        if (time == MeteoricSlam.STICKS) {
            RunicEffects.shake(feet, 0.7D);
            lights(feet, 6.0D, FIRE, 16.0D, 0.7D);
            RunicEffects.sound(feet, SoundEvents.GENERIC_EXPLODE, 0.8D, 0.7D);
        }
        if (time >= MeteoricSlam.STICKS && time <= MeteoricSlam.HEAVES) {
            double strong = (double) (time - MeteoricSlam.STICKS) / (MeteoricSlam.HEAVES - MeteoricSlam.STICKS);
            for (boolean right : BOTH) {
                Vec3 stuck = RunicEffects.onGround(MeteoricSlam.bladeBehind(feet, ahead, right ? -1 : 1));
                this.behind(performer, right, stuck, time, strong);
            }
        }
        if (time > MeteoricSlam.HEAVES && time < MeteoricSlam.SLAMS - 2) {
            for (boolean right : BOTH) {
                Performer.Held blade = performer.weapon(right);
                for (int i = 0; i < many(3.0D); i++) {
                    dash(blade.along(0.8D * some()), new Vec3(both() * 0.16D, 0.05D + 0.12D * some(), both() * 0.16D), Tone.FIRE.color(i), 9.0D + 6.0D * some(), 0.018D, 1.5D);
                }
                flare(blade.along(0.5D), 1.2D, FIRE, 4.0D, 0.7D);
            }
        }
        if (time > MeteoricSlam.STICKS && time < MeteoricSlam.SLAMS) { // the ground keeps shaking while the stones hang in the air
            double strong = (double) (time - MeteoricSlam.STICKS) / (MeteoricSlam.SLAMS - MeteoricSlam.STICKS);
            if (time % 5 == 0) {
                lights(feet.add(ahead.scale(3.0D)), 4.0D + 3.0D * strong, FIRE, 9.0D, 0.18D + 0.42D * strong);
                RunicEffects.shake(feet, 0.12D + 0.15D * strong);
                RunicEffects.sound(feet.add(ahead.scale(4.0D)), SoundEvents.GENERIC_EXPLODE, 0.25D + 0.2D * strong, 0.5D);
            }
            double start = Mth.atan2(ahead.x, ahead.z);
            for (int i = 0; i < many(2.0D); i++) {
                double angle = start + both() * 80.0D * Mth.DEG_TO_RAD;
                Vec3 place = RunicEffects.onGround(feet.add(new Vec3(Math.sin(angle), 0.0D, Math.cos(angle)).scale(1.5D + 7.5D * some())));
                ember(place.add(0.0D, 0.05D, 0.0D), new Vec3(0.0D, 0.06D + 0.08D * some(), 0.0D), 18.0D + 10.0D * some(), 0.04D + 0.03D * some());
            }
        }
        if (time == MeteoricSlam.SLAMS) {
            Vec3 place = RunicEffects.onGround(feet.add(ahead.scale(MeteoricSlam.SLAMS_AHEAD)));
            impact(place, true);
            FireWheelEffects.blast(RunicEffects.level(), performer.player(), place, 1.5D, 0.9D, ahead);
            BladesFire.sparks(place.add(0.0D, 0.1D, 0.0D), new Vec3(0.0D, 0.6D, 0.0D), 20);
            crown(place, Tone.FIRE, 84, 4.0D, 0.8D, 0.3D, 0.045D, 1.65D, 11.0D);
            crown(feet, Tone.FIRE, 64, 8.0D, 0.05D, 1.1D, 0.05D, 1.3D, 11.0D);
            wave(feet, ahead, new Wave.Shape(0.9D, 6.9D, 0.95D, 180.0D, 2.4D), Tone.FIRE, 0.82D, 0.0D, 1.0D, 1.0D, 5);
            flare(place.add(0.0D, 0.4D, 0.0D), 3.75D, FIRE, 8.0D, 1.0D);
            lights(feet, 8.25D, FIRE, 22.0D, 1.0D);
            puffs(place, 14, 0.18D);
            RunicEffects.shake(place, 1.05D);
            RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 1.4D, 0.7D);
        }
    }

    /** One of the blades sticks in the ground behind the player, and the chain is under strain. */
    private void behind(Performer performer, boolean right, Vec3 place, int time, double strong) {
        if (time == MeteoricSlam.STICKS) {
            impact(place, false);
            crown(place, Tone.FIRE, 30, 2.0D, 0.8D, 0.2D, 0.038D, 0.8D, 10.0D);
            flare(place.add(0.0D, 0.3D, 0.0D), 1.6D, FIRE, 7.0D, 1.0D);
            lights(place, 2.8D, FIRE, 18.0D, 0.9D);
            puffs(place, 9, 0.15D);
            lumps(place, 4, 0.24D, 0.34D, 0.13D, 0.6D, BURNT);
            return;
        }
        if (time == MeteoricSlam.HEAVES) {
            crown(place, Tone.FIRE, 44, 3.0D, 1.0D, 0.25D, 0.045D, 1.1D, 11.0D);
            flare(place.add(0.0D, 0.4D, 0.0D), 2.1D, FIRE, 8.0D, 1.0D);
            lights(place, 3.6D, FIRE, 16.0D, 1.0D);
            lumps(place, 8, 0.30D, 0.46D, 0.14D, 0.6D, BURNT);
            stones(place, 12, 0.19D);
            puffs(place, 10, 0.18D);
            RunicEffects.sound(place, SoundEvents.CHAIN_BREAK, 1.0D, 0.6D);
            return;
        }
        Performer.Held blade = performer.weapon(right);
        for (int i = 0; i < many(1.0D + 3.0D * strong); i++) {
            Vec3 link = blade.chain().apply(0.15D + 0.85D * some());
            ember(link, new Vec3(both() * 0.03D, 0.03D + 0.06D * some(), both() * 0.03D), 8.0D + 7.0D * some(), 0.035D + 0.04D * strong);
            if (some() < strong) {
                dash(link, new Vec3(both() * 0.12D, 0.06D + 0.14D * some(), both() * 0.12D), Tone.FIRE.color(i), 8.0D + 6.0D * some(), 0.018D, 1.5D);
            }
        }
        if (time % 2 == 0) {
            flare(place.add(0.0D, 0.2D, 0.0D), 0.7D + 0.8D * strong, FIRE, 3.0D, 0.3D + 0.5D * strong);
            stones(place, 1, 0.06D + 0.08D * strong);
        }
        if (time % 4 == 0) {
            lights(place, 1.8D + 1.6D * strong, FIRE, 8.0D, 0.25D + 0.45D * strong);
            if (right) {
                RunicEffects.sound(performer.feet(), SoundEvents.CHAIN_STEP, 1.0D, 0.6D + 0.4D * strong);
            }
        }
        for (int i = 0; i < many(2.0D * strong); i++) {
            dash(place, new Vec3(both() * 0.16D, 0.12D + 0.2D * some(), both() * 0.16D), Tone.FIRE.color(i), 10.0D, 0.018D, 1.5D);
        }
    }

    // ---------------------------------------------------------------- every frame

    @Override
    public void draw(Performer performer, RunicAttack attack, Canvas canvas, double time) {
        if (attack != RunicAttack.HELIOS_FLARE || time < HeliosFlare.BANGS || time > HeliosFlare.FIRES + 0.2D) {
            return;
        }
        boolean own = performer.isSeenByThemself(canvas);
        double grown = Curves.smooth((time - HeliosFlare.BANGS) / 12.0D);
        Vec3 middle = performer.shown(canvas, true).grip().add(performer.shown(canvas, false).grip()).scale(0.5D).add(performer.player().getViewVector(canvas.partialTick).scale(own ? 0.62D : 0.26D));
        middle = own ? middle.add(0.0D, 0.17D, 0.0D) : middle;
        double size = (0.06D + 0.17D * grown) * (own ? 0.8D : 1.0D) * (1.0D + 0.08D * Math.sin(canvas.now() * 2.1D));
        if (canvas.isSolid()) {
            canvas.fireBall(middle, size, canvas.now() % 40.0D, false);
        } else {
            canvas.glow(middle, size * 6.0D, FIRE, 0.55D + 0.45D * grown);
            canvas.glow(middle, size * 2.6D, HOT, 0.8D * grown);
        }
    }

    // ---------------------------------------------------------------- whom it hits

    @Override
    public void hear(Player player, RunicEvent event) {
        LivingEntity target = AttackEffects.target(player, event);
        switch (event.kind()) {
            case CYCLONE_HITS, BLADES_TEAR -> {
                Vec3 middle = AttackEffects.middle(target, event);
                BladesFire.sparks(middle, event.way().scale(0.7D), 12);
                sparkBall(middle, 1.4D, 34, Tone.FIRE, event.way(), 8.0D);
                BladesFire.burst(middle, 0.7D);
                flare(middle, 1.3D, FIRE, 5.0D, 0.9D);
                RunicEffects.sound(middle, SoundEvents.PLAYER_ATTACK_CRIT, 0.8D, 0.7D);
            }
            case FLARE_FLIES -> this.fly(player, event.place(), event.way());
            case FLARE_BITES -> this.bite(player, target, event.place(), event.way());
            case FLARE_BURSTS -> {
                Bite bite = this.bites.get(player);
                if (bite != null) {
                    bite.over = true;
                }
                inferno(player, event.place().subtract(0.0D, 0.3D, 0.0D), 2.0D, 1.0D, 1.1D, event.way());
                RunicEffects.shake(event.place(), 0.85D);
                RunicEffects.sound(event.place(), SoundEvents.GENERIC_EXPLODE, 1.4D, 0.8D);
            }
            case PIECE_FLIES -> piece(player, event.place(), event.way(), event.number());
            case STONE_RISES -> this.stones.rise(player, event);
            case STONE_FALLS -> this.stones.fall(player, event);
            default -> {
            }
        }
    }
}
