package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.deriys.divinerelics.miniboss.dreki.DrekiBody;
import com.deriys.divinerelics.miniboss.dreki.DrekiMoves;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import static com.deriys.divinerelics.entities.client.miniboss.dreki.StormLight.STORM;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** What one sees of the Dreki besides its body: dust where its weight comes down, lightning that crawls over it, and the ground it breaks out of. */
@OnlyIn(Dist.CLIENT)
class DrekiShow extends BossShow<Dreki> {
    /** Where the lightning sits: throat, neck, quills, tail. */
    private static final String[] CHARGED = {"throat_right", "throat_left", "neck_right", "neck_left", "quill", "quill_front", "quill_back", "chest_top", "tail", "tail_end", "fan"};
    private static final String[] BACK = {"head_top", "neck_top", "chest_top", "back", "hips_top", "tail_top"};
    private static final String[] FEET = {"left_foot", "right_foot", "right_hand", "left_hand"};
    /** Where flakes come off it while it dissolves. */
    private static final String[] DISSOLVES = {"head", "neck_top", "crest", "chest", "back", "left_chest", "left_hips", "hips_top", "tail_top", "tail_low", "right_hand", "left_foot"};
    private static final ResourceLocation SHRED = new ResourceLocation("block/deepslate");
    /** A foot that comes down past this height, in blocks, steps on the ground. */
    private static final double STEPS = 0.30D;
    /** Lightning in the water runs so far. */
    private static final double IN_WATER = 8.5D;

    /** Its jaws and its tail strike nobody farther away. */
    private static final double REACH = 7.0D;
    /** So many ticks ago somebody was hurt at most. */
    private static final int JUST_HURT = 3;

    private final double[] feet = new double[FEET.length];
    /** On whom there have been sparks already in this blow. */
    private final IntSet sparked = new IntOpenHashSet();
    @Nullable
    private TornEarth earth;
    @Nullable
    private Vec3 crest;
    /** For so many ticks it has not turned: it turns to its enemy when it appears, and its crest would draw a circle. */
    private int straight;

    DrekiShow(Dreki boss) {
        super(boss);
        this.watch("throat_right", "throat", 4.0D, 10.0D, -34.0D);
        this.watch("throat_left", "throat", -4.0D, 10.0D, -34.0D);
        this.watch("neck_right", "neck", 7.0D, 14.0D, -22.0D);
        this.watch("neck_left", "neck", -7.0D, 14.0D, -22.0D);
        this.watch("quill", "mane_neck", 0.0D, 40.0D, -14.0D);
        this.watch("quill_front", "mane_neck", 0.0D, 34.0D, -20.0D);
        this.watch("quill_back", "mane_back", 0.0D, 34.0D, -6.0D);
        this.watch("chest_top", "chest", 0.0D, 27.0D, -12.0D);
        this.watch("tail", "tail_3", 0.0D, 24.0D, 40.0D);
        this.watch("tail_end", "tail_6", 0.0D, 24.0D, 62.0D);
        this.watch("fan", "fan_top", 0.0D, 34.0D, 72.0D);
        this.watch("throat", "throat", 0.0D, 10.0D, -34.0D);
        this.watch("mouth", "mouth", 0.0D, 14.0D, -52.0D);
        this.watch("mouth_right", "mouth", 10.0D, 14.0D, -52.0D);
        this.watch("lips", "mouth", 0.0D, 14.0D, -60.0D);
        this.watch("tongue", "mouth", 0.0D, 14.0D, -40.0D);
        this.watch("head", "head", 0.0D, 14.0D, -54.0D);
        this.watch("jaw", "jaw", 0.0D, 11.0D, -50.0D);
        this.watch("chest", "chest", 0.0D, 10.0D, -14.0D);
        this.watch("tail_low", "tail_5", 0.0D, 19.0D, 48.0D);
        this.watch("left_chest", "chest", -14.0D, 20.0D, -13.0D);
        this.watch("left_hips", "hips", -12.0D, 20.0D, 10.0D);
        this.watch("left_head", "head", -5.0D, 17.0D, -45.0D);
        this.watch("head_top", "head", 0.0D, 20.0D, -46.0D);
        this.watch("neck_top", "neck", 0.0D, 26.0D, -22.0D);
        this.watch("back", "body", 0.0D, 25.0D, 0.0D);
        this.watch("hips_top", "hips", 0.0D, 27.0D, 12.0D);
        this.watch("tail_top", "tail_2", 0.0D, 24.0D, 30.0D);
        this.watch("crest", "mane_neck", 0.0D, 30.0D, -16.0D);
        this.watch("right_hand", "right_hand", 9.5D, 0.0D, -13.0D);
        this.watch("left_hand", "left_hand", -9.5D, 0.0D, -13.0D);
        this.watch("right_foot", "right_foot", 7.5D, 0.0D, 11.0D);
        this.watch("left_foot", "left_foot", -7.5D, 0.0D, 11.0D);
    }

    /** Whether something in these seconds of a movement happens in this tick. */
    private static boolean isAt(int tick, double seconds) {
        return tick == BossMove.ticks(seconds);
    }

    private static boolean isIn(int tick, double from, double to) {
        return tick >= BossMove.ticks(from) && tick < BossMove.ticks(to);
    }

    /** Where its mouth was drawn last. */
    Vec3 mouth() {
        return this.at("mouth");
    }

    /** The direction from there to the left corner of its jaws. */
    Vec3 leftOfMouth() {
        return this.at("mouth").subtract(this.at("mouth_right")).normalize();
    }

    // ---------------------------------------------------------------- the movements, with the moments of their animations

    @Override
    protected void show(BossMove move, int tick) {
        if (move == DrekiMoves.BITE) {
            this.bite(tick);
        } else if (move == DrekiMoves.SNAP) {
            this.snap(tick);
        } else if (move == DrekiMoves.TAIL) {
            this.tail(tick);
        } else if (move == DrekiMoves.GRAB) {
            this.grab(tick);
        } else if (move == DrekiMoves.DISCHARGE) {
            this.discharge(tick);
        } else if (move == DrekiMoves.SPIT) {
            this.spit(tick);
        } else if (move.getName().equals(BossMove.STAGGER)) {
            this.stagger(tick);
        } else if (move.getName().equals(BossMove.DEATH)) {
            this.death(tick);
        } else if (move.getName().equals(BossMove.INTRO)) {
            this.intro(tick);
        }
    }

    private void bite(int tick) {
        this.sparksOnVictims(tick, DrekiMoves.BITE);
        if (tick == DrekiMoves.BITE.getHit(0)) {
            this.dust("right_hand", 0.35D);
            this.dust("left_hand", 0.35D);
        } else if (isAt(tick, 0.75D)) {
            this.thud("jaw", 0.8D, 5);
        }
    }

    private void snap(int tick) {
        this.sparksOnVictims(tick, DrekiMoves.SNAP);
        if (tick == DrekiMoves.SNAP.getHit(0)) {
            this.dust("right_hand", 0.35D);
        } else if (isAt(tick, 0.70D)) {
            this.dust("left_hand", 0.25D);
        }
    }

    private void tail(int tick) {
        this.sparksOnVictims(tick, DrekiMoves.TAIL);
        if (isIn(tick, 0.28D, 0.86D)) {
            Vec3 place = this.onGround(this.boss.whereIs(DrekiBody.Place.TAIL_END, 0.0F));
            stones(place, 2, 0.05D);
            if (some() < 0.5D) {
                lumps(place, 1, 0.10D, 0.16D, 0.08D, 0.1D, earthAt(place));
            }
        }
    }

    private void grab(int tick) {
        if (isAt(tick, 0.785D)) {
            this.thud("right_foot", 0.9D, 5);
            this.thud("left_foot", 0.6D, 3);
        } else if (isAt(tick, 1.27D)) {
            this.thud("right_hand", 0.6D, 3);
        } else if (isAt(tick, 1.38D)) {
            this.thud("right_foot", 0.5D, 2);
        } else if (tick == DrekiMoves.GRAB.getHit(1)) {
            Vec3 place = this.below("mouth");
            cloud(place, 1.3D);
            lumps(place, 9, 0.2D, 0.30D, 0.15D, 0.3D, earthAt(place));
            windRing(place.add(0.0D, 0.08D, 0.0D), UP, 0.4D, 2.2D, 8.0D, 0.0D, AIR);
            RunicEffects.shake(place, 1.0D);
        } else if (isIn(tick, 2.12D, 2.50D) && some() < 0.4D) {
            stones(this.below("right_hand"), 1, 0.04D);
        } else if (isAt(tick, 2.67D)) {
            this.dust("right_hand", 0.4D);
        } else if (isAt(tick, 2.77D)) {
            this.dust("left_hand", 0.4D);
        }
        if ((tick == DrekiMoves.GRAB.getHit(0) + 1 || tick == DrekiMoves.GRAB.getHit(1)) && this.boss.isVehicle()) {
            strike(this.at("mouth"), tick == DrekiMoves.GRAB.getHit(1) ? 0.9D : 0.6D, Shapes.Tone.WIND);
        }
    }

    private void discharge(int tick) {
        if (isIn(tick, 0.08D, 0.58D)) {
            this.crackle(CHARGED.length, 1.1D);
        }
        if (isIn(tick, 0.12D, 0.50D)) {
            gather(this.at("throat"), StormLight.TONE, 2, 1.3D);
        }
        double radius = this.boss.isInWater() ? IN_WATER : 4.2D;
        Vec3 ground = this.boss.position().add(0.0D, this.boss.isInWater() ? this.boss.getFluidHeight(FluidTags.WATER) : 0.02D, 0.0D); // over water it runs on top of it
        if (tick == DrekiMoves.DISCHARGE.getHit(0)) {
            this.thud("chest", 1.2D, 8);
            StormLight.dome(this.at("chest"), ground, 4.2D, 7.0D, 7);
            StormLight.net(ground, radius, 26.0D, () -> 0.6D);
            lights(ground, radius * 1.2D, STORM, 26.0D, 0.2D);
        }
        for (int hit = 1; hit < 4; hit++) {
            if (tick == DrekiMoves.DISCHARGE.getHit(hit)) {
                double far = hit == 2 ? 3.9D : 3.2D;
                int count = hit == 3 ? 2 : 3;
                for (int i = 0; i < count; i++) {
                    Vec3 end = ground.add(around((i + 0.8D * some()) / count * Mth.TWO_PI).scale(far * (0.7D + 0.3D * some())));
                    StormLight.toGround(() -> this.at("throat"), end, 4.0D, 0.042D);
                }
                lights(ground, far, STORM, 4.0D, 0.4D);
            }
        }
        if (isIn(tick, 0.60D, 1.25D)) {
            this.crackle(CHARGED.length, 0.8D);
        }
    }

    private void spit(int tick) {
        if (isIn(tick, 0.12D, 0.44D)) {
            gather(this.at("throat"), StormLight.TONE, 2, 1.0D);
        }
        if (isIn(tick, 0.36D, 0.50D)) {
            flare(this.at("mouth"), 0.35D, STORM, 2.0D, 0.5D);
        }
        if (tick == DrekiMoves.SPIT.getHit(0)) {
            flare(this.boss.whereIs(DrekiBody.Place.LIPS, 0.0F), 0.7D, STORM, 3.0D, 0.7D);
        }
    }

    private void stagger(int tick) {
        if (tick == 0) {
            strike(this.at("head"), 0.9D, Shapes.Tone.WIND);
        } else if (isAt(tick, 0.50D)) {
            this.thud("chest", 1.0D, 6);
        } else if (isAt(tick, 0.60D)) {
            this.thud("jaw", 0.5D, 3);
        } else if (isAt(tick, 0.70D)) {
            this.thud("tail_low", 0.5D, 2);
        } else if (isIn(tick, 1.12D, 1.60D) && some() < 0.35D) {
            stones(this.below("right_hand"), 1, 0.03D);
        } else if (isAt(tick, 2.44D)) {
            this.dust("left_hand", 0.3D);
        } else if (isAt(tick, 2.58D)) {
            this.dust("right_hand", 0.3D);
        }
    }

    private void death(int tick) {
        if (isIn(tick, 0.05D, 1.05D)) {
            this.crackle(CHARGED.length, 0.8D);
        } else if (isIn(tick, 1.35D, 1.65D)) {
            this.crackle(8, 0.3D);
        }
        if (isAt(tick, 0.84D)) {
            this.thud("chest", 1.0D, 6);
        } else if (isAt(tick, 1.05D)) {
            this.thud("jaw", 0.5D, 3);
        } else if (isAt(tick, 1.87D)) {
            this.thud("left_chest", 1.2D, 6);
            this.thud("left_hips", 0.8D, 3);
        } else if (isAt(tick, 1.97D)) {
            this.thud("left_head", 0.4D, 2);
        } else if (isAt(tick, 2.02D)) {
            this.thud("tail_low", 0.4D, 1);
        }
        if (isIn(tick, 3.0D, 4.9D)) { // its body dissolves
            for (int i = 0; i < 3; i++) {
                this.flakes(DISSOLVES[random().nextInt(DISSOLVES.length)], 1, 0.45D, StormLight.TONE, SHRED);
            }
        }
    }

    private void intro(int tick) {
        Vec3 middle = this.boss.place(0.6D, 0.0D, 0.02D);
        if (tick == 0) {
            this.earth = new TornEarth(middle, tick);
            this.crest = null;
            this.straight = 0;
        }
        this.straight = Mth.abs(Mth.wrapDegrees(this.boss.yBodyRot - this.boss.yBodyRotO)) > 0.5F ? 0 : this.straight + 1;
        if (isIn(tick, 0.0D, 1.05D) && this.straight > 1) { // its crest cuts through the earth like a fin
            Vec3 place = this.below("crest");
            if (this.earth != null && this.crest != null) {
                this.earth.furrow(this.crest, place, tick);
            }
            this.crest = place;
            stones(place, 1, 0.05D);
            if (some() < 0.7D) {
                lumps(place, 1, 0.16D, 0.15D, 0.07D, 0.3D, earthAt(place));
            }
        } else if (isAt(tick, 1.05D)) {
            cloud(this.below("crest"), 0.5D);
        } else if (isAt(tick, 1.36D)) {
            lumps(middle, 6, 0.18D, 0.25D, 0.08D, 0.4D, earthAt(middle));
            this.earth = this.earth == null ? new TornEarth(middle, tick) : this.earth; // whoever came too late has not seen the furrow
            this.earth.breaksOpen(this.boss.place(0.35D, 0.0D, 0.02D), this.boss.forward(), tick);
        } else if (tick == Dreki.BREAKS_OUT) {
            lumps(middle, 6, 0.42D, 0.36D, 0.13D, 0.9D, earthAt(middle));
            lumps(middle, 12, 0.22D, 0.42D, 0.16D, 0.9D, earthAt(middle));
            cloud(middle, 2.0D);
            RunicEffects.shake(middle, 1.2D);
        } else if (isAt(tick, 1.80D)) {
            for (String hand : new String[]{"right_hand", "left_hand"}) {
                Vec3 place = this.below(hand);
                cloud(place, 0.9D);
                lumps(place, 4, 0.16D, 0.22D, 0.12D, 0.2D, earthAt(place));
            }
            RunicEffects.shake(middle, 1.0D);
        } else if (isAt(tick, 2.16D)) {
            this.thud("right_foot", 0.4D, 3);
        } else if (isAt(tick, 2.32D)) {
            this.thud("left_foot", 0.4D, 3);
        } else if (isAt(tick, 3.80D) || isAt(tick, 4.05D)) { // it roars
            Vec3 way = this.at("lips").subtract(this.at("tongue")).normalize();
            for (int i = 0; i < 3; i++) {
                windRing(this.at("mouth").add(way.scale(0.3D * i)), way, 0.15D, 1.2D, 9.0D, 2.0D * i, AIR);
            }
            RunicEffects.shake(middle, 0.4D);
        }
        if (isIn(tick, 1.45D, 1.85D) || isIn(tick, 2.55D, 3.15D)) {
            this.crumbs();
        }
    }

    // ---------------------------------------------------------------- whatever it does

    @Override
    protected void always() {
        if (!this.boss.isAlive()) {
            return;
        }
        if (this.boss.isCharged() && !this.boss.isDoing(BossMove.STAGGER)) {
            this.crackle(CHARGED.length, 0.5D);
        }
        boolean steps = this.boss.getMove() == null && !this.boss.isInWater();
        boolean runs = this.boss.isRunning() && steps;
        for (int i = 0; i < FEET.length; i++) {
            double height = this.isDrawn() ? this.at(FEET[i]).y - this.boss.getY() : 0.0D; // before that its feet seem to be in the middle of its body
            if (runs && this.feet[i] > STEPS && height <= STEPS) {
                this.dust(FEET[i], 0.18D);
            }
            if (steps && this.feet[i] > STEPS && height <= STEPS) {
                this.stepSounds(this.below(FEET[i]));
            }
            this.feet[i] = height;
        }
    }

    /**
     * Lightning crawls over its body.
     *
     * @param places from the throat to so many of them
     * @param bolts  how many begin in a tick
     */
    private void crackle(int places, double bolts) {
        for (double left = many(bolts * 10.0D) / 10.0D; left > 0.0D; left--) {
            String one = CHARGED[random().nextInt(places)];
            String other = CHARGED[random().nextInt(places)];
            if (some() < left && !one.equals(other)) {
                StormLight.jump(() -> this.at(one), () -> this.at(other), 0.026D, 3.0D);
            }
        }
    }

    /** Earth that falls off its back. */
    private void crumbs() {
        BlockState ground = this.boss.level.getBlockState(new BlockPos(this.boss.getX(), this.boss.getY() - 0.2D, this.boss.getZ()));
        if (ground.getRenderShape() != RenderShape.INVISIBLE) {
            for (int i = 0; i < many(4.0D); i++) {
                Vec3 place = this.at(BACK[random().nextInt(BACK.length)]).add(0.3D * both(), 0.05D, 0.3D * both());
                this.boss.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), place.x, place.y, place.z, 1.4D * both(), 1.0D + some(), both());
            }
        }
    }

    // ---------------------------------------------------------------- weight

    private Vec3 onGround(Vec3 place) {
        return new Vec3(place.x, this.boss.getY() + 0.02D, place.z);
    }

    /** Dust that rolls away. @param strong 1 for something heavy */
    private static void cloud(Vec3 ground, double strong) {
        stones(ground, (int) Math.round(11.0D * strong), 0.14D * Math.sqrt(strong));
        puffs(ground, (int) Math.round(9.0D * strong), 0.15D * Math.sqrt(strong));
    }

    private void dust(String place, double strong) {
        cloud(this.below(place), strong);
    }

    /** A heavy part comes down: dust and a few stones, no light. */
    private void thud(String place, double strong, int stones) {
        Vec3 ground = this.below(place);
        cloud(ground, strong);
        lumps(ground, stones, 0.14D, 0.20D, 0.10D, 0.2D, earthAt(ground));
        RunicEffects.shake(ground, 0.6D * strong);
    }

    /** Whoever has just been hurt while its jaws or its tail strike has been struck by them. */
    private void sparksOnVictims(int tick, BossMove move) {
        if (tick == 0) {
            this.sparked.clear();
        }
        if (tick < move.getHit(0)) {
            return;
        }
        for (LivingEntity target : this.boss.level.getEntitiesOfClass(LivingEntity.class, this.boss.getBoundingBox().inflate(REACH, 2.0D, REACH))) {
            if (target != this.boss && target.hurtTime > Math.max(0, target.hurtDuration - JUST_HURT) && this.sparked.add(target.getId())) {
                strike(target.position().add(0.0D, 0.6D * target.getBbHeight(), 0.0D), 0.8D, Shapes.Tone.WIND);
            }
        }
    }

    /** A blow on a body: short and bright. */
    private static void strike(Vec3 place, double strong, Shapes.Tone tone) {
        flare(place, 0.8D * strong, tone.color(1), 5.0D, 0.8D);
        flare(place, 0.35D * strong, PURE, 3.0D, 1.0D);
        sparkBall(place, 0.9D * strong, (int) Math.round(16.0D * strong), tone, new Vec3(0.0D, 0.4D, 0.0D), 8.0D);
        RunicEffects.shake(place, 0.4D * strong);
    }
}
