package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.Whirlwind;
import com.deriys.divinerelics.runic.strikes.ArtilleryOfTheAncients;
import com.deriys.divinerelics.runic.strikes.FingerOfRuin;
import com.deriys.divinerelics.runic.strikes.HuldraCharge;
import com.deriys.divinerelics.runic.strikes.ThrustOfAThousandSoldiers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Wind and light: the runic attacks of the Draupnir Spear. */
@OnlyIn(Dist.CLIENT)
final class SpearEffects implements AttackEffects {
    static final SpearEffects INSTANCE = new SpearEffects();
    private static final double TIP = 1.3D;
    private static final int WARM = 0xFFF2CC;

    /** Where spears will fall, on this client. */
    private static final class Area {
        private LivingEntity target;
        private Vec3 place;
        private Vec3 before;
        private boolean stays;
        private int age;
    }

    /** A whirlwind on this client. The server says every now and then where it really is. */
    private static final class Whirl {
        private Vec3 place;
        private Vec3 before;
        private final Vec3 ahead;
        private double pace = 0.05D;

        private Whirl(Vec3 place, Vec3 ahead) {
            this.place = place;
            this.before = place;
            this.ahead = ahead;
        }

        private Vec3 at(float partialTick) {
            return this.before.lerp(this.place, partialTick);
        }
    }

    private final Map<Player, Area> areas = new WeakHashMap<>();
    private final Map<Player, Whirl> whirls = new WeakHashMap<>();

    @Override
    public void tick(Performer performer, RunicAttack attack, int x) {
        switch (attack) {
            case HULDRA_CHARGE -> huldra(performer, x);
            case THRUST_OF_A_THOUSAND_SOLDIERS -> thrust(performer, x);
            case ARTILLERY_OF_THE_ANCIENTS -> artillery(performer, x);
            case FINGER_OF_RUIN -> finger(performer, x);
            default -> {
            }
        }
    }

    /** A hit of the spear as in the game: a ball of white sparks, a ring of rays, a ring of air. */
    private static void burst(Vec3 place, Vec3 way, double big) {
        sparkBall(place, 2.7D * big, (int) Math.round(120.0D * big), Tone.WIND, way.scale(0.35D), 12.0D);
        wheel(place, way, 2.1D * big, Tone.WIND, 8.0D, 34);
        windRing(place, way, 0.3D, 2.6D * big, 9.0D, 0.0D, AIR);
        windRing(place.add(way.scale(0.6D)), way, 0.2D, 1.7D * big, 9.0D, 2.0D, AIR);
        windBall(place, 1.15D * big, 10.0D, 9, 0.0D);
        flare(place, 2.7D * big, SUN, 7.0D, 1.0D);
        flare(place, 1.3D * big, PURE, 4.0D, 1.0D);
        lights(place, 3.6D * big, SUN, 14.0D, 0.9D);
        puffs(RunicEffects.onGround(place), (int) Math.round(12.0D * big), 0.17D);
        stones(RunicEffects.onGround(place), (int) Math.round(7.0D * big), 0.16D);
        RunicEffects.shake(place, 0.75D * big);
        RunicEffects.sound(place, DRSounds.DRAUPNIR_SPEAR_EXPLOSION.get(), 0.9D, 1.2D);
        RunicEffects.sound(place, SoundEvents.TRIDENT_HIT, 1.0D, 0.6D);
    }

    // ---------------------------------------------------------------- Huldra Charge

    private static void huldra(Performer performer, int x) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        Vec3 tip = performer.point();
        Vec3 side = ahead.cross(UP).normalize();
        if (x > 1 && x < HuldraCharge.LEAVES) {
            double strong = x / 14.0D;
            double start = some() * Mth.TWO_PI;
            gather(tip, Tone.WIND, 2 + (int) Math.round(3.0D * strong), 1.0D + 0.4D * strong);
            streak(way -> tip.add(ahead.scale(-1.0D + way * 0.36D)).add(side.scale(Math.cos(start + way * 2.4D) * (0.72D - way * 0.17D))).add(0.0D, Math.sin(start + way * 2.4D) * (0.72D - way * 0.17D), 0.0D),
                    7.0D, 0.5D, 1.7D, 0.022D, x % 2 == 1 ? AIR : GOLD, 0.8D);
            if (x % 3 == 0) {
                puffs(feet.subtract(ahead.scale(0.3D)), 1, 0.07D);
            }
            if (x == 2) {
                RunicEffects.sound(feet, SoundEvents.TRIDENT_RIPTIDE_1, 0.35D, 1.4D);
            }
        }
        if (x == HuldraCharge.LEAVES - 1) {
            flare(tip, 0.95D, SUN, 4.0D, 1.0D);
        }
        if (x == HuldraCharge.LEAVES) {
            Vec3 behind = feet.subtract(ahead.scale(0.3D));
            puffs(behind, 14, 0.18D);
            stones(behind, 8, 0.16D);
            lights(behind, 2.4D, SUN, 10.0D, 0.7D);
            windRing(behind.add(0.0D, 0.9D, 0.0D), ahead, 0.4D, 2.0D, 9.0D, 0.0D, AIR);
            crown(behind.add(0.0D, 0.05D, 0.0D), Tone.WIND, 24, 2.4D, 0.35D, 0.3D, 0.035D, 0.8D, 8.0D);
            RunicEffects.sound(feet, SoundEvents.TRIDENT_RIPTIDE_3, 0.7D, 1.3D);
            RunicEffects.sound(feet, DRSounds.DRAUPNIR_SPEAR_THROWING.get(), 1.0D, 0.8D);
        }
        if (x >= HuldraCharge.LEAVES && x < HuldraCharge.LEAVES + 4 && !performer.act().isFree()) {
            Vec3 middle = feet.add(ahead.scale(0.6D)).add(0.0D, 1.05D, 0.0D);
            windRing(middle, ahead, 0.45D, 1.5D, 7.0D, 0.0D, AIR);
            if (x % 2 == 1) {
                wheel(middle, ahead, 1.0D, Tone.WIND, 5.0D, 16);
            }
            puffs(feet, 3, 0.10D);
            for (int i = 0; i < many(6.0D); i++) {
                dash(feet.add(ahead.scale(1.4D * some())).add(both() * 0.8D, 0.3D + 1.5D * some(), both() * 0.8D), ahead.scale(-0.34D), Tone.WIND.color(i), 6.0D, 0.0D, 2.6D);
            }
        }
    }

    // ---------------------------------------------------------------- Thrust of a Thousand Soldiers

    private static void thrust(Performer performer, int x) {
        Vec3 look = performer.look();
        Vec3 tip = performer.point();
        if (x < 10) {
            gather(tip, Tone.WIND, 2, 0.9D);
        }
        if (x > 35 && x < 45) {
            double strong = (x - 35.0D) / 10.0D;
            gather(tip, Tone.WIND, 3 + (int) Math.round(4.0D * strong), 1.2D + 0.5D * strong);
            if (x % 3 == 0) {
                windRing(tip, look, 1.0D, 0.12D, 6.0D, 0.0D, AIR);
            }
            puffs(performer.feet(), 1, 0.06D);
        }
        if (x == 37) {
            RunicEffects.sound(performer.feet(), SoundEvents.TRIDENT_RIPTIDE_1, 0.4D, 1.3D);
        }
        if (x == 44) {
            flare(tip, 1.2D, PURE, 4.0D, 1.0D);
        }
        boolean last = x == ThrustOfAThousandSoldiers.LAST;
        if (!last && ThrustOfAThousandSoldiers.stab(x) < 0) {
            return;
        }
        for (int i = 0; i < many(last ? 14.0D : 5.0D); i++) {
            dash(tip.add(any(0.18D)), look.scale(0.5D + 0.4D * some()).add(any(0.06D)), Tone.WIND.color(i), 6.0D + 4.0D * some(), 0.01D, 2.4D);
        }
        windRing(tip.subtract(look.scale(0.45D)), look, 0.10D, last ? 2.0D : 0.8D, last ? 9.0D : 6.0D, 0.0D, AIR);
        RunicEffects.sound(tip, SoundEvents.PLAYER_ATTACK_SWEEP, last ? 1.0D : 0.45D, last ? 0.6D : 1.3D + 0.05D * ThrustOfAThousandSoldiers.stab(x));
        if (last) {
            wheel(tip, look, 1.6D, Tone.WIND, 8.0D, 26);
            puffs(performer.feet(), 10, 0.15D);
        }
    }

    // ---------------------------------------------------------------- Artillery of the Ancients

    private static void artillery(Performer performer, int x) {
        Vec3 feet = performer.feet();
        Performer.Held spear = performer.weapon(true);
        if (x > 1 && x < ArtilleryOfTheAncients.THROWS) {
            double strong = x / 18.0D;
            double start = some() * Mth.TWO_PI;
            gather(spear.along(0.6D), Tone.WIND, 2 + (int) Math.round(3.0D * strong), 1.3D);
            if (x % 4 == 1) {
                windRing(feet.add(0.0D, 0.4D + 1.2D * some(), 0.0D), UP, 1.5D, 0.3D, 8.0D, 0.0D, AIR);
            }
            streak(way -> feet.add(around(start + way * 1.3D).scale(1.3D - 0.2D * way)).add(0.0D, 0.1D + 0.42D * way, 0.0D), 9.0D, 0.38D, 1.8D, 0.024D, x % 2 == 1 ? AIR : GOLD, 0.7D);
            if (x % 3 == 0) {
                puffs(feet, 2, 0.07D);
            }
        }
        if (x == ArtilleryOfTheAncients.THROWS) {
            hurl(performer, spear.grip().add(0.0D, 0.3D, 0.0D));
        }
        if (x == ArtilleryOfTheAncients.IS_BACK) {
            sparkBall(spear.along(0.4D), 1.1D, 36, Tone.WIND, spear.way(), 8.0D);
            windRing(spear.grip(), spear.way(), 0.1D, 0.9D, 7.0D, 0.0D, AIR);
            flare(spear.along(0.6D), 1.1D, SUN, 6.0D, 0.9D);
            RunicEffects.sound(feet, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0D, 0.8D);
        }
    }

    /** The spear flies up, and high above it becomes many. */
    private static void hurl(Performer performer, Vec3 from) {
        Vec3 feet = performer.feet();
        RunicEffects.shake(feet, 0.55D);
        RunicEffects.sound(feet, DRSounds.DRAUPNIR_SPEAR_THROWING.get(), 1.4D, 0.7D);
        RunicEffects.sound(feet, SoundEvents.TRIDENT_RIPTIDE_3, 0.6D, 1.5D);
        crown(feet.add(0.0D, 0.05D, 0.0D), Tone.WIND, 44, 3.0D, 0.5D, 0.4D, 0.04D, 1.0D, 10.0D);
        lights(feet, 3.2D, SUN, 14.0D, 0.9D);
        flare(from.add(0.0D, 1.2D, 0.0D), 2.3D, SUN, 7.0D, 1.0D);
        puffs(feet, 14, 0.17D);
        stones(feet, 7, 0.14D);
        for (int i = 0; i < 4; i++) {
            windRing(from.add(0.0D, 1.0D + i * 1.7D, 0.0D), UP, 0.15D, 1.5D - 0.2D * i, 8.0D, i * 1.2D, AIR);
        }
        RunicEffects.solid(14.0D, 0.0D, (canvas, age, part) -> {
            Vec3 now = from.add(0.0D, 1.6D * age + 0.09D * age * age, 0.0D);
            spear(canvas, now.add(0.0D, 1.0D, 0.0D), UP, age * 50.0D);
            Vec3[] tail = new Vec3[9];
            for (int i = 0; i < tail.length; i++) {
                tail[i] = new Vec3(from.x, Math.max(from.y - 0.001D * i, now.y - 1.2D - i * 0.9D), from.z);
            }
            if (age > 1.0D) {
                canvas.band(tail, u -> 0.15D * (1.0D - 0.5D * u), u -> (1.0D - u) * (1.0D - age / 18.0D), 7.0D, FireColors.WIND, 20.0D);
            }
        });
        RunicEffects.light(14.0D, 0.0D, (canvas, age, part) -> canvas.glow(from.add(0.0D, 1.0D + 1.6D * age + 0.09D * age * age, 0.0D), 0.95D, SUN, 1.0D));
        Vec3 sky = from.add(performer.ahead().scale(4.0D)).add(0.0D, 16.0D, 0.0D);
        RunicEffects.after(11.0D, () -> {
            sparkBall(sky, 4.2D, 90, Tone.WIND, new Vec3(0.0D, -0.4D, 0.0D), 14.0D);
            flare(sky, 5.5D, SUN, 12.0D, 1.0D);
            RunicEffects.sound(sky, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, 2.0D, 0.7D);
        });
    }

    private void lock(Player player, RunicEvent event, LivingEntity target) {
        Area area = this.areas.get(player);
        boolean stays = event.kind() == RunicEvent.Kind.AREA_STAYS;
        if (area == null || area.stays || area.age > 60) {
            if (stays) {
                return;
            }
            area = new Area();
            area.place = event.place();
            area.before = event.place();
            this.areas.put(player, area);
            this.show(area);
        }
        area.target = target;
        if (stays) {
            area.stays = true;
            area.place = event.place();
        } else if (target == null) {
            area.place = event.place();
        }
    }

    /** Rings on the ground, and arrows that point to the middle as long as the area still moves. */
    private void show(Area area) {
        RunicEffects.every(110, age -> {
            area.age = age;
            area.before = area.place;
            if (!area.stays && area.target != null && area.target.isAlive()) {
                area.place = area.place.lerp(RunicEffects.onGround(area.target.position()), ArtilleryOfTheAncients.FOLLOWS);
            }
        });
        float[] flat = new float[24];
        double wide = ArtilleryOfTheAncients.WIDE;
        RunicEffects.light(105.0D, 0.0D, (canvas, age, part) -> {
            Vec3 middle = area.before.lerp(area.place, canvas.partialTick);
            double now = canvas.now();
            double strong = Curves.smooth(age / 10.0D) * Curves.smooth((1.0D - part) * 4.0D);
            canvas.shine(middle, wide * 1.25D, area.stays ? RunicEffects.heights(middle, wide * 1.25D) : flat, SUN, 0.26D * strong * (area.stays ? 1.0D : 0.55D + 0.25D * Math.sin(now * 0.8D)));
            for (int k = 0; k < 3; k++) {
                Vec3[] ring = new Vec3[17];
                for (int i = 0; i < ring.length; i++) {
                    ring[i] = canvas.ground(middle.add(around(now * 0.15D + k * Mth.TWO_PI / 3.0D + i / 16.0D * 1.45D).scale(wide)), middle.y).add(0.0D, 0.08D, 0.0D);
                }
                canvas.ribbon(ring, 0.045D, k % 2 == 1 ? AIR : GOLD, 0.8D * strong, false);
            }
            for (int k = 0; !area.stays && k < 4; k++) {
                Vec3 out = around(k * Mth.TWO_PI / 4.0D - now * 0.10D);
                double inner = wide * (0.42D + 0.05D * Math.sin(now * 0.5D));
                canvas.dart(canvas.ground(middle.add(out.scale(inner + 0.7D)), middle.y).add(0.0D, 0.09D, 0.0D), canvas.ground(middle.add(out.scale(inner)), middle.y).add(0.0D, 0.09D, 0.0D), 0.07D, SUN, 0.9D * strong);
            }
        });
    }

    /** A spear falls from the sky, point first. */
    private static void fall(Vec3 place, Vec3 way, boolean stays) {
        if (!RunicEffects.isNear(place)) {
            return;
        }
        double fast = 2.6D;
        int falls = ArtilleryOfTheAncients.FALLS;
        double spin = some() * 360.0D;
        double seed = some() * 50.0D;
        RunicEffects.solid(falls, 0.0D, (canvas, age, part) -> {
            Vec3 tip = place.subtract(way.scale(fast * (falls - age)));
            spear(canvas, tip, way, spin + age * 35.0D);
            Vec3[] tail = new Vec3[7];
            for (int i = 0; i < tail.length; i++) {
                tail[i] = tip.subtract(way.scale(0.6D + i * 0.95D));
            }
            canvas.band(tail, u -> 0.10D * (1.0D - 0.6D * u), u -> 0.95D * (1.0D - u), seed, FireColors.WIND, 18.0D);
        });
        RunicEffects.light(falls, 0.0D, (canvas, age, part) -> canvas.glow(place.subtract(way.scale(fast * (falls - age) + 0.1D)), 0.55D, SUN, 0.9D));
        RunicEffects.after(falls, () -> {
            crown(place.add(0.0D, 0.05D, 0.0D), Tone.WIND, 18, 1.5D, 0.8D, 0.12D, 0.032D, 0.65D, 8.0D);
            flare(place.add(0.0D, 0.35D, 0.0D), 1.25D, SUN, 5.0D, 0.95D);
            lights(place, 1.7D, SUN, 9.0D, 0.7D);
            windRing(place.add(0.0D, 0.06D, 0.0D), UP, 0.15D, 1.5D, 8.0D, 0.0D, AIR);
            puffs(place, 3, 0.12D);
            stones(place, 3, 0.12D);
            splinter(place.add(0.0D, 0.15D, 0.0D), new Vec3(both() * 0.14D, 0.12D + 0.12D * some(), both() * 0.14D));
            RunicEffects.shake(place, 0.2D);
            RunicEffects.sound(place, DRSounds.DRAUPNIR_SPEAR_LANDING.get(), 0.8D, 1.1D);
            if (!stays) { // it goes up in wind
                windBall(place.add(0.0D, 0.45D, 0.0D), 0.55D, 7.0D, 4, 0.0D);
            }
        });
    }

    // ---------------------------------------------------------------- The Finger of Ruin

    private static void finger(Performer performer, int x) {
        Vec3 feet = performer.feet();
        Vec3 ahead = performer.ahead();
        if (x > 7 && x < 37) {
            double strong = Curves.smooth((x - 6.0D) / 18.0D);
            Vec3 above = feet.add(0.0D, 2.0D, 0.0D);
            Vec3 pointing = performer.weapon(true).way();
            double angle = Mth.atan2(pointing.z, pointing.x);
            for (int i = 0; i < (x % 2 == 1 ? 1 : 2); i++) {
                double radius = 1.4D + 2.4D * some() * strong;
                double height = both() * 0.75D;
                double start = angle + i * 2.6D;
                streak(way -> above.add(around(start + way).scale(radius)).add(0.0D, height + 0.10D * Math.sin(way * 2.0D), 0.0D), 13.0D, -0.30D - 0.16D * strong, -2.4D, 0.024D + 0.02D * strong, some() < 0.3D ? GOLD : AIR, 0.8D);
            }
            for (int i = 0; i < many(2.0D + 3.0D * strong); i++) {
                Vec3 out = around(some() * Mth.TWO_PI);
                streams(feet.add(out.scale(1.0D + 2.6D * some())).add(0.0D, 0.3D + 2.2D * some(), 0.0D), new Vec3(out.z * 0.3D * strong, 0.03D, -out.x * 0.3D * strong), Tone.WIND.color(i), 9.0D, 2.0D);
            }
            if (x % 2 == 1) {
                Vec3 out = around(some() * Mth.TWO_PI);
                mist(feet.add(out.scale(1.2D + 1.6D * some() * strong)).add(0.0D, 0.1D, 0.0D), new Vec3(out.z, 0.06D, -out.x).scale(0.18D * strong), 0.34D);
            }
            if (x % 6 == 2) {
                RunicEffects.sound(feet, SoundEvents.PLAYER_ATTACK_SWEEP, 0.4D + 0.4D * strong, 0.6D + 0.5D * strong);
            }
            if (x == 28) {
                lights(feet, 3.0D, SUN, 14.0D, 0.5D);
            }
        }
        Vec3 place = RunicEffects.onGround(feet.add(ahead.scale(1.75D)));
        if (x == FingerOfRuin.STABS) { // driven into the ground, dragged for a moment, and torn up
            RunicEffects.shake(place, 0.65D);
            RunicEffects.sound(place, SoundEvents.TRIDENT_HIT_GROUND, 1.2D, 0.5D);
            RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 0.4D, 1.3D);
            crown(place, Tone.WIND, 54, 2.6D, 0.55D, 0.25D, 0.04D, 0.95D, 10.0D);
            flare(place.add(0.0D, 0.3D, 0.0D), 2.2D, SUN, 7.0D, 1.0D);
            lights(place, 3.4D, SUN, 14.0D, 0.9D);
            puffs(place, 14, 0.17D);
            stones(place, 12, 0.17D);
            lumps(place, 7, 0.22D, 0.34D, 0.13D, 0.6D, earthAt(place));
        } else if (x > FingerOfRuin.STABS && x < FingerOfRuin.BREAKS_OUT) {
            stones(place.add(ahead.scale(0.2D * (x - FingerOfRuin.STABS))), 3, 0.14D);
            for (int i = 0; i < many(5.0D); i++) {
                Vec3 out = around(some() * Mth.TWO_PI);
                streams(place.add(out.scale(1.4D)).add(0.0D, 0.1D, 0.0D), new Vec3(-out.x * 0.12D - out.z * 0.2D, 0.05D, -out.z * 0.12D + out.x * 0.2D), Tone.WIND.color(i), 8.0D, 2.0D);
            }
        }
    }

    private void whirlwind(Player player, Vec3 place, Vec3 ahead) {
        RunicEffects.shake(place, 0.95D);
        RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 0.8D, 1.0D);
        RunicEffects.sound(place, SoundEvents.TRIDENT_RIPTIDE_3, 1.0D, 0.7D);
        crown(place, Tone.WIND, 80, 3.6D, 1.25D, 0.3D, 0.05D, 1.5D, 13.0D);
        windRing(place.add(0.0D, 0.12D, 0.0D), UP, 0.3D, 3.4D, 11.0D, 0.0D, AIR);
        windRing(place.add(0.0D, 1.2D, 0.0D), UP, 0.3D, 2.4D, 10.0D, 2.0D, AIR);
        windBall(place.add(0.0D, 1.0D, 0.0D), 1.8D, 12.0D, 12, 0.0D);
        flare(place.add(0.0D, 1.0D, 0.0D), 3.4D, SUN, 9.0D, 1.0D);
        lights(place, 4.8D, SUN, 18.0D, 1.0D);
        puffs(place, 18, 0.22D);
        stones(place, 14, 0.2D);
        ResourceLocation earth = earthAt(place);
        lumps(place, 14, 0.26D, 0.52D, 0.14D, 0.6D, earth);
        for (int i = 0; i < many(30.0D); i++) {
            RunicEffects.dash(place.add(both() * 0.4D, 0.2D, both() * 0.4D), new Vec3(both() * 0.10D + ahead.x * 0.05D, 0.35D + 0.45D * some(), both() * 0.10D + ahead.z * 0.05D), Tone.WIND.color(i), 14.0D, 0.0D, 0.86D, 0.02D, 2.4D, 0.03D);
        }
        Whirl whirl = new Whirl(place, ahead);
        this.whirls.put(player, whirl);
        this.show(whirl, earth);
    }

    private static final int LASTS = Whirlwind.LASTS;
    private static final double HIGH = 6.8D;

    private static double wide(double height) {
        return 0.40D + 0.30D * Math.pow(height, 1.18D);
    }

    private static double grown(double age) {
        return Curves.smooth(age / 8.0D) * Curves.smooth((LASTS - age) / 14.0D);
    }

    /** How high the wind has carried something, again and again from the ground to the top. */
    private static double rising(double start, double age) {
        return (start + age * 0.005D) % 1.0D;
    }

    private void show(Whirl whirl, ResourceLocation earth) {
        double[][] lines = new double[40][];
        for (int i = 0; i < lines.length; i++) {
            double kind = some();
            lines[i] = new double[]{(i + 0.5D) / lines.length, some() * Mth.TWO_PI, 0.32D + 0.26D * some(), 1.2D + 1.7D * some(), 0.022D + 0.036D * some(), kind < 0.2D ? GOLD : kind < 0.5D ? PURE : AIR};
        }
        double[][] veils = new double[9][];
        for (int i = 0; i < veils.length; i++) {
            veils[i] = new double[]{(i + 0.4D) / veils.length, some() * Mth.TWO_PI, 0.36D + 0.2D * some(), some() * 60.0D};
        }
        double[][] stones = new double[12][];
        for (int i = 0; i < stones.length; i++) {
            stones[i] = new double[]{some(), some() * Mth.TWO_PI, 0.22D + 0.2D * some(), 0.10D + 0.12D * some(), some()};
        }
        RunicEffects.solid(LASTS, 0.0D, (canvas, age, part) -> {
            Vec3 middle = whirl.at(canvas.partialTick);
            double grown = grown(age);
            double near = near(canvas, middle);
            for (double[] stone : stones) {
                double height = (stone[0] + age * 0.006D) % 1.0D * HIGH * 0.75D * grown + 0.15D;
                Vec3 out = around(stone[1] + age * stone[2]).scale(wide(height) * 1.05D);
                lump(canvas, middle.add(out).add(0.0D, height, 0.0D), stone[3] * grown, age, stone[4], earth);
            }
            for (double[] veil : veils) {
                double height = 0.15D + (HIGH - 0.4D) * rising(veil[0], age) * grown;
                double radius = wide(height) * (0.92D + 0.1D * Math.sin(age * 0.2D + veil[3]));
                Vec3[] points = new Vec3[10];
                for (int i = 0; i < points.length; i++) {
                    double angle = veil[1] + age * veil[2] + i / 9.0D * 2.5D;
                    points[i] = middle.add(around(angle).scale(radius)).add(0.0D, height + 0.16D * Math.sin(angle * 2.0D), 0.0D);
                }
                canvas.band(points, u -> (0.16D + 0.05D * height) * Math.sin(Math.PI * Mth.clamp(u * 0.98D + 0.01D, 0.0D, 1.0D)), u -> 0.62D * grown * near, veil[3], FireColors.WIND, 6.0D);
            }
        });
        RunicEffects.light(LASTS, 0.0D, (canvas, age, part) -> {
            Vec3 middle = whirl.at(canvas.partialTick);
            double grown = grown(age);
            double near = near(canvas, middle);
            canvas.shine(middle, 2.6D * grown, new float[24], SUN, 0.40D * grown * near);
            canvas.glow(middle.add(0.0D, 1.2D, 0.0D), 1.9D * grown, 0xBFD9FF, 0.30D * near);
            for (double[] line : lines) {
                double height = 0.08D + (HIGH - 0.1D) * rising(line[0], age) * grown;
                double radius = wide(height) * (0.92D + 0.22D * Math.sin(age * 0.21D + line[1])) * (0.5D + 0.5D * grown);
                double bend = 0.22D * Math.sin(age * 0.09D + height * 0.9D) * height;
                Vec3[] points = new Vec3[12];
                for (int i = 0; i < points.length; i++) {
                    double angle = line[1] + age * line[2] + i / 11.0D * line[3];
                    points[i] = middle.add(around(angle).scale(radius)).add(bend * 0.35D, height + 0.10D * Math.sin(angle * 2.0D), bend * 0.2D);
                }
                canvas.ribbon(points, line[4], (int) line[5], 0.72D * grown * near, false);
            }
        });
        RunicEffects.every(LASTS, age -> {
            whirl.before = whirl.place;
            whirl.pace = Mth.lerp(0.2D, whirl.pace, age < 8 ? 0.05D : Whirlwind.FAST);
            whirl.place = RunicEffects.onGround(whirl.place.add(whirl.ahead.scale(whirl.pace)));
            Vec3 middle = whirl.place;
            if (age < LASTS - 10) {
                for (int i = 0; i < many(3.0D); i++) {
                    Vec3 out = around(some() * Mth.TWO_PI);
                    mist(middle.add(out.scale(0.7D)).add(0.0D, 0.12D, 0.0D), new Vec3(-out.z * 0.17D, 0.03D, out.x * 0.17D), 0.40D);
                }
                for (int i = 0; i < many(2.0D); i++) {
                    Vec3 out = around(some() * Mth.TWO_PI);
                    double height = 0.3D + 5.0D * some();
                    streams(middle.add(out.scale(wide(height))).add(0.0D, height, 0.0D), new Vec3(-out.z * 0.36D, 0.07D, out.x * 0.36D), Tone.WIND.color(age + i), 9.0D, 2.0D);
                }
                if (age % 4 == 0) {
                    stones(middle, 2, 0.18D);
                }
                if (age % 14 == 1) {
                    RunicEffects.sound(middle, SoundEvents.ELYTRA_FLYING, 0.7D, 1.2D);
                }
            }
            if (age == LASTS - 12) {
                windRing(middle.add(0.0D, 1.0D, 0.0D), UP, 0.6D, 3.6D, 12.0D, 0.0D, AIR);
                sparkBall(middle.add(0.0D, 1.6D, 0.0D), 2.4D, 60, Tone.WIND, new Vec3(0.0D, 0.4D, 0.0D), 12.0D);
                puffs(middle, 12, 0.2D);
                RunicEffects.sound(middle, SoundEvents.TRIDENT_RIPTIDE_2, 0.8D, 0.8D);
            }
        });
    }

    /** Right in front of one's own eyes there is less of it. */
    private static double near(Canvas canvas, Vec3 middle) {
        return canvas.view.firstPerson ? Curves.smooth((middle.subtract(canvas.view.eye).horizontalDistance() - 0.8D) / 2.5D) : 1.0D;
    }

    // ---------------------------------------------------------------- every frame

    @Override
    public void draw(Performer performer, RunicAttack attack, Canvas canvas, double x) {
        double strong = switch (attack) {
            case HULDRA_CHARGE -> x < 15.0D ? Curves.smooth(x / 14.0D) * 0.9D : Curves.smooth((34.0D - x) / 14.0D);
            case THRUST_OF_A_THOUSAND_SOLDIERS -> x < 9.0D ? Curves.smooth(x / 9.0D) * 0.5D : x < 35.0D ? 0.5D + 0.02D * (x - 9.0D) : x < 46.0D ? 0.6D + 0.4D * Curves.smooth((x - 35.0D) / 9.0D) : Curves.smooth((62.0D - x) / 12.0D);
            case ARTILLERY_OF_THE_ANCIENTS -> x < 19.3D ? Curves.smooth(x / 17.0D) : x >= 34.0D ? Curves.smooth((44.0D - x) / 10.0D) : 0.0D;
            case FINGER_OF_RUIN -> x < 41.0D ? 0.25D + 0.55D * Curves.smooth((x - 8.0D) / 26.0D) : Curves.smooth((62.0D - x) / 16.0D);
            default -> 0.0D;
        };
        Performer.Held spear = performer.shown(canvas, true);
        boolean own = performer.isSeenByThemself(canvas);
        if (!canvas.isSolid() && strong >= 0.05D) { // the spear glows white and gold from its tip
            int count = own ? 5 : 7;
            for (int i = 0; i < count; i++) {
                double part = i / (count - 1.0D);
                canvas.glow(spear.along(Mth.lerp(part, TIP + 0.05D, -0.55D)), (0.36D - 0.14D * part) * (0.7D + 0.5D * strong), i % 2 == 1 ? SUN : WARM, strong * (1.0D - 0.72D * part) * 0.75D);
            }
            canvas.glow(spear.along(TIP), 0.50D + 0.35D * strong, SUN, strong);
        }
        if (attack == RunicAttack.HULDRA_CHARGE && x > 13.6D && x < 25.0D) {
            whirlAround(canvas, spear, own, Curves.smooth((x - 13.6D) / 2.0D) * Curves.smooth((25.0D - x) / 5.0D));
        }
    }

    /** Air that winds around the spear while it charges. */
    private static void whirlAround(Canvas canvas, Performer.Held spear, boolean own, double strong) {
        if (canvas.isSolid()) {
            if (!own) {
                Vec3[] points = new Vec3[6];
                for (int i = 0; i < points.length; i++) {
                    points[i] = spear.along(Mth.lerp(i / 5.0D, TIP + 0.2D, -0.5D));
                }
                canvas.band(points, u -> 0.05D + 0.30D * u, u -> strong * (1.0D - 0.75D * u), 3.0D, FireColors.WIND, 14.0D);
            }
            return;
        }
        Vec3[] axes = across(spear.way());
        for (int k = 0; k < 5; k++) {
            Vec3[] points = new Vec3[17];
            for (int i = 0; i < points.length; i++) {
                double part = i / 16.0D;
                double angle = k * Mth.TWO_PI / 5.0D + part * 5.2D - canvas.now() * 1.1D;
                double radius = (0.06D + 0.46D * Math.pow(1.0D - part, 1.2D)) * (own ? 0.7D : 1.0D);
                points[i] = spear.along(Mth.lerp(part, -0.35D, TIP + 0.16D)).add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
            }
            canvas.ribbon(points, 0.026D, k % 2 == 1 ? AIR : GOLD, 0.85D * strong, true);
        }
    }

    // ---------------------------------------------------------------- whom it hits

    @Override
    public void hear(Player player, RunicEvent event) {
        Entity entity = event.target() < 0 ? null : player.level.getEntity(event.target());
        LivingEntity target = entity instanceof LivingEntity living ? living : null;
        Vec3 middle = target == null ? event.place() : middle(target);
        switch (event.kind()) {
            case LUNGE_HITS -> {
                burst(middle, event.way(), 1.0D);
                Vec3 back = middle.add(event.way().scale((target == null ? 0.7D : target.getBbWidth()) * 0.5D + 0.1D));
                for (int i = 0; i < many(14.0D); i++) {
                    dash(back, event.way().scale(0.35D + 0.4D * some()).add(any(0.14D)).add(0.0D, 0.05D, 0.0D), Tone.WIND.color(i), 8.0D + 6.0D * some(), 0.018D, 2.0D);
                }
                wheel(back, event.way(), 1.1D, Tone.WIND, 7.0D, 20);
            }
            case STAB_HITS -> {
                int stab = event.number();
                Vec3 front = middle.subtract(event.way().scale(target == null ? 0.4D : target.getBbWidth() * 0.5D + 0.05D)).add(any(0.15D));
                wheel(front, event.way(), 0.80D + 0.05D * stab, Tone.WIND, 5.0D, 18);
                sparkBall(front, 0.95D + 0.05D * stab, 22, Tone.WIND, event.way().scale(-0.9D), 7.0D);
                flare(front, 0.75D + 0.06D * stab, SUN, 4.0D, 0.9D);
                lights(middle, 1.3D + 0.1D * stab, SUN, 7.0D, 0.45D);
                RunicEffects.sound(front, DRSounds.DRAUPNIR_SPEAR_HIT.get(), 0.6D, 1.1D + 0.05D * stab);
            }
            case LAST_THRUST_HITS -> burst(middle, event.way(), 1.05D);
            case AREA, AREA_STAYS -> this.lock(player, event, target);
            case SPEAR_FALLS -> fall(event.place(), event.way(), event.number() == 1);
            case SPEAR_HITS -> {
                sparkBall(middle, 1.4D, 34, Tone.WIND, new Vec3(0.0D, 0.6D, 0.0D), 9.0D);
                wheel(middle, UP, 1.0D, Tone.WIND, 6.0D, 18);
            }
            case WHIRLWIND -> this.whirlwind(player, event.place(), event.way());
            case WHIRLWIND_IS_AT -> {
                Whirl whirl = this.whirls.get(player);
                if (whirl != null) {
                    double off = whirl.place.distanceTo(event.place());
                    whirl.place = off > 3.0D ? event.place() : whirl.place.lerp(event.place(), 0.4D);
                    whirl.pace = off > 0.4D ? Whirlwind.HELD_UP : whirl.pace; // somebody heavy stands in its way
                }
            }
            case WHIRL_HITS -> sparkBall(middle, 0.9D, 16, Tone.WIND, Vec3.ZERO, 7.0D);
            default -> {
            }
        }
    }
}
