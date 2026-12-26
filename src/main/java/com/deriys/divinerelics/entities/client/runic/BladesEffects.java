package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import com.deriys.divinerelics.runic.strikes.CycloneOfChaos;
import com.deriys.divinerelics.runic.strikes.HeliosFlare;
import com.deriys.divinerelics.runic.strikes.MeteoricSlam;
import com.deriys.divinerelics.runic.strikes.NemeanCrush;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Fire: the runic attacks of the Blades of Chaos. */
@OnlyIn(Dist.CLIENT)
final class BladesEffects implements AttackEffects {
    static final BladesEffects INSTANCE = new BladesEffects();
    private static final ResourceLocation BURNT = new ResourceLocation("block/blackstone");
    private static final boolean[] BOTH = {true, false};

    /** A stone that hangs in the air until it falls. */
    private static final class Stone {
        private final Vec3 from;
        private final double high;
        private final double size;
        private final double late;
        private final double seed = some();
        private Vec3 to;
        private double falls = Double.MAX_VALUE;

        private Stone(Vec3 from, double high, double size, double late) {
            this.from = from;
            this.high = high;
            this.size = size;
            this.late = late;
        }

        private Vec3 hanging(double age, double now) {
            return this.from.add(0.0D, -0.3D + this.high * Curves.smooth((age - this.late) / 23.0D) + 0.12D * Math.sin(now * 0.18D + this.seed * 13.0D), 0.0D);
        }

        /** On its way down: faster and faster, a little aslant. */
        private Vec3 falling(double part) {
            return this.from.add(0.0D, this.high - 0.3D, 0.0D).lerp(this.to.add(0.0D, 0.2D, 0.0D), part * (0.35D + 0.65D * part));
        }
    }

    /** What a flare that has bitten into somebody burns in. */
    private static final class Bite {
        private Vec3 place;
        private boolean over;
    }

    private final Map<Player, Map<Integer, Stone>> stones = new WeakHashMap<>();
    private final Map<Player, Bite> bites = new WeakHashMap<>();
    private final Map<Player, boolean[]> flying = new WeakHashMap<>();

    @Override
    public void tick(Performer performer, RunicAttack attack, int x) {
        switch (attack) {
            case CYCLONE_OF_CHAOS -> cyclone(performer, x);
            case HELIOS_FLARE -> helios(performer, x);
            case NEMEAN_CRUSH -> nemean(performer, x);
            case METEORIC_SLAM -> meteoric(performer, x);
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

    private static void cyclone(Performer performer, int x) {
        Vec3 feet = performer.feet();
        double far = CycloneOfChaos.FAR;
        if (x > 1 && x < 16) {
            kindle(performer, x / 15.0D, 2);
            if (x % 3 == 0) {
                lights(feet, 1.6D + 0.12D * x, FIRE, 8.0D, 0.3D + 0.02D * x);
                puffs(feet, 1, 0.06D);
            }
        }
        if (x == 4) {
            RunicEffects.sound(feet, SoundEvents.CHAIN_PLACE, 1.0D, 0.7D);
        }
        if (x == 16) {
            puffs(feet, 12, 0.16D);
            stones(feet, 6, 0.14D);
            lights(feet, 5.0D, FIRE, 14.0D, 0.8D);
            RunicEffects.sound(feet, SoundEvents.FIRECHARGE_USE, 0.8D, 0.6D);
        }
        if (x < CycloneOfChaos.BEGINS || x > CycloneOfChaos.ENDS) {
            return;
        }
        double pace = Curves.smooth((x - 17.0D) / 12.0D) * Curves.smooth((62.0D - x) / 6.0D);
        if (x % 4 == 0) {
            lights(feet, far + 2.2D, FIRE, 8.0D, 0.55D * pace);
        }
        if (x % 4 == 1) {
            RunicEffects.sound(feet, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5D + 0.3D * pace, 0.55D + 0.35D * pace);
            RunicEffects.sound(feet, SoundEvents.CHAIN_HIT, 0.4D, 0.8D + 0.4D * pace);
        }
        double yaw = performer.act().yaw();
        double side = CycloneOfChaos.side(performer.player());
        for (int blade = 0; blade < 2; blade++) {
            double angle = (side * (CycloneOfChaos.angle(x - 1.2D) + blade * 180.0D) - yaw) * Mth.DEG_TO_RAD;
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
        if (x == CycloneOfChaos.LAST_TURN) { // the last turn lets the fire go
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

    private static void helios(Performer performer, int x) {
        Vec3 feet = performer.feet();
        Vec3 look = performer.look();
        if (x <= 1 || x >= HeliosFlare.FIRES) {
            return;
        }
        Vec3 middle = between(performer);
        if (x < HeliosFlare.BANGS) {
            kindle(performer, 0.35D + 0.5D * x / HeliosFlare.BANGS, 1);
        } else if (x == HeliosFlare.BANGS) { // the blades are banged together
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
        } else if (x <= 24) { // they press on each other, and the fire grows
            double strong = Curves.smooth((x - HeliosFlare.BANGS) / 11.0D);
            for (int i = 0; i < many(4.0D + 4.0D * strong); i++) {
                Vec3 out = around(some() * Mth.TWO_PI);
                dash(middle.add(out.scale(0.08D)), out.scale(0.05D + 0.13D * some()).add(0.0D, -0.02D - 0.10D * some(), 0.0D), Tone.FIRE.color(i), 10.0D + 8.0D * some(), 0.020D, 1.7D);
            }
            dash(middle, new Vec3(both() * 0.12D, 0.14D + 0.16D * some(), both() * 0.12D), Tone.FIRE.color(x), 9.0D + 7.0D * some(), 0.03D, 1.5D);
            gather(middle, Tone.FIRE, 2, 0.8D);
            if (x % 2 == 1) {
                lights(feet, 1.8D + 1.6D * strong, FIRE, 6.0D, 0.35D + 0.35D * strong);
            }
            if (x % 4 == 0) {
                RunicEffects.sound(feet, SoundEvents.FIRE_AMBIENT, 1.0D, 0.8D + 0.5D * strong);
                RunicEffects.sound(feet, SoundEvents.GRINDSTONE_USE, 0.25D, 1.5D);
            }
        } else {
            gather(middle, Tone.FIRE, 3, 1.1D);
            if (x == 29) {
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

    private static void nemean(Performer performer, int x) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        Vec3 left = Wielder.left(ahead);
        if (x > 1 && x < 9) {
            kindle(performer, x / 8.0D, 2);
        }
        if (x == 9) {
            RunicEffects.sound(feet, SoundEvents.TRIDENT_THROW, 0.9D, 0.7D);
            RunicEffects.sound(feet, SoundEvents.CHAIN_PLACE, 1.0D, 0.7D);
        }
        if (x == NemeanCrush.SPREAD) {
            for (boolean right : BOTH) {
                Vec3 place = RunicEffects.onGround(performer.weapon(right).along(0.5D));
                BladesFire.sparks(place, new Vec3(0.0D, 0.5D, 0.0D), 14);
                stones(place, 8, 0.12D);
                crown(place, Tone.FIRE, 20, 1.6D, 0.7D, 0.15D, 0.03D, 0.6D, 8.0D);
                lights(place, 2.0D, FIRE, 12.0D, 0.8D);
            }
        }
        if (x > 12 && x < 30) { // the chains are taut and glow hotter and hotter, the ground under them begins to smoke
            double strong = (x - 12.0D) / 18.0D;
            for (boolean right : BOTH) {
                Performer.Held blade = performer.weapon(right);
                for (int i = 0; i < many(1.0D + 2.0D * strong); i++) {
                    Vec3 place = blade.chain().apply(some());
                    ember(place, new Vec3(both() * 0.03D, 0.05D * some(), both() * 0.03D), 7.0D + 6.0D * some(), 0.045D);
                    if (some() < strong) {
                        dash(place, new Vec3(both() * 0.10D, 0.08D + 0.12D * some(), both() * 0.10D), Tone.FIRE.color(i), 8.0D, 0.018D, 1.5D);
                    }
                }
                if (x % 4 == 0) {
                    lights(feet.add(left.scale(right ? -4.0D : 4.0D)), 2.4D, FIRE, 8.0D, 0.18D + 0.4D * strong);
                }
            }
            if (x % 3 == 0) {
                puffs(feet, 1, 0.05D);
                lights(feet, 1.5D + 1.5D * strong, FIRE, 7.0D, 0.2D + 0.3D * strong);
            }
            if (x % 5 == 0) {
                RunicEffects.sound(feet, SoundEvents.CHAIN_STEP, 1.0D, 0.6D + 0.4D * strong);
            }
        }
        if (x > 28 && x < NemeanCrush.CRUSHES) {
            for (boolean right : BOTH) {
                Performer.Held blade = performer.weapon(right);
                for (int i = 0; i < many(4.0D); i++) {
                    dash(blade.along(0.8D * some()), new Vec3(both() * 0.2D, 0.06D + 0.12D * some(), both() * 0.2D), Tone.FIRE.color(i), 9.0D + 6.0D * some(), 0.018D, 1.5D);
                }
                flare(blade.along(0.5D), 1.3D, FIRE, 4.0D, 0.8D);
                flame(blade.grip().add(0.0D, -0.3D, 0.0D), 7.0D, 0.9D, 0.6D);
            }
        }
        if (x == NemeanCrush.CRUSHES) {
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

    private static void piece(Player player, Vec3 from, Vec3 to, int flies) {
        streamer(from.add(0.0D, 0.9D, 0.0D), to, flies, 0.20D, 9.0D);
        RunicEffects.after(flies, () -> {
            inferno(player, to, 0.85D, 0.7D, 0.95D, UP);
            FireWheelEffects.burn(RunicEffects.level(), to, false);
            RunicEffects.shake(to, 0.2D);
            RunicEffects.sound(to, SoundEvents.GENERIC_EXPLODE, 0.5D, 1.3D);
        });
    }

    // ---------------------------------------------------------------- Meteoric Slam

    private void meteoric(Performer performer, int x) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        if (x > 1 && x < 9) {
            kindle(performer, x / 8.0D, 3);
            if (x % 3 == 0) {
                lights(feet, 1.6D + 0.15D * x, FIRE, 8.0D, 0.3D + 0.03D * x);
            }
        }
        if (x == 10) {
            RunicEffects.sound(feet, SoundEvents.TRIDENT_THROW, 0.9D, 0.6D);
            RunicEffects.sound(feet, SoundEvents.CHAIN_PLACE, 1.0D, 0.7D);
        }
        if (x == MeteoricSlam.STICKS) {
            this.stones.put(performer.player(), new HashMap<>());
            RunicEffects.shake(feet, 0.7D);
            lights(feet, 6.0D, FIRE, 16.0D, 0.7D);
            RunicEffects.sound(feet, SoundEvents.GENERIC_EXPLODE, 0.8D, 0.7D);
        }
        if (x >= MeteoricSlam.STICKS && x <= MeteoricSlam.HEAVES) {
            double strong = (double) (x - MeteoricSlam.STICKS) / (MeteoricSlam.HEAVES - MeteoricSlam.STICKS);
            for (boolean right : BOTH) {
                Vec3 stuck = RunicEffects.onGround(MeteoricSlam.bladeBehind(feet, ahead, right ? -1 : 1));
                this.behind(performer, right, stuck, x, strong);
            }
        }
        if (x > MeteoricSlam.HEAVES && x < MeteoricSlam.SLAMS - 2) {
            for (boolean right : BOTH) {
                Performer.Held blade = performer.weapon(right);
                for (int i = 0; i < many(3.0D); i++) {
                    dash(blade.along(0.8D * some()), new Vec3(both() * 0.16D, 0.05D + 0.12D * some(), both() * 0.16D), Tone.FIRE.color(i), 9.0D + 6.0D * some(), 0.018D, 1.5D);
                }
                flare(blade.along(0.5D), 1.2D, FIRE, 4.0D, 0.7D);
            }
        }
        if (x > MeteoricSlam.STICKS && x < MeteoricSlam.SLAMS) { // the ground keeps shaking while the stones hang in the air
            double strong = (double) (x - MeteoricSlam.STICKS) / (MeteoricSlam.SLAMS - MeteoricSlam.STICKS);
            if (x % 5 == 0) {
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
        if (x == MeteoricSlam.SLAMS) {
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
    private void behind(Performer performer, boolean right, Vec3 place, int x, double strong) {
        if (x == MeteoricSlam.STICKS) {
            impact(place, false);
            crown(place, Tone.FIRE, 30, 2.0D, 0.8D, 0.2D, 0.038D, 0.8D, 10.0D);
            flare(place.add(0.0D, 0.3D, 0.0D), 1.6D, FIRE, 7.0D, 1.0D);
            lights(place, 2.8D, FIRE, 18.0D, 0.9D);
            puffs(place, 9, 0.15D);
            lumps(place, 4, 0.24D, 0.34D, 0.13D, 0.6D, BURNT);
            return;
        }
        if (x == MeteoricSlam.HEAVES) {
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
        if (x % 2 == 0) {
            flare(place.add(0.0D, 0.2D, 0.0D), 0.7D + 0.8D * strong, FIRE, 3.0D, 0.3D + 0.5D * strong);
            stones(place, 1, 0.06D + 0.08D * strong);
        }
        if (x % 4 == 0) {
            lights(place, 1.8D + 1.6D * strong, FIRE, 8.0D, 0.25D + 0.45D * strong);
            if (right) {
                RunicEffects.sound(performer.feet(), SoundEvents.CHAIN_STEP, 1.0D, 0.6D + 0.4D * strong);
            }
        }
        for (int i = 0; i < many(2.0D * strong); i++) {
            dash(place, new Vec3(both() * 0.16D, 0.12D + 0.2D * some(), both() * 0.16D), Tone.FIRE.color(i), 10.0D, 0.018D, 1.5D);
        }
    }

    /** A stone comes out of the ground, rises, hangs in the air and begins to glow. */
    private void rise(Player player, RunicEvent event) {
        Stone stone = new Stone(event.place(), event.way().x, event.way().y, event.way().z);
        this.stones.computeIfAbsent(player, key -> new HashMap<>()).put(event.number(), stone);
        ResourceLocation earth = earthAt(event.place());
        RunicEffects.after(stone.late, () -> {
            stones(stone.from, 6, 0.13D);
            crown(stone.from.add(0.0D, 0.04D, 0.0D), Tone.FIRE, 12, 1.1D, 0.5D, 0.15D, 0.026D, 0.5D, 7.0D);
        });
        double seed = some() * 60.0D;
        double longest = 90.0D;
        RunicEffects.solid(longest, 0.0D, (canvas, age, part) -> {
            double now = canvas.now();
            if (age < stone.late) {
                return;
            }
            if (now < stone.falls) {
                draw(canvas, stone, stone.hanging(age, now), stone.size, stone.seed * 360.0D + age * 4.0D, Curves.smooth((age - 13.0D) / 17.0D) * 0.85D, earth);
                return;
            }
            double since = now - stone.falls;
            double way = since / MeteoricSlam.FALLS;
            double fades = Curves.smooth((MeteoricSlam.FALLS + 8.0D - since) / 7.0D);
            if (fades <= 0.0D) {
                return;
            }
            Vec3 place = stone.falling(Math.min(1.0D, way));
            Vec3 top = stone.falling(0.0D).add(0.0D, 3.4D, 0.0D);
            Vec3[] column = new Vec3[9]; // of fire, which it leaves behind
            for (int i = 0; i < column.length; i++) {
                column[i] = place.lerp(top, i / 8.0D);
            }
            canvas.band(column, u -> stone.size * (0.62D + 0.35D * u) * (way < 1.0D ? 1.0D : 0.6D + 0.4D * fades), u -> (1.0D - 0.55D * u) * fades, seed, FireColors.FIRE, -14.0D);
            if (way < 1.0D) {
                draw(canvas, stone, place, stone.size * 1.1D, stone.seed * 360.0D + age * 14.0D, 1.0D, earth);
                for (int i = 0; i < 5; i++) {
                    double before = way - i * 0.06D;
                    if (before > 0.0D) {
                        canvas.fireBall(stone.falling(before), stone.size * (1.1D - i * 0.14D), age + i * 0.7D, true);
                    }
                }
            }
        });
        RunicEffects.light(longest, 0.0D, (canvas, age, part) -> {
            double now = canvas.now();
            if (now < stone.falls) {
                canvas.glow(stone.hanging(age, now), stone.size * 2.6D, FIRE, 0.65D * Curves.smooth((age - 13.0D) / 17.0D));
            } else if (now - stone.falls < MeteoricSlam.FALLS) {
                canvas.glow(stone.falling((now - stone.falls) / MeteoricSlam.FALLS), stone.size * 4.6D, FIRE, 1.0D);
            }
        });
    }

    /** A block with hot layers that glow through. */
    private static void draw(Canvas canvas, Stone stone, Vec3 place, double size, double turned, double hot, ResourceLocation earth) {
        Turn turn = Turn.y(turned).times(Turn.x(turned * 0.6D));
        int red = (int) Mth.lerp(hot, 255.0D, 190.0D);
        int other = (int) Mth.lerp(hot, 255.0D, 110.0D);
        int light = canvas.lightAt(place);
        canvas.box(place, turn, new Vec3(size, size * 0.8D, size * 0.9D), Canvas.sprite(hot > 0.35D ? BURNT : earth), red << 16 | other << 8 | other, light, stone.seed);
        double[][] layers = {{0.62D, 0.62D, 0.72D, 0.30D, 0.28D, 0.12D, 0.55D}, {0.7D, 0.5D, 0.62D, -0.22D, -0.26D, -0.18D, 0.8D}, {0.42D, 0.4D, 0.44D, -0.30D, 0.32D, 0.22D, 1.0D}};
        for (double[] layer : layers) {
            Vec3 middle = place.add(turn.apply(layer[3] * size, layer[4] * size, layer[5] * size));
            Vec3 large = new Vec3(layer[0], layer[1], layer[2]).scale(size);
            if (hot > 0.35D) {
                canvas.glowingBox(middle, turn, large, FireColors.ember(0.18D + 0.8D * hot * layer[6]));
            } else {
                canvas.box(middle, turn, large, Canvas.sprite(earth), red << 16 | other << 8 | other, light, stone.seed + layer[0]);
            }
        }
    }

    private void fall(Player player, RunicEvent event) {
        Stone stone = this.stones.getOrDefault(player, Map.of()).get(event.number());
        if (stone != null) {
            stone.to = event.place();
            stone.falls = BladesFire.now();
        }
        Vec3 place = event.place();
        RunicEffects.after(MeteoricSlam.FALLS, () -> {
            inferno(player, place, 1.45D, 0.75D, 1.0D, UP);
            FireWheelEffects.burn(RunicEffects.level(), place, true);
            lumps(place, 4, 0.24D, 0.34D, 0.13D, 0.6D, BURNT);
            for (int i = 0; i < 3; i++) {
                flame(RunicEffects.onGround(place.add(both() * 0.6D, 0.0D, both() * 0.6D)), 26.0D + 14.0D * some(), 0.8D + 0.5D * some(), 0.6D);
            }
            RunicEffects.shake(place, 0.5D);
            RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 1.0D, 0.9D);
        });
    }

    // ---------------------------------------------------------------- every frame

    @Override
    public void draw(Performer performer, RunicAttack attack, Canvas canvas, double x) {
        if (attack != RunicAttack.HELIOS_FLARE || x < HeliosFlare.BANGS || x > HeliosFlare.FIRES + 0.2D) {
            return;
        }
        boolean own = performer.isSeenByThemself(canvas);
        double grown = Curves.smooth((x - HeliosFlare.BANGS) / 12.0D);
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
        Entity entity = event.target() < 0 ? null : player.level.getEntity(event.target());
        LivingEntity target = entity instanceof LivingEntity living ? living : null;
        switch (event.kind()) {
            case CYCLONE_HITS, BLADES_TEAR -> {
                Vec3 middle = target == null ? event.place() : middle(target);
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
            case STONE_RISES -> this.rise(player, event);
            case STONE_FALLS -> this.fall(player, event);
            default -> {
            }
        }
    }
}
