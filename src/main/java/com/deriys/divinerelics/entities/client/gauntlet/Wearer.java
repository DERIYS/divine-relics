package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.BladesOfChaos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * What a client knows about somebody who uses Heimdall's Gauntlet: since when, for how long, which blows they have dodged, and what they looked like in the last ticks. All times are on the
 * clock of the effects, in ticks.
 */
@OnlyIn(Dist.CLIENT)
final class Wearer {
    private static final double LONG_AGO = -1.0E6D;
    /** If the server has not answered a click until then, it never will. */
    private static final double ANSWERS = 40.0D;
    /** Whoever has just come into sight has been protected before. */
    private static final int KNOWN = 5;
    /** If it lasts so much longer than a tick ago, it has been switched on once more. */
    private static final int LONGER = 5;
    /** The light of the protection becomes weaker for the last ticks, and is gone so many ticks after its end. */
    private static final double FADES = 60.0D;
    private static final double FAINT = 0.55D;
    private static final double GONE = 4.0D;
    private static final double REMEMBERS = 6.5D;
    /** The effects at the end, and when it can be used again, are over by then. */
    private static final double AFTERGLOW = 24.0D;
    /** The cooldown from the off hand is longer. */
    private static final int LONGER_IN_OFF_HAND = 200;

    /** What somebody looked like at a moment. */
    record Frame(double time, Vec3 feet, Figure figure, Joint head, Joint rightArm, Joint leftArm) {
        Joint arm(boolean left) {
            return left ? this.leftArm : this.rightArm;
        }
    }

    /**
     * What a client can see of the gauntlet and its effect in one tick.
     *
     * @param lasts    so many ticks the protection still lasts, 0 without any
     * @param usually  how long it lasts after a click, by the settings
     * @param cooldown so many ticks after a click it can be used again, by the settings
     * @param over     how much of the cooldown is over; the server only tells the wearer, so it is less than 0 for everybody else
     * @param hand     the one with the gauntlet, or {@code null}
     * @param isKnown  whether they have been in sight for a while
     */
    record Sight(int lasts, int usually, int cooldown, double over, @Nullable InteractionHand hand, boolean isKnown) {
        static Sight of(Player player, boolean isOwn) {
            MobEffectInstance effect = player.getEffect(DREffects.BIFROST_PROTECTION.get());
            return new Sight(effect == null ? 0 : effect.getDuration(), DivineRelicsCommonConfig.HEIMDALL_GAUNTLET_DURATION.get(), DivineRelicsCommonConfig.HEIMDALL_GAUNTLET_COOLDOWN.get(),
                    isOwn ? cooldownOver(player, 0.0F) : -1.0D, handOf(player), player.tickCount > KNOWN);
        }
    }

    private final WeakReference<Player> player;
    private final boolean isOwn;
    private double clicked = LONG_AGO;
    private double began = LONG_AGO;
    private double ended = LONG_AGO;
    private double ready = LONG_AGO;
    /** The hand that has switched it on. */
    @Nullable
    private InteractionHand hand;
    /** Whether the server has said something about the last click. */
    private boolean isAnswered = true;
    private boolean isProtected;
    private boolean isResting;
    /** So many ticks after the click it can be used again, for those whom the server does not tell. */
    private int cooldown;
    private int whole = 1;
    private int left;
    /** How much of the cooldown was over when the protection ended. */
    private double overAtEnd;
    private double tick;
    private final List<Dodge> dodges = new ArrayList<>();
    private final Deque<Frame> frames = new ArrayDeque<>();

    /** @param isOwn whether it is the player at this computer */
    Wearer(@Nullable Player player, boolean isOwn) {
        this.player = new WeakReference<>(player);
        this.isOwn = isOwn;
    }

    boolean isOf(Player player) {
        return this.player.get() == player;
    }

    // ---------------------------------------------------------------- what happens

    /** The player at this computer switches it on, before the server knows about it. */
    void clicks(InteractionHand hand, double now) {
        if (now - this.clicked < ANSWERS && !this.isAnswered) {
            return; // the button is held, and the server does not know about the first click yet
        }
        this.isAnswered = false;
        this.clicked = now;
        this.began = now;
        this.hand = hand;
    }

    void dodges(Dodge dodge) {
        this.dodges.add(dodge);
    }

    void tick(Sight sight, double now) {
        this.tick = now;
        if (sight.lasts > 0) {
            if (!this.isProtected || sight.lasts > this.left + LONGER) {
                this.begins(sight, now);
            }
            this.left = sight.lasts;
        } else if (this.isProtected) {
            this.isProtected = false;
            this.ended = now;
            this.overAtEnd = this.cooldownOver(sight.over, now);
        }
        boolean rests = !this.isProtected && this.cooldownOver(sight.over, now) < 1.0D;
        if (this.isResting && !rests && !this.isProtected) {
            this.ready = now;
        }
        this.isResting = rests;
        this.dodges.removeIf(dodge -> dodge.isOver(now));
        this.frames.removeIf(frame -> frame.time < now - REMEMBERS);
    }

    private void begins(Sight sight, double now) {
        this.isProtected = true;
        if (now - this.clicked < ANSWERS) {
            this.whole = sight.lasts;
            this.isAnswered = true;
        } else if (!this.isOwn && sight.isKnown) { // somebody else has switched it on just now
            this.whole = sight.lasts;
            this.began = now;
            this.hand = sight.hand;
        } else { // it has begun before: they have come into sight, or into another world
            this.whole = Math.max(sight.usually, sight.lasts);
            this.began = now - (this.whole - sight.lasts) - GauntletMove.LENGTH;
            this.hand = null;
        }
        this.cooldown = this.hand == null ? 0 : sight.cooldown + (this.hand == InteractionHand.OFF_HAND ? LONGER_IN_OFF_HAND : 0);
    }

    /** The hand with the gauntlet, first the main hand, or {@code null}. */
    @Nullable
    static InteractionHand handOf(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).is(DRItems.HEIMDALL_GAUNTLET.get())) {
                return hand;
            }
        }
        return null;
    }

    /** The one hand in which others see it. Whoever holds the Blades of Chaos has the second one there instead. */
    @Nullable
    static InteractionHand wornOn(Player player) {
        return BladesOfChaos.isHeldBy(player) ? null : handOf(player);
    }

    static double cooldownOver(Player player, float partialTick) {
        return 1.0D - player.getCooldowns().getCooldownPercent(DRItems.HEIMDALL_GAUNTLET.get(), partialTick);
    }

    /** @param told how much of the cooldown is over, if the server says so, or less than 0: then it is worked out from the settings */
    private double cooldownOver(double told, double now) {
        return told >= 0.0D ? told : this.cooldown <= 0 ? 1.0D : Mth.clamp((now - this.began) / this.cooldown, 0.0D, 1.0D);
    }

    /** Whether there is still something to remember about them. */
    boolean isInteresting(double now) {
        return this.isOwn || this.isProtected || this.isResting || !this.dodges.isEmpty() || now - Math.max(this.ended, Math.max(this.ready, this.clicked)) < AFTERGLOW;
    }

    // ---------------------------------------------------------------- what is true at a moment

    boolean isProtected() {
        return this.isProtected;
    }

    /** Ticks since the light broke out; less than 0 before that. */
    double sinceLit(double now) {
        return now - this.began - GauntletMove.LIT;
    }

    double sinceClick(double now) {
        return now - this.began;
    }

    /** Ticks since the click if the hand is still drawing the light, or -1. */
    double switchesOn(Player player, double now) {
        double ticks = this.sinceClick(now);
        return ticks >= 0.0D && ticks < GauntletMove.LENGTH && this.hand != null && player.getItemInHand(this.hand).is(DRItems.HEIMDALL_GAUNTLET.get()) ? ticks : -1.0D;
    }

    @Nullable
    InteractionHand hand() {
        return this.hand;
    }

    /** So many ticks the protection still lasts. */
    double lasts(double now) {
        return this.isProtected ? Math.max(0.0D, this.left - (now - this.tick)) : 0.0D;
    }

    /** How much of the protection is left, from 0 to 1. */
    double left(double now) {
        return Mth.clamp(this.lasts(now) / this.whole, 0.0D, 1.0D);
    }

    /** Ticks since the protection ended, or before that so many ticks less than 0. */
    double sinceEnd(double now) {
        return this.isProtected ? -this.lasts(now) : now - this.ended;
    }

    double sinceReady(double now) {
        return now - this.ready;
    }

    /** How strong the light around them is, from 0 to 1. */
    double shines(double now) {
        double begins = Curves.smooth((this.sinceLit(now) - 1.5D) / 5.0D);
        if (this.isProtected) {
            return begins * Mth.lerp(Curves.smooth((FADES - this.lasts(now)) / FADES), 1.0D, FAINT);
        }
        return begins * FAINT * (1.0D - Curves.smooth((now - this.ended) / GONE));
    }

    /** @param told how much of the cooldown is over, as in {@link Sight} */
    GauntletGlow glow(double told, double now) {
        double ticks = now - this.began;
        if (this.isProtected) {
            Dodge last = this.lastDodge();
            return GauntletGlow.burning(ticks, this.left(now), this.lasts(now), last == null ? -1.0D : now - last.time());
        }
        if (now - this.clicked < GauntletMove.LIT) { // the server has not answered yet
            return GauntletGlow.burning(ticks, 1.0D, this.whole, -1.0D);
        }
        double over = this.cooldownOver(told, now);
        return over < 1.0D ? GauntletGlow.resting(now - this.ended, Mth.clamp((over - this.overAtEnd) / (1.0D - this.overAtEnd), 0.0D, 1.0D)) : GauntletGlow.ready(now - this.ready);
    }

    // ---------------------------------------------------------------- dodges

    List<Dodge> dodges() {
        return this.dodges;
    }

    @Nullable
    Dodge lastDodge() {
        return this.dodges.isEmpty() ? null : this.dodges.get(this.dodges.size() - 1);
    }

    /** The game has them at the end of a dodge at once. So far away from there they are still drawn. */
    Vec3 behind(double now) {
        Dodge dodge = this.lastDodge();
        return dodge == null ? Vec3.ZERO : dodge.to().subtract(dodge.from()).scale(GauntletMove.slides(now - dodge.time()) - 1.0D);
    }

    // ---------------------------------------------------------------- what they looked like

    /** Whether it has to be remembered what they look like. */
    boolean isWatched(double now) {
        return this.isProtected || this.shines(now) > 0.0D || now - this.began < GauntletMove.LENGTH;
    }

    void remember(Frame frame) {
        if (!this.frames.isEmpty() && this.frames.getLast().time >= frame.time) {
            this.frames.removeLast(); // drawn twice in the same picture
        }
        this.frames.addLast(frame);
    }

    /** What they looked like last, but not if they have not been drawn for some time. */
    @Nullable
    Frame lastFrame(double now) {
        return this.frames.isEmpty() || now - this.frames.getLast().time > 1.5D ? null : this.frames.getLast();
    }

    /** The two pictures around a moment, and how far it is from the first to the second one. */
    record Between(Frame before, Frame after, double share) {
        Vec3 feet() {
            return this.before.feet.lerp(this.after.feet, this.share);
        }

        Figure figure() {
            return this.before.figure.towards(this.after.figure, this.share);
        }

        Joint head() {
            return this.before.head.towards(this.after.head, this.share);
        }

        Joint arm(boolean left) {
            return this.before.arm(left).towards(this.after.arm(left), this.share);
        }
    }

    @Nullable
    Between at(double time) {
        Frame after = null;
        for (Iterator<Frame> newestFirst = this.frames.descendingIterator(); newestFirst.hasNext(); ) {
            Frame before = newestFirst.next();
            if (before.time <= time) {
                return after == null ? new Between(before, before, 0.0D) : new Between(before, after, (time - before.time) / (after.time - before.time));
            }
            after = before;
        }
        return after == null ? null : new Between(after, after, 0.0D);
    }
}
