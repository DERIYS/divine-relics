package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.boss.GreatBossShow;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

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

    private final SigrunWings wings = new SigrunWings(this);
    private final SigrunSky sky = new SigrunSky(this);
    private final SigrunScenes scenes = new SigrunScenes(this);
    private final SigrunBlindness blindness;
    private int stopped;

    SigrunShow(Sigrun boss) {
        super(boss);
        this.blindness = new SigrunBlindness(boss);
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

    /** The same place until something breaks off what she is doing, and then {@code null}: nothing goes on growing there. */
    Supplier<Vec3> whileItLasts(Supplier<Vec3> place) {
        int move = this.boss.getMoveStart();
        return () -> this.boss.getMoveStart() == move ? place.get() : null;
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
        this.blindness.tick();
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

    @Override
    protected String loop() {
        if (this.boss.isFlying() && this.boss.getMove() == null && this.boss.isAlive()) {
            return "hover_loop";
        }
        String loop = super.loop();
        return loop != null && this.boss.getPhase() > 0 ? "idle_fury_loop" : loop;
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
}
