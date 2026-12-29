package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.boss.GreatBossShow;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/**
 * What one sees of Sigrun besides the body. This class knows where everything of her is, and shows what has nothing to do with a single move; her attacks are in {@link SigrunWings} and
 * {@link SigrunSky}, and her introduction, her fury and her death in {@link SigrunScenes}.
 */
@OnlyIn(Dist.CLIENT)
class SigrunShow extends GreatBossShow<Sigrun> {
    /** The wing tips of both sides. */
    static final String[] SIDES = {"right", "left"};
    /** So many feathers whirl round the head of somebody who is blinded. */
    private static final int WHIRL = 9;
    /** With flashes switched off in the settings one's own view gets only so white. */
    private static final double GENTLE = 0.35D;

    private final SigrunWings wings = new SigrunWings(this);
    private final SigrunSky sky = new SigrunSky(this);
    private final SigrunScenes scenes = new SigrunScenes(this);
    private CompoundTag blinded;
    /** The entities that see nothing right now, and since which game time. */
    private final Map<Integer, Integer> whirls = new HashMap<>();
    private int stopped;

    SigrunShow(Sigrun boss) {
        super(boss);
        this.blinded = boss.getBlinded();
        this.stopped = boss.getStopped();
        for (String side : SIDES) {
            double right = side.equals("right") ? 1.0D : -1.0D;
            this.watch(side + "_tip", side + "_prim_6", 86.0D * right, 43.0D, 5.0D);
            this.watch(side + "_tip_inside", side + "_prim_6", 73.0D * right, 43.0D, 5.0D);
            this.watch(side + "_blade", side + "_prim_3", 84.0D * right, 43.0D, 5.0D);
            this.watch(side + "_blade_inside", side + "_prim_3", 70.0D * right, 43.0D, 5.0D);
            this.watch(side + "_wrist", side + "_wing_hand", 27.5D * right, 43.0D, 5.0D);
            this.watch(side + "_elbow", side + "_wing_fore", 14.5D * right, 43.0D, 5.0D);
            this.watch(side + "_fingers", side + "_fingers", 5.5D * right, 22.5D, 0.0D);
            this.watch(side + "_toes", side + "_toes", 2.75D * right, 0.5D, -3.0D);
            this.watch(side + "_shin", side + "_shin", 2.75D * right, 8.0D, 0.0D);
            for (int i = 1; i <= 6; i++) { // the ends of the blades, where her feathers come from
                this.watch(side + "_long_" + i, side + "_prim_" + i, 74.0D * right, 43.0D, 5.0D);
            }
            for (int i = 1; i <= 5; i += 2) {
                this.watch(side + "_short_" + i, side + "_seco_" + i, 44.0D * right, 43.0D, 5.0D);
            }
        }
        this.watch("chest", "chest", 0.0D, 42.0D, 0.0D);
        this.watch("back", "chest", 0.0D, 44.0D, 7.0D);
        this.watch("breast", "chest", 0.0D, 41.5D, -4.4D);
        this.watch("body", "body", 0.0D, 30.0D, 0.0D);
        this.watch("feet", "body", 0.0D, 2.0D, -6.0D);
        this.watch("head", "head", 0.0D, 56.0D, -3.0D);
        this.watch("hammer", "hammer", 7.0D, 22.5D, -18.0D);
        this.watch("hammer_in", "hammer", 7.0D, 22.5D, -8.0D);
        this.watch("hammer_out", "hammer", 7.0D, 22.5D, -25.0D);
        this.watch("scythe_heel", "scythe", 7.0D, 16.0D, -37.0D);
        this.watch("scythe_point", "scythe", 7.0D, -7.0D, -23.0D);
        this.watch("scythe_edge", "scythe", 7.0D, 6.0D, -29.0D);
        this.watch("scythe_foot", "scythe", 7.0D, 22.5D, 31.0D);
        this.watch("scythe_head", "scythe", 7.0D, 22.5D, -34.0D);
    }

    // ---------------------------------------------------------------- times and places, also for the other classes

    static boolean at(int tick, double seconds) {
        return tick == BossMove.ticks(seconds);
    }

    static boolean between(int tick, double from, double to) {
        return tick >= BossMove.ticks(from) && tick <= BossMove.ticks(to);
    }

    /** How many ticks pass between two moments. */
    static double span(double from, double to) {
        return BossMove.ticks(to) - BossMove.ticks(from);
    }

    Sigrun sigrun() {
        return this.boss;
    }

    Vec3 of(String name) {
        return this.at(name);
    }

    Supplier<Vec3> on(String name) {
        return () -> this.at(name);
    }

    /** The ground below a place of her, however high she is. */
    Vec3 groundBelow(String name) {
        return SigrunRunes.below(this.at(name));
    }

    /** The ground below her. */
    Vec3 here() {
        return SigrunRunes.below(this.boss.position().add(0.0D, 0.5D, 0.0D));
    }

    /** A direction as she sees it. */
    Vec3 way(double right, double up, double ahead) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.boss.yBodyRot);
        return new Vec3(forward.x * ahead - forward.z * right, up, forward.z * ahead + forward.x * right);
    }

    /** A place so many blocks ahead of her, to her right and above her feet. */
    Vec3 ahead(double ahead, double right, double up) {
        return this.boss.position().add(this.way(right, up, ahead));
    }

    /** Which way she is going. */
    Vec3 going() {
        return new Vec3(this.boss.getX() - this.boss.xo, this.boss.getY() - this.boss.yo, this.boss.getZ() - this.boss.zo);
    }

    /** The chest of whoever is nearest to a place where one of her blows lands, or {@code null} if nobody is there. */
    Vec3 victimAt(Vec3 place) {
        LivingEntity nearest = null;
        for (LivingEntity one : this.boss.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(place, 3.0D, 3.0D, 3.0D), one -> one != this.boss && one.isAlive() && !one.isSpectator())) {
            nearest = nearest == null || one.distanceToSqr(place) < nearest.distanceToSqr(place) ? one : nearest;
        }
        return nearest == null ? null : nearest.position().add(0.0D, nearest.getBbHeight() * 0.65D, 0.0D);
    }

    // ---------------------------------------------------------------- what several moves share

    /** A line that curls up behind one of her places for so many ticks. */
    void vortex(String name, double lasts, double life, double width, double grow, double strong, Glow glow) {
        double born = this.boss.tickCount;
        SigrunLight.vortex(tick -> this.when(name, born + tick), () -> this.boss.tickCount + Minecraft.getInstance().getFrameTime() - born, lasts, life, width, grow, strong, glow);
    }

    void wingTips(double lasts, double life, double width, Glow glow) {
        for (String side : SIDES) {
            this.vortex(side + "_tip", lasts, life, width, 0.035D, 0.75D, glow);
        }
    }

    /** The bright edge a wing leaves behind: the long blades of its hand. */
    void cut(String side, double lasts, FireColors.Palette palette) {
        this.trail(side + "_tip_inside", side + "_tip", lasts, 3.0D, palette);
        this.trail(side + "_blade_inside", side + "_blade", lasts, 3.0D, palette);
    }

    void sheet(String inner, String outer, double lasts, double life) {
        this.trail(inner, outer, lasts, life, FireColors.WIND);
    }

    /** A cone of air before one of her places while she is fast. */
    void bow(String name, double lasts, double size, double strong, Glow glow) {
        SigrunLight.bow(this.on(name), this::going, lasts, size, strong, glow);
    }

    /** Every beat with which she leaves the ground: her sign under her, the air pressed away. */
    void liftOff(double strong) {
        Vec3 ground = this.here();
        SigrunRunes.small(ground, this.way(0.0D, 0.0D, 1.0D), 0.96D * strong, 22.0D, 0.7D, Glow.GLORY);
        SigrunImpacts.gust(ground, 1.1D * strong);
        windRing(ground.add(0.0D, 0.35D, 0.0D), UP, 0.5D, 2.6D * strong, 9.0D, 0.0D, AIR);
        SigrunLight.moult(ground.add(0.0D, 1.0D, 0.0D), (int) Math.round(5.0D * strong), 0.9D, 0.12D, Glow.GLORY);
        this.wingTips(5.0D, 9.0D, 1.0D, Glow.GLORY);
        RunicEffects.sound(ground, SoundEvents.ENDER_DRAGON_FLAP, 0.8D * strong, 1.2D);
    }

    /** Strength gathers in one of her places in this tick. */
    void gathers(String name, Tone tone, int count, double far) {
        gather(this.at(name), tone, count, far);
    }

    /** Small embers of gold that rise. */
    static void golden(Vec3 place, int count, double wide, double up) {
        for (int i = 0; i < many(count); i++) {
            ember(place.add(both() * wide, both() * wide * 0.7D, both() * wide), new Vec3(both() * 0.02D, up * (0.6D + 0.8D * some()), both() * 0.02D), 18.0D + 16.0D * some(), 0.03D + 0.03D * some());
        }
    }

    /** Red rings around a place that she aims at herself. */
    void marks(BossMark mark, Supplier<Vec3> place) {
        this.mark(mark, canvas -> place.get());
    }

    // ---------------------------------------------------------------- whatever she does

    @Override
    protected void always() {
        super.always();
        if (this.boss.getBlinded() != this.blinded) {
            this.blinded = this.boss.getBlinded();
            this.blindness();
        }
        if (this.boss.getStopped() != this.stopped) {
            this.stopped = this.boss.getStopped();
            this.wings.stopsBlow();
        }
        if (this.boss.getPhase() > 0 && this.boss.isAlive()) {
            this.burns();
        }
        if (this.boss.isFlying() && this.boss.getMove() == null && some() < 0.4D) {
            stones(this.here(), 2, 0.06D);
        }
    }

    /** From her second phase on the edges of her long blades lose embers. */
    void burns() {
        for (String side : SIDES) {
            for (String blade : new String[]{"_tip_inside", "_blade_inside"}) {
                if (some() < 0.25D * many(1.0D)) {
                    ember(this.at(side + blade).add(0.0D, SigrunRenderer.FLIES * this.boss.getLift(1.0F), 0.0D), new Vec3(both() * 0.012D, 0.015D + 0.03D * some(), both() * 0.012D), 9.0D + 9.0D * some(), 0.03D + 0.03D * some());
                }
            }
        }
    }

    @Override
    protected void show(BossMove move, int tick) {
        if (move.getName().equals(SigrunMoves.DODGE.getName())) {
            this.wings.dodge(tick);
        } else if (move == SigrunMoves.INTRO) {
            this.scenes.introduce(tick);
        } else if (move == SigrunMoves.FURY) {
            this.scenes.fury(tick);
        } else if (move == SigrunMoves.DEATH) {
            this.scenes.die(tick);
        } else if (!this.wings.show(move, tick)) {
            this.sky.show(move, tick);
        }
    }

    // ---------------------------------------------------------------- blindness

    /** Whoever she has blinded: black and white feathers whirl round their head, and in their own view everything goes white. */
    private void blindness() {
        int age = (int) this.boss.level.getGameTime() - this.blinded.getInt("Since");
        double lasts = this.blinded.getInt("Ticks");
        if (age > lasts / 2.0D) {
            return; // it was over before this player came here
        }
        int since = this.blinded.getInt("Since");
        for (int id : this.blinded.getIntArray("Whom")) {
            if (this.boss.level.getEntity(id) instanceof LivingEntity victim) {
                boolean goesOn = this.whirls.put(id, since) != null; // blinded once more before it was over
                double turned = some() * Mth.TWO_PI;
                RunicEffects.light(lasts, 0.0D, (canvas, now, part) -> {
                    double strong = (goesOn ? 1.0D : Curves.smooth(now / 3.0D)) * Curves.smooth((1.0D - part) * 4.0D);
                    if (this.whirls.getOrDefault(id, since) != since || !victim.isAlive()) {
                        return; // another whirl has taken its place
                    }
                    if (!canvas.view.isThrough(victim)) {
                        whirl(canvas, victim.getEyePosition(canvas.partialTick), turned, now, strong);
                    } else if (victim.hasEffect(MobEffects.BLINDNESS)) { // it may have been cured
                        whiteOut(canvas, turned, now, part);
                    }
                });
                RunicEffects.after(lasts, () -> this.whirls.remove(id, since));
            }
        }
    }

    private static void whirl(Canvas canvas, Vec3 head, double turned, double age, double strong) {
        SigrunLight.glimmer(canvas, head, 0.62D, 0.55D * strong, Glow.GLORY);
        for (int i = 0; i < WHIRL; i++) {
            double angle = turned + (double) i / WHIRL * Mth.TWO_PI + age * (0.20D + 0.05D * (i % 3));
            double radius = 0.42D + 0.10D * Math.sin(age * 0.2D + i);
            Vec3 out = around(angle);
            SigrunLight.quill(canvas, head.add(out.scale(radius)).add(0.0D, 0.16D * Math.sin(angle * 1.7D + i), 0.0D), new Vec3(-out.z, 0.25D * Math.sin(age * 0.3D + i), out.x), out.add(0.0D, 0.5D, 0.0D), 0.34D, strong, Glow.GLORY, i % 2 == 0);
        }
    }

    /** Minecraft's own blindness lets everything sink into black fog that is not right before the eyes, so this is. */
    private static void whiteOut(Canvas canvas, double turned, double age, double part) {
        double strong = Curves.smooth((1.0D - part) * 4.0D);
        double white = Math.min(1.0D, 1.5D * strong * (1.0D - part * 0.55D)) * (Minecraft.getInstance().options.hideLightningFlash().get() ? GENTLE : 1.0D);
        Vec3 left = canvas.view.left.scale(0.4D);
        Vec3 up = canvas.view.up.scale(0.4D);
        Vec3 middle = canvas.view.eye.add(canvas.view.ahead.scale(0.12D));
        SigrunLight.quad(canvas, middle.add(left).add(up), middle.add(left).subtract(up), middle.subtract(left).subtract(up), middle.subtract(left).add(up), 0xFFFFF5, white, white, white, white);
        for (int i = 0; i < 7; i++) {
            double angle = turned + i * 0.9D + age * 0.11D * (i % 2 == 0 ? -1.0D : 1.0D);
            double radius = 0.34D + 0.016D * i;
            Vec3 place = canvas.view.eye.add(canvas.view.ahead.scale(1.0D)).add(canvas.view.left.scale(Math.cos(angle) * radius * 1.5D)).add(canvas.view.up.scale(Math.sin(angle) * radius));
            SigrunLight.feather(canvas, place, canvas.view.left.scale(-Math.sin(angle)).add(canvas.view.up.scale(Math.cos(angle))), canvas.view.ahead, 0.36D, strong * 0.85D, Glow.GLORY, i % 2 == 0);
        }
    }
}
