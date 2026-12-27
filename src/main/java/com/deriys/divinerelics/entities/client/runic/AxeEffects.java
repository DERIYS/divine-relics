package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.runic.IceField;
import com.deriys.divinerelics.runic.LooseIce;
import com.deriys.divinerelics.runic.RunicAct;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.strikes.BreathOfThamur;
import com.deriys.divinerelics.runic.strikes.IvaldisAnvil;
import com.deriys.divinerelics.runic.strikes.StrikeOfTheUtgard;
import com.deriys.divinerelics.runic.strikes.WrathOfTheFrostAncient;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Frost: the runic attacks of the Leviathan Axe. */
@OnlyIn(Dist.CLIENT)
final class AxeEffects implements AttackEffects {
    static final AxeEffects INSTANCE = new AxeEffects();
    private static final double SPIKE_GROWS = 2.2D;
    /** In ticks, a little more than any spike stands. */
    private static final int LONGEST_SPIKE = 190;

    /** A spike of ice on this client. It does not know whether anybody will step on it until the server says so. */
    private static final class Standing {
        private final IceField.Spike spike;
        private final LooseIce ice;
        private boolean gone;

        private Standing(IceField.Spike spike) {
            this.spike = spike;
            this.ice = new LooseIce(spike.place());
        }

        /** So far up from the ground to its tip. */
        private Vec3 along(double part) {
            return this.ice.place().add(this.spike.lean().scale(this.spike.height() * part));
        }
    }

    /** Somebody in a crust of ice, until a moment on the clock of the effects. */
    private static final class Crust {
        private double until;
    }

    private final Map<Player, List<Standing>> spikes = new WeakHashMap<>();
    private final Map<LivingEntity, Crust> crusts = new WeakHashMap<>();
    /** Whom each player's beam of ice meets. */
    private final Map<Player, Integer> met = new WeakHashMap<>();
    /** Where the axe is in the ground. */
    private final Map<Player, Vec3> hits = new WeakHashMap<>();

    @Override
    public void tick(Performer performer, RunicAttack attack, int x) {
        switch (attack) {
            case WRATH_OF_THE_FROST_ANCIENT -> this.wrath(performer, x);
            case STRIKE_OF_THE_UTGARD -> this.utgard(performer, x);
            case IVALDIS_ANVIL -> this.anvil(performer, x);
            case BREATH_OF_THAMUR -> this.breath(performer, x);
            default -> {
            }
        }
    }

    /** The head of the axe freezes over while strength gathers in it. */
    private static Vec3 freezeHead(Performer performer, double strong, int sparks, double far) {
        Vec3 head = performer.point();
        flare(head, 0.55D + 0.5D * strong, COLD, 3.0D, 0.35D + 0.45D * strong);
        if (some() < 0.4D + 0.6D * strong) {
            flake(head.add(any(0.3D)), new Vec3(both() * 0.012D, -0.022D, both() * 0.012D));
        }
        if (some() < 0.45D * strong + 0.15D) {
            mist(head, new Vec3(both() * 0.01D, -0.012D, both() * 0.01D), 0.2D);
        }
        gather(head, Tone.FROST, sparks, far);
        return head;
    }

    // ---------------------------------------------------------------- Wrath of the Frost Ancient

    private void wrath(Performer performer, int x) {
        Vec3 look = performer.look();
        Vec3 feet = performer.feet();
        if (x < WrathOfTheFrostAncient.BEGINS) {
            freezeHead(performer, x / 20.0D, x < 8 ? 2 : 4, 1.0D + 0.4D * some());
            if (x == 1) {
                this.met.remove(performer.player());
                RunicEffects.sound(feet, SoundEvents.POWDER_SNOW_STEP, 1.2D, 0.6D);
            }
            if (x == 8 || x == 15) {
                lights(feet, 1.5D, COLD, 12.0D, 0.35D);
                RunicEffects.sound(feet, SoundEvents.GLASS_PLACE, 0.5D, 0.7D + 0.03D * x);
            }
            return;
        }
        Vec3 head = performer.point();
        if (x == WrathOfTheFrostAncient.BEGINS) {
            flare(head.add(look.scale(0.2D)), 1.7D, COLD, 7.0D, 1.0D);
            sparkBall(head.add(look.scale(0.3D)), 1.1D, 40, Tone.FROST, look.scale(1.3D), 8.0D);
            wheel(head.add(look.scale(0.35D)), look, 1.1D, Tone.FROST, 7.0D, 26);
            iceBurst(head, 0.4D, 5);
            puffs(feet, 8, 0.12D);
            lights(feet, 2.6D, COLD, 12.0D, 0.8D);
            RunicEffects.shake(feet, 0.25D);
            RunicEffects.sound(feet, SoundEvents.TRIDENT_THUNDER, 0.25D, 1.9D);
            RunicEffects.sound(feet, SoundEvents.PLAYER_HURT_FREEZE, 1.0D, 0.6D);
        }
        if (x > RunicAct.BEAM_ENDS) {
            return;
        }
        Vec3 eye = performer.player().getEyePosition();
        double far = this.beamReaches(performer.player());
        if (x % 6 == 0) {
            RunicEffects.sound(feet, SoundEvents.POWDER_SNOW_PLACE, 1.0D, 1.5D);
            RunicEffects.sound(eye.add(look.scale(far * 0.7D)), SoundEvents.GLASS_BREAK, 0.25D, 1.6D);
        }
        for (int i = 0; i < many(2.0D); i++) {
            double along = 0.4D + some() * far * 0.8D;
            streams(head.add(look.scale(along)).add(any(0.14D)), look.scale(0.55D + 0.3D * some()).add(any(0.03D)), Tone.FROST.color(i), 6.0D, 2.0D);
        }
        Vec3 end = eye.add(look.scale(far));
        Vec3 ground = RunicEffects.onGround(end);
        if (end.y - ground.y < WrathOfTheFrostAncient.CLOSE_TO_GROUND) {
            mist(end, new Vec3(both() * 0.04D, 0.02D, both() * 0.04D), 0.25D);
            if (x % WrathOfTheFrostAncient.FREEZES_GROUND == 2) {
                FrostGround.freeze(ground, WrathOfTheFrostAncient.ICE_AT_THE_END, look);
            }
        }
        if (some() < 0.6D) {
            flake(head.add(look.scale(0.3D + some() * 3.0D)), look.scale(0.1D).add(any(0.02D)));
        }
    }

    private double beamReaches(Player player) {
        return WrathOfTheFrostAncient.reach(player, player.level.getEntity(this.met.getOrDefault(player, -1)) instanceof LivingEntity living ? living : null);
    }

    /** The beam: a bright core, streaming frost around it, and lines that wind along. */
    private void beam(Performer performer, Canvas canvas, double x) {
        Performer.Held axe = performer.shown(canvas, true);
        boolean own = performer.isSeenByThemself(canvas);
        Vec3 from = axe.along(own ? 0.69D : 0.64D);
        Player player = performer.player();
        Vec3 eye = player.getEyePosition(canvas.partialTick);
        Vec3 look = player.getViewVector(canvas.partialTick);
        double part = Math.min(1.0D, (x - WrathOfTheFrostAncient.BEGINS + 0.4D) / 2.4D);
        Vec3 to = from.lerp(eye.add(look.scale(this.beamReaches(player))), part);
        Vec3 whole = to.subtract(from);
        double length = whole.length();
        if (length < 0.2D) {
            return;
        }
        Vec3 way = whole.scale(1.0D / length);
        Vec3[] axes = across(way);
        double now = canvas.now();
        if (canvas.isSolid()) {
            for (int i = 0; i < 3; i++) {
                double angle = i * Math.PI / 3.0D;
                Vec3 side = axes[0].scale(Math.cos(angle)).add(axes[1].scale(Math.sin(angle)));
                double near = 0.17D * (own ? 0.55D : 0.75D);
                double wide = 0.17D * 1.45D * (0.9D + 0.1D * Math.sin(now * 2.3D + i));
                canvas.sheet(new Canvas.Edge(from.subtract(side.scale(near)), from.add(side.scale(near)), 0.0D, near * 2.0D, 1.0D),
                        new Canvas.Edge(to.subtract(side.scale(wide)), to.add(side.scale(wide)), length, wide * 2.0D, 1.0D), i * 60.0D, 14.0D, true, FireColors.FROST);
            }
            return;
        }
        int count = Math.max(3, (int) Math.ceil(length * 2.2D));
        for (int k = 0; k < 3; k++) {
            Vec3[] points = new Vec3[count + 1];
            for (int i = 0; i <= count; i++) {
                double along = (double) i / count * length;
                double angle = k * Mth.TWO_PI / 3.0D + along * 1.5D - now * 0.8D;
                double radius = (0.2D + 0.015D * along) * Math.min(1.0D, along * 1.2D + 0.2D);
                points[i] = from.add(way.scale(along)).add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
            }
            canvas.ribbon(points, 0.016D, k == 0 ? PURE : 0xD6F3FA, 0.8D, false);
        }
        double end = 0.16D + 0.05D * Math.sin(now * 3.0D);
        canvas.spot(to, end * 1.6D, 0xD6F3FA, 0.55D);
        canvas.spot(to, end * 0.88D, PURE, 0.9D);
        canvas.spot(from, own ? 0.05D : 0.13D, PURE, 0.8D);
        canvas.glow(from, own ? 0.42D : 0.75D + 0.12D * Math.sin(now * 2.3D), COLD, 0.95D);
        canvas.glow(to, 0.95D + 0.15D * Math.sin(now * 1.7D), COLD, 0.9D);
    }

    // ---------------------------------------------------------------- Strike of the Utgard

    private void utgard(Performer performer, int x) {
        if (x > 1 && x < 16 || x > 22 && x < 33) {
            freezeHead(performer, x < 16 ? x / 15.0D : 0.7D, x < 16 ? 3 : 2, 1.1D);
        }
        if (x == 13 || x == 30) {
            RunicEffects.sound(performer.feet(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.0D, 0.55D);
        }
        if (x == StrikeOfTheUtgard.FIRST) {
            crescent(performer, false);
        } else if (x == StrikeOfTheUtgard.SECOND) {
            crescent(performer, true);
        }
    }

    private static void crescent(Performer performer, boolean second) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        double strong = second ? 1.05D : 0.9D;
        Wave.Shape shape = second ? StrikeOfTheUtgard.SECOND_WAVE : StrikeOfTheUtgard.FIRST_WAVE;
        RunicEffects.shake(feet, 0.35D * strong);
        RunicEffects.sound(feet, SoundEvents.GLASS_BREAK, 1.0D, second ? 0.5D : 0.65D);
        RunicEffects.sound(feet, SoundEvents.PLAYER_HURT_FREEZE, 0.9D, 0.5D);
        flare(feet.add(ahead.scale(1.5D)).add(0.0D, 1.0D, 0.0D), 2.0D * strong, COLD, 6.0D, 0.95D);
        lights(feet.add(ahead.scale(2.2D)), 3.6D * strong, COLD, 14.0D, 0.8D);
        puffs(feet.add(ahead.scale(0.6D)), 8, 0.14D);
        double start = Mth.atan2(ahead.x, ahead.z);
        for (int i = 0; i < many(22.0D * strong); i++) {
            double angle = start + both() * 42.0D * Mth.DEG_TO_RAD;
            Vec3 out = new Vec3(Math.sin(angle), Math.tan((6.0D + 20.0D * some()) * Mth.DEG_TO_RAD), Math.cos(angle)).normalize();
            dash(feet.add(0.0D, 0.95D, 0.0D).add(out.scale(1.0D + some())), out.scale(0.42D + 0.35D * some()), Tone.FROST.color(i), 9.0D + 7.0D * some(), 0.03D, 1.8D);
        }
        for (int i = 0; i < many(9.0D * strong); i++) {
            double angle = start + both() * 40.0D * Mth.DEG_TO_RAD;
            Vec3 out = new Vec3(Math.sin(angle), 0.0D, Math.cos(angle));
            mist(feet.add(0.0D, 0.5D + some(), 0.0D).add(out.scale(1.4D + some())), out.scale(0.26D + 0.2D * some()), 0.6D + 0.4D * some());
        }
        FrostGround.freeze(feet, StrikeOfTheUtgard.ice(shape), ahead);
        wave(feet, ahead, shape, Tone.FROST, 1.75D * strong, 0.98D, 1.35D, 1.0D, 7);
    }

    // ---------------------------------------------------------------- Ivaldi's Anvil

    private void anvil(Performer performer, int x) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        if (x > 1 && x < 24) {
            Vec3 head = freezeHead(performer, x / 23.0D, 3, 1.2D);
            if (x == 21) {
                flare(head, 1.2D, PURE, 5.0D, 0.9D);
                RunicEffects.sound(feet, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0D, 0.5D);
            }
        }
        if (x == IvaldisAnvil.SLAMS) {
            this.hits.put(performer.player(), IvaldisAnvil.groundAhead(performer.player(), ahead, IvaldisAnvil.AHEAD));
        }
        Vec3 hit = this.hits.getOrDefault(performer.player(), feet); // everything begins where the axe is in the ground
        if (x == IvaldisAnvil.SLAMS) {
            RunicEffects.shake(hit, 0.95D);
            RunicEffects.sound(hit, SoundEvents.ANVIL_LAND, 0.9D, 0.5D);
            RunicEffects.sound(hit, SoundEvents.GLASS_BREAK, 1.4D, 0.5D);
            RunicEffects.sound(hit, SoundEvents.GENERIC_EXPLODE, 0.5D, 1.3D);
            flare(hit.add(0.0D, 0.5D, 0.0D), 3.6D, COLD, 8.0D, 1.0D);
            lights(hit, 6.4D, COLD, 20.0D, 1.0D);
            crown(hit, Tone.FROST, 110, 3.5D, 0.85D, 0.35D, 0.062D, 1.35D, 12.0D);
            crown(hit, Tone.FROST, 46, 4.6D, 0.14D, 0.5D, 0.05D, 1.2D, 10.0D);
            iceBurst(hit.add(0.0D, 0.2D, 0.0D), 1.6D, 10);
            lumps(hit, 14, 0.28D, 0.40D, 0.15D, 0.6D, Canvas.ICE);
            FrostGround.freeze(hit, IvaldisAnvil.FIRST_ICE, ahead);
            wave(hit, ahead, IvaldisAnvil.FIRST_WAVE, Tone.FROST, 1.15D, 0.0D, 1.0D, 1.0D, 8);
            windRing(hit.add(0.0D, 0.5D, 0.0D), UP, 0.6D, 5.8D, 9.0D, 0.0D, 0xD6F3FA);
        } else if (x > 27 && x < IvaldisAnvil.PULLS) { // strength gathers in the axe again, the ice hums and trembles
            double strong = (x - 27.0D) / (IvaldisAnvil.PULLS - 27.0D);
            flare(hit.add(0.0D, 0.25D, 0.0D), 0.6D + 0.9D * strong, COLD, 3.0D, 0.25D + 0.6D * strong);
            if (x % 2 == 1) {
                gather(hit.add(0.0D, 0.25D, 0.0D), Tone.FROST, (int) (2.0D + 3.0D * strong), 1.3D + strong);
                mist(hit.add(around(some() * Mth.TWO_PI).scale(1.0D + 3.6D * some())).add(0.0D, 0.12D, 0.0D), any(0.02D), 0.45D);
            }
            if (x % 4 == 0) {
                lights(hit, 2.0D + 3.0D * strong, COLD, 7.0D, 0.18D + 0.4D * strong);
                RunicEffects.sound(hit, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8D, 0.5D + 0.5D * strong);
            }
            if (strong > 0.45D) {
                shard(hit.add(around(some() * Mth.TWO_PI).scale(1.0D + 3.4D * some())).add(0.0D, 0.05D, 0.0D), new Vec3(0.0D, 0.10D + 0.10D * strong, 0.0D));
            }
        } else if (x == IvaldisAnvil.PULLS) { // torn out: the second wave throws everybody away
            RunicEffects.shake(hit, 1.05D);
            RunicEffects.sound(hit, SoundEvents.GLASS_BREAK, 1.6D, 0.4D);
            RunicEffects.sound(hit, SoundEvents.GENERIC_EXPLODE, 0.8D, 1.0D);
            RunicEffects.sound(hit, SoundEvents.TRIDENT_THUNDER, 0.35D, 1.6D);
            flare(hit.add(0.0D, 0.9D, 0.0D), 4.4D, COLD, 9.0D, 1.0D);
            lights(hit, 7.4D, COLD, 18.0D, 1.0D);
            crown(hit, Tone.FROST, 120, 4.2D, 0.75D, 0.7D, 0.06D, 1.5D, 13.0D);
            crown(hit, Tone.FROST, 50, 5.6D, 0.12D, 0.8D, 0.055D, 1.4D, 11.0D);
            FrostGround.freeze(hit, IvaldisAnvil.SECOND_ICE, ahead);
            iceBurst(hit.add(0.0D, 0.4D, 0.0D), 1.8D, 12);
            lumps(hit, 16, 0.26D, 0.46D, 0.19D, 1.0D, Canvas.ICE);
            windRing(hit.add(0.0D, 0.9D, 0.0D), UP, 0.6D, 7.0D, 8.0D, 0.0D, 0xD6F3FA);
            windRing(hit.add(0.0D, 0.2D, 0.0D), UP, 0.6D, 7.8D, 10.0D, 1.0D, PURE);
            wave(hit, ahead, IvaldisAnvil.SECOND_WAVE, Tone.FROST, 1.7D, 1.15D, 1.3D, 1.0D, 12);
        }
    }

    private void grow(Player player, RunicEvent event) {
        if (RunicEffects.level() == null) {
            return;
        }
        List<Standing> all = new ArrayList<>();
        for (IceField.Spike spike : IceField.spikes(RunicEffects.level(), event.place(), (float) event.way().x, event.number(), event.kind() == RunicEvent.Kind.MORE_ICE_GROWS)) {
            Standing standing = new Standing(spike);
            all.add(standing);
            RunicEffects.solid(spike.life(), spike.late(), (canvas, age, part) -> {
                if (!standing.gone) {
                    double grown = Curves.smooth(age / SPIKE_GROWS) * (1.0D + 0.12D * Math.max(0.0D, 1.0D - Math.abs(age - 2.4D) / 1.2D));
                    canvas.pillar(standing.ice.place(canvas.partialTick), spike.lean(), spike.height() * grown, spike.width() * (spike.life() - age < 1.2D ? 0.8D : 1.0D), spike.seed());
                }
            });
            RunicEffects.after(spike.late() + spike.life(), () -> {
                if (!standing.gone) {
                    for (int i = 0; i < many(3.0D); i++) {
                        shard(standing.along(0.2D + 0.7D * some()), new Vec3(both() * 0.07D, 0.05D + 0.06D * some(), both() * 0.07D));
                    }
                    flake(standing.along(0.6D), new Vec3(0.0D, 0.01D, 0.0D));
                }
            });
        }
        RunicEffects.every(LONGEST_SPIKE, age -> all.forEach(standing -> standing.ice.tick(player.level)));
        boolean second = event.kind() == RunicEvent.Kind.MORE_ICE_GROWS;
        radiate(event.place(), all, second ? 6.4D : 4.6D, second ? 175 : 20);
        List<Standing> old = this.spikes.put(player, all);
        if (old != null) {
            RunicEffects.after(7.0D, () -> old.forEach(standing -> standing.gone = true)); // the second wave breaks the first ones
        }
    }

    /** As long as the ice lies there, cold comes from it: mist creeps over the ground, a few flakes hang in the air, and thin wisps of vapour rise from the spikes. */
    private static void radiate(Vec3 middle, List<Standing> spikes, double far, int ticks) {
        RunicEffects.every(ticks, age -> {
            for (int i = 0; i < many(some() < 0.5D ? 3.0D : 2.0D); i++) {
                Vec3 out = around(some() * Mth.TWO_PI);
                Vec3 place = RunicEffects.onGround(middle.add(out.scale(far * Math.sqrt(some()))));
                mist(place.add(0.0D, 0.15D + 0.35D * some(), 0.0D), out.scale(0.03D + 0.03D * some()).add(0.0D, 0.02D, 0.0D), 0.55D + 0.35D * some());
            }
            if (some() < 0.7D * BladesFire.amount()) {
                Vec3 place = RunicEffects.onGround(middle.add(around(some() * Mth.TWO_PI).scale(far * Math.sqrt(some()))));
                flake(place.add(0.0D, 0.3D + 0.9D * some(), 0.0D), new Vec3(both() * 0.015D, 0.03D * some(), both() * 0.015D));
            }
            Standing standing = spikes.isEmpty() ? null : spikes.get(random().nextInt(spikes.size()));
            if (standing != null && !standing.gone && age > 8 && age % 2 == 0) {
                vapour(standing);
            }
        });
    }

    /** A wisp that rises from the tip of a spike and is gone after a second and a half. */
    private static void vapour(Standing standing) {
        Vec3 tip = standing.along(0.7D + 0.3D * some());
        double turned = some() * Mth.TWO_PI;
        double high = 0.55D + 0.5D * some();
        double wide = 0.05D + 0.05D * some();
        RunicEffects.light(30.0D, 0.0D, (canvas, age, part) -> {
            if (standing.gone) {
                return;
            }
            Vec3[] points = new Vec3[9];
            for (int i = 0; i < points.length; i++) {
                double up = high * (0.35D + 0.65D * part) * i / 8.0D + 0.35D * part;
                double angle = turned + up * 4.5D - age * 0.10D;
                points[i] = tip.add(Math.cos(angle) * wide * (0.3D + up), up, Math.sin(angle) * wide * (0.3D + up));
            }
            canvas.ribbon(points, 0.035D + 0.03D * part, 0xD6F3FA, 0.6D * Curves.smooth(part * 4.0D) * Curves.smooth((1.0D - part) * 1.6D), false);
            canvas.glow(tip, 0.42D, COLD, 0.30D * Math.sin(Math.PI * part));
        });
        mist(tip, new Vec3(both() * 0.012D, -0.01D, both() * 0.012D), 0.3D);
    }

    private void burst(Player player, RunicEvent event) {
        for (Standing standing : this.spikes.getOrDefault(player, List.of())) {
            if (standing.spike.number() == event.number() && standing.spike.place().subtract(event.place()).horizontalDistance() < 2.0D) {
                standing.gone = true;
            }
        }
        Vec3 place = event.place();
        Vec3 middle = place.add(event.way().scale(0.45D));
        iceBurst(middle, 0.8D, 4);
        sparkBall(middle, 1.25D, 30, Tone.FROST, new Vec3(0.0D, 0.6D, 0.0D), 8.0D);
        flare(middle, 1.4D, COLD, 6.0D, 0.9D);
        lights(place, 1.9D, COLD, 10.0D, 0.7D);
        lumps(place, 4, 0.18D, 0.30D, 0.12D, 0.3D, Canvas.ICE);
        RunicEffects.sound(place, SoundEvents.GLASS_BREAK, 1.0D, 1.1D);
    }

    // ---------------------------------------------------------------- Breath of Thamur

    private void breath(Performer performer, int x) {
        Vec3 feet = performer.feet();
        double far = BreathOfThamur.REACH;
        if (x > 1 && x < BreathOfThamur.BEGINS) {
            freezeHead(performer, x / 18.0D, 3, 1.4D);
            if (x % 4 == 2) {
                lights(feet, 1.4D + x * 0.1D, COLD, 8.0D, 0.3D);
            }
            if (x > 8) {
                Vec3 out = around(some() * Mth.TWO_PI);
                mist(feet.add(out.scale(2.0D)).add(0.0D, 0.12D, 0.0D), out.scale(-0.10D), 0.4D);
            }
        }
        if (x == BreathOfThamur.BEGINS) {
            RunicEffects.shake(feet, 0.85D);
            RunicEffects.sound(feet, SoundEvents.GENERIC_EXPLODE, 0.6D, 1.4D);
            RunicEffects.sound(feet, SoundEvents.GLASS_BREAK, 1.2D, 0.6D);
            flare(feet.add(0.0D, 2.0D, 0.0D), 4.2D, COLD, 10.0D, 1.0D);
            lights(feet, 8.0D, COLD, 26.0D, 1.0D);
            crown(feet, Tone.FROST, 90, 3.8D, 0.8D, 0.9D, 0.055D, 1.3D, 12.0D);
            lumps(feet, 26, 0.34D, 0.46D, 0.20D, 1.7D, Canvas.ICE);
            curtains(feet, 1.25D, 14, 4.6D, Tone.FROST, 30.0D);
            wave(feet, performer.ahead(), new Wave.Shape(1.0D, far + 0.6D, 1.05D, 180.0D, 5.0D), Tone.FROST, 1.5D, 0.0D, 1.0D, 1.0D, 9);
            iceBurst(feet.add(0.0D, 0.3D, 0.0D), 1.6D, 12);
            FrostGround.freeze(feet, BreathOfThamur.ICE, performer.ahead());
            windRing(feet.add(0.0D, 0.4D, 0.0D), UP, 0.5D, far, 11.0D, 0.0D, 0xD6F3FA);
        }
        if (x == BreathOfThamur.LETS_GO) { // everything flies outwards once more
            RunicEffects.shake(feet, 0.5D);
            RunicEffects.sound(feet, SoundEvents.GENERIC_EXPLODE, 0.6D, 1.2D);
            RunicEffects.sound(feet, SoundEvents.GLASS_BREAK, 1.2D, 0.5D);
            flare(feet.add(0.0D, 1.6D, 0.0D), 3.2D, COLD, 8.0D, 0.9D);
            crown(feet.add(0.0D, 0.4D, 0.0D), Tone.FROST, 60, 5.0D, 0.35D, 1.2D, 0.045D, 1.3D, 12.0D);
            wave(feet, performer.ahead(), BreathOfThamur.GUST, Tone.FROST, 0.95D, 0.0D, 1.0D, 1.0D, 6);
        }
        if (x < BreathOfThamur.BEGINS || x >= BreathOfThamur.LETS_GO) {
            return;
        }
        if (x == 48 || x == 74) {
            curtains(feet, 1.3D, 8, 3.8D, Tone.FROST, 20.0D);
            lights(feet, 6.0D, COLD, 18.0D, 0.6D);
        }
        if (x % 12 == 8) {
            RunicEffects.sound(feet, SoundEvents.ELYTRA_FLYING, 0.5D, 1.5D);
            RunicEffects.sound(feet, SoundEvents.POWDER_SNOW_BREAK, 1.2D, 0.6D);
        }
        if (x < 90 && x % 4 == 3) {
            racingFrost(feet);
        }
        if (x < 92) {
            for (int i = 0; i < (x % 2 == 0 ? 2 : 1); i++) {
                double radius = 1.9D + (far - 1.9D) * Math.sqrt(some());
                streak(circle(feet, radius, 0.3D + 3.8D * some(), 0.12D), 15.0D + 9.0D * some(), 0.24D + 1.1D / (radius + 2.4D), 1.1D + 3.2D / radius, 0.03D + 0.045D * some(), some() < 0.55D ? 0xD6F3FA : PURE, 0.95D);
            }
        }
        for (int i = 0; i < many(7.0D); i++) {
            Vec3 out = around(some() * Mth.TWO_PI);
            Vec3 place = feet.add(out.scale(1.4D + (far - 1.0D) * Math.sqrt(some()))).add(0.0D, 0.2D + 4.0D * some(), 0.0D);
            Vec3 speed = new Vec3(-out.z, -0.035D, out.x).scale(0.34D + 0.16D * some());
            if (i % 7 < 4) {
                flake(place, speed);
            } else {
                streams(place, speed, Tone.FROST.color(i), 11.0D, 1.9D);
            }
        }
        for (int i = 0; i < 2; i++) {
            Vec3 out = around(some() * Mth.TWO_PI);
            mist(feet.add(out.scale(2.0D + (far - 2.0D) * some())).add(0.0D, i == 1 ? 0.2D : 0.5D + 2.0D * some(), 0.0D), new Vec3(-out.z, 0.03D, out.x).scale(0.26D), 0.6D + 0.35D * some());
        }
    }

    /** Around a place, a little aslant. */
    private static Path circle(Vec3 middle, double radius, double height, double slant) {
        double start = some() * Mth.TWO_PI;
        double slantX = both() * slant;
        double slantZ = both() * slant;
        return way -> {
            Vec3 out = around(start + way);
            return middle.add(out.scale(radius)).add(0.0D, Math.max(0.15D, height + radius * (slantX * out.x + slantZ * out.z)), 0.0D);
        };
    }

    /** A thick band of frost that races around. */
    private static void racingFrost(Vec3 middle) {
        double radius = 2.4D + 4.4D * some();
        Path path = circle(middle, radius, 0.7D + 2.5D * some(), 0.16D);
        double speed = 0.24D + 0.7D / (radius + 1.0D);
        double seed = some() * 50.0D;
        double wide = 0.13D + 0.10D * some();
        double life = 20.0D + 8.0D * some();
        RunicEffects.solid(life, 0.0D, (canvas, age, part) -> {
            double strong = Math.min(1.0D, part * 5.0D) * Curves.smooth((1.0D - part) * 3.0D);
            Vec3[] points = new Vec3[16];
            for (int i = 0; i < points.length; i++) {
                points[i] = path.at(age * speed - i / 15.0D * (1.5D + 3.0D / radius));
            }
            canvas.band(points, u -> wide * (1.0D - 0.75D * u), u -> strong * (1.0D - u * 0.8D), seed, FireColors.FROST, -16.0D);
        });
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> canvas.glow(path.at(age * speed), 0.55D, COLD, 0.75D * Math.min(1.0D, part * 5.0D) * Curves.smooth((1.0D - part) * 3.0D)));
    }

    // ---------------------------------------------------------------- every frame

    @Override
    public void draw(Performer performer, RunicAttack attack, Canvas canvas, double x) {
        if (attack == RunicAttack.WRATH_OF_THE_FROST_ANCIENT && x >= WrathOfTheFrostAncient.BEGINS - 0.4D && x < RunicAct.BEAM_ENDS + 0.5D) {
            this.beam(performer, canvas, x);
        }
    }

    // ---------------------------------------------------------------- whom it hits

    @Override
    public void hear(Player player, RunicEvent event) {
        Entity entity = event.target() < 0 ? null : player.level.getEntity(event.target());
        LivingEntity target = entity instanceof LivingEntity living ? living : null;
        Vec3 middle = target == null ? event.place() : middle(target);
        switch (event.kind()) {
            case FROZEN -> {
                if (target != null) {
                    this.freeze(target, event.number());
                }
            }
            case BEAM_MEETS -> this.met.put(player, event.target());
            case BEAM_HITS -> {
                sparkBall(middle.subtract(event.way().scale(0.4D)), 0.6D, 12, Tone.FROST, event.way().scale(-1.0D), 7.0D);
                iceBurst(middle, 0.25D, 2);
                if (target != null) {
                    FrostGround.freeze(RunicEffects.onGround(target.position()), WrathOfTheFrostAncient.ICE_AT_FEET, event.way());
                }
            }
            case BEAM_BLAST -> {
                Vec3 ground = RunicEffects.onGround(event.place());
                flare(event.place(), 2.4D, COLD, 8.0D, 1.0D);
                iceBurst(event.place(), 1.2D, 6);
                sparkBall(event.place(), 2.3D, 90, Tone.FROST, Vec3.ZERO, 10.0D);
                wheel(event.place(), event.way(), 1.9D, Tone.FROST, 8.0D, 26);
                if (event.place().y - ground.y < WrathOfTheFrostAncient.BLAST_ABOVE_GROUND) {
                    lights(ground, 3.4D, COLD, 12.0D, 0.9D);
                    FrostGround.freeze(ground, WrathOfTheFrostAncient.ICE_OF_THE_BLAST, event.way());
                }
                RunicEffects.shake(event.place(), 0.35D);
                RunicEffects.sound(event.place(), SoundEvents.GLASS_BREAK, 1.3D, 0.6D);
                RunicEffects.sound(event.place(), SoundEvents.GENERIC_EXPLODE, 0.4D, 1.6D);
            }
            case ICE_GROWS, MORE_ICE_GROWS -> this.grow(player, event);
            case SPIKE_BURSTS -> this.burst(player, event);
            case CRESCENT_HITS -> this.hit(middle, event.way(), 0.7D, 1.1D, 24);
            case ANVIL_HITS -> this.hit(middle, UP, 0.8D, 1.2D, 22);
            case ANVIL_WAVE_HITS -> this.hit(middle, event.way(), 1.1D, 1.7D, 40);
            case STORM_HITS -> this.hit(middle, event.way(), 0.3D, 0.9D, 16);
            case GUST_HITS -> this.hit(middle, event.way(), 0.9D, 1.2D, 24);
            default -> {
            }
        }
    }

    private void hit(Vec3 middle, Vec3 way, double ice, double sparks, int count) {
        iceBurst(middle, ice, 3);
        sparkBall(middle, sparks, count, Tone.FROST, way, 8.0D);
        RunicEffects.sound(middle, SoundEvents.GLASS_BREAK, 0.5D + 0.3D * ice, 1.4D - 0.4D * ice);
    }

    // ---------------------------------------------------------------- crusts

    /** Where the lumps of a crust are: aside, up (in halves of the body), ahead, and how large they are. */
    private static final double[][] CRUST = {{-0.30D, 0.0D, 0.16D, 0.34D}, {0.26D, 0.0D, -0.22D, 0.40D}, {0.10D, 0.0D, 0.30D, 0.30D}, {-0.18D, 0.0D, -0.30D, 0.32D}, {0.30D, 0.42D, 0.05D, 0.24D},
            {-0.28D, 0.62D, -0.06D, 0.22D}, {0.06D, 1.05D, -0.20D, 0.22D}, {-0.10D, 1.45D, 0.14D, 0.18D}};

    /** Lumps of ice around the feet and on the body, as long as somebody is frozen. */
    private void freeze(LivingEntity target, int ticks) {
        Crust crust = this.crusts.get(target);
        double now = BladesFire.now();
        if (crust != null && crust.until > now) {
            crust.until = now + ticks;
            return;
        }
        Crust fresh = new Crust();
        fresh.until = now + ticks;
        this.crusts.put(target, fresh);
        RunicEffects.sound(target.position(), SoundEvents.PLAYER_HURT_FREEZE, 0.8D, 0.9D);
        RunicEffects.solid(200.0D, 0.0D, (canvas, age, part) -> {
            double left = fresh.until - canvas.now();
            if (left <= 0.0D || !target.isAlive() || canvas.view.isThrough(target)) {
                return;
            }
            this.drawCrust(canvas, target, Curves.smooth(age / 2.0D) * Math.min(1.0D, 0.4D + left / 3.0D));
        });
        RunicEffects.every(200, age -> {
            if (Math.abs(fresh.until - BladesFire.now()) < 0.5D && target.isAlive()) {
                iceBurst(middle(target), 0.6D, 2);
                RunicEffects.sound(target.position(), SoundEvents.GLASS_BREAK, 0.6D, 1.3D);
            }
        });
    }

    private void drawCrust(Canvas canvas, LivingEntity target, double grown) {
        Vec3 feet = target.getPosition(canvas.partialTick);
        Turn turn = Turn.y(-Mth.rotLerp(canvas.partialTick, target.yBodyRotO, target.yBodyRot));
        double wide = target.getBbWidth() / 0.72D;
        TextureAtlasSprite ice = Canvas.sprite(Canvas.ICE);
        int light = Canvas.icy(canvas.lightAt(feet.add(0.0D, 0.5D, 0.0D)));
        for (int i = 0; i < CRUST.length; i++) {
            double[] lump = CRUST[i];
            double size = lump[3] * wide * grown;
            Turn own = Turn.y(target.getId() * 50.0D + i * 71.0D).times(Turn.x(i % 3 * 14.0D - 14.0D));
            Vec3 place = feet.add(turn.apply(lump[0] * wide, lump[1] * target.getBbHeight() / 2.2D + (lump[1] == 0.0D ? size * 0.55D : 0.0D), lump[2] * wide));
            canvas.box(place, own, new Vec3(size, lump[1] == 0.0D ? size * 1.35D : size, size), ice, 0xF0F6FF, light, i * 0.13D);
        }
    }
}
