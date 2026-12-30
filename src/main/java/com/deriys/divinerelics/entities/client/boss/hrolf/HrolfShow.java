package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.boss.hrolf.PoisonPool;
import com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.Cloud;
import com.deriys.divinerelics.entities.client.particle.GroundCracks;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.bit;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.flash;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.glint;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.hit;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.nearby;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.smoke;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.soul;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.wall;
import static com.deriys.divinerelics.entities.client.runic.Shapes.UP;
import static com.deriys.divinerelics.entities.client.runic.Shapes.around;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.dust;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/** What one sees of King Hrolf Kraki besides the body: when which of his effects happens, as in the demo that the user has approved. All moments are seconds of his movements. */
@OnlyIn(Dist.CLIENT)
class HrolfShow extends HrolfStage {
    private static final ResourceLocation RED_SCALES = new ResourceLocation("block/red_nether_bricks");
    private static final ResourceLocation GOLD = new ResourceLocation("block/raw_gold_block");
    private static final ResourceLocation SILVER = new ResourceLocation("block/iron_block");
    /** When he dies, what lies farthest out goes first: which parts, and from which part of that time to which. */
    private static final List<Part> DISSOLVES = List.of(new Part(0.0D, 0.30D, "right_antler", "left_antler", "right_toe", "left_toe"), new Part(0.12D, 0.5D, "right_hem", "left_hem", "right_fist", "right_knee", "left_knee"),
            new Part(0.25D, 0.62D, "right_scales", "left_scales", "left_fist", "top"), new Part(0.45D, 0.85D, "middle", "spine", "shoulder"), new Part(0.6D, 0.97D, "chest", "heart"), new Part(0.3D, 0.6D, "hilt"),
            new Part(0.55D, 0.9D, "blade"));
    private static final double DISSOLVES_FROM = HrolfRenderer.DISSOLVES_FROM / 20.0D;
    private static final double DISSOLVES_UNTIL = HrolfRenderer.DISSOLVES_UNTIL / 20.0D;
    /** When he throws one ball of fire and then the other. */
    private static final double THROWS = 1.32D;
    private static final double THROWS_AGAIN = 1.74D;

    /** Parts of him that dissolve at the same time. */
    private record Part(double from, double to, String... places) {
    }

    HrolfShow(Hrolf boss) {
        super(boss);
    }

    @Override
    protected void show(BossMove move, int tick) {
        if (!this.isNear()) {
            return;
        }
        this.now = tick;
        if (HrolfMoves.isSmokeFall(move)) {
            this.smokeFall(move);
        } else if (move == HrolfMoves.LEAP_FIST) {
            this.leapFist();
        } else if (move == HrolfMoves.SWORD_LEAP) {
            this.swordLeap();
        } else if (move == HrolfMoves.LEAP_BACK) {
            this.leapBack();
        } else if (move == HrolfMoves.MAUL_SPIN) {
            this.maulSpin();
        } else if (move == HrolfMoves.POISON_SLAM) {
            this.poisonSlam();
        } else if (move == HrolfMoves.MACE_CLAP) {
            this.maceClap();
        } else if (move == HrolfMoves.STORM) {
            this.storm(move);
        } else if (move == HrolfMoves.FIRE_ORBS) {
            this.fireOrbs();
        } else if (move == HrolfMoves.BIFROST) {
            this.bifrost();
        } else if (move == HrolfMoves.STAGGER) {
            this.stagger();
        } else if (move == HrolfMoves.WRATH) {
            this.wrath();
        } else if (move.getName().equals(BossMove.DEATH)) {
            this.death();
        } else {
            this.intro();
        }
    }

    private void smokeFall(BossMove move) {
        BossMark mark = move.getMarks().get(0);
        if (!this.boss.comesAsSmoke()) {
            this.vanishes(0.335D);
        }
        this.takesShape(1.30D);
        if (this.now == mark.locked()) {
            Vec3 place = this.boss.getMark();
            KingPool.warns(place, mark.radius(), mark.blow() - mark.locked(), KingPool.BLOOD, 0.22D, false, this.asLongAsItLasts());
            KingShapes.seal(this.boss::getMark, 2.6D, mark.blow() - mark.locked(), 26.0D, 0.8D, this.asLongAsItLasts());
        }
        if (this.isNow(1.46D)) {
            dust(this.ground(), 1.3D);
        }
        this.conjured(1.44D, "right_mace", "left_mace");
        if (this.during(1.5D, 1.94D)) {
            smoke(this.at("spine"), 2, Cloud.of(0.5D, 0.24D).lasts(13.0D));
            if (some() < 0.7D) {
                glint(this.at("spine"), 1, 0.8D, 0.02D);
            }
        }
        if (this.isNow(1.56D)) {
            this.images.leave(4, 0.34D, 7.0D, 0.75D);
        }
        if (this.isNow(1.875D)) {
            this.sweep("right_mace", 0.125D, 5.2D, 0.055D, true);
            this.sweep("left_mace", 0.125D, 5.2D, 0.055D, true);
        }
        if (this.now == mark.blow()) {
            Vec3 place = this.below(this.between("right_mace", "left_mace"));
            KingShapes.thud(place, 1.35D);
            wall(place, 0.5D, 3.6D, 1.1D, 11.0D);
            KingShapes.antlers(place, 1.7D, 13, 1.7D, 15.0D);
            cracks(place, 2.4D);
            hit(this.at("right_mace"), 1.0D, KingLight.KING);
            hit(this.at("left_mace"), 0.9D, KingLight.KING);
            this.burns(place, 1.8D, 8);
        }
        this.gone(2.60D, "right_mace", "left_mace");
        this.conjured(2.94D, "blade");
    }

    private void leapFist() {
        this.gone(0.08D, "blade", "hilt");
        this.kindles(0.36D, 1.17D, KingLight.KING, 0.35D, 0.95D, "right_fist");
        if (this.isNow(0.45D)) {
            this.rays("right_fist", 0.63D, 2.3D, 10, KingLight.KING);
        }
        if (this.during(0.55D, 1.05D) && some() < 0.6D) {
            glint(this.ground().add(1.6D * both(), 0.1D, 1.6D * both()), 1, 0.1D, 0.10D);
        }
        if (this.isNow(1.07D)) {
            Vec3 ground = this.ground();
            dust(ground, 1.5D);
            wall(ground, 0.3D, 1.9D, 0.5D, 8.0D);
            GroundCracks.open(ground, 1.2D, 6, GroundCracks.NO_GLOW);
            this.images.leave(5, 0.23D, 8.0D, 0.75D);
        }
        if (this.isNow(1.10D)) {
            this.sweep("fist", 0.30D, 5.0D, 0.09D, true);
        }
        if (this.isNow(1.32D)) {
            Vec3 fist = this.at("right_fist");
            Vec3 ahead = this.ahead();
            hit(fist, 1.3D, KingLight.KING);
            KingShapes.pushRings(fist, ahead, 3.0D, 1.7D, KingLight.KING, 3);
            smoke(fist, 8, Cloud.of(0.4D, 0.18D).spreads(0.16D));
            cracks(this.below(fist.add(ahead.scale(0.2D))), 1.6D);
            dust(this.below(fist.add(ahead)), 1.0D);
            this.burns(this.below(fist), 1.2D, 8);
            RunicEffects.shake(fist, 0.6D);
        }
        if (this.isNow(1.36D)) {
            dust(this.under("left_toe"), 1.1D);
        }
        this.conjured(2.24D, "blade");
    }

    private void swordLeap() {
        if (this.isNow(0.40D)) {
            this.lightRunsUpTheBlade();
        }
        if (this.during(0.45D, 0.92D) && some() < 0.5D + 0.4D * this.part(0.45D, 0.92D)) {
            glint(this.at("hilt").lerp(this.at("tip"), some() * this.part(0.45D, 0.92D)), 1, 0.10D, 0.05D);
        }
        if (this.isNow(0.93D)) {
            Vec3 ground = this.ground();
            dust(ground, 1.4D);
            wall(ground, 0.3D, 1.8D, 0.45D, 8.0D);
            this.images.leave(5, 0.38D, 8.0D, 0.75D);
        }
        if (this.isNow(1.25D)) {
            this.sweep("sword", 0.55D, 5.5D, 0.055D, false);
        }
        if (this.isNow(1.41D)) {
            Vec3 blade = this.between("blade", "tip");
            Vec3 ahead = this.ahead();
            hit(blade, 1.1D, KingLight.KING);
            KingShapes.crescent(blade.add(0.0D, 0.5D, 0.0D), ahead, UP, 1.6D, 2.6D, 9.0D);
            cracks(this.below(blade), 1.6D);
            dust(this.under("left_toe"), 1.2D);
            this.burns(this.below(blade), 1.2D, 6);
            RunicEffects.shake(blade, 0.5D);
        }
        if (this.during(1.44D, 1.66D) && this.at("tip").y - this.under("tip").y < 0.7D) { // the point scratches over the ground
            for (int i = 0; i < 2; i++) {
                bit(this.under("tip").add(0.0D, 0.04D, 0.0D), new Vec3(0.12D * both(), 0.12D + 0.14D * some(), 0.12D * both()), 9.0D, 0.88D, 0.012D, 1.4D, 0.026D, i == 0 ? KingLight.KING : KingLight.FIRE);
            }
        }
        if (this.isNow(2.10D)) {
            dust(this.under("right_toe"), 0.9D);
            this.sweep("sword", 0.62D, 6.5D, 0.055D, false);
        }
        if (this.isNow(2.28D)) {
            Vec3 blade = this.at("blade").lerp(this.at("tip"), 0.4D);
            Vec3 ahead = this.ahead();
            hit(blade, 1.2D, KingLight.KING);
            KingShapes.crescent(blade, ahead, this.aside(), 2.3D, 2.8D, 10.0D);
            KingShapes.crescent(blade.add(0.0D, -0.25D, 0.0D), ahead, this.aside(), 1.7D, 1.8D, 8.0D);
            smoke(blade, 6, Cloud.of(0.4D, 0.18D).spreads(0.16D));
            this.burns(this.below(blade), 1.6D, 9);
            dust(this.below(blade.add(ahead)), 0.7D);
        }
    }

    /** Light runs from the hilt of his sword to its tip. */
    private void lightRunsUpTheBlade() {
        Supplier<Boolean> alive = this.asLongAsItLasts();
        KingShapes.light(20.0D, 0.0D, (brush, age, part) -> {
            if (alive.get()) {
                Vec3 hilt = this.at("hilt");
                Vec3 tip = this.at("tip");
                double runs = Curves.smooth(part * 1.25D);
                brush.line(new Vec3[]{hilt, hilt.lerp(tip, 0.5D * runs), hilt.lerp(tip, runs)}, 0.05D + 0.03D * part, at -> (0.4D + 0.6D * part) * (part > 0.92D ? (1.0D - part) / 0.08D : 1.0D), KingLight.KING, 0.8D);
                brush.haze(hilt.lerp(tip, runs), 0.30D + 0.15D * part, 0.8D * (1.0D - part * 0.4D), KingLight.KING);
                brush.field(this.below(hilt), 2.4D, 0.4D * part, KingLight.KING);
            }
        });
    }

    private void leapBack() {
        if (this.isNow(0.21D)) {
            Vec3 ground = this.ground();
            dust(ground, 1.3D);
            wall(ground, 0.3D, 2.0D, 0.5D, 8.0D);
            smoke(ground.add(0.0D, 0.4D, 0.0D), 8, Cloud.of(0.7D, 0.24D));
            this.images.leave(4, 0.42D, 8.0D, 0.6D);
        }
        if (this.isNow(0.70D)) {
            Vec3 ground = this.ground();
            dust(ground, 1.4D);
            wall(ground, 0.3D, 2.2D, 0.35D, 8.0D, KingLight.KING, 0.7D, 0.0D);
            RunicEffects.shake(ground, 0.5D);
        }
        if (this.during(0.70D, 0.84D)) {
            dust(this.under("right_toe"), 0.35D);
            dust(this.under("left_toe"), 0.35D);
        }
    }

    private void maulSpin() {
        this.gone(0.02D, "blade", "hilt");
        this.conjured(0.12D, "maul");
        this.kindles(0.5D, 1.05D, KingLight.KING, 0.3D, 0.6D, "maul");
        if (this.isNow(1.0D)) {
            KingShapes.whirl(this::ground, ticks(1.85D), 2.7D, 2.4D, 0.55D, this.asLongAsItLasts());
        }
        if (this.isNow(1.05D)) {
            this.sweep("maul", 1.92D, 7.0D, 0.065D, true);
        }
        if (this.isAnyOf(0.30D, 0.54D, 1.25D, 1.54D, 1.69D, 1.84D, 2.0D, 2.15D, 2.27D, 2.52D, 2.66D, 2.79D, 2.94D)) {
            dust(this.ground(), 0.45D);
        }
        if (this.isNow(1.34D) || this.isNow(2.34D)) {
            Vec3 maul = this.at("maul");
            Vec3 ahead = this.ahead();
            Vec3 way = this.aside().scale(0.7D).add(ahead.scale(0.7D)); // it goes from his left to his right
            hit(maul, 1.3D, KingLight.KING);
            KingShapes.crescent(maul, way, UP.cross(way), 1.5D, 2.4D, 8.0D);
            wall(this.below(maul), 0.3D, 2.2D, 0.45D, 8.0D, KingLight.KING, 0.8D, 0.0D);
            this.burns(this.below(maul), 1.2D, 7);
            RunicEffects.shake(maul, 0.5D);
        }
        this.kindles(2.75D, 3.31D, KingLight.KING, 0.4D, 1.1D, "maul");
        if (this.isNow(3.14D)) {
            this.sweep("maul", 0.24D, 6.0D, 0.08D, true);
        }
        if (this.isNow(3.17D)) {
            dust(this.under("left_toe"), 0.7D);
        }
        if (this.isNow(3.36D)) {
            Vec3 maul = this.under("maul");
            KingShapes.thud(maul, 1.7D);
            wall(maul, 0.5D, 3.8D, 1.3D, 12.0D);
            cracks(maul, 2.4D);
            this.burns(maul, 1.6D, 9);
        }
        if (this.isNow(3.49D)) {
            dust(this.under("right_toe"), 0.9D);
        }
        if (this.isNow(3.57D)) { // it ploughs on and drags him along
            Vec3 maul = this.under("maul");
            dust(maul, 0.8D);
            wall(maul, 0.2D, 1.4D, 0.3D, 7.0D, KingLight.KING, 0.7D, 0.0D);
            RunicEffects.shake(maul, 0.35D);
        }
        this.gone(4.08D, "maul");
        this.conjured(4.54D, "blade");
    }

    private void poisonSlam() {
        double radius = HrolfMoves.POOL_RADIUS;
        this.gone(0.02D, "blade", "hilt");
        this.conjured(0.14D, "maul");
        if (this.isNow(0.22D)) {
            this.sweep("maul", 0.64D, 6.0D, 0.055D, true);
        }
        if (this.warnsOnce(PoisonPool.SPREADS / 20.0D, 3.0D)) {
            Vec3 ground = this.ground();
            PoisonShow.spreads(ground, ticks(3.0D) - this.now, this.asLongAsItLasts());
        }
        if (this.isAnyOf(1.15D, 1.60D, 2.0D, 2.32D, 2.58D)) {
            this.beat(radius);
        }
        if (this.during(0.7D, 2.98D)) {
            double part = this.part(0.7D, 2.98D);
            for (int i = 0; i < 3; i++) {
                PoisonShow.seethes(nearby(this.ground(), radius * 0.97D), 0.25D + 0.4D * part, 0.35D, 0.12D + 0.45D * part * part);
            }
        }
        if (this.during(1.0D, 2.8D) && this.now % 5 == 0) {
            int i = (this.now - 20) / 5;
            Vec3 place = this.ground().add(around(i * 2.4D + 1.0D).scale(radius * (0.35D + 0.08D * i))).add(0.0D, 0.05D, 0.0D);
            soul(place, new Vec3(0.02D * both(), 0.075D, 0.02D * both()), 24.0D, 0.9D, 0.0D);
        }
        this.kindles(1.2D, 2.9D, KingLight.KING, 0.4D, 1.2D, "maul");
        if (this.isNow(2.86D)) {
            this.sweep("maul", 0.16D, 6.0D, 0.08D, true);
        }
        if (this.isNow(3.0D)) {
            Supplier<Boolean> stays = () -> !this.boss.isRemoved() && !this.boss.isDeadOrDying();
            PoisonShow.bursts(this.ground(), this.under("maul"), this.boss.getPoolStays(), stays);
            Recordings.playFor(BossSounds.of("hrolf", "pool_loop"), SoundSource.HOSTILE, this.ground(), this.boss.getPoolStays(), stays::get);
        }
        this.gone(3.46D, "maul");
        this.conjured(3.82D, "blade");
    }

    private void maceClap() {
        this.gone(0.02D, "blade", "hilt");
        this.kindles(0.30D, 0.92D, KingLight.KING, 0.25D, 0.7D, "right_fist", "left_fist");
        this.conjured(0.96D, "right_mace", "left_mace");
        if (this.during(0.82D, 1.1D)) {
            smoke(this.at("shoulder"), 4, Cloud.of(0.4D, 0.2D).spreads(-0.08D));
        }
        this.kindles(1.05D, 2.88D, KingLight.KING, 0.45D, 1.3D, "right_mace", "left_mace");
        if (this.during(1.25D, 2.72D) && some() < 0.25D + 0.6D * this.part(1.25D, 2.72D)) { // sparks jump between them, more and more often
            double part = this.part(1.25D, 2.72D);
            Vec3 middle = this.between("right_mace", "left_mace").add(0.0D, 0.9D * (0.6D + 0.5D * part), 0.0D);
            Supplier<Vec3> bow = () -> middle;
            KingShapes.arc(() -> this.at("right_mace"), bow, 2.4D, 0.028D + 0.030D * part, 0.6D + 0.4D * part, KingLight.KING);
            KingShapes.arc(bow, () -> this.at("left_mace"), 2.4D, 0.028D + 0.030D * part, 0.6D + 0.4D * part, KingLight.KING);
        }
        if (this.isAnyOf(1.5D, 2.05D, 2.42D)) {
            this.beat(3.2D);
        }
        if (this.during(1.8D, 2.7D) && some() < 0.6D * this.part(1.8D, 2.7D)) {
            smoke(this.ground().add(0.0D, 0.2D, 0.0D), 1, Cloud.of(1.3D, 0.2D).rises(0.05D));
        }
        if (this.isNow(2.75D)) {
            this.sweep("right_mace", 0.22D, 6.0D, 0.07D, true);
            this.sweep("left_mace", 0.22D, 6.0D, 0.07D, true);
        }
        if (this.isNow(2.80D)) {
            dust(this.ground(), 1.0D);
        }
        if (this.isNow(2.95D)) {
            Vec3 maces = this.between("right_mace", "left_mace");
            Vec3 ahead = this.ahead();
            Vec3 ground = this.below(maces);
            hit(maces, 1.8D, KingLight.KING);
            flash(maces, 2.4D, 1.0D, 6.0D);
            KingShapes.pushRings(maces, ahead, 3.6D, 2.3D, KingLight.KING, 4);
            KingShapes.crescent(maces, this.aside(), UP, 1.5D, 2.4D, 9.0D);
            KingShapes.crescent(maces, this.aside().reverse(), UP, 1.5D, 2.4D, 9.0D);
            wall(ground, 0.4D, 4.2D, 0.9D, 11.0D);
            cracks(this.below(maces.add(ahead.scale(0.5D))), 2.4D);
            smoke(maces, 10, Cloud.of(0.6D, 0.24D).spreads(0.18D));
            dust(ground, 1.2D);
            dust(this.under("left_toe"), 1.0D);
            this.burns(this.below(maces.add(ahead)), 1.8D, 12);
            RunicEffects.shake(maces, 1.1D);
        }
        if (this.during(3.0D, 3.6D)) {
            glint(this.between("right_mace", "left_mace").add(0.0D, 0.2D, 0.0D), 1, 1.1D, 0.02D);
        }
        this.gone(3.62D, "right_mace", "left_mace");
        this.conjured(3.94D, "blade");
    }

    private void storm(BossMove move) {
        this.vanishes(0.335D);
        this.takesShape(0.70D);
        this.vanishes(6.80D);
        this.takesShape(7.06D);
        if (this.during(0.8D, 6.6D) && some() < 0.7D) { // he hangs in his own smoke
            smoke(this.at("middle").add(0.0D, -0.9D, 0.0D), 1, Cloud.of(0.45D, 0.22D).rises(-0.010D));
        }
        for (int i = 0; i < move.getMarks().size(); i++) {
            BossMark mark = move.getMarks().get(i);
            double points = mark.shown() / 20.0D - 0.12D;
            double strikes = mark.blow() / 20.0D;
            String[] hands = i == 3 ? new String[]{"right_fist", "left_fist"} : new String[]{i % 2 == 1 ? "left_fist" : "right_fist"};
            this.kindles(points, strikes - 0.04D, KingLight.LIGHTNING, 0.2D, 0.65D, hands);
            if (this.during(points + 0.25D, strikes - 0.05D) && some() < 0.3D + 0.4D * this.part(points + 0.25D, strikes)) {
                for (String hand : hands) {
                    double angle = some() * Mth.TWO_PI;
                    KingShapes.arc(() -> this.at(hand), () -> this.at(hand).add(0.5D * Math.sin(angle), 2.2D, 0.4D * Math.cos(angle)), 2.0D, 0.028D, 0.8D, KingLight.LIGHTNING);
                }
            }
            if (this.now == mark.locked()) {
                this.gathersIn(mark);
            }
            if (this.now == mark.blow()) {
                this.lightningFalls(this.boss.getMark());
            }
        }
        this.conjured(7.52D, "blade");
    }

    /** The place is fixed: the ground turns red, lightning closes round it, and little sparks jump out of it. */
    private void gathersIn(BossMark mark) {
        Vec3 place = this.boss.getMark();
        double lasts = mark.blow() - mark.locked();
        Supplier<Boolean> alive = this.asLongAsItLasts();
        KingPool.warns(place, mark.radius(), lasts, KingPool.BLOOD, 0.55D, false, alive);
        KingShapes.light(lasts, 0.0D, (brush, age, part) -> {
            if (!alive.get()) {
                return;
            }
            brush.line(brush.circle(place, mark.radius() * (1.0D - 0.92D * part), 40, 0.08D), 0.06D, 0.4D + 0.6D * part, KingLight.LIGHTNING);
            for (int i = 0; i < 5; i++) {
                if (Shapes.chance(Math.floor(brush.canvas().now()), i) < 0.35D + 0.5D * part) {
                    Vec3 foot = brush.onGround(place.add(around(i / 5.0D * Mth.TWO_PI + age * 0.12D).scale(1.6D)), place.y, 0.05D);
                    brush.line(KingShapes.jagged(foot, foot.add(0.0D, 0.5D + 1.3D * part, 0.0D), Math.floor(brush.canvas().now()) + i, 0.10D), 0.022D, at -> 0.8D, KingLight.LIGHTNING, 0.3D);
                }
            }
        });
    }

    private void lightningFalls(Vec3 place) {
        KingShapes.bolt(place.add(1.2D, 13.0D, -1.0D), place, 6.0D, 0.12D);
        KingShapes.bolt(place.add(-0.8D, 12.0D, 0.6D), place, 4.0D, 0.06D);
        flash(place.add(0.0D, 0.4D, 0.0D), 1.5D, 1.0D, 5.0D, KingLight.LIGHTNING);
        wall(place, 0.3D, 2.5D, 0.9D, 8.0D, KingLight.LIGHTNING, 1.0D, 0.0D);
        KingShapes.shines(place, 4.6D, 1.0D, 10.0D, KingLight.LIGHTNING);
        GroundCracks.open(place, 1.5D, 6, KingLight.LIGHTNING.bright());
        KingShapes.burst(place.add(0.0D, 0.3D, 0.0D), 1.6D, 12, KingLight.LIGHTNING, new Vec3(0.0D, 0.8D, 0.0D), 9.0D);
        Shapes.rubble(place, 4, 0.22D, 0.30D, 0.13D);
        dust(place, 1.0D);
        this.burns(place, 1.4D, 8);
        RunicEffects.shake(place, 1.0D);
        RunicEffects.sound(place, SoundEvents.TRIDENT_THUNDER, 1.6D, 1.1D);
    }

    private void fireOrbs() {
        this.gone(0.02D, "blade", "hilt");
        if (this.isNow(0.18D)) {
            this.ballGrows();
        }
        if (this.during(0.18D, 0.60D)) {
            KingShapes.drawIn(this.betweenHands(), KingLight.FIRE, 2, 1.2D);
        }
        if (this.isNow(0.66D)) { // and he tears it in two
            Vec3 middle = this.betweenHands();
            flash(middle, 1.5D, 1.0D, 5.0D, KingLight.FIRE);
            KingShapes.pushRings(middle, this.ahead(), 0.4D, 1.3D, KingLight.FIRE, 2);
            KingShapes.burst(middle, 1.3D, 14, KingLight.FIRE, new Vec3(0.0D, 0.2D, 0.0D), 7.0D);
            this.hovers("right_fist", ticks(THROWS - 0.66D));
            this.hovers("left_fist", ticks(THROWS_AGAIN - 0.66D));
        }
        if (this.during(0.72D, THROWS)) {
            HrolfFireView.embers(this.at("right_fist").add(0.0D, 0.5D, 0.0D), 1);
        }
        if (this.during(0.72D, THROWS_AGAIN)) {
            HrolfFireView.embers(this.at("left_fist").add(0.0D, 0.5D, 0.0D), 1);
        }
        if (this.isNow(THROWS) || this.isNow(THROWS_AGAIN)) {
            Vec3 fist = this.at(this.isNow(THROWS) ? "right_fist" : "left_fist").add(0.0D, 0.5D, 0.0D);
            KingShapes.pushRings(fist, this.ahead(), 0.7D, 0.8D, KingLight.FIRE, 2);
        }
        this.conjured(3.62D, "blade");
    }

    /** A ball of fire grows between his hands, and light is drawn into it. */
    private void ballGrows() {
        Supplier<Boolean> alive = this.asLongAsItLasts();
        KingShapes.light(ticks(0.48D), 0.0D, (brush, age, part) -> {
            if (!alive.get()) {
                return;
            }
            Vec3 middle = this.betweenHands();
            brush.ball(middle, Mth.lerp(Curves.smooth(part * 1.2D), 0.10D, 0.44D), 1.0D, KingLight.FIRE);
            brush.field(this.below(middle), 3.4D, 0.5D * part, KingLight.FIRE);
            for (int i = 0; i < 3; i++) {
                Vec3[] way = new Vec3[8];
                for (int j = 0; j < way.length; j++) {
                    double angle = age * 0.5D + i * 2.1D - j * 0.28D;
                    double radius = 0.95D * (1.0D - part * 0.55D) + 0.03D * j;
                    way[j] = middle.add(brush.canvas().view.left.scale(Math.cos(angle) * radius)).add(brush.canvas().view.up.scale(Math.sin(angle) * radius));
                }
                brush.line(way, 0.035D, at -> 0.8D * (1.0D - at), KingLight.FIRE, 0.2D);
            }
        });
    }

    private Vec3 betweenHands() {
        return this.between("right_fist", "left_fist").add(this.ahead().scale(0.28D));
    }

    /** One of the two hangs over his fist until he throws it. */
    private void hovers(String fist, double lasts) {
        Supplier<Boolean> alive = this.asLongAsItLasts();
        KingShapes.light(lasts, 0.0D, (brush, age, part) -> {
            if (alive.get()) {
                Vec3 place = this.betweenHands().lerp(this.at(fist).add(0.0D, 0.5D, 0.0D), Curves.smooth(age / 3.0D));
                HrolfFireView.draw(brush, place, Mth.lerp(Curves.smooth(age / 5.0D), 0.24D, 0.40D));
                brush.field(this.below(place), 3.6D, 0.5D, KingLight.FIRE);
            }
        });
    }

    private void bifrost() {
        this.vanishes(0.335D);
        this.takesShape(0.70D);
        this.kindles(0.95D, 2.62D, KingLight.BIFROST, 0.22D, 0.75D, "right_fist", "left_fist");
        Supplier<Boolean> alive = this.asLongAsItLasts();
        Supplier<Vec3> right = () -> this.at("right_fist");
        Supplier<Vec3> left = () -> this.at("left_fist");
        if (this.isNow(1.05D)) {
            BifrostBurst.halo(() -> this.at("chest").add(0.0D, -0.25D, 0.0D), ticks(1.95D), 1.75D, alive);
        }
        if (this.warnsOnce(1.2D, 3.0D)) {
            KingPool.warns(this.ground(), HrolfMoves.BIFROST_RADIUS, ticks(3.0D) - this.now, KingPool.DUSK, 0.42D, true, alive);
        }
        if (this.isNow(1.2D)) {
            BifrostBurst.drawn(this.ground(), right, left, ticks(1.8D), alive);
        }
        if (this.isNow(1.45D)) {
            BifrostBurst.betweenHands(right, left, 31.5D, alive);
        }
        if (this.during(1.1D, 2.95D)) {
            double part = this.part(1.1D, 2.95D);
            if (some() < 0.10D + 0.15D * part) {
                BifrostBurst.flecks((some() < 0.5D ? right : left).get(), 3, 0.8D, 18.0D);
            }
            if (some() < 0.3D + 0.5D * part) {
                KingShapes.drawIn(this.at("spine"), some() < 0.75D ? KingLight.BIFROST : KingLight.CYAN, 2, 2.4D);
            }
        }
        if (this.isNow(2.45D)) {
            this.rays("chest", 0.55D, 2.6D, 9, KingLight.BIFROST);
        }
        if (this.isNow(2.62D)) {
            KingShapes.light(7.4D, 0.0D, (brush, age, part) -> {
                if (alive.get()) {
                    brush.haze(this.at("spine"), 0.9D + 0.8D * part, 0.85D, KingLight.BIFROST);
                }
            });
        }
        if (this.isNow(3.0D)) {
            Vec3 heart = this.at("chest");
            Vec3 ground = this.ground();
            BifrostBurst.breaksOut(heart, ground);
            dust(ground, 1.8D);
            RunicEffects.shake(ground, 1.5D);
        }
        if (this.isNow(3.65D)) { // he comes down
            KingShapes.thud(this.ground(), 0.8D);
            cracks(this.ground(), 1.5D);
        }
        this.conjured(4.46D, "blade");
    }

    private void stagger() {
        if (this.isNow(0.0D)) {
            hit(this.at("chest"), 1.1D, KingLight.YELLOW);
            smoke(this.at("spine"), 14, Cloud.of(0.7D, 0.22D).spreads(0.14D));
        }
        if (this.isNow(0.28D)) {
            dust(this.under("right_toe"), 0.6D);
        }
        if (this.isNow(0.52D)) {
            dust(this.under("left_toe"), 0.6D);
        }
        if (this.isNow(0.95D)) { // Skofnung goes into the ground, and he down behind it
            Vec3 tip = this.under("tip");
            Shapes.rubble(tip, 8, 0.16D, 0.2D, 0.12D);
            dust(tip, 0.8D);
            KingShapes.ring(tip, 0.2D, 1.5D, 8.0D, KingLight.KING, 0.07D, 0.7D);
            RunicEffects.shake(tip, 0.4D);
        }
        if (this.isNow(1.0D)) {
            dust(this.under("right_knee"), 0.9D);
        }
    }

    private void wrath() {
        double opens = HrolfMoves.WRATH.getHit(0) / 20.0D;
        if (this.warnsOnce(0.30D, opens)) {
            KingPool.warns(this.ground(), HrolfMoves.WRATH_RADIUS, ticks(opens) - this.now, KingPool.WRATH, 0.40D, true, this.asLongAsItLasts());
            KingShapes.seal(this::ground, HrolfMoves.WRATH_RADIUS * 0.9D, ticks(opens) - this.now, 16.0D, 0.9D, this.asLongAsItLasts());
        }
        if (this.during(0.35D, 1.14D)) { // all the smoke about him is drawn into the shoulder
            Vec3 shoulder = this.at("shoulder");
            for (int i = 0; i < 5; i++) {
                Vec3 way = new Vec3(both(), 0.8D * some(), both()).normalize();
                KingPieces.drawn(shoulder.add(way.scale(1.6D + 1.6D * some())), shoulder, 0.34D, 0.75D, 9.0D);
            }
            if (some() < 0.6D) {
                KingShapes.drawIn(shoulder, KingLight.KING, 2, 1.8D);
            }
            if (this.now % 2 == 0) {
                double angle = some() * Mth.TWO_PI;
                Vec3 off = new Vec3(Math.sin(angle) * 2.6D, 0.5D + some(), Math.cos(angle) * 2.6D);
                soul(shoulder.add(off), off.scale(-1.0D / 12.0D), 12.0D, 0.9D, 0.0D);
            }
        }
        if (this.isNow(1.12D)) {
            flash(this.at("shoulder"), 1.2D, 0.9D, 6.0D);
        }
        if (this.isNow(opens)) {
            this.burstsOpen();
        }
        if (this.during(opens + 0.04D, opens + 0.5D)) {
            for (String tip : TIPS) {
                glint(this.at(tip), 1, 0.18D, 0.10D);
                if (some() < 0.5D) {
                    smoke(this.at(tip), 1, new Cloud(0.14D, 0.17D, 0.07D, 0.02D, 12.0D, 0.55D, 1.0D));
                }
            }
        }
        if (this.during(1.35D, 2.35D)) {
            glint(this.ground(), 2, 1.6D, 0.10D);
            Shapes.stones(this.ground().add(2.0D * both(), 0.0D, 2.0D * both()), 2, 0.09D);
        }
    }

    private void burstsOpen() {
        Vec3 spine = this.at("spine");
        Vec3 ground = this.ground();
        flash(spine, 3.4D, 1.0D, 9.0D);
        flash(this.at("middle"), 2.2D, 1.0D, 5.0D);
        KingShapes.shout(this.at("mouth"), this.ahead().scale(0.8D).add(0.0D, 0.5D, 0.0D), 2.2D);
        wall(ground, 0.7D, 5.6D, 1.8D, 15.0D);
        KingShapes.antlers(ground, 1.9D, 15, 2.1D, 17.0D);
        cracks(ground, 3.4D);
        smoke(spine, 30, new Cloud(1.1D, 0.32D, 0.04D, 0.22D, 18.0D, 0.62D, 2.0D));
        for (int i = 0; i < 3; i++) {
            Shapes.windRing(spine.add(0.0D, -0.8D + 0.7D * i, 0.0D), UP, 0.6D, 4.6D, 11.0D, 2.0D * i, EMERALD);
        }
        dust(ground, 1.8D);
        RunicEffects.shake(ground, 1.6D);
        this.plates(spine.add(0.0D, 0.4D, 0.0D), 12, 0.27D, RED_SCALES);
        this.plates(spine.add(0.0D, 0.5D, 0.0D), 9, 0.22D, GOLD);
        this.plates(spine.add(0.0D, -0.2D, 0.0D), 7, 0.20D, SILVER);
    }

    /** His plates fly off him: red scales, gold, silver studs. */
    private void plates(Vec3 from, int count, double size, ResourceLocation block) {
        double ground = this.ground().y;
        for (int i = 0; i < Shapes.many(count); i++) {
            Vec3 way = around(some() * Mth.TWO_PI).scale(0.30D * (0.4D + some())).add(0.0D, 0.34D * (0.6D + 0.6D * some()), 0.0D);
            double large = size * (0.5D + 0.9D * some());
            double seed = some();
            double lands = (way.y + Math.sqrt(way.y * way.y + 0.11D * Math.max(0.0D, from.y - ground))) / 0.055D;
            RunicEffects.solid(lands + 14.0D, 0.0D, (canvas, age, part) -> {
                double flown = Math.min(age, lands);
                double height = Math.max(ground + large * 0.3D, from.y + way.y * flown - 0.0275D * flown * flown);
                Shapes.lump(canvas, new Vec3(from.x + way.x * flown, height, from.z + way.z * flown), large * Math.min(1.0D, (1.0D - part) * 6.0D), flown, seed, block);
            });
        }
    }

    private void intro() {
        if (this.isNow(0.0D)) {
            this.appears();
        }
        if (this.during(0.05D, 0.42D)) {
            for (int i = 0; i < 4; i++) {
                bit(this.ground().add(1.1D * both(), 0.1D, 1.1D * both()), new Vec3(0.0D, 0.26D + 0.2D * some(), 0.0D), 9.0D, 0.97D, 0.0D, 2.4D, 0.028D, KingLight.KING);
            }
        }
        if (this.during(0.4D, 1.8D) && some() < 0.6D) {
            smoke(this.at("spine"), 1, Cloud.of(0.8D, 0.22D).rises(0.03D));
        }
        if (this.isNow(1.78D)) {
            dust(this.under("right_toe"), 0.6D);
        }
        this.conjured(2.16D, "hilt", "blade", "tip");
        if (this.isNow(2.68D)) {
            hit(this.at("left_fist"), 0.4D, KingLight.KING);
        }
        if (this.isNow(3.26D)) {
            this.sweep("sword", 0.34D, 6.0D, 0.055D, false);
        }
        if (this.isNow(3.46D)) {
            KingShapes.crescent(this.at("blade"), this.ahead(), this.aside(), 1.8D, 1.4D, 8.0D);
        }
        if (this.isNow(4.04D)) {
            Vec3 ground = this.ground();
            KingShapes.shout(this.at("mouth"), this.ahead().add(0.0D, 0.15D, 0.0D), 1.5D);
            wall(ground, 0.6D, 7.0D, 0.6D, 16.0D, KingLight.KING, 0.8D, 0.0D);
            dust(ground, 1.2D);
            smoke(this.at("spine"), 12, Cloud.of(1.0D, 0.2D).spreads(0.12D));
        }
    }

    /** All at once he is there. */
    private void appears() {
        Vec3 ground = this.ground();
        Vec3 middle = ground.add(0.0D, 1.2D, 0.0D);
        flash(middle, 3.2D, 1.0D, 8.0D);
        wall(ground, 0.6D, 6.2D, 1.5D, 14.0D);
        KingShapes.jaggedRing(ground, 0.6D, 4.2D, 22.0D);
        dust(ground, 2.0D);
        cracks(ground, 3.2D);
        smoke(middle, 40, new Cloud(1.3D, 0.40D, 0.045D, 0.10D, 20.0D, 0.62D, 3.0D));
        RunicEffects.shake(ground, 1.7D);
        for (int i = 0; i < 6; i++) {
            Vec3 out = around(i / 6.0D * Mth.TWO_PI + 0.4D);
            soul(ground.add(out.scale(0.5D)).add(0.0D, 1.0D, 0.0D), out.scale(0.13D).add(0.0D, 0.07D, 0.0D), 18.0D + 6.0D * some(), 1.0D, 0.0D);
        }
    }

    private void death() {
        if (this.isNow(0.0D)) {
            hit(this.at("chest"), 1.3D, KingLight.YELLOW);
            smoke(this.at("spine"), 16, Cloud.of(0.7D, 0.24D).spreads(0.16D));
        }
        if (this.isNow(1.0D)) { // on both knees, beside his sword
            dust(this.under("right_knee"), 1.1D);
            dust(this.under("left_knee"), 1.1D);
            Vec3 sword = this.under("blade");
            Shapes.rubble(sword, 9, 0.16D, 0.2D, 0.12D);
            dust(sword, 0.8D);
            KingShapes.ring(sword, 0.2D, 1.5D, 8.0D, KingLight.KING, 0.07D, 0.7D);
            RunicEffects.shake(sword, 0.8D);
        }
        if (this.during(2.3D, 3.0D)) { // his fire goes out: smoke, and the last sparks
            for (int i = 0; i < 2; i++) {
                Vec3 tip = this.at(TIPS.get((int) (some() * TIPS.size())));
                smoke(tip, 1, new Cloud(0.16D, 0.17D, 0.05D, 0.02D, 20.0D, 0.6D, 2.0D));
                if (some() < 0.6D * (1.0D - this.part(2.3D, 3.0D))) {
                    glint(tip, 1, 0.15D, 0.07D);
                }
            }
        }
        if (this.isNow(3.30D)) {
            this.strikesTheGround();
        }
        double lasts = DISSOLVES_UNTIL - DISSOLVES_FROM;
        for (Part part : DISSOLVES) {
            if (this.during(DISSOLVES_FROM + lasts * part.from, DISSOLVES_FROM + lasts * part.to)) {
                Vec3 place = this.at(part.places[(int) (some() * part.places.length)]).add(0.25D * both(), 0.05D, 0.25D * both());
                smoke(place, 1, new Cloud(0.22D, 0.20D, 0.055D, 0.02D, 22.0D, 0.6D, 2.0D));
                glint(place, 2, 0.28D, 0.07D);
                if (some() < 0.5D) {
                    bit(place, new Vec3(0.03D * both(), 0.05D + 0.05D * some(), 0.03D * both()), 16.0D, 0.96D, -0.002D, 0.7D, 0.034D, KingLight.KING);
                }
            }
        }
        double[] when = {0.18D, 0.35D, 0.5D, 0.68D, 0.86D};
        String[] where = {"right_fist", "left_antler", "left_knee", "spine", "chest"};
        for (int i = 0; i < when.length; i++) {
            if (this.isNow(DISSOLVES_FROM + lasts * when[i])) {
                soul(this.at(where[i]).add(0.0D, 0.1D, 0.0D), new Vec3(0.03D * both(), 0.075D, 0.03D * both()), 26.0D, 1.0D, 0.0D);
            }
        }
        if (this.isNow(DISSOLVES_UNTIL - 0.05D)) {
            Vec3 last = this.under("chest").add(0.0D, 0.4D, 0.0D);
            smoke(last, 8, Cloud.of(0.35D, 0.24D).rises(0.07D).lasts(24.0D));
            glint(last, 12, 0.4D, 0.12D);
        }
    }

    /** A burnt, black king falls on his face. */
    private void strikesTheGround() {
        String[] parts = {"chest", "middle", "top", "right_fist", "left_knee"};
        double[] strong = {2.0D, 1.3D, 1.0D, 0.6D, 0.6D};
        for (int i = 0; i < parts.length; i++) {
            dust(this.under(parts[i]), 1.6D * strong[i]);
            Shapes.rubble(this.under(parts[i]), (int) Math.round(7.0D * strong[i]), 0.19D, 0.27D, 0.15D);
        }
        Vec3 chest = this.under("chest");
        GroundCracks.open(chest, 2.4D, 8, GroundCracks.NO_GLOW);
        smoke(chest.add(0.0D, 0.3D, 0.0D), 14, Cloud.of(1.1D, 0.26D).spreads(0.20D).rises(0.02D));
        RunicEffects.shake(chest, 1.7D);
    }

    /** Nobody is left to fight with: he goes back into his grave. */
    void leaves() {
        Vec3 ground = this.boss.position();
        for (int i = 0; i < 24; i++) {
            smoke(ground.add(0.35D * both(), 0.1D + 2.4D * some(), 0.35D * both()), 1, new Cloud(0.4D, 0.42D, 0.03D, 0.05D, 16.0D, 0.9D, 2.0D));
        }
        flash(ground.add(0.0D, 1.2D, 0.0D), 1.6D, 0.8D, 8.0D);
    }
}
