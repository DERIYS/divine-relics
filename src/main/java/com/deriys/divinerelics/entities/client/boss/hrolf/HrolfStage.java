package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.boss.GreatBossShow;
import com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.Cloud;
import com.deriys.divinerelics.entities.client.miniboss.BossGlow;
import com.deriys.divinerelics.entities.client.particle.GroundCracks;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.flash;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.glint;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.nearby;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.smoke;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.soul;
import static com.deriys.divinerelics.entities.client.runic.Shapes.any;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.dust;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/**
 * What King Hrolf's effects have in common: the places on him, the clock of his movements, his smoke that comes and goes, and what a weapon leaves in the air. When which of them happens is said in
 * {@link HrolfShow}.
 */
@OnlyIn(Dist.CLIENT)
abstract class HrolfStage extends GreatBossShow<Hrolf> {
    /** From where his smoke comes when all of him goes up in it. */
    private static final List<String> BODY = List.of("middle", "chest", "spine", "mouth", "top", "right_antler", "left_antler", "right_knee", "left_knee", "right_fist", "left_fist");
    /** After his wrath fire comes out of these. */
    protected static final List<String> TIPS = List.of("right_crown", "left_crown", "right_high_crown", "left_high_crown", "right_fire", "left_fire", "right_low_fire", "left_low_fire", "right_hem", "left_hem");
    private static final Cloud SHROUD = new Cloud(0.40D, 0.42D, 0.012D, 0.0D, 6.0D, 0.96D, 1.0D);
    /** So many ticks ago he was still whole when he has just vanished. */
    private static final double BEFORE = 1.6D;
    protected static final int EMERALD = KingLight.KING.bright();

    private final boolean[] footLifted = new boolean[2];
    /** The tick of his movement that is being shown. */
    protected int now;
    /** The movement whose place on the ground was shown last. */
    private int warnedMove = Integer.MIN_VALUE;
    /** When after-images of him are due, by the clock of his age, and what they are like. */
    private double nextImage;
    private double lastImage = -1.0D;
    private double imagesApart;
    private double imageLife;
    private double imageStrong;
    private boolean wasSmoke;

    protected HrolfStage(Hrolf boss) {
        super(boss);
        this.watch("right_fist", "right_hand", 14.0D, 32.0D, 0.0D);
        this.watch("left_fist", "left_hand", -14.0D, 32.0D, 0.0D);
        this.watch("maul", "maul", 14.0D, 32.0D, -36.0D);
        this.watch("right_mace", "right_mace", 14.0D, 32.0D, -32.0D);
        this.watch("left_mace", "left_mace", -14.0D, 32.0D, -32.0D);
        this.watch("tip", "sword", -14.0D, 32.0D, -48.0D);
        this.watch("blade", "sword", -14.0D, 32.0D, -26.0D);
        this.watch("hilt", "sword", -14.0D, 32.0D, -8.0D);
        this.watch("chest", "chest", 0.0D, 52.0D, -6.0D);
        this.watch("heart", "chest", 0.0D, 53.5D, -9.5D);
        this.watch("spine", "chest", 0.0D, 54.0D, 9.0D);
        this.watch("middle", "hips", 0.0D, 38.0D, 0.0D);
        this.watch("shoulder", "right_arm", 17.0D, 57.0D, 5.0D);
        this.watch("arm", "right_arm", 18.5D, 47.0D, 5.0D);
        this.watch("mouth", "head", 0.0D, 62.5D, -8.0D);
        this.watch("top", "head", 0.0D, 73.0D, 0.0D);
        this.watch("right_antler", "head", 14.0D, 84.0D, 0.0D);
        this.watch("left_antler", "head", -14.0D, 84.0D, 0.0D);
        this.watch("right_toe", "right_foot", 5.0D, 1.0D, -7.0D);
        this.watch("left_toe", "left_foot", -5.0D, 1.0D, -7.0D);
        this.watch("right_knee", "right_shin", 5.0D, 20.0D, -3.0D);
        this.watch("left_knee", "left_shin", -5.0D, 20.0D, -3.0D);
        this.watch("right_scales", "right_shoulder_2", 20.0D, 53.0D, 0.0D);
        this.watch("left_scales", "left_shoulder_2", -20.0D, 53.0D, 0.0D);
        this.watch("right_crown", "crown", 24.0D, 95.0D, 13.0D);
        this.watch("left_crown", "crown", -24.0D, 95.0D, 13.0D);
        this.watch("right_high_crown", "crown", 17.5D, 102.0D, 12.0D);
        this.watch("left_high_crown", "crown", -17.5D, 102.0D, 12.0D);
        this.watch("right_fire", "mantle_right", 18.0D, 80.0D, 21.0D);
        this.watch("left_fire", "mantle_left", -18.0D, 80.0D, 21.0D);
        this.watch("right_low_fire", "mantle_right", 20.5D, 70.0D, 20.0D);
        this.watch("left_low_fire", "mantle_left", -20.5D, 70.0D, 20.0D);
        this.watch("right_hem", "cape_right_4", 10.0D, 10.0D, 10.0D);
        this.watch("left_hem", "cape_left_4", -10.0D, 10.0D, 10.0D);
        // The inner and the outer end of what cuts through the air.
        this.watch("fist_in", "right_hand", 14.0D, 37.0D, 0.0D);
        this.watch("fist_out", "right_hand", 14.0D, 27.0D, 0.0D);
        this.watch("maul_in", "maul", 14.0D, 22.0D, -36.0D);
        this.watch("maul_out", "maul", 14.0D, 42.0D, -36.0D);
        this.watch("right_mace_in", "right_mace", 14.0D, 24.0D, -32.0D);
        this.watch("right_mace_out", "right_mace", 14.0D, 40.0D, -34.0D);
        this.watch("left_mace_in", "left_mace", -14.0D, 24.0D, -32.0D);
        this.watch("left_mace_out", "left_mace", -14.0D, 40.0D, -34.0D);
        this.watch("sword_in", "sword", -14.0D, 32.0D, -16.0D);
        this.watch("sword_out", "sword", -14.0D, 32.0D, -50.0D);
    }

    // ---------------------------------------------------------------- when

    /** Whether this second of the movement is now. */
    protected final boolean isNow(double second) {
        return this.now == BossMove.ticks(second);
    }

    protected final boolean isAnyOf(double... seconds) {
        for (double second : seconds) {
            if (this.isNow(second)) {
                return true;
            }
        }
        return false;
    }

    /** From this second on, but not in the last tick any more. However short it is, it is one tick at least. */
    protected final boolean during(double from, double to) {
        return this.now >= BossMove.ticks(from) && this.now < Math.max(BossMove.ticks(from) + 1, BossMove.ticks(to));
    }

    /** Between these seconds the ground says where a blow will fall. Whoever comes into sight in the middle of that has to see it as well. */
    protected final boolean warnsOnce(double from, double to) {
        if (!this.during(from, to) || this.warnedMove == this.boss.getMoveStart()) {
            return false;
        }
        this.warnedMove = this.boss.getMoveStart();
        return true;
    }

    /** How much of the time between two seconds is over, from 0 to 1. */
    protected final double part(double from, double to) {
        return Mth.clamp((this.now - from * 20.0D) / ((to - from) * 20.0D), 0.0D, 1.0D);
    }

    protected static double ticks(double seconds) {
        return seconds * 20.0D;
    }

    /** As long as he goes on with this movement: when he is brought down, everything that belongs to it is gone. */
    protected final Supplier<Boolean> asLongAsItLasts() {
        int start = this.boss.getMoveStart();
        return () -> this.boss.getMoveStart() == start && !this.boss.isRemoved();
    }

    protected final boolean isNear() {
        return RunicEffects.isNear(this.boss.position());
    }

    private boolean isLate() {
        return HrolfGlow.isLate(this.boss);
    }

    // ---------------------------------------------------------------- where

    /** The ground right below him, also when he hangs in the air. */
    protected final Vec3 ground() {
        return this.below(this.boss.position());
    }

    protected final Vec3 below(Vec3 place) {
        return KingShapes.below(place, Math.min(place.y, this.boss.getY() + 0.5D), 6);
    }

    /** The ground below one of his places. Behind the player's back he is not drawn, and nobody knows where they are: then it is right before him. */
    protected final Vec3 under(String place) {
        return this.below(this.isDrawn() ? this.at(place) : this.boss.place(1.5D, 0.0D, 0.5D));
    }

    /** To his own right. */
    protected final Vec3 aside() {
        Vec3 ahead = this.ahead();
        return new Vec3(-ahead.z, 0.0D, ahead.x);
    }

    protected final Vec3 between(String a, String b) {
        return this.at(a).lerp(this.at(b), 0.5D);
    }

    private Vec3 place(float partialTick) {
        return this.boss.getPosition(partialTick);
    }

    // ---------------------------------------------------------------- always

    @Override
    protected void always() {
        super.always();
        if (!this.isNear()) {
            return;
        }
        this.lightsTheGround();
        boolean isSmoke = this.boss.isAlive() && this.boss.isOutOfReach();
        if (isSmoke) {
            this.ball();
        } else {
            this.footfall(0, "right_toe");
            this.footfall(1, "left_toe");
            this.smoulders();
        }
        this.wasSmoke = isSmoke;
    }

    @Override
    protected String loop() {
        String loop = super.loop();
        return loop != null && this.boss.getPhase() >= Hrolf.LATE ? "idle_late_loop" : loop;
    }

    /** The ground round him is as bright as he blazes. */
    private void lightsTheGround() {
        BossMove move = this.boss.getMove();
        HrolfGlow.Blaze blaze = HrolfGlow.blazeOf(this.boss);
        if (move == null || blaze == null) {
            return;
        }
        Vec3 ground = this.ground();
        KingShapes.light(1.0D, 0.0D, (brush, age, part) -> {
            if (this.boss.getMove() == move) {
                double strong = HrolfGlow.at(blaze, BossGlow.seconds(this.boss));
                Vec3 here = this.place(brush.canvas().partialTick);
                brush.field(new Vec3(here.x, ground.y, here.z), blaze.radius() * (0.55D + 0.45D * strong), 0.95D * strong * (0.93D + 0.07D * Shapes.chance(Math.floor(brush.canvas().now() / 2.0D), 3.0D)), KingLight.KING);
            }
        });
    }

    /** The ball of smoke he is, with a light in it that shows where. */
    private void ball() {
        Vec3 middle = this.boss.position().add(0.0D, 0.85D, 0.0D);
        smoke(middle, 5, new Cloud(0.40D, 0.42D, 0.008D, 0.0D, 8.0D, 0.9D, 1.0D));
        if (some() < 0.5D) {
            glint(middle.add(0.0D, 0.3D, 0.0D), 1, 0.7D, 0.04D);
        }
        if (some() < 0.6D) {
            smoke(middle.add(0.0D, 0.35D, 0.0D), 1, Cloud.of(0.35D, 0.20D).rises(0.05D));
        }
        KingShapes.light(1.0D, 0.0D, (brush, age, part) -> brush.haze(this.place(brush.canvas().partialTick).add(0.0D, 0.85D, 0.0D), 1.15D + 0.12D * Math.sin(brush.canvas().now() * 0.8D), 0.62D, KingLight.KING));
        if (!this.wasSmoke) { // souls are drawn to it
            for (int i = 0; i < 3; i++) {
                double angle = i * 2.3D + some();
                Vec3 out = new Vec3(Math.sin(angle) * 1.7D, 0.9D, Math.cos(angle) * 1.7D);
                soul(middle.add(out), new Vec3(-out.x, -0.7D, -out.z).scale(1.0D / 13.0D), 13.0D, 0.8D, 4.4D * i);
            }
        }
    }

    /** Before his wrath his right shoulder is only smoke. Afterwards sparks and wisps come off the tips of crown, flames and cape. */
    private void smoulders() {
        BossMove move = this.boss.getMove();
        double second = move == null ? 0.0D : this.boss.getMoveTick(0.0F) / 20.0D;
        if (!this.isDrawn() || move == HrolfMoves.WRATH && second > 0.6D && second < 1.7D || this.boss.isDoing(BossMove.DEATH) && second > 2.3D) {
            return;
        }
        if (this.isLate()) {
            Vec3 tip = this.at(TIPS.get((int) (some() * TIPS.size())));
            if (some() < 0.7D) {
                glint(tip, 1, 0.12D, 0.06D);
            }
            if (some() < 0.45D) {
                smoke(tip, 1, new Cloud(0.10D, 0.13D, 0.045D, 0.02D, 12.0D, 0.45D, 1.0D));
            }
        } else if (!hasShoulder(move, second)) {
            Vec3 place = this.at("shoulder").lerp(this.at("arm"), Math.pow(some(), 1.6D));
            smoke(place, 1, new Cloud(0.10D, 0.105D, 0.028D, 0.02D, 17.0D, 0.62D, 1.0D));
            if (some() < 0.10D) {
                glint(place, 1, 0.15D, 0.03D);
            }
        }
    }

    /** In two of his attacks he needs both arms, and his shoulder is whole for a while. */
    private static boolean hasShoulder(BossMove move, double second) {
        return HrolfMoves.isSmokeFall(move) && second > 0.16D && second < 2.8D || move == HrolfMoves.MACE_CLAP && second > 0.8D && second < 3.8D || move != null && move.getName().equals(BossMove.INTRO) && second < 0.3D;
    }

    /** While he walks there is dust whenever a foot comes down. */
    private void footfall(int foot, String toe) {
        double height = this.at(toe).y - this.boss.getY();
        if (height > 0.11D) {
            this.footLifted[foot] = true;
        } else if (height < 0.06D && this.footLifted[foot]) {
            this.footLifted[foot] = false;
            if (this.boss.getMove() == null) {
                this.stepSounds(this.under(toe));
                dust(this.under(toe), 0.35D);
            }
        }
    }

    // ---------------------------------------------------------------- after-images

    /** Pictures of him between now and so many seconds later, each fading. */
    protected final void images(int count, double lasts, double life, double strong) {
        double from = this.boss.tickCount;
        this.nextImage = from + 0.5D;
        this.lastImage = from + ticks(lasts) + 0.5D;
        this.imagesApart = ticks(lasts) / Math.max(1, count - 1);
        this.imageLife = life;
        this.imageStrong = strong;
    }

    /** Whether the renderer should take one now. He is in the pose of this moment then. */
    boolean takesImage(float partialTick) {
        double clock = this.boss.tickCount + partialTick;
        if (clock < this.nextImage || clock > this.lastImage + this.imagesApart) {
            return false;
        }
        this.nextImage = Math.max(this.nextImage + this.imagesApart, clock);
        return this.nextImage <= this.lastImage + this.imagesApart;
    }

    void imageTaken(AfterImages image, Vec3 place) {
        image.shines(place, this.imageLife, this.imageStrong);
    }

    // ---------------------------------------------------------------- what comes again and again

    /** Smoke over all of him for the moment in which he goes. */
    private void shroud() {
        for (String part : BODY) {
            smoke(this.at(part), 1, SHROUD);
        }
    }

    /** He goes up in smoke, and all of it is drawn into the ball. */
    protected final void vanishes(double second) {
        if (this.during(second - 0.17D, second)) {
            this.shroud();
        }
        if (this.isNow(second + 0.015D)) {
            Vec3 ball = this.when("middle", this.boss.tickCount - BEFORE);
            for (String part : BODY) {
                for (int i = 0; i < 3; i++) {
                    KingPieces.drawn(this.when(part, this.boss.tickCount - BEFORE).add(any(0.3D)), ball, 0.44D, 0.9D, 7.0D);
                }
            }
            flash(ball, 1.2D, 0.6D, 6.0D);
        }
    }

    /** He takes shape: smoke over all of him, and in the next moment it is blown away. */
    protected final void takesShape(double second) {
        if (this.during(second - 0.13D, second + 0.02D)) {
            for (int i = 0; i < 11; i++) {
                smoke(this.boss.position().add(0.35D * both(), 0.2D + 2.2D * i / 10.0D, 0.35D * both()), 1, SHROUD.lasts(3.4D));
            }
        }
        if (this.isNow(second + 0.05D)) {
            Vec3 spine = this.at("spine");
            smoke(spine, 16, new Cloud(0.9D, 0.26D, 0.03D, 0.22D, 11.0D, 0.55D, 1.0D));
            flash(spine, 1.7D, 0.7D, 6.0D);
            glint(spine, 14, 1.1D, 0.05D);
        }
    }

    /** A weapon goes up in smoke. */
    protected final void gone(double second, String... places) {
        if (this.during(second, second + 0.12D)) {
            for (String place : places) {
                smoke(this.at(place), 3, new Cloud(0.26D, 0.20D, 0.026D, 0.02D, 11.0D, 0.7D, 2.0D));
            }
        }
    }

    /** Or it grows out of it. */
    protected final void conjured(double second, String... places) {
        if (this.during(second - 0.10D, second + 0.12D)) {
            for (String place : places) {
                smoke(this.at(place), 2, new Cloud(0.26D, 0.20D, 0.026D, 0.02D, 10.0D, 0.7D, 2.0D));
                KingShapes.drawIn(this.at(place), KingLight.KING, 2, 0.9D);
            }
        }
        if (this.isNow(second + 0.08D)) {
            for (String place : places) {
                flash(this.at(place), 0.7D, 0.8D, 5.0D);
            }
        }
    }

    /**
     * A light that grows in a hand, or on a weapon, between two moments.
     *
     * @param small how large it is at first, and {@code large} at the end
     */
    protected final void kindles(double from, double to, KingLight light, double small, double large, String... places) {
        if (this.isNow(from)) {
            Supplier<Boolean> alive = this.asLongAsItLasts();
            KingShapes.light(ticks(to - from), 0.0D, (brush, age, part) -> {
                for (int i = 0; alive.get() && i < places.length; i++) {
                    Vec3 place = this.at(places[i]);
                    double size = Mth.lerp(part, small, large) * (0.9D + 0.18D * Shapes.chance(Math.floor(brush.canvas().now()), i + 5.0D));
                    brush.haze(place, size, 0.55D + 0.45D * part, light);
                    if (light != KingLight.KING) {
                        brush.field(this.below(place), 1.5D + 2.5D * large * part, 0.5D * part, light);
                    }
                }
            });
        }
        if (this.during(from, to)) {
            double part = this.part(from, to);
            for (String place : places) {
                if (some() < 0.5D + 0.5D * part) {
                    KingShapes.drawIn(this.at(place), light, (int) Math.ceil(1.0D + 2.0D * part), 0.6D + 0.8D * part);
                }
            }
        }
    }

    /**
     * The path a weapon leaves in the air: a sheet of green light, its outer edge bright. To be called when it begins.
     *
     * @param weapon two watched places are called after it, its inner and its outer end
     * @param lasts  for so many seconds it cuts
     * @param life   so many ticks later nothing of it is left at a place
     * @param both   whether both edges are bright
     */
    protected final void sweep(String weapon, double lasts, double life, double width, boolean both) {
        double from = this.boss.tickCount;
        double cuts = ticks(lasts);
        double stays = Math.min(9.0D, life * (this.isLate() ? 1.35D : 1.0D));
        Supplier<Boolean> alive = this.asLongAsItLasts();
        KingShapes.light(cuts + stays, 0.0D, (brush, age, part) -> {
            double clock = this.boss.tickCount + brush.canvas().partialTick; // the time its places are remembered with, or the light would lag behind the weapon
            double start = Math.max(from, clock - stays);
            double end = Math.min(from + cuts, clock);
            if (end - start < 0.15D || !alive.get()) {
                return;
            }
            int count = Math.max(4, (int) Math.ceil((end - start) / 0.2D));
            Vec3[] inner = new Vec3[count + 1];
            Vec3[] outer = new Vec3[count + 1];
            double[] strong = new double[count + 1];
            for (int i = 0; i <= count; i++) {
                double tick = Mth.lerp((double) i / count, start, end);
                inner[i] = this.when(weapon + "_in", tick);
                outer[i] = this.when(weapon + "_out", tick);
                strong[i] = Math.pow(Math.max(0.0D, 1.0D - (clock - tick) / stays), 1.2D) * ofView(brush, inner[i], outer[i]);
            }
            for (int i = 1; i <= count; i++) {
                Vec3 before = inner[i - 1].lerp(outer[i - 1], 0.5D);
                Vec3 middle = inner[i].lerp(outer[i], 0.5D);
                double a = strong[i - 1];
                double b = strong[i];
                brush.face(inner[i - 1], before, middle, inner[i], KingLight.KING.deep(), 0.10D * a, 0.45D * a, 0.45D * b, 0.10D * b);
                brush.face(before, outer[i - 1], outer[i], middle, KingLight.KING.bright(), 0.45D * a, 0.80D * a, 0.80D * b, 0.45D * b);
            }
            brush.line(outer, width, at -> strong[(int) Math.round(at * count)], KingLight.KING, 1.0D);
            if (both) {
                brush.line(inner, 0.030D, at -> strong[(int) Math.round(at * count)], KingLight.KING, 1.0D);
            }
        });
    }

    /** Through the eyes of whoever is struck, light close to them must not cover the picture. */
    private static double ofView(KingBrush brush, Vec3 inner, Vec3 outer) {
        BladesFire.View view = brush.canvas().view;
        return view.firstPerson ? Curves.smooth((Math.min(inner.distanceTo(view.eye), outer.distanceTo(view.eye)) - 1.2D) / 2.4D) : 1.0D;
    }

    /** Shafts of light round something that is hidden behind him, turning slowly. */
    protected final void rays(String place, double lasts, double radius, int count, KingLight light) {
        double[][] shafts = new double[count][];
        for (int i = 0; i < count; i++) {
            shafts[i] = new double[]{(i + 0.6D * some()) / count * Mth.TWO_PI, 0.6D + 0.6D * some()};
        }
        Supplier<Boolean> alive = this.asLongAsItLasts();
        KingShapes.light(ticks(lasts), 0.0D, (brush, age, part) -> {
            Vec3 middle = this.at(place);
            for (int i = 0; alive.get() && i < count; i++) {
                double angle = shafts[i][0] + age * 0.035D;
                Vec3 way = brush.canvas().view.left.scale(-Math.cos(angle)).add(brush.canvas().view.up.scale(Math.sin(angle)));
                double length = radius * shafts[i][1] * (0.25D + 0.75D * part) * (0.85D + 0.2D * Shapes.chance(Math.floor(brush.canvas().now() / 2.0D), i));
                brush.line(new Vec3[]{middle.add(way.scale(0.16D)), middle.add(way.scale(length * 0.5D)), middle.add(way.scale(length))}, 0.055D + 0.05D * part, at -> (0.35D + 0.5D * part) * (1.0D - at), light, 0.35D);
            }
        });
    }

    /** The ground draws towards him: a ring from far out to near. */
    protected final void beat(double radius) {
        Vec3 ground = this.ground();
        Supplier<Boolean> alive = this.asLongAsItLasts();
        KingShapes.light(8.0D, 0.0D, (brush, age, part) -> {
            if (alive.get()) {
                brush.line(brush.circle(ground, Mth.lerp(part * part, radius, 1.1D), 64, 0.07D), 0.10D * (1.0D - 0.5D * part), 0.25D + 0.75D * part, KingLight.KING);
            }
        });
    }

    /** After his wrath it burns for a while where he strikes. */
    protected final void burns(Vec3 ground, double radius, int count) {
        if (this.isLate()) {
            KingShapes.flames(i -> this.below(nearby(ground, radius)), count, 0.75D, 26.0D, KingLight.KING, 6.0D);
        }
    }

    protected static void cracks(Vec3 ground, double radius) {
        GroundCracks.open(ground, radius, radius < 2.0D ? 6 : 8, EMERALD);
    }
}
