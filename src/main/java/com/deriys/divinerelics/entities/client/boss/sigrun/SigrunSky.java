package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Flight;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.FrostGround;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.traveller.PlantedSword;
import com.deriys.divinerelics.runic.IceSheet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.boss.sigrun.SigrunImpacts.*;
import static com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.*;
import static com.deriys.divinerelics.entities.client.boss.sigrun.SigrunShow.*;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;
import static com.deriys.divinerelics.miniboss.BossMove.isAt;
import static com.deriys.divinerelics.miniboss.BossMove.isBetween;

/** What one sees of the attacks that she makes out of the air. The seconds are those of her demo. */
@OnlyIn(Dist.CLIENT)
final class SigrunSky {
    /** When she leaves the ground, when she is highest, when she lands, and how strong the landing is. */
    private record Leap(double up, double top, double hit, double strong) {
    }

    private static final Leap[] PLUNGE = {new Leap(0.38D, 0.90D, 1.36D, 1.0D)};
    private static final Leap[] PLUNGE_THRICE = {new Leap(0.38D, 0.90D, 1.36D, 0.75D), new Leap(1.72D, 2.14D, 2.54D, 0.95D), new Leap(3.02D, 3.56D, 4.02D, 1.5D)};
    /** So many feathers she throws with each wing. Most of them find their enemy, the others stick in the ground around them. */
    private static final int FEATHERS = 9;
    /** When each pillar breaks out of the sky. */
    private static final double[] PILLARS_FALL = {1.02D, 1.50D};
    private static final double SKY = 13.0D;
    /** Out of so many puffs her mist is made. */
    private static final int BANK = 34;

    private final SigrunShow show;

    SigrunSky(SigrunShow show) {
        this.show = show;
    }

    void show(BossMove move, int tick) {
        if (move == SigrunMoves.PLUNGE) {
            this.plunge(tick, PLUNGE);
        } else if (move == SigrunMoves.PLUNGE_THRICE) {
            this.plunge(tick, PLUNGE_THRICE);
        } else if (move == SigrunMoves.FEATHERS) {
            this.feathers(tick);
        } else if (move == SigrunMoves.PILLARS) {
            this.pillars(tick);
        } else if (move == SigrunMoves.ICE) {
            this.ice(tick);
        } else if (move == SigrunMoves.HAMMER) {
            this.hammer(tick);
        } else if (move == SigrunMoves.FLASH) {
            this.flash(tick);
        }
    }

    // ---------------------------------------------------------------- plunges

    private void plunge(int tick, Leap[] leaps) {
        for (int i = 0; i < leaps.length; i++) {
            double up = leaps[i].up;
            double top = leaps[i].top;
            double hit = leaps[i].hit;
            Glow glow = i == leaps.length - 1 && leaps.length > 1 ? Glow.BLAZE : Glow.GLORY;
            double strong = leaps[i].strong;
            if (isAt(tick, up + 0.03D)) {
                this.show.liftOff(0.9D + 0.15D * strong);
                rubble(this.show.here(), 5, 0.16D, 0.24D, 0.12D);
                Vec3 ground = this.show.here();
                for (int k = 0; k < 3; k++) { // the air she leaves behind
                    windRing(ground.add(0.0D, 1.2D + 1.6D * k, 0.0D), UP, 0.3D, 1.3D + 0.2D * k, 9.0D, k * 1.6D, AIR);
                }
            }
            if (isBetween(tick, up + 0.05D, up + 0.34D) && some() < 0.8D) {
                moult(this.show.of("body"), 1, 0.5D, 0.05D, Glow.GLORY);
            }
            if (isAt(tick, top - 0.14D)) { // a star behind her while the wings brake
                rays(this.show.on("back"), 7.0D, 2.3D, 15, 0.62D, glow, true);
                glimmerOn(this.show.on("back"), 1.1D, 9.0D, 0.8D, glow);
                moult(this.show.of("chest"), 7, 1.4D, 0.06D, Glow.GLORY);
            } else if (isAt(tick, top + 0.10D)) {
                this.show.wingTips(span(top + 0.10D, hit), 9.0D, 1.5D, glow);
            } else if (isAt(tick, top + 0.16D)) { // the air burns around her feet
                this.show.bow("feet", span(top + 0.16D, hit), 1.15D + 0.2D * strong, 1.0D, glow);
            } else if (isAt(tick, hit)) {
                this.lands(strong, glow);
            }
        }
    }

    private void lands(double strong, Glow glow) {
        Vec3 ground = this.show.here();
        double root = Math.sqrt(strong);
        SigrunRunes.sign(ground, this.show.way(0.0D, 0.0D, 1.0D), 1.73D * root, 38.0D + 14.0D * strong, 1.0D, glow);
        rift(ground, 2.2D * root, glow);
        pool(ground, 3.6D * root, 16.0D, 0.75D, glow);
        column(ground, 3.2D * strong + 1.5D, 10.0D, 0.30D, 1.3D * root, glow);
        slam(ground, strong, glow);
        ring(ground, 0.5D, 4.4D * root, 11.0D, 0.17D, 0.9D, glow);
        rubble(ground, (int) Math.round(9.0D * strong), 0.2D, 0.36D, 0.17D);
        plumage(ground.add(0.0D, 0.4D, 0.0D), (int) Math.round(13.0D * strong), 2.7D * root, 0.55D, 0.42D, glow, 0.0D);
        windRing(ground.add(0.0D, 0.4D, 0.0D), UP, 0.7D, 3.6D * root, 10.0D, 0.0D, AIR);
        int count = many(6.0D * strong);
        for (int i = 0; i < count; i++) { // some of her blades stick in the ground around her
            Vec3 out = around((i + some() * 0.7D) / count * Mth.TWO_PI);
            Vec3 there = SigrunRunes.below(ground.add(out.scale((1.3D + 1.3D * some()) * root)).add(0.0D, 0.5D, 0.0D));
            fling(ground.add(out.scale(0.4D)).add(0.0D, 1.8D, 0.0D), there, out.scale(1.2D).add(0.0D, 2.6D, 0.0D), out.scale(0.4D).add(0.0D, -3.0D, 0.0D), 0.4D, 6.4D + 2.4D * some(), new Flight(0.46D, glow, false, 26.0D, false, 0.2D, 0.6D));
        }
    }

    // ---------------------------------------------------------------- feathers

    private void feathers(int tick) {
        if (isAt(tick, 0.24D)) {
            this.show.liftOff(0.9D);
        }
        int[] thrown = SigrunMoves.thrown(SigrunMoves.FEATHERS);
        for (int lash = 0; lash < thrown.length; lash++) {
            Vec3 aim = this.show.sigrun().getAim(lash);
            for (int i = 0; i < SIDES.length; i++) {
                if (lash < 2 && lash != i) {
                    continue; // first one wing, then the other, then both
                }
                String side = SIDES[i];
                if (tick == thrown[lash] - 3) {
                    grows(this.show.on(side + "_wrist"), 5.0D, 0.35D, 0.35D, 0.0D, 0.75D, Glow.GLORY);
                } else if (tick == thrown[lash] - 1) {
                    this.show.vortex(side + "_tip", 4.0D, 7.0D, 1.5D, 0.035D, 0.75D, Glow.GLORY);
                    this.show.cut(side, 3.0D, FireColors.WIND);
                } else if (tick == thrown[lash]) {
                    this.lash(side, aim, SigrunMoves.FEATHERS.getHit(lash) - tick);
                }
            }
            if (tick == SigrunMoves.FEATHERS.getHit(lash)) {
                glimmerOn(() -> aim, 0.9D, 5.0D, 1.0D, Glow.GLORY);
                sparkBall(aim, 0.7D, 12, GOLDEN, new Vec3(0.0D, 0.2D, 0.0D), 8.0D);
                plumage(aim, 7, 1.0D, 0.35D, 0.28D, Glow.GLORY, 0.5D);
                moult(aim, 6, 0.4D, 0.10D, -0.012D, 26.0D, 0.20D, 2.0D, Glow.GLORY, 0.5D);
            }
        }
    }

    /** The blades let go of their feathers one after the other, from the shoulder to the point of the wing. They fan out and close in. */
    private void lash(String side, Vec3 aim, int lasts) {
        Vec3 chest = this.show.of("chest");
        RunicEffects.sound(chest, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0D, 1.5D);
        for (int i = 0; i < FEATHERS; i++) {
            Vec3 from = this.show.of(i < 3 ? side + "_short_" + (2 * i + 1) : side + "_long_" + (i - 2));
            boolean finds = i % 2 == 0 || i == 5;
            Vec3 to = finds ? aim.add(both() * 0.22D, both() * 0.45D, 0.0D) : SigrunRunes.below(aim.add(this.show.way(both() * 1.7D, 0.0D, 0.4D + 1.7D * some())));
            Vec3 end = this.open(from, to);
            Vec3 way = end.subtract(from);
            Vec3 out = from.subtract(chest).normalize();
            fling(from, end, out.scale(way.length() * 0.75D).add(this.show.way(0.0D, 0.8D + 0.5D * both(), 0.6D)), way.scale(1.25D).add(0.0D, finds ? 0.0D : -2.2D, 0.0D), i * 0.22D, lasts + (finds ? (i - 4) * 0.24D : 1.2D + 2.0D * some()) - i * 0.22D,
                    new Flight(0.80D, Glow.GLORY, i % 2 == 1, finds ? 4.0D : 30.0D, false, 0.9D, 1.0D));
        }
    }

    /** Where something ends that flies there: at the first wall. */
    private Vec3 open(Vec3 from, Vec3 to) {
        HitResult wall = this.show.sigrun().level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.show.sigrun()));
        return wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
    }

    // ---------------------------------------------------------------- pillars of fire

    private void pillars(int tick) {
        Sigrun sigrun = this.show.sigrun();
        if (isAt(tick, 0.24D)) {
            this.show.liftOff(0.9D);
        }
        for (int i = 0; i < PILLARS_FALL.length; i++) {
            BossMark mark = SigrunMoves.PILLAR_MARKS.get(i);
            int number = i;
            Supplier<Vec3> place = () -> sigrun.getAim(number);
            double falls = PILLARS_FALL[i];
            String hand = SIDES[i] + "_fingers";
            if (tick == mark.shown()) {
                this.show.marks(mark, place);
            } else if (tick == mark.locked() + 1) { // embers glow in the ground
                Vec3 ground = place.get();
                double lasts = mark.blow() - tick;
                SigrunRunes.small(ground, this.show.way(0.0D, 0.0D, -1.0D), 0.86D, lasts + 4.0D, 0.55D, Glow.BLAZE);
                burnt(ground, false);
                lights(ground, 1.6D, FIRE, lasts, 0.6D);
            }
            if (tick > mark.locked() && tick < mark.blow()) {
                for (int k = 0; k < many(3.0D); k++) {
                    ember(place.get().add(both() * 0.8D, 0.05D, both() * 0.8D), new Vec3(both() * 0.02D, 0.06D + 0.06D * some(), both() * 0.02D), 8.0D + 8.0D * some(), 0.05D + 0.04D * some());
                }
            }
            if (isBetween(tick, falls - 0.34D, falls)) {
                this.show.gathers(hand, Tone.FIRE, 2, 0.9D);
            }
            if (isAt(tick, falls - 0.06D)) { // from her hand a thread of fire up into the sky, and there it breaks loose
                double seed = some() * 90.0D;
                Supplier<Vec3> begins = this.show.whileItLasts(this.show.on(hand));
                RunicEffects.light(mark.blow() - tick, 0.0D, (canvas, age, part) -> {
                    Vec3 from = begins.get();
                    if (from == null) {
                        return;
                    }
                    Vec3 to = place.get().add(0.0D, 12.0D * (1.0D - part * part) + 0.5D, 0.0D);
                    ray(canvas, zigzag(from, from.lerp(to, Math.min(1.0D, part * 3.0D)), seed + Math.floor(age / 2.0D), 0.10D), 0.030D, 0.8D * (1.0D - part), Glow.BLAZE, 0.5D);
                });
            } else if (isAt(tick, falls)) {
                this.fallsDown(place.get(), mark.blow() - tick);
            } else if (tick == mark.blow()) {
                this.burstsOpen(place.get());
            }
        }
    }

    /** A column of flames comes down out of the sky, and its end follows it into the ground. */
    private void fallsDown(Vec3 ground, double falls) {
        int shift = random().nextInt(100);
        double turned = some() * Mth.TWO_PI;
        Sigrun sigrun = this.show.sigrun();
        int move = sigrun.getMoveStart();
        boolean[] over = new boolean[1]; // somebody has brought her down before it was there
        RunicEffects.solid(falls + 8.0D, 0.0D, (canvas, age, part) -> {
            over[0] |= age < falls && sigrun.getMoveStart() != move;
            if (over[0]) {
                return;
            }
            double low = lowEnd(age, falls);
            double high = highEnd(age, falls);
            for (int i = 0; i < 9 && high > low; i++) {
                double up = low + i * (Math.min(high, low + 9.0D) - low) / 9.0D;
                canvas.flame(ground.add(0.10D * Math.sin(canvas.now() * 0.9D + i * 2.1D), up, 0.10D * Math.cos(canvas.now() * 1.1D + i)), 0.85D, 1.7D, 1.0D, shift + i * 7);
            }
        });
        RunicEffects.light(falls + 8.0D, 0.0D, (canvas, age, part) -> {
            double low = lowEnd(age, falls);
            double high = highEnd(age, falls);
            if (high <= low || over[0]) {
                return;
            }
            Vec3[] core = new Vec3[5];
            for (int i = 0; i < core.length; i++) {
                core[i] = ground.add(0.0D, Mth.lerp(i / 4.0D, low, Math.min(high, low + 8.0D)), 0.0D);
            }
            ray(canvas, core, 0.16D, along -> 1.0D - 0.7D * along, Glow.BLAZE, 0.5D);
            for (int line = 0; line < 2; line++) {
                Vec3[] winds = new Vec3[17];
                for (int i = 0; i < winds.length; i++) {
                    double along = i / 16.0D;
                    winds[i] = ground.add(around(turned + along * 6.0D + canvas.now() * 0.8D + line * Math.PI).scale(0.35D + 0.25D * along)).add(0.0D, Mth.lerp(along, low, Math.min(high, low + 6.0D)), 0.0D);
                }
                ray(canvas, winds, 0.045D, along -> 1.0D - along, Glow.BLAZE, 0.5D);
            }
            if (age < falls) {
                canvas.glow(ground.add(0.0D, low, 0.0D), 1.6D, FIRE, 0.8D);
            }
        });
    }

    private static double lowEnd(double age, double falls) {
        return Math.max(0.0D, SKY * (1.0D - Math.pow(age / falls, 1.6D)));
    }

    private static double highEnd(double age, double falls) {
        return age > falls ? SKY * (1.0D - (age - falls) / 8.0D) : SKY;
    }

    private void burstsOpen(Vec3 ground) {
        slam(ground, 1.1D, Glow.BLAZE);
        ring(ground, 0.4D, 3.3D, 8.0D, 0.16D, 0.7D, Glow.BLAZE);
        SigrunRunes.sign(ground, this.show.way(0.0D, 0.0D, -1.0D), 1.28D, 62.0D, 1.0D, Glow.BLAZE);
        rift(ground, 1.9D, Glow.BLAZE);
        burnt(ground, true);
        if (this.show.sigrun().level instanceof ClientLevel level) {
            FireWheelEffects.blast(level, this.show.sigrun(), ground, 1.0D, 0.5D, Vec3.ZERO);
        }
        plumage(ground.add(0.0D, 0.3D, 0.0D), 10, 2.0D, 0.8D, 0.42D, Glow.BLAZE, 0.0D);
        for (int i = 0; i < many(14.0D); i++) {
            ember(ground.add(both() * 0.4D, 0.3D, both() * 0.4D), new Vec3(both() * 0.12D, 0.14D + 0.12D * some(), both() * 0.12D), 14.0D + 12.0D * some(), 0.06D + 0.05D * some());
        }
        RunicEffects.sound(ground, SoundEvents.FIRECHARGE_USE, 1.0D, 0.7D);
        int burns = this.show.sigrun().getBurning();
        Recordings.playFor(BossSounds.of("sigrun", "burning_loop"), SoundSource.HOSTILE, ground, burns, () -> true);
        RunicEffects.every(burns, age -> {
            if (age % 4 == 0) {
                flame(SigrunRunes.below(ground.add(both() * 0.9D, 0.5D, both() * 0.9D)), Math.min(12.0D + 8.0D * some(), burns - age + 2.0D), 0.8D + 0.4D * some(), 0.9D);
            }
        });
    }

    private static void burnt(Vec3 ground, boolean large) {
        if (Minecraft.getInstance().level != null) {
            FireWheelEffects.burn(Minecraft.getInstance().level, ground, large);
        }
    }

    // ---------------------------------------------------------------- ice out of the mist

    private void ice(int tick) {
        if (isAt(tick, 0.52D)) {
            gust(this.show.here(), 1.4D);
            SigrunRunes.small(this.show.here(), this.show.way(0.0D, 0.0D, 1.0D), 1.09D, 60.0D, 0.7D, Glow.RIME);
            this.show.wingTips(6.0D, 9.0D, 1.0D, Glow.RIME);
            RunicEffects.sound(this.show.of("chest"), SoundEvents.PLAYER_HURT_FREEZE, 1.0D, 0.6D);
        } else if (isAt(tick, 0.7D)) {
            FrostGround.freeze(this.show.here(), IceSheet.round(2.6D, 90.0D), this.show.way(0.0D, 0.0D, 1.0D));
        }
        if (isAt(tick, 0.60D)) {
            this.bank(span(0.60D, 5.35D));
        }
        if (isBetween(tick, 0.50D, 5.05D)) { // single wisps that come loose from it
            this.wisp(this.show.ahead(1.0D + 0.6D * both(), 2.6D * both(), 1.7D + 0.6D * both()), this.show.way(both() * 0.03D, both() * 0.01D, 0.02D * some()), 0.4D + 0.3D * some());
        }
        int[] thrown = SigrunMoves.thrown(SigrunMoves.ICE);
        for (int i = 0; i < thrown.length; i++) {
            String hand = SIDES[i % 2] + "_fingers";
            int hit = SigrunMoves.ICE.getHit(i);
            if (tick >= thrown[i] - 6 && tick <= thrown[i]) {
                this.show.gathers(hand, Tone.FROST, 2, 0.8D);
            }
            if (tick == thrown[i] - 6) { // each one is seen growing at her hand before it flies
                this.iceGrows(hand);
            } else if (tick == thrown[i]) {
                this.splinters(this.show.of(hand).add(this.show.way(0.0D, 0.0D, 0.35D)), this.show.sigrun().getAim(i), hit - tick);
            } else if (tick == hit) {
                Vec3 place = this.show.sigrun().getAim(i);
                iceBurst(place, 0.45D, 5);
                flare(place, 0.95D, COLD, 3.5D, 0.85D);
                sparkBall(place, 0.9D, 14, Tone.FROST, new Vec3(0.0D, 0.3D, 0.0D), 7.0D);
                Vec3 ground = SigrunRunes.below(place);
                rift(ground, 1.1D, Glow.RIME);
                FrostGround.freeze(ground, IceSheet.round(1.65D, 38.0D), this.show.way(0.0D, 0.0D, 1.0D));
                ring(ground, 0.4D, 1.9D, 9.0D, 0.16D, 1.0D, Glow.RIME);
                plumage(place, 8, 1.3D, 0.35D, 0.34D, Glow.RIME, 0.0D);
                RunicEffects.sound(place, SoundEvents.GLASS_BREAK, 0.8D, 1.3D);
            }
        }
    }

    /** Three feathers of ice grow at her hand before they fly. */
    private void iceGrows(String hand) {
        RunicEffects.light(6.0D, 0.0D, (canvas, age, part) -> {
            Vec3 place = this.show.of(hand).add(this.show.way(0.0D, 0.0D, 0.35D));
            glimmer(canvas, place, 0.3D + 0.5D * part, 0.8D * part, Glow.RIME);
            for (int k = -1; k <= 1; k++) {
                quill(canvas, place.add(this.show.way(k * 0.16D, 0.0D, -0.3D)), this.show.way(k * 0.25D, 0.04D, 1.0D), UP, (0.9D - 0.2D * Math.abs(k)) * part, 0.95D, Glow.RIME, false);
            }
        });
    }

    /** Three feathers of ice: the middle one finds its enemy, the others stick in the ground beside them. */
    private void splinters(Vec3 from, Vec3 aim, int lasts) {
        windRing(from, this.show.way(0.0D, 0.0D, 1.0D), 0.15D, 1.3D, 7.0D, 0.0D, COLD);
        flare(from, 0.8D, COLD, 4.0D, 0.8D);
        RunicEffects.sound(from, SoundEvents.TRIDENT_THROW, 0.8D, 1.5D);
        for (int k = -1; k <= 1; k++) {
            Vec3 to = k == 0 ? aim : SigrunRunes.below(aim.add(this.show.way(k * (0.8D + 0.3D * some()), 0.0D, 0.5D + 0.6D * some())));
            Vec3 end = this.open(from, to);
            Vec3 way = end.subtract(from);
            fling(from, end, this.show.way(k * 2.0D, 0.7D, way.length()), way.scale(1.3D), 0.0D, lasts + (k == 0 ? 0.0D : 1.0D), new Flight(k == 0 ? 1.05D : 0.75D, Glow.RIME, false, k == 0 ? 3.0D : 34.0D, false, k == 0 ? 0.9D : 0.3D, 1.6D));
        }
    }

    /** Of the same stuff as the bank. Particles would cut holes into it. */
    private void wisp(Vec3 place, Vec3 drifts, double size) {
        RunicEffects.light(16.0D, 0.0D, (canvas, age, part) -> {
            Vec3 now = place.add(drifts.scale(age));
            cloud(canvas, now, size * (0.6D + 0.6D * part), 0.45D * Math.sin(part * Math.PI), 0xE6F0FF, Canvas.icy(canvas.lightAt(now)));
        });
    }

    /**
     * One puff of her bank of mist.
     *
     * @param right where it is, seen from her
     * @param sways where in its swaying it begins
     * @param late  so many ticks after the others it grows
     */
    private record Puff(double right, double up, double ahead, double size, double sways, double late) {
    }

    /** A bank of frozen mist, wide and flat, that gathers before her until only her shadow is left. It is darker by night, and drifts apart when somebody brings her down. */
    private void bank(double lasts) {
        Puff[] puffs = new Puff[BANK];
        for (int i = 0; i < puffs.length; i++) {
            double aside = both();
            puffs[i] = new Puff(aside * 2.9D, 1.55D + both() * 0.75D * (1.0D - Math.abs(aside) * 0.6D), 1.05D + 0.55D * both(), 0.75D + 0.45D * some(), some() * Mth.TWO_PI, 26.0D * Math.abs(aside) * some());
        }
        int move = this.show.sigrun().getMoveStart();
        double[] brokenOffAt = {-1.0D};
        RunicEffects.light(lasts, 0.0D, (canvas, age, part) -> {
            Sigrun sigrun = this.show.sigrun();
            if (brokenOffAt[0] < 0.0D && sigrun.getMoveStart() != move) {
                brokenOffAt[0] = age;
            }
            double fades = Math.min(1.0D, (lasts - age) / 10.0D) * (brokenOffAt[0] < 0.0D ? 1.0D : Math.max(0.0D, 1.0D - (age - brokenOffAt[0]) / 10.0D));
            if (sigrun.isRemoved() || fades <= 0.0D) {
                return;
            }
            Vec3 feet = sigrun.getPosition(canvas.partialTick);
            int light = Canvas.icy(canvas.lightAt(feet.add(0.0D, 1.5D, 0.0D)));
            for (Puff puff : puffs) {
                double grown = Curves.smooth((age - puff.late) / 14.0D);
                Vec3 place = feet.add(this.show.way(puff.right + 0.12D * Math.sin(age * 0.06D + puff.sways), puff.up + 0.09D * Math.sin(age * 0.08D + puff.sways * 1.7D), puff.ahead));
                cloud(canvas, place, puff.size * (0.5D + 0.5D * grown), 0.75D * grown * fades, 0xE6F0FF, light);
            }
        });
    }

    // ---------------------------------------------------------------- the hammer of light

    private void hammer(int tick) {
        Sigrun sigrun = this.show.sigrun();
        if (isAt(tick, 0.24D)) {
            this.show.liftOff(1.0D);
        } else if (isAt(tick, 0.50D)) {
            Vec3 head = this.show.of("hammer");
            glimmerOn(this.show.on("hammer"), 1.1D, 9.0D, 1.0D, Glow.GLORY);
            sparkBall(head, 0.6D, 16, PALE, new Vec3(0.0D, 0.1D, 0.0D), 9.0D);
            plumage(head, 9, 1.0D, 0.35D, 0.3D, Glow.GLORY, 0.0D);
            RunicEffects.sound(head, SoundEvents.BEACON_ACTIVATE, 1.0D, 1.5D);
        } else if (isAt(tick, 0.55D)) {
            RunicEffects.light(49.0D, 0.0D, (canvas, age, part) -> {
                if (sigrun.getMove() == SigrunMoves.HAMMER) {
                    glimmer(canvas, this.show.of("hammer"), 0.40D + 0.08D * Math.sin(canvas.now() * 0.9D), 0.75D, Glow.GLORY);
                }
            });
        } else if (isAt(tick, 0.74D)) {
            this.show.sheet("hammer_in", "hammer_out", span(0.74D, 1.94D), 4.4D);
            this.show.vortex("hammer_out", span(0.74D, 1.94D), 10.0D, 1.6D, 0.012D, 0.75D, Glow.GLORY);
        } else if (isAt(tick, 2.05D)) {
            rays(this.show.whileItLasts(this.show.on("hammer")), span(2.05D, 2.86D), 1.9D, 13, 0.7D, Glow.GLORY, false);
        } else if (tick == SigrunMoves.HAMMER_MARK.shown()) {
            this.show.marks(SigrunMoves.HAMMER_MARK, sigrun::getHammerPlace);
        } else if (isAt(tick, 2.84D)) {
            this.show.sheet("hammer_in", "hammer_out", span(2.84D, 3.08D), 4.0D);
        } else if (isAt(tick, 2.90D)) {
            this.lightFalls(sigrun);
        } else if (isAt(tick, 2.98D)) {
            this.lightStrikes(sigrun.getHammerPlace());
        }
        if (isBetween(tick, 0.74D, 1.94D)) {
            golden(this.show.of("hammer"), 4, 0.10D, 0.004D);
        }
        if (isBetween(tick, 2.05D, 2.80D)) {
            this.show.gathers("hammer", PALE, 3, 1.4D);
        }
    }

    /** The light leaves her mace, runs down to the ground before it and stays tied to it while it goes out. */
    private void lightFalls(Sigrun sigrun) {
        RunicEffects.light(8.0D, 0.0D, (canvas, age, part) -> {
            Vec3 from = this.show.of("hammer");
            Vec3 to = sigrun.getHammerPlace();
            double runs = Mth.clamp((age + 0.2D) / 1.6D, 0.0D, 1.0D);
            double left = age < 3.0D ? 1.0D : Math.max(0.0D, 1.0D - (age - 3.0D) / 4.4D);
            Vec3[] points = new Vec3[13];
            for (int i = 0; i < points.length; i++) {
                double along = i / 12.0D * runs;
                double bends = Math.sin(along * Math.PI);
                points[i] = from.lerp(to, along).add(Math.sin(along * 6.6D) * 0.34D * bends, 0.0D, Math.cos(along * 5.1D) * 0.22D * bends);
            }
            ray(canvas, points, 0.22D * left, Math.sqrt(left), Glow.GLORY, 1.0D);
            ray(canvas, points, 0.08D, left, Glow.GLORY, 1.0D);
        });
    }

    private void lightStrikes(Vec3 ground) {
        glimmerOn(() -> ground.add(0.0D, 0.5D, 0.0D), 2.6D, 7.0D, 1.0D, Glow.GLORY);
        SigrunRunes.sign(ground, this.show.way(0.0D, 0.0D, 1.0D), 1.98D, 58.0D, 1.0D, Glow.GLORY);
        rift(ground, 2.6D, Glow.GLORY);
        column(ground, 5.5D, 9.0D, 0.4D, 1.5D, Glow.GLORY);
        pool(ground, 4.6D, 18.0D, 0.8D, Glow.GLORY);
        slam(ground, 1.6D, Glow.MOON);
        rubble(ground, 12, 0.2D, 0.38D, 0.15D);
        plumage(ground.add(0.0D, 0.4D, 0.0D), 18, 3.0D, 0.7D, 0.42D, Glow.GLORY, 0.0D);
        RunicEffects.sound(ground, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.9D, 1.2D);
        PlantedSword.Ring ring = SigrunMoves.HAMMER_RING;
        RunicEffects.light(ring.lasts() + 2.0D, 0.0D, (canvas, age, part) -> this.runs(canvas, ground, ring.radius(age), age, Math.min(1.0D, (1.0D - part) * 2.4D)));
        RunicEffects.every(ring.lasts(), age -> {
            for (int i = 0; i < 5; i++) {
                stones(SigrunRunes.below(ground.add(around(some() * Mth.TWO_PI).scale(ring.radius(age))).add(0.0D, 0.5D, 0.0D)), 1, 0.05D);
            }
        });
    }

    /** The ring that runs out over the field, crowned with feathers, low enough to be jumped over. */
    private void runs(Canvas canvas, Vec3 middle, double radius, double age, double strong) {
        int feathers = Math.min(56, (int) Math.round(8.0D + radius * 7.0D));
        Vec3[] points = new Vec3[feathers + 1];
        for (int i = 0; i <= feathers; i++) {
            points[i] = canvas.ground(middle.add(around((double) (i % feathers) / feathers * Mth.TWO_PI).scale(radius)), middle.y).add(0.0D, 0.08D, 0.0D);
        }
        ray(canvas, points, 0.10D, strong, Glow.GLORY, 1.0D);
        for (int i = 0; i < feathers; i++) {
            Vec3 out = around((double) i / feathers * Mth.TWO_PI);
            quill(canvas, points[i], out.scale(0.45D).add(0.0D, 1.0D, 0.0D), out, 0.50D + 0.12D * Math.sin(i * 2.7D + age), strong * 0.85D, Glow.GLORY, false);
        }
    }

    // ---------------------------------------------------------------- the blinding light

    private void flash(int tick) {
        Supplier<Vec3> light = () -> this.show.of("chest").add(this.show.way(0.0D, -0.1D, 0.75D));
        if (isAt(tick, 0.24D)) {
            this.show.liftOff(1.0D);
        } else if (isAt(tick, 0.62D) || isAt(tick, 1.08D)) {
            this.show.wingTips(5.0D, 9.0D, 1.0D, Glow.GLORY);
        } else if (isAt(tick, 1.28D)) {
            rays(this.show.whileItLasts(light), span(1.28D, 2.26D), 2.9D, 19, 0.85D, Glow.GLORY, false);
            grows(this.show.whileItLasts(light), 19.0D, 0.5D, 1.0D, 0.35D, 0.6D, Glow.GLORY);
            RunicEffects.sound(light.get(), SoundEvents.BEACON_POWER_SELECT, 1.0D, 1.6D);
        } else if (isAt(tick, 2.27D)) {
            this.clap(light.get());
        }
        if (isBetween(tick, 1.30D, 2.12D)) {
            gather(light.get(), PALE, 4, 2.2D);
            if (some() < 0.7D) {
                moult(light.get().add(both() * 1.6D, both() * 1.2D, both() * 0.4D), 1, 0.1D, 0.05D, 0.03D, 26.0D, 0.22D, 2.0D, Glow.GLORY, 0.0D);
            }
        }
    }

    private void clap(Vec3 place) {
        RunicEffects.light(17.0D, 0.0D, (canvas, age, part) -> {
            double fades = Math.pow(1.0D - part, 1.6D);
            canvas.glow(place, 5.2D * (0.55D + 0.6D * (1.0D - (1.0D - part) * (1.0D - part))), 0xFFFFEB, 0.8D * fades);
        });
        glimmerOn(() -> place, 3.0D, 9.0D, 1.0D, Glow.GLORY);
        rays(() -> place, 11.0D, 7.0D, 22, 1.0D, Glow.GLORY, true);
        plumage(place, 34, 4.6D, 0.1D, 0.56D, Glow.GLORY, 0.0D);
        pool(this.show.here(), 6.5D, 18.0D, 0.7D, Glow.GLORY);
        RunicEffects.light(10.0D, 0.0D, (canvas, age, part) -> {
            double radius = 0.6D + 13.0D * (1.0D - Math.pow(1.0D - part, 1.6D));
            Vec3[] points = new Vec3[57];
            for (int i = 0; i < points.length; i++) {
                points[i] = place.add(around(i / 56.0D * Mth.TWO_PI).scale(radius));
            }
            ray(canvas, points, 0.13D * (1.0D - part * 0.5D), 1.0D - part, Glow.GLORY, 1.0D);
        });
        moult(place, 26, 3.0D, 0.05D, -0.012D, 34.0D, 0.24D, 6.0D, Glow.GLORY, 0.0D);
        RunicEffects.shake(place, 0.66D);
        RunicEffects.sound(place, SoundEvents.BELL_BLOCK, 2.0D, 1.5D);
        RunicEffects.sound(place, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.4D, 1.2D);
    }
}
