package com.deriys.divinerelics.entities.client.thor;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.render.WatchedPlaces;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.Lightning;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.entities.client.sound.HeldSound;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.thor.ThorDefeat;
import com.deriys.divinerelics.thor.ThorSounds;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoModel;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;

/**
 * What a client hears and sees of Thor's defeat besides himself: his voice, which goes with him wherever he does, the lightning that leaves him, his heavy steps, and how he shoots up into
 * the sky. All ticks are those of his movement, see {@link ThorDefeat}.
 */
@OnlyIn(Dist.CLIENT)
public final class DefeatShow {
    /** When more ticks than this were missed at once, what belongs to them is not made up for. */
    private static final int LONGEST_GAP = 5;
    /** Between two of them the lightning runs over him: a name, its bone and the place on the model. */
    private static final String[] BODY = {"rightArm", "leftArm", "rightHand", "leftHand", "leftKnee", "rightKnee", "rightShoulder", "leftShoulder", "rightHip", "leftHip", "rightShin"};
    private static final String[] BODY_AND_HAMMER = {"rightArm", "leftArm", "rightHand", "leftHand", "leftKnee", "rightKnee", "rightShoulder", "leftShoulder", "rightHip", "leftHip", "rightShin", "hammer", "handle"};
    private static final String[] HAMMER_ARM = {"hammer", "leftHand", "leftArm"};
    private static final String[] BACK = {"rightShoulder", "leftShoulder", "rightNeck", "leftNeck", "rightArm"};
    /** Farther apart than this no bolt runs from one to the other, in blocks. */
    private static final double FARTHEST = 2.4D;

    private final ThorEntity thor;
    private final ThorDefeat defeat;
    private final WatchedPlaces places = new WatchedPlaces();
    final DefeatPose.Footing footing = new DefeatPose.Footing();
    /** Up to which tick everything has been shown, and of which beginning. */
    private int shown = Integer.MIN_VALUE;
    @Nullable
    private ThorDefeat.Way shownWay;
    /** In which of his ticks he was drawn last. */
    private int drawnAt = Integer.MIN_VALUE;

    private DefeatShow(ThorEntity thor) {
        this.thor = thor;
        this.defeat = thor.defeat();
        this.places.watch("rightArm", "right_arm_up", 20.0D, 47.0D, 0.0D);
        this.places.watch("leftArm", "left_arm_up", -20.0D, 47.0D, 0.0D);
        this.places.watch("rightHand", "right_arm_down", 20.0D, 36.0D, 0.0D);
        this.places.watch("leftHand", "left_arm_down", -20.0D, 36.0D, 0.0D);
        this.places.watch("leftKnee", "up2", -11.0D, 20.0D, -6.0D);
        this.places.watch("rightKnee", "up3", 11.0D, 20.0D, -6.0D);
        this.places.watch("rightShoulder", "shoulders", 14.0D, 59.0D, 2.0D);
        this.places.watch("leftShoulder", "shoulders", -14.0D, 59.0D, 2.0D);
        this.places.watch("rightNeck", "up", 6.0D, 57.0D, 6.0D);
        this.places.watch("leftNeck", "up", -6.0D, 57.0D, 6.0D);
        this.places.watch("rightHip", "down", 14.0D, 30.0D, 2.0D);
        this.places.watch("leftHip", "down", -14.0D, 30.0D, 2.0D);
        this.places.watch("rightShin", "shin2", 7.0D, 9.0D, -4.0D);
        this.places.watch("hammer", "mjolnir", -16.5D, 37.5D, 0.0D);
        this.places.watch("handle", "mjolnir", -16.5D, 30.0D, 0.0D);
        this.places.watch("hammerFace", "mjolnir", -24.5D, 37.5D, 0.0D);
        this.places.watch("palm", "hand", -16.5D, 28.5D, 0.0D);
        this.places.watch("kneeOnTheGround", "shin", -6.5D, 13.0D, -3.0D);
        this.places.watch("leftFoot", "feet", -6.5D, 0.0D, -2.0D);
        this.places.watch("rightFoot", "feet2", 6.5D, 0.0D, -2.0D);
    }

    /** Every tick while he is beaten. @param show what this has returned for him the last time */
    public static Object tick(ThorEntity thor, @Nullable Object show) {
        DefeatShow ours = show instanceof DefeatShow known ? known : new DefeatShow(thor);
        ours.tick();
        return ours;
    }

    @Nullable
    static DefeatShow of(ThorEntity thor) {
        return thor.getDefeatShow() instanceof DefeatShow show ? show : null;
    }

    /** Called when he has been drawn, so his bones are in the pose of this moment. */
    public static void drawn(ThorEntity thor, GeoModel model, float scale, float partialTick) {
        DefeatShow show = of(thor);
        if (show != null) {
            PoseStack pose = new PoseStack();
            pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - show.defeat.stance().yaw(partialTick)));
            pose.scale(scale, scale, scale);
            show.drawnAt = thor.tickCount;
            show.places.drawn(model, pose, thor.tickCount + partialTick, thor.getPosition(partialTick).add(show.defeat.place(partialTick)));
        }
    }

    private void tick() {
        if (this.defeat.beginsToSpeak()) {
            this.speak();
        }
        ThorDefeat.Way way = this.defeat.wayAt(0.0F);
        if (way == ThorDefeat.Way.FALLING) {
            return;
        }
        int tick = (int) Math.floor(20.0D * this.defeat.seconds(0.0F) + 1.0E-6D);
        if (this.shownWay != way || tick - this.shown > LONGEST_GAP) {
            this.shownWay = way;
            this.shown = tick <= LONGEST_GAP ? -1 : tick - 1;
        }
        while (this.shown < Math.min(tick, ThorDefeat.GONE)) {
            this.show(way, ++this.shown);
        }
    }

    /** His voice comes from his mouth, also when he has walked away from where he was struck. */
    private void speak() {
        Minecraft.getInstance().getSoundManager().play(voice(DRSounds.THOR_DEATH_SOUND.get(), this.defeat::mouth, () -> !this.thor.isRemoved()));
    }

    static HeldSound voice(SoundEvent words, Supplier<Vec3> mouth, BooleanSupplier isThere) {
        return HeldSound.once(words, SoundSource.HOSTILE, isThere).at(mouth).loud(() -> ThorSounds.FAR_SOUND);
    }

    // ---------------------------------------------------------------- when

    private void show(ThorDefeat.Way way, int tick) {
        boolean isLanding = way == ThorDefeat.Way.LANDED;
        boolean hasMjolnir = this.thor.hasMjolnirInHands();
        if (isLanding && tick == 0) {
            Vec3 place = this.thor.position();
            thud(place, 1.15D, 0.9D);
            Shapes.windRing(place.add(0.0D, 0.1D, 0.0D), Shapes.UP, 0.5D, 2.6D, 10.0D, 0.0D, Shapes.AIR);
        } else if (isLanding && tick == 7 && !hasMjolnir) {
            thud(this.below("palm"), 0.45D, 0.2D);
        } else if (way == ThorDefeat.Way.STANDING && tick == 8) {
            thud(this.below("leftFoot"), 0.55D, 0.4D);
        } else if (way == ThorDefeat.Way.STANDING && tick == 18) {
            thud(this.below("rightFoot"), 0.6D, 0.4D);
        }
        if (tick == (isLanding ? 3 : 20) && way != ThorDefeat.Way.KNEELING) {
            this.fallOnKnee(hasMjolnir);
        }
        if (tick >= 22 && tick <= 46) {
            this.loseLightning((tick - 22) / 24.0D);
        }
        switch (tick) {
            case 21 -> this.runOver(hasMjolnir ? BODY_AND_HAMMER : BODY, 30.0D, part -> 1.9D * (1.0D - part) * (1.0D - 0.4D * part), 0.017D);
            case 53 -> thud(this.below("leftFoot"), 0.5D, 0.15D);
            case 70 -> this.catchMjolnir();
            case 112, 175 -> thud(this.below("leftFoot"), 0.35D, 0.08D);
            case 124, 188 -> thud(this.below("rightFoot"), 0.42D, 0.09D);
            case 228 -> {
                thud(this.below("leftFoot"), 0.5D, 0.11D);
                this.runOver(HAMMER_ARM, 10.0D, part -> 1.0D + 2.0D * part, 0.020D);
            }
            case 238 -> this.runOver(BODY, 16.0D, part -> 2.0D + 5.0D * part, 0.024D);
            case ThorDefeat.LEAVES -> this.leave();
            case ThorDefeat.GONE -> {
                Vec3 place = this.defeat.body(0.0F);
                this.thor.level.addParticle(DRParticles.THOR_FALL.get(), true, place.x, place.y, place.z, 0.0D, 0.0D, 0.0D); // the sky closes behind him
            }
            default -> {
            }
        }
        if (tick >= 231 && tick < ThorDefeat.LEAVES && Shapes.some() < 0.5D + 0.5D * (tick - 231) / 10.0D) {
            this.strikeTheGround();
        }
    }

    // ---------------------------------------------------------------- what

    /** Where a place on him is, or his middle if he is not in view. */
    private Vec3 at(String name) {
        Vec3 place = this.drawnAt < this.thor.tickCount - 2 ? null : this.places.at(name);
        return place == null ? this.defeat.body(0.0F) : place;
    }

    private Vec3 below(String name) {
        Vec3 place = this.at(name);
        return new Vec3(place.x, this.thor.getY() + this.defeat.stance().shift(1.0F).y + 0.02D, place.z);
    }

    /** Dust and earth where something heavy meets the ground. */
    private static void thud(Vec3 place, double power, double shake) {
        if (!RunicEffects.isNear(place)) {
            return;
        }
        double root = Math.sqrt(power);
        Shapes.puffs(place, (int) Math.round(10.0D * power), 0.16D * root);
        Shapes.stones(place, (int) Math.round(13.0D * power), 0.15D * root);
        if (power > 0.55D) {
            Shapes.lumps(place, (int) Math.round(3.5D * power), 0.17D + 0.05D * power, 0.26D * root, 0.12D, 0.1D, Shapes.earthAt(place));
        }
        RunicEffects.shake(place, shake);
    }

    private void fallOnKnee(boolean hasMjolnir) {
        thud(this.below("kneeOnTheGround"), 0.8D, 0.5D);
        if (hasMjolnir) { // he holds himself up on it
            Vec3 place = this.below("hammerFace");
            thud(place, 0.5D, 0.15D);
            Lightning.arcs(place, 3, 0.9D, 6.0D, 0.022D);
            Shapes.flare(this.at("hammerFace"), 0.8D, Lightning.VOLT, 4.0D, 0.5D);
        } else if (this.shownWay != ThorDefeat.Way.LANDED) {
            thud(this.below("palm"), 0.45D, 0.2D);
        }
    }

    /** Bolts run over him from one place to another. @param many how many at a time, by how much of it is over */
    private void runOver(String[] spots, double lasts, DoubleUnaryOperator many, double width) {
        long seed = Shapes.random().nextLong();
        RunicEffects.light(lasts, 0.0D, (canvas, age, part) -> {
            double count = many.applyAsDouble(part);
            for (int i = 0; i < Math.ceil(count); i++) {
                long shape = Lightning.shape(canvas, seed) + i * 131L;
                if (Lightning.chance(shape + 5) < 0.3D || i + 1 > count && Lightning.chance(shape + 6) > count - i) {
                    continue;
                }
                Vec3 from = this.places.at(spots[(int) (Lightning.chance(shape + 1) * spots.length)]);
                Vec3 to = this.places.at(spots[(int) (Lightning.chance(shape + 2) * spots.length)]);
                if (from != null && to != null && from != to && from.distanceTo(to) < FARTHEST) {
                    Lightning.bolt(canvas, before(canvas, from), before(canvas, to), shape, width, 0.6D + 0.4D * Lightning.chance(shape + 7));
                }
            }
        });
    }

    /** A little nearer to the eye, or it would be inside of him. */
    private static Vec3 before(Canvas canvas, Vec3 place) {
        return place.add(canvas.view.eye.subtract(place).normalize().scale(0.2D));
    }

    /** The lightning goes out of him: it rises from his back and dies. */
    private void loseLightning(double part) {
        if (Shapes.some() > 0.34D * (1.0D - part)) {
            return;
        }
        String spot = BACK[Shapes.random().nextInt(BACK.length)];
        long seed = Shapes.random().nextLong();
        Vec3 up = new Vec3(0.4D * Shapes.both(), 0.6D + 0.9D * Shapes.some(), 0.4D * Shapes.both());
        RunicEffects.light(3.0D + 2.0D * Shapes.some(), 0.0D, (canvas, age, over) -> {
            Vec3 place = this.places.at(spot);
            if (place != null) {
                double risen = Curves.smooth((age + 1.0D) / 2.0D);
                Lightning.bolt(canvas, place.add(up.scale(0.8D * risen * over)), place.add(up.scale(risen)), Lightning.shape(canvas, seed), 0.018D, 1.0D - 0.7D * over);
            }
        });
        for (int i = 0; i < Shapes.many(2.0D); i++) {
            RunicEffects.dash(this.at(spot).add(0.15D * Shapes.both(), 0.05D, 0.15D * Shapes.both()), new Vec3(0.02D * Shapes.both(), 0.09D + 0.1D * Shapes.some(), 0.02D * Shapes.both()),
                    i == 0 ? Lightning.CORE : Lightning.VOLT, 9.0D + 8.0D * Shapes.some(), 0.0D, 0.96D, -0.003D, 0.8D, 0.012D + 0.01D * Shapes.some());
        }
    }

    /** Mjölnir is in his hand again. If it always was, there is nothing to see. */
    private void catchMjolnir() {
        if (this.defeat.isWithoutMjolnir()) {
            Vec3 place = this.at("palm").add(0.0D, 0.35D, 0.0D);
            Shapes.flare(place, 0.8D, Lightning.VOLT, 4.0D, 0.45D);
            Shapes.sparkBall(place, 0.8D, 12, Shapes.Tone.LIGHTNING, new Vec3(0.0D, 0.1D, 0.0D), 7.0D);
            RunicEffects.shake(place, 0.3D);
        }
    }

    /** While he crouches and gathers his strength, bolts jump from the hammer into the ground. */
    private void strikeTheGround() {
        Vec3 hammer = this.at("hammer");
        Vec3 ground = this.below("hammer").add(0.9D * Shapes.both(), 0.02D, 0.9D * Shapes.both());
        if (hammer.y - ground.y < 1.7D) {
            long seed = Shapes.random().nextLong();
            RunicEffects.light(2.5D, 0.0D, (canvas, age, part) -> Lightning.bolt(canvas, this.at("hammer"), ground, Lightning.shape(canvas, seed), 0.022D, 1.0D - 0.6D * part));
        }
    }

    /** He shoots up into the sky as he came: the ground bursts, a pillar of lightning stands behind him, and blue haze stays where he was. */
    private void leave() {
        Vec3 ground = this.below("leftFoot").lerp(this.below("rightFoot"), 0.5D);
        this.sound(ground, RelicSound.THOR_LEAVES.get(), ThorSounds.FAR_SOUND);
        this.sound(ground, SoundEvents.TRIDENT_RIPTIDE_3, 2.0F);
        if (!RunicEffects.isNear(ground)) {
            return;
        }
        Lightning.quake(ground, 0.7D, false);
        Lightning.scar(ground, 1.9D, 90.0D);
        RunicEffects.shake(ground, 1.7D);
        Shapes.windRing(ground.add(0.0D, 0.1D, 0.0D), Shapes.UP, 0.6D, 5.4D, 11.0D, 0.0D, Shapes.AIR);
        Shapes.lumps(ground, 7, 0.28D, 0.46D, 0.17D, 0.2D, Shapes.earthAt(ground));
        Shapes.stones(ground, 22, 0.26D);
        long seed = Shapes.random().nextLong();
        RunicEffects.light(9.0D, 0.0D, (canvas, age, part) -> {
            Vec3 top = this.defeat.body(canvas.partialTick).subtract(0.0D, 0.6D, 0.0D);
            for (int i = 0; i < 3; i++) {
                long shape = Lightning.shape(canvas, seed) + i * 131L;
                double strong = Math.pow(1.0D - part, 0.7D) * (age > 3.0D && Lightning.chance(shape + 4) < 0.25D ? 0.35D : 1.0D);
                Lightning.bolt(canvas, ground.add(0.9D * (Lightning.chance(seed + i) - 0.5D), 0.05D, 0.9D * (Lightning.chance(seed + i + 3) - 0.5D)),
                        top.add(0.6D * (Lightning.chance(seed + i + 6) - 0.5D), 0.6D, 0.6D * (Lightning.chance(seed + i + 9) - 0.5D)), shape, i == 0 ? 0.09D : 0.045D, strong);
            }
        });
        for (int i = 0; i < Shapes.many(60.0D); i++) {
            RunicEffects.dash(ground.add(1.5D * Shapes.both(), 0.3D + 3.4D * Shapes.some(), 1.5D * Shapes.both()), new Vec3(0.03D * Shapes.both(), 0.05D * Shapes.some(), 0.03D * Shapes.both()),
                    i % 3 == 0 ? Lightning.CORE : Lightning.VOLT, 18.0D + 26.0D * Shapes.some(), 2.0D + 6.0D * Shapes.some(), 0.97D, 0.0022D, 0.5D, 0.012D + 0.014D * Shapes.some());
        }
        RunicEffects.light(26.0D, 0.0D, (canvas, age, part) -> canvas.glow(ground.add(0.0D, 1.5D, 0.0D), 2.6D + 1.4D * part, 0x4C94F2, 0.42D * Math.pow(1.0D - part, 1.6D)));
    }

    private void sound(Vec3 place, SoundEvent sound, float volume) {
        this.thor.level.playLocalSound(place.x, place.y, place.z, sound, SoundSource.HOSTILE, volume, 1.0F, false);
    }

    // ---------------------------------------------------------------- how bright

    /** How wildly it crackles around Mjölnir: when he has caught it, and when he gathers his strength for the leap. From 0 to about 1.2. */
    public static double crackles(ThorDefeat defeat, float partialTick) {
        if (defeat.wayAt(partialTick) == ThorDefeat.Way.FALLING) {
            return 0.0D;
        }
        double seconds = defeat.seconds(partialTick);
        if (defeat.isWithoutMjolnir() && seconds >= 3.48D && seconds < 3.93D) {
            return 0.45D * (1.0D - (seconds - 3.48D) / 0.45D);
        }
        double gathers = (seconds - 11.28D) / 1.57D;
        return gathers > 0.0D && gathers < 1.0D ? 0.3D + 0.9D * gathers : 0.0D;
    }

    /** How brightly the runes of Mjölnir glow: they flicker when he is struck, burn low while he talks, and light up again before he leaves. */
    public static double runes(ThorEntity thor) {
        ThorDefeat defeat = thor.defeat();
        float partialTick = Minecraft.getInstance().getPartialTick();
        double seconds = defeat.seconds(partialTick);
        if (!defeat.isOn() || defeat.wayAt(partialTick) == ThorDefeat.Way.FALLING || seconds < 0.0D) {
            return 1.0D;
        }
        double low = 0.32D + 0.06D * Math.sin(2.3D * seconds);
        if (defeat.isWithoutMjolnir() && seconds < 3.83D) {
            return Math.min(1.0D, 1.0D + (low - 1.0D) * Curves.smooth((seconds - 3.48D) / 0.35D));
        }
        if (seconds < 1.1D) {
            return 1.0D - 0.35D * Lightning.chance((long) (seconds * 20.0D));
        }
        if (seconds < 2.5D) {
            double flickers = 0.45D + 0.55D * Lightning.chance((long) (seconds * 13.0D));
            return flickers + (low - flickers) * Curves.smooth((seconds - 1.1D) / 1.4D);
        }
        return low + (1.0D - low) * Curves.smooth((seconds - 10.95D) / 0.5D);
    }
}
