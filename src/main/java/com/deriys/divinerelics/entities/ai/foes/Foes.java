package com.deriys.divinerelics.entities.ai.foes;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * Server: everybody a boss fights, and whom it goes for next. It does not stick to one of them: before every attack it makes up its mind anew, by chance. Whoever is nearer, has hurt it more
 * lately, or has been left alone for a while is more likely, but nobody can count on it, and nobody is ever safe. As long as only one fights it, that one is all it knows.
 */
public final class Foes {
    /** So much less likely somebody becomes with every attack that went to them right before, up to the fourth. */
    private static final double AGAIN = 0.7D;

    /** What it remembers about one of them. */
    private static final class Foe {
        /** How much they have hurt it. That fades. */
        private double hurt;
        /** How old it was when it attacked them for the last time, or met them. */
        private int since;
        private int inARow;

        private Foe(int since) {
            this.since = since;
        }
    }

    private final Mob boss;
    private final ToDoubleFunction<LivingEntity> distance;
    private final Map<LivingEntity, Foe> known = new LinkedHashMap<>();
    /** Whether {@link FoesGoal} looks around for it. Otherwise it only goes for whom it is told to. */
    private boolean looksAround;
    private int lookedAt;

    /** @param distance how far away somebody is, from body to body */
    public Foes(Mob boss, ToDoubleFunction<LivingEntity> distance) {
        this.boss = boss;
        this.distance = distance;
    }

    // ---------------------------------------------------------------- whom it knows

    /** It looks who is there. Whoever is dead or gone is forgotten, and old wounds hurt less. */
    void look() {
        int age = this.boss.tickCount;
        double fades = Math.pow(0.5D, (age - this.lookedAt) / (FoesSettings.MEMORY.get() * 20.0D));
        this.looksAround = true;
        this.lookedAt = age;
        this.known.keySet().removeIf(foe -> !this.canFight(foe));
        this.known.values().forEach(foe -> foe.hurt *= fades);
        for (Player player : this.boss.level.players()) {
            if (!this.known.containsKey(player) && this.canFight(player) && this.notices(player)) {
                this.known.put(player, new Foe(age));
            }
        }
    }

    /** Whoever sneaks or is invisible has to come closer before it notices them. */
    private boolean notices(Player player) {
        double sees = this.boss.getAttributeValue(Attributes.FOLLOW_RANGE) * player.getVisibilityPercent(this.boss);
        return this.boss.distanceToSqr(player) <= sees * sees && this.boss.getSensing().hasLineOfSight(player);
    }

    private boolean canFight(LivingEntity foe) {
        double sees = this.boss.getAttributeValue(Attributes.FOLLOW_RANGE);
        return isThere(foe, this.boss) && this.boss.canAttack(foe) && !this.boss.isAlliedTo(foe) && this.boss.distanceToSqr(foe) <= sees * sees
                && !(foe instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    private static boolean isThere(LivingEntity foe, Mob boss) {
        return foe.isAlive() && !foe.isRemoved() && foe.level == boss.level;
    }

    /** If whom it goes for has died, left or gone too far away, it goes for one of the others at once. */
    void replaceWhoeverIsGone() {
        LivingEntity target = this.boss.getTarget();
        if (target == null ? !this.known.isEmpty() : !isThere(target, this.boss) || target instanceof Player && !this.canFight(target)) {
            this.boss.setTarget(this.choose(foe -> foe != target && this.canFight(foe), 1.0D));
        }
    }

    /** Somebody has hurt it. Another boss may be among them. */
    public void hurtBy(@Nullable LivingEntity foe, double damage) {
        if (this.looksAround && foe != null && foe != this.boss && damage > 0.0D && this.canFight(foe)) {
            this.known.computeIfAbsent(foe, key -> new Foe(this.boss.tickCount)).hurt += damage;
        }
    }

    /**
     * It begins an attack against this one.
     *
     * @param others who gets a part of it too
     */
    public void attacks(@Nullable LivingEntity target, List<LivingEntity> others) {
        this.known.forEach((foe, memory) -> {
            memory.inARow = foe == target ? memory.inARow + 1 : 0;
            memory.since = foe == target || others.contains(foe) ? this.boss.tickCount : memory.since;
        });
    }

    /** Everybody it could go for now. Whom it goes for already comes first. */
    public List<LivingEntity> all() {
        List<LivingEntity> all = new ArrayList<>();
        LivingEntity target = this.boss.getTarget();
        if (target != null && target.isAlive()) {
            all.add(target);
        }
        for (LivingEntity foe : this.known.keySet()) {
            if (foe != target && this.canFight(foe)) {
                all.add(foe);
            }
        }
        return all;
    }

    // ---------------------------------------------------------------- whom it goes for

    /**
     * Draws one of them.
     *
     * @param fits  who comes into question
     * @param stays so many times as likely it stays with whom it goes for already
     * @return null if nobody fits
     */
    @Nullable
    public LivingEntity choose(Predicate<LivingEntity> fits, double stays) {
        List<LivingEntity> some = this.all().stream().filter(fits).toList();
        LivingEntity target = this.boss.getTarget();
        return some.size() < 2 ? some.isEmpty() ? null : some.get(0) : draw(some, foe -> this.weigh(foe) * (foe == target ? stays : 1.0D), this.boss.getRandom());
    }

    /**
     * One after the other for an attack that strikes at several places: the one it is meant for first, and then the others, in an order that is drawn.
     *
     * @param follows whether the second one may come right after the first one
     */
    public List<LivingEntity> inTurn(LivingEntity first, BiPredicate<LivingEntity, LivingEntity> follows) {
        List<LivingEntity> order = new ArrayList<>(List.of(first));
        while (true) {
            LivingEntity last = order.get(order.size() - 1);
            List<LivingEntity> next = this.all().stream().filter(foe -> !order.contains(foe) && follows.test(last, foe)).toList();
            if (next.isEmpty()) {
                return order;
            }
            order.add(draw(next, this::weigh, this.boss.getRandom()));
        }
    }

    /** Whose turn it is with this blow, counted from 0. Whoever has died or left meanwhile is passed over. Null if only one was meant, or nobody is left. */
    @Nullable
    public static LivingEntity nextOf(List<LivingEntity> order, int blow, Mob boss) {
        for (int i = 0; order.size() > 1 && i < order.size(); i++) {
            LivingEntity foe = order.get((blow + i) % order.size());
            if (isThere(foe, boss)) {
                return foe;
            }
        }
        return null;
    }

    private double weigh(LivingEntity foe) {
        Foe memory = this.known.get(foe);
        if (memory == null) {
            return weight(this.distance.applyAsDouble(foe), 0.0D, 0.0D, 0);
        }
        double all = this.known.values().stream().mapToDouble(other -> other.hurt).sum();
        return weight(this.distance.applyAsDouble(foe), all <= 0.0D ? 0.0D : memory.hurt / all, (this.boss.tickCount - memory.since) / 20.0D, memory.inARow);
    }

    /**
     * How likely it goes for somebody, compared with the others. It never gets to nothing.
     *
     * @param away    in blocks, from body to body
     * @param part    how much of what has hurt it lately came from them, from 0 to 1
     * @param alone   for how many seconds it has left them alone
     * @param inARow  how many of its last attacks went to them, one after the other
     */
    static double weight(double away, double part, double alone, int inARow) {
        double near = away / FoesSettings.NEAR.get();
        return 1.0D / (1.0D + near * near) * (1.0D + FoesSettings.ANGER.get() * part) * (1.0D + Math.min(1.0D, alone / FoesSettings.LEFT_ALONE.get())) * Math.pow(AGAIN, Math.min(4, inARow));
    }

    /** One of them by chance, the heavier the more likely. */
    public static <T> T draw(List<T> some, ToDoubleFunction<T> weight, RandomSource random) {
        double[] weights = some.stream().mapToDouble(weight).toArray();
        double left = random.nextDouble() * Arrays.stream(weights).sum();
        for (int i = 0; i < weights.length; i++) {
            left -= weights[i];
            if (left < 0.0D) {
                return some.get(i);
            }
        }
        return some.get(some.size() - 1);
    }

    // ---------------------------------------------------------------- how many of them an attack reaches

    /** So many times as likely an attack becomes because of how many it would reach if it is aimed at this one. */
    public double crowd(@Nullable AttackArea area, LivingEntity aimed) {
        return area == null ? 1.0D : this.crowd(foe -> area.covers(this.boss, aimed, foe), aimed);
    }

    public double crowd(Predicate<LivingEntity> reaches, LivingEntity aimed) {
        return crowd((int) this.all().stream().filter(foe -> foe == aimed || reaches.test(foe)).count());
    }

    static double crowd(int reached) {
        return 1.0D + FoesSettings.CROWD.get() * Math.max(0, reached - 1);
    }
}
