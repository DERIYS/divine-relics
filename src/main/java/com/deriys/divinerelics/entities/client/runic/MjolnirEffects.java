package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.strikes.EyeOfTheStorm;
import com.deriys.divinerelics.runic.strikes.FallenStar;
import com.deriys.divinerelics.runic.strikes.HuntOfMjolnir;
import com.deriys.divinerelics.runic.strikes.RiftOfThrudheim;
import com.deriys.divinerelics.runic.strikes.Thunderclap;
import com.deriys.divinerelics.runic.strikes.ThundersDrum;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;


import static com.deriys.divinerelics.entities.client.runic.Lightning.CORE;
import static com.deriys.divinerelics.entities.client.runic.Lightning.VOLT;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Thunder: the runic attacks of Mjölnir. */
@OnlyIn(Dist.CLIENT)
final class MjolnirEffects implements AttackEffects {
    static final MjolnirEffects INSTANCE = new MjolnirEffects();
    /** From this strength on sparks are drawn to the hammer. */
    private static final double DRAWS_SPARKS = 0.25D;
    /** How far lightning jumps between enemies that Thunderclap has filled with it. */
    private static final double JUMPS = 5.0D;

    private final FlyingHammer flying = new FlyingHammer();

    // ---------------------------------------------------------------- the hammer in the hand

    private static double swell(double time, double from, double full, double until, double over) {
        return Curves.smooth((time - from) / (full - from)) * (1.0D - Curves.smooth((time - until) / (over - until)));
    }

    private static double fades(double time, double from, double ticks) {
        return Mth.clamp(1.0D - (time - from) / ticks, 0.0D, 1.0D);
    }

    /** How much lightning licks round the hammer, from 0 to 1. */
    private static double charge(RunicAttack attack, double time) {
        return switch (attack) {
            case THUNDERS_DRUM -> time < 40.0D ? 0.35D + 0.65D * Math.max(swell(time, 2.0D, 11.0D, 12.0D, 16.0D), Math.max(swell(time, 15.0D, 22.0D, 23.0D, 27.0D), swell(time, 26.0D, 36.0D, 37.0D, 42.0D)))
                    : 0.35D * fades(time, 40.0D, 10.0D);
            case RIFT_OF_THRUDHEIM -> time < RiftOfThrudheim.RIPS ? 0.15D + 0.85D * Curves.smooth(time / 20.0D) : fades(time, RiftOfThrudheim.RIPS, 9.0D);
            case HUNT_OF_MJOLNIR -> time < HuntOfMjolnir.LEAVES ? 0.2D + 0.8D * Curves.smooth(time / 9.0D) : time < HuntOfMjolnir.IS_BACK ? 0.0D : 0.9D * fades(time, HuntOfMjolnir.IS_BACK, 8.0D);
            case FALLEN_STAR -> time < FallenStar.THROWS ? 0.2D + 0.8D * Curves.smooth(time / 12.0D) : time < FallenStar.IS_BACK ? 0.0D : fades(time, FallenStar.IS_BACK, 10.0D);
            case THUNDERCLAP -> time < Thunderclap.CLAPS ? 0.25D + 0.75D * Curves.smooth(time / 12.0D) : fades(time, Thunderclap.CLAPS, 9.0D);
            case EYE_OF_THE_STORM -> time < EyeOfTheStorm.CALLS ? 0.2D + 0.4D * time / EyeOfTheStorm.CALLS : fades(time, EyeOfTheStorm.SLAMS + 2.0D, 8.0D);
            default -> 0.0D;
        };
    }

    @Override
    public void draw(Performer performer, RunicAttack attack, Canvas canvas, double time) {
        if (!canvas.isSolid()) {
            Lightning.lick(canvas, performer.shownPoint(canvas), charge(attack, time), performer.isSeenByThemself(canvas) ? 0.62D : 1.0D);
        }
        if (attack == RunicAttack.HUNT_OF_MJOLNIR) {
            this.flying.drawHunt(performer, canvas, time);
        } else if (attack == RunicAttack.FALLEN_STAR) {
            this.flying.drawStar(performer, canvas, time);
        }
    }

    @Override
    public void tick(Performer performer, RunicAttack attack, int time) {
        double charge = charge(attack, time);
        if (charge > DRAWS_SPARKS) {
            Vec3 head = performer.point();
            gather(head, Tone.LIGHTNING, 1 + (int) Math.round(3.0D * charge), 0.9D + 0.7D * charge);
            if (some() < 0.5D * charge) {
                dash(head.add(any(0.2D)), any(0.06D).add(0.0D, 0.05D, 0.0D), VOLT, 8.0D, 0.0D, 1.5D);
            }
        }
        switch (attack) {
            case THUNDERS_DRUM -> drum(performer, time);
            case RIFT_OF_THRUDHEIM -> rift(performer, time);
            case HUNT_OF_MJOLNIR -> this.flying.hunt(performer, time);
            case FALLEN_STAR -> this.flying.star(performer, time);
            case THUNDERCLAP -> clap(performer, time);
            case EYE_OF_THE_STORM -> eye(performer, time);
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- Thunder's Drum

    private static void drum(Performer performer, int time) {
        int blow = ThundersDrum.blow(time);
        if (blow < 0) {
            return;
        }
        boolean last = blow == ThundersDrum.BLOWS.length - 1;
        Vec3 place = ThundersDrum.place(performer.player(), performer.act().yaw(), blow);
        Lightning.quake(place, last ? 1.15D : 0.72D, true);
        RunicEffects.shake(place, last ? 1.0D : 0.6D);
        RunicEffects.sound(place, DRSounds.MJOLNIR_IMPACT.get(), last ? 1.2D : 0.9D, last ? 0.8D : 1.15D);
    }

    /** Lightning out of the sky, on somebody or on the ground. */
    private static void struck(Vec3 place, double power, boolean onGround) {
        Lightning.sky(place, 0.17D * power, 3, 9.0D);
        if (onGround) {
            Lightning.quake(place, power, true);
        }
        RunicEffects.shake(place, 0.35D * power);
        RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7D * power, 1.3D);
        if (power > 0.9D) {
            RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5D, 1.2D);
        }
    }

    // ---------------------------------------------------------------- Rift of Thrúdheim

    private static void rift(Performer performer, int time) {
        Vec3 ahead = performer.ahead();
        if (time > 16 && time < RiftOfThrudheim.RIPS && time % 3 == 0) {
            Vec3 behind = RunicEffects.onGround(performer.point());
            Lightning.arcs(behind, 3, 0.9D + 0.05D * time, 5.0D, 0.022D);
            lights(behind, 1.4D + 0.06D * time, VOLT, 5.0D, 0.45D);
            stones(behind, 2, 0.08D);
        }
        if (time == RiftOfThrudheim.RIPS) {
            Vec3 place = RiftOfThrudheim.place(performer.player(), performer.act().yaw());
            Lightning.quake(place, 1.15D, false);
            lumps(place.add(ahead.scale(0.9D)), 16, 0.24D, 0.36D, 0.16D, 1.0D, earthAt(place));
            RunicEffects.shake(place, 1.1D);
            RunicEffects.sound(place, DRSounds.MJOLNIR_IMPACT.get(), 1.3D, 0.65D);
            RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 0.7D, 0.8D);
            RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7D, 1.1D);
        }
    }

    // ---------------------------------------------------------------- Thunderclap

    private static void clap(Performer performer, int time) {
        if (time != Thunderclap.CLAPS) {
            return;
        }
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        Vec3 hands = feet.add(ahead.scale(0.95D)).add(0.0D, 1.28D, 0.0D);
        RunicEffects.shake(hands, 1.4D);
        flare(hands, 3.4D, VOLT, 8.0D, 1.0D);
        flare(hands, 1.6D, PURE, 5.0D, 1.0D);
        lights(feet.add(ahead.scale(1.6D)), 5.6D, VOLT, 14.0D, 1.0D);
        sparkBall(hands, 2.6D, 110, Tone.LIGHTNING, ahead.scale(1.1D), 11.0D);
        wheel(hands, ahead, 2.0D, Tone.LIGHTNING, 8.0D, 34);
        for (int i = 0; i < 3; i++) {
            windRing(hands.add(ahead.scale(0.5D + i)), ahead, 0.3D + 0.3D * i, 2.0D + 1.1D * i, 9.0D, 2.0D * i, i == 0 ? CORE : AIR);
        }
        for (int i = 0; i < many(34.0D); i++) {
            Vec3 way = aside(performer, 46.0D * both(), -6.0D + 24.0D * some());
            RunicEffects.dash(hands.add(way.scale(0.6D + some())), way.scale(0.50D + 0.45D * some()), Tone.LIGHTNING.color(i), 8.0D + 7.0D * some(), 0.0D, 0.86D, 0.012D, 2.2D, 0.032D);
        }
        long seed = random().nextLong();
        RunicEffects.light(10.0D, 0.0D, (canvas, age, part) -> { // long bolts fan out ahead
            for (int i = 0; i < 9; i++) {
                long shape = Lightning.shape(canvas, seed) + i * 131L;
                Vec3 way = aside(performer, (i - 4) * 11.0D + 3.5D * Lightning.sway(seed + i), -5.0D + 9.0D * Lightning.chance(seed - i));
                double far = 7.2D * (0.65D + 0.4D * Lightning.chance(seed + 31L * i)) * Curves.smooth((age + 1.0D) / 2.4D);
                Lightning.bolt(canvas, hands.add(way.scale(0.2D)), hands.add(way.scale(far)), shape, 0.055D, Math.pow(1.0D - part, 0.7D) * (Lightning.chance(shape) < 0.2D ? 0.3D : 1.0D));
            }
        });
        Lightning.arcs(RunicEffects.onGround(feet.add(ahead.scale(1.2D))), 9, 3.4D, 9.0D, 0.035D);
        puffs(feet, 12, 0.22D);
        Lightning.wave(feet, ahead, Thunderclap.WAVE, 2.0D);
        RunicEffects.sound(hands, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0D, 1.35D);
        RunicEffects.sound(hands, SoundEvents.ANVIL_LAND, 0.5D, 0.6D);
        RunicEffects.sound(hands, DRSounds.MJOLNIR_IMPACT.get(), 1.0D, 1.0D);
    }

    /** So many degrees to the side of where the player looks, and up. */
    private static Vec3 aside(Performer performer, double degrees, double up) {
        return ahead(performer.act().yaw() + (float) degrees).scale(Math.cos(up * Mth.DEG_TO_RAD)).add(0.0D, Math.sin(up * Mth.DEG_TO_RAD), 0.0D);
    }

    /** The lightning jumps out of somebody again, and over to the others next to them. */
    private static void echo(Player player, Entity target, Vec3 middle) {
        flare(middle, 2.4D, VOLT, 7.0D, 1.0D);
        flare(middle, 1.0D, PURE, 4.0D, 1.0D);
        sparkBall(middle, 1.7D, 44, Tone.LIGHTNING, new Vec3(0.0D, 0.3D, 0.0D), 9.0D);
        lights(middle, 3.0D, VOLT, 9.0D, 0.9D);
        RunicEffects.shake(middle, 0.45D);
        RunicEffects.sound(middle, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6D, 1.3D);
        if (target instanceof LivingEntity one) {
            for (LivingEntity other : player.level.getEntitiesOfClass(LivingEntity.class, one.getBoundingBox().inflate(JUMPS), other -> other != one && other != player && other.isAlive() && other.hurtTime > 0
                    && other.getId() > one.getId())) {
                Lightning.between(() -> Shapes.middle(one), () -> Shapes.middle(other), 0.045D, 8.0D);
            }
        }
    }

    // ---------------------------------------------------------------- Eye of the Storm

    private static void eye(Performer performer, int time) {
        Vec3 feet = performer.feet();
        if (time == EyeOfTheStorm.CALLS) {
            calls(performer);
        }
        if (time > EyeOfTheStorm.CALLS + 3 && time < EyeOfTheStorm.SLAMS - 4) {
            int since = time - EyeOfTheStorm.CALLS - 3;
            if (since % 3 == 0) { // round the player in wider and wider circles
                double far = 1.9D + 5.4D * since / (EyeOfTheStorm.SLAMS - EyeOfTheStorm.CALLS - 8.0D);
                Vec3 place = RunicEffects.onGround(feet.add(around(0.80D * since + performer.act().yaw() * Mth.DEG_TO_RAD).scale(far)));
                Lightning.sky(place, 0.065D, 2, 7.0D);
                Lightning.quake(place, 0.48D, true);
                RunicEffects.shake(place, 0.3D);
                RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4D, 1.3D);
            }
            if (time % 2 == 0) {
                Vec3 up = around(some() * Mth.TWO_PI).scale(2.6D).add(0.0D, 2.4D + 3.0D * some(), 0.0D);
                long seed = random().nextLong();
                RunicEffects.light(3.0D, 0.0D, (canvas, age, part) -> {
                    Vec3 head = performer.shownPoint(canvas);
                    Lightning.bolt(canvas, head, head.add(up), seed, 0.045D, 1.0D - 0.6D * part);
                });
            }
        }
        if (time == EyeOfTheStorm.SLAMS) {
            Vec3 place = RunicEffects.onGround(feet.add(performer.ahead().scale(EyeOfTheStorm.AHEAD)));
            Lightning.quake(place, 1.9D, true);
            Lightning.sky(place, 0.22D, 5, 12.0D);
            Lightning.arcs(feet, 14, 6.5D, 12.0D, 0.045D);
            Lightning.wave(feet, performer.ahead(), EyeOfTheStorm.WAVE, 1.5D);
            crown(feet.add(0.0D, 0.05D, 0.0D), Tone.LIGHTNING, 90, 5.6D, 0.22D, 1.0D, 0.065D, 1.7D, 13.0D);
            curtains(feet, 2.2D, 18, 4.8D, Tone.LIGHTNING, 14.0D);
            RunicEffects.shake(place, 1.9D);
            RunicEffects.sound(place, DRSounds.MJOLNIR_IMPACT.get(), 1.5D, 0.65D);
            RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 1.0D, 0.7D);
            RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2D, 0.8D);
        }
    }

    /** The sky strikes the raised hammer, and as long as the storm lasts wind and light race round the player. */
    private static void calls(Performer performer) {
        Vec3 feet = performer.feet();
        Vec3 head = performer.point();
        int lasts = EyeOfTheStorm.SLAMS - EyeOfTheStorm.CALLS;
        RunicEffects.shake(head, 1.6D);
        Lightning.sky(head, 0.22D, 5, 15.0D);
        flare(head, 4.6D, VOLT, 11.0D, 1.0D);
        flare(head, 2.0D, PURE, 6.0D, 1.0D);
        lights(feet, 8.0D, VOLT, 16.0D, 1.0D);
        Lightning.quake(feet, 0.8D, false);
        curtains(feet, 1.5D, 14, 4.2D, Tone.LIGHTNING, 16.0D);
        sparkBall(head, 2.2D, 80, Tone.LIGHTNING, new Vec3(0.0D, -0.2D, 0.0D), 11.0D);
        Lightning.clouds(() -> performer.isStill() ? performer.feet() : null, 7.5D, 9.5D, lasts + 4);
        RunicEffects.sound(head, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.3D, 1.0D);
        RunicEffects.sound(head, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0D, 0.8D);
        for (int k = 0; k < 13; k++) {
            int number = k;
            double radius = 1.7D + 5.6D * some();
            double high = 0.25D + 2.5D * some();
            double speed = (0.30D + 0.22D * some()) * 7.0D / (radius + 3.5D);
            double start = some() * Mth.TWO_PI;
            boolean burns = k % 3 == 0;
            RunicEffects.Look look = (canvas, age, part) -> {
                if (!performer.isStill() || performer.isSeenByThemself(canvas) && radius < 3.0D) {
                    return;
                }
                double strong = Curves.smooth(age / 7.0D) * Curves.smooth((1.0D - part) * 9.0D);
                Vec3 middle = performer.player().getPosition(canvas.partialTick);
                Vec3[] points = new Vec3[17];
                for (int i = 0; i < points.length; i++) {
                    double angle = start - age * speed + 0.085D * i;
                    points[i] = middle.add(around(angle).scale(radius)).add(0.0D, high + 0.25D * Math.sin(2.0D * angle + start), 0.0D);
                }
                if (burns) {
                    canvas.band(points, u -> 0.17D * (1.0D - 0.7D * u), u -> (1.0D - u) * strong, number, Tone.LIGHTNING.palette(), 9.0D);
                } else {
                    canvas.ribbon(points, 0.034D, number % 2 == 1 ? AIR : VOLT, 0.75D * strong, true);
                }
            };
            if (burns) {
                RunicEffects.solid(lasts + 2.0D, 0.0D, look);
            } else {
                RunicEffects.light(lasts + 2.0D, 0.0D, look);
            }
        }
        RunicEffects.light(lasts + 1.0D, 0.0D, (canvas, age, part) -> {
            if (!performer.isStill()) {
                return;
            }
            Vec3 middle = performer.player().getPosition(canvas.partialTick);
            for (int i = 0; i < 5 && !performer.isSeenByThemself(canvas); i++) {
                long shape = Lightning.shape(canvas, i * 131L);
                double angle = Lightning.chance(shape) * Mth.TWO_PI;
                Lightning.bolt(canvas, middle.add(around(angle).scale(0.55D)).add(0.0D, 0.2D + 1.6D * Lightning.chance(shape + 1), 0.0D),
                        middle.add(around(angle + 1.4D).scale(0.55D)).add(0.0D, 0.2D + 1.6D * Lightning.chance(shape + 2), 0.0D), shape + 3, 0.022D, 0.85D);
            }
            canvas.shine(middle, 2.6D, Canvas.FLAT, VOLT, 0.55D + 0.2D * Math.sin(1.3D * canvas.now()));
        });
    }

    // ---------------------------------------------------------------- what only the server knew

    @Override
    public void forget() {
        this.flying.forget();
    }

    @Override
    public void hear(Player player, RunicEvent event) {
        LivingEntity target = AttackEffects.target(player, event);
        Vec3 middle = AttackEffects.middle(target, event);
        switch (event.kind()) {
            case BOLT_HITS -> {
                double power = event.number() / 100.0D;
                Vec3 ground = target == null ? event.place() : RunicEffects.onGround(target.position());
                boolean stands = target == null || target.getY() - ground.y < 0.6D;
                struck(stands ? ground : middle, power, stands);
                sparkBall(middle, 1.2D, 24, Tone.LIGHTNING, new Vec3(0.0D, 0.4D, 0.0D), 8.0D);
            }
            case BOLT_STRIKES -> struck(event.place(), event.number() / 100.0D, true);
            case RIFT_RUNS -> RiftWave.run(event.place(), event.way());
            case RIFT_HITS -> {
                sparkBall(middle, 1.8D, 46, Tone.LIGHTNING, event.way(), 10.0D);
                flare(middle, 2.2D, VOLT, 6.0D, 1.0D);
                RunicEffects.sound(middle, DRSounds.MJOLNIR_PIERCE.get(), 1.0D, 0.7D);
            }
            case HUNT_FLIES -> this.flying.fliesTo(player, event.number(), target, event.place());
            case HUNT_HITS -> this.flying.strikes(player, target, middle, event.way());
            case STAR_AREA, STAR_FALLS -> this.flying.area(player, event, target);
            case STAR_HITS, EYE_HITS -> sparkBall(middle, 1.5D, 36, Tone.LIGHTNING, event.way(), 9.0D);
            case CLAP_HITS -> sparkBall(middle, 1.3D, 26, Tone.LIGHTNING, event.way(), 8.0D);
            case CLAP_ECHOES -> echo(player, target, middle);
            default -> {
            }
        }
    }
}
