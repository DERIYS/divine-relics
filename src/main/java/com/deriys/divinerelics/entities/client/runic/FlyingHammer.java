package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.strikes.FallenStar;
import com.deriys.divinerelics.runic.strikes.HuntOfMjolnir;
import com.deriys.divinerelics.sound.RelicSound;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import static com.deriys.divinerelics.entities.client.runic.Lightning.CORE;
import static com.deriys.divinerelics.entities.client.runic.Lightning.VOLT;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Mjölnir in the two runic attacks in which it leaves the hand: how it jumps from enemy to enemy, and how it falls out of the clouds. Only drawn: the item stays where it is. */
@OnlyIn(Dist.CLIENT)
final class FlyingHammer {
    private static final double SIZE = 0.8D * 0.9375D;
    /** How far the middle of the head is from the middle of the model, in blocks. */
    private static final double HEAD = 0.5D;
    private static final double STAR_SIZE = 2.4D;
    private static final double STAR_HIGH = 30.0D;
    private static final double STAR_BEHIND = 7.0D;
    /** So long it lies where it fell before it comes back. */
    private static final double LIES = 5.0D;
    private static final double AHEAD = 7.0D;
    private static final double HIGH = 1.5D;

    /** On the hunt. It keeps to the clock of the attack, and only learns from the server whom it goes for next. */
    private static final class Hunt {
        private final ItemStack hammer;
        /** Where it was in every tick since it left the hand. */
        private final List<Vec3> path = new ArrayList<>();
        private Vec3 from;
        private Vec3 free;
        @Nullable
        private LivingEntity target;
        @Nullable
        private LivingEntity last;
        private int blow;
        private double began = HuntOfMjolnir.LEAVES;
        private double arrives = HuntOfMjolnir.BLOWS[0];
        private int bow = 1;
        private boolean comesBack;

        private Hunt(ItemStack hammer, Vec3 from, Vec3 free) {
            this.hammer = hammer;
            this.from = from;
            this.free = free;
            this.path.add(from);
        }

        private Vec3 now() {
            return this.path.get(this.path.size() - 1);
        }

        /** In which tick of the attack it is there. */
        private double time() {
            return HuntOfMjolnir.LEAVES + this.path.size() - 1.0D;
        }

        private void fly(int blow, @Nullable LivingEntity target, Vec3 free) {
            this.from = this.now();
            this.began = this.time();
            this.blow = blow;
            this.arrives = Math.max(HuntOfMjolnir.BLOWS[Mth.clamp(blow, 0, HuntOfMjolnir.BLOWS.length - 1)], this.began + 2.0D);
            this.target = target;
            this.free = free;
            this.bow = -this.bow;
        }

        private void move(Vec3 hand) {
            if (!this.comesBack && this.blow == HuntOfMjolnir.BLOWS.length - 1 && this.time() >= this.arrives) {
                this.comesBack = true;
                this.from = this.now();
                this.began = this.time();
                this.arrives = Math.max(HuntOfMjolnir.IS_BACK, this.began + 1.0D);
            }
            if (this.target != null && this.target.isAlive()) {
                this.free = middle(this.target);
            }
            Vec3 to = this.comesBack ? hand : this.free;
            double part = Mth.clamp((this.time() + 1.0D - this.began) / (this.arrives - this.began), 0.0D, 1.0D);
            double bent = Math.sin(Math.PI * part);
            Vec3 way = to.subtract(this.from).multiply(1.0D, 0.0D, 1.0D).normalize();
            double aside = this.comesBack ? 1.9D : this.bow * (this.blow == 0 ? 0.5D : 1.15D);
            this.path.add(this.from.lerp(to, this.comesBack ? part * part * (1.6D - 0.6D * part) : part).add(new Vec3(way.z, 0.0D, -way.x).scale(aside * bent)).add(0.0D, (this.comesBack ? 0.6D : 0.35D) * bent, 0.0D));
        }

        private Vec3 at(double age) {
            double part = Mth.clamp(age, 0.0D, this.path.size() - 1.0D);
            int i = Math.min((int) part, this.path.size() - 2);
            return i < 0 ? this.path.get(0) : this.path.get(i).lerp(this.path.get(i + 1), part - i);
        }
    }

    /** Out of the clouds. */
    private static final class Star {
        private final ItemStack hammer;
        @Nullable
        private Vec3 place;
        private double lands;

        private Star(ItemStack hammer) {
            this.hammer = hammer;
        }
    }

    private final Map<Player, Hunt> hunts = new WeakHashMap<>();
    /** The first flight, if the server speaks of it before this client shows how the hammer leaves the hand of somebody else. */
    private final Map<Player, Consumer<Hunt>> early = new WeakHashMap<>();
    private final Map<Player, Star> stars = new WeakHashMap<>();
    private final AreaSigns areas = new AreaSigns(FallenStar.WIDE, 43, VOLT, VOLT, CORE);

    /** The hammer itself. Its head is at the place, and its handle points down as long as it is not turned. */
    private static void put(Canvas canvas, ItemStack hammer, Vec3 head, Turn turn, double size) {
        Vec3 place = head.subtract(canvas.view.eye);
        PoseStack poseStack = canvas.view.poseStack;
        poseStack.pushPose();
        poseStack.translate(place.x, place.y, place.z);
        PlayerPose.turn(poseStack, turn);
        poseStack.scale((float) (SIZE * size), (float) (SIZE * size), (float) (SIZE * size));
        poseStack.translate(0.0D, -HEAD, 0.0D);
        Minecraft.getInstance().getItemRenderer().renderStatic(hammer, TransformType.NONE, canvas.lightAt(head), OverlayTexture.NO_OVERLAY, poseStack, canvas.buffers(), 0);
        poseStack.popPose();
    }

    /** Light and small bolts around it. */
    private static void sparkle(Canvas canvas, Vec3 head, double size) {
        canvas.glow(head, 1.25D * size, VOLT, 0.9D);
        canvas.glow(head, 0.5D * size, PURE, 0.7D);
        for (int i = 0; i < 4; i++) {
            long shape = Lightning.shape(canvas, i * 131L);
            Lightning.bolt(canvas, head, head.add(new Vec3(Lightning.sway(shape), Lightning.sway(shape + 1), Lightning.sway(shape + 2)).scale(0.85D * size)), shape, 0.027D, 0.9D);
        }
    }

    void forget() {
        this.hunts.clear();
        this.early.clear();
        this.stars.clear();
        this.areas.forget();
    }

    // ---------------------------------------------------------------- Hunt of Mjölnir

    void hunt(Performer performer, int time) {
        Player player = performer.player();
        if (time < HuntOfMjolnir.LEAVES / 2) { // what is left of the last one
            this.hunts.remove(player);
            this.early.remove(player);
        }
        Vec3 hand = performer.weapon(true).grip();
        if (time == HuntOfMjolnir.LEAVES) {
            Vec3 ahead = performer.ahead();
            Hunt hunt = new Hunt(player.getMainHandItem().copy(), hand, performer.feet().add(ahead.scale(AHEAD)).add(0.0D, HIGH, 0.0D));
            this.hunts.put(player, hunt);
            Consumer<Hunt> first = this.early.remove(player);
            if (first != null) {
                first.accept(hunt);
            }
            RunicEffects.shake(hand, 0.35D);
            flare(hand, 1.4D, VOLT, 5.0D, 0.9D);
            windRing(hand.add(ahead.scale(0.4D)), ahead, 0.2D, 1.1D, 7.0D, 0.0D, VOLT);
            RunicEffects.sound(hand, DRSounds.MJOLNIR_THROWING.get(), 1.0D, 1.15D);
        } else if (time > HuntOfMjolnir.LEAVES && time <= HuntOfMjolnir.IS_BACK) {
            Hunt hunt = this.hunts.get(player);
            if (hunt != null) {
                boolean wasOut = !hunt.comesBack;
                hunt.move(hand);
                if (wasOut && hunt.comesBack) {
                    RunicEffects.sound(hunt.now(), RelicSound.MJOLNIR_PULL_START.get(), 0.7D, 1.0D);
                }
            }
        }
        if (time == HuntOfMjolnir.IS_BACK) {
            this.caught(performer, 1.0D);
        }
    }

    private void caught(Performer performer, double power) {
        Vec3 hand = performer.weapon(true).grip();
        flare(hand, 1.7D * power, VOLT, 6.0D, 1.0D);
        sparkBall(hand, 0.9D * power, 24, Tone.LIGHTNING, performer.ahead().scale(-1.0D), 8.0D);
        windRing(hand, performer.ahead(), 0.15D, 0.9D, 6.0D, 0.0D, VOLT);
        RunicEffects.shake(hand, 0.4D);
        RunicEffects.sound(hand, DRSounds.MJOLNIR_PIERCE.get(), 0.6D, 0.8D);
    }

    /** The server says whom it goes for next. */
    void fliesTo(Player player, int blow, @Nullable LivingEntity target, Vec3 place) {
        Hunt hunt = this.hunts.get(player);
        Consumer<Hunt> flight = out -> out.fly(blow, target, target == null ? place : middle(target));
        if (hunt == null && blow == 0) {
            this.early.put(player, flight);
        } else if (hunt != null && !hunt.comesBack) {
            flight.accept(hunt);
        }
    }

    /** It has struck somebody. Lightning stays between them and the one before for a moment. */
    void strikes(Player player, @Nullable LivingEntity target, Vec3 place, Vec3 way) {
        sparkBall(place, 1.5D, 38, Tone.LIGHTNING, way, 9.0D);
        flare(place, 2.0D, VOLT, 6.0D, 1.0D);
        flare(place, 0.9D, PURE, 4.0D, 1.0D);
        wheel(place, way, 1.2D, Tone.LIGHTNING, 6.0D, 20);
        lights(place, 2.6D, VOLT, 8.0D, 0.8D);
        RunicEffects.shake(place, 0.5D);
        RunicEffects.sound(place, DRSounds.MJOLNIR_PIERCE.get(), 0.9D, 1.1D);
        RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.35D, 1.6D);
        Hunt hunt = this.hunts.get(player);
        if (hunt != null) {
            LivingEntity last = hunt.last;
            if (last != null && target != null && last != target) {
                Lightning.between(() -> middle(last), () -> middle(target), 0.05D, 10.0D);
            }
            hunt.last = target;
        }
    }

    void drawHunt(Performer performer, Canvas canvas, double time) {
        Hunt hunt = this.hunts.get(performer.player());
        if (hunt == null || time < HuntOfMjolnir.LEAVES || time >= HuntOfMjolnir.IS_BACK) {
            return;
        }
        double age = time - HuntOfMjolnir.LEAVES;
        Vec3 now = hunt.at(age);
        Vec3[] tail = new Vec3[Mth.clamp((int) (age / 0.34D), 0, 16)];
        for (int i = 0; i < tail.length; i++) {
            tail[i] = hunt.at(age - 0.34D * i);
        }
        if (canvas.isSolid()) {
            Vec3 way = hunt.at(age + 0.3D).subtract(hunt.at(age - 0.6D));
            put(canvas, hunt.hammer, now, Turn.y(Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG).times(Turn.x(83.0D * age)).times(Turn.y(90.0D)), 1.0D);
            if (tail.length > 3) {
                canvas.band(tail, u -> 0.26D * (1.0D - 0.8D * u), u -> 1.1D * (1.0D - u), 7.0D, Tone.LIGHTNING.palette(), 8.0D);
            }
        } else {
            if (tail.length > 3) {
                canvas.ribbon(tail, 0.030D, CORE, 0.9D, true);
            }
            sparkle(canvas, now, 1.0D);
            canvas.shine(canvas.ground(now, performer.feet().y), 1.8D, Canvas.FLAT, VOLT, 0.45D);
        }
    }

    // ---------------------------------------------------------------- Fallen Star

    void star(Performer performer, int time) {
        Player player = performer.player();
        if (time == FallenStar.THROWS) {
            this.hurl(performer);
        } else if (time > FallenStar.THROWS + 6 && time < FallenStar.STAYS + FallenStar.LANDS) {
            Vec3 place = this.areas.of(player);
            if (place != null) {
                if (time % 4 == 0) {
                    Lightning.arcs(place, 4, 2.2D, 6.0D, 0.026D);
                }
                if (time % 3 == 0) {
                    streams(place.add(around(some() * Mth.TWO_PI).scale(2.2D * some())).add(0.0D, 0.05D, 0.0D), new Vec3(0.0D, 0.16D + 0.14D * some(), 0.0D), VOLT, 14.0D, 2.4D);
                }
            }
        } else if (time == FallenStar.IS_BACK) {
            this.caught(performer, 1.1D);
        }
    }

    private void hurl(Performer performer) {
        Player player = performer.player();
        Vec3 hand = performer.weapon(true).grip();
        Vec3 feet = performer.feet();
        Star star = new Star(player.getMainHandItem().copy());
        this.stars.put(player, star);
        RunicEffects.shake(hand, 0.8D);
        Lightning.quake(feet, 0.55D, false);
        flare(hand, 2.0D, VOLT, 6.0D, 1.0D);
        windRing(hand, UP, 0.2D, 1.6D, 8.0D, 0.0D, VOLT);
        RunicEffects.sound(hand, DRSounds.MJOLNIR_THROWING.get(), 1.3D, 0.8D);
        RunicEffects.sound(hand, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5D, 1.2D);
        RunicEffects.after(9.0D, () -> RunicEffects.sound(feet.add(0.0D, 9.0D, 0.0D), SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6D, 0.7D));
        RunicEffects.solid(9.0D, 0.0D, (canvas, age, part) -> {
            Vec3 now = hand.add(0.0D, 2.6D * age + 0.12D * age * age, 0.0D);
            put(canvas, star.hammer, now, Turn.y(70.0D * age), 1.0D);
            canvas.band(new Vec3[]{now.add(0.0D, 0.5D, 0.0D), now, hand.add(0.0D, 1.7D * age, 0.0D), hand.add(0.0D, 0.8D * age, 0.0D)}, u -> 0.42D * (1.0D - 0.7D * u), u -> 1.1D * (1.0D - u), 3.0D, Tone.LIGHTNING.palette(), 10.0D);
        });
        RunicEffects.light(9.0D, 0.0D, (canvas, age, part) -> {
            Vec3 now = hand.add(0.0D, 2.6D * age + 0.12D * age * age, 0.0D);
            Lightning.bolt(canvas, hand, now, Lightning.shape(canvas, 5L), 0.05D, 1.0D - part);
            canvas.glow(now, 1.8D, VOLT, 1.0D);
        });
        Lightning.clouds(() -> star.place != null ? star.place : performer.isStill() ? this.areas.of(player) : null, 5.2D, 8.6D, FallenStar.STAYS + FallenStar.LANDS - FallenStar.THROWS + 6);
    }

    /** The server says where it will fall, and at last that this does not change any more. */
    void area(Player player, RunicEvent event, @Nullable LivingEntity target) {
        boolean stays = event.kind() == RunicEvent.Kind.STAR_FALLS;
        this.areas.hear(player, event, stays, target);
        if (stays && RunicEffects.isNear(event.place())) {
            Star star = this.stars.computeIfAbsent(player, thrower -> new Star(thrower.getMainHandItem().copy()));
            star.place = event.place();
            star.lands = BladesFire.now() + FallenStar.LANDS;
            Vec3 ahead = ahead(player.getYRot());
            RunicEffects.after(FallenStar.APPEARS, () -> falls(star.hammer, event.place(), ahead));
            RunicEffects.after(FallenStar.LANDS, () -> lands(event.place(), ahead));
        }
    }

    private static void falls(ItemStack hammer, Vec3 place, Vec3 ahead) {
        double whole = FallenStar.LANDS - FallenStar.APPEARS;
        Vec3 from = place.add(0.0D, STAR_HIGH, 0.0D).subtract(ahead.scale(STAR_BEHIND));
        Vec3 to = place.add(0.0D, 0.45D, 0.0D);
        Vec3 way = to.subtract(from).normalize();
        RunicEffects.solid(whole, 0.0D, (canvas, age, part) -> {
            Vec3 now = from.lerp(to, Math.pow(part, 1.15D));
            put(canvas, hammer, now, Turn.between(UP, way).times(Turn.y(50.0D * age)), STAR_SIZE);
            Vec3[] tail = new Vec3[12];
            for (int i = 0; i < tail.length; i++) {
                tail[i] = now.subtract(way.scale(1.05D * i - 0.8D));
            }
            canvas.band(tail, u -> 1.15D * (1.0D - 0.8D * u) * Math.min(1.0D, 0.25D + 5.0D * u), u -> 1.25D * (1.0D - 0.9D * u), 5.0D, Tone.LIGHTNING.palette(), 16.0D);
            canvas.band(tail, u -> 0.55D * (1.0D - 0.8D * u), u -> 1.3D * (1.0D - u), 9.0D, Tone.LIGHTNING.palette(), 20.0D);
        });
        RunicEffects.light(whole, 0.0D, (canvas, age, part) -> {
            Vec3 now = from.lerp(to, Math.pow(part, 1.15D));
            canvas.glow(now, 3.6D, VOLT, 1.0D);
            canvas.glow(now, 1.7D, PURE, 1.0D);
            canvas.shine(place, 3.0D + 4.0D * part, Canvas.FLAT, VOLT, 0.4D + 0.6D * part);
            for (int i = 0; i < 4; i++) {
                long shape = Lightning.shape(canvas, i * 131L);
                Lightning.bolt(canvas, now, now.subtract(way.scale(2.0D + 3.0D * Lightning.chance(shape))).add(2.0D * Lightning.sway(shape + 1), 0.0D, 2.0D * Lightning.sway(shape + 2)), shape, 0.06D, 1.0D);
            }
        });
    }

    private static void lands(Vec3 place, Vec3 ahead) {
        RunicEffects.shake(place, 2.0D);
        Lightning.quake(place, 2.0D, false);
        Lightning.scar(place, 3.4D, 90.0D);
        Lightning.sky(place, 0.24D, 5, 13.0D);
        Lightning.wave(place, ahead, FallenStar.WAVE, 1.25D);
        crown(place.add(0.0D, 0.05D, 0.0D), Tone.LIGHTNING, 110, 5.2D, 0.30D, 0.8D, 0.07D, 1.7D, 13.0D);
        lumps(place, 24, 0.40D, 0.55D, 0.24D, 1.2D, earthAt(place));
        curtains(place, 1.7D, 14, 4.6D, Tone.LIGHTNING, 15.0D);
        RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 1.3D, 0.6D);
        RunicEffects.sound(place, DRSounds.MJOLNIR_IMPACT.get(), 1.6D, 0.6D);
        RunicEffects.sound(place, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2D, 0.9D);
        for (int i = 0; i < 6; i++) {
            Vec3 beside = place.add(around((i + 0.5D * some()) / 6.0D * Mth.TWO_PI).scale(3.2D + 1.6D * some()));
            RunicEffects.after(2.0D + 2.0D * i, () -> {
                Vec3 ground = RunicEffects.onGround(beside);
                Lightning.sky(ground, 0.05D, 2, 7.0D);
                Lightning.quake(ground, 0.45D, false);
                RunicEffects.sound(ground, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.35D, 1.4D);
            });
        }
    }

    /** It lies in the ground for a moment and flies back into the hand. */
    void drawStar(Performer performer, Canvas canvas, double time) {
        Star star = this.stars.get(performer.player());
        if (star == null || star.place == null || time < FallenStar.STAYS || time >= FallenStar.IS_BACK) {
            return;
        }
        double age = canvas.now() - star.lands;
        if (age < 0.0D) {
            return;
        }
        double whole = Math.max(2.0D, age + FallenStar.IS_BACK - time - LIES);
        double back = Curves.smooth((age - LIES) / whole);
        Vec3 now = star.place.add(0.0D, 0.15D, 0.0D).lerp(performer.shown(canvas, true).grip(), Math.pow(back, 1.4D)).add(0.0D, 1.2D * Math.sin(Math.PI * back), 0.0D);
        if (canvas.isSolid()) {
            double tumbles = Math.max(0.0D, age - LIES);
            put(canvas, star.hammer, now, Turn.y(60.0D * back - performer.act().yaw()).times(Turn.z(tumbles > 0.0D ? 0.0D : -16.0D)).times(Turn.x(180.0D + 64.0D * tumbles)), 1.0D);
        } else {
            sparkle(canvas, now, 1.05D);
        }
    }
}
