package com.deriys.divinerelics.entities.client.sound;

import com.deriys.divinerelics.boss.hrolf.HrolfFire;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.dreki.DrekiSpark;
import com.deriys.divinerelics.miniboss.frostancient.IceMissile;
import com.deriys.divinerelics.miniboss.hateful.HatefulFire;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** What one hears of what the bosses throw or send off, for as long as it flies, runs, or lies there. Where it lands is up to the server. */
@OnlyIn(Dist.CLIENT)
public final class ShotSounds {
    private static final Map<Entity, ShotSounds> SOUNDS = new WeakHashMap<>();
    /** Tongues of fire that run side by side this close to each other sound like one. */
    private static final double SIDE_BY_SIDE = 8.0D;

    private final LoopTrack loops = new LoopTrack();
    private final FlyPast past = new FlyPast();
    private Vec3 burns = Vec3.ZERO;

    private ShotSounds() {
    }

    private static ShotSounds of(Entity shot) {
        return SOUNDS.computeIfAbsent(shot, key -> new ShotSounds());
    }

    /** Whatever is gone, or in another world than this one, is forgotten. Its loop knows it, so it would stay in the memory otherwise. */
    static void forget(@Nullable Level level) {
        SOUNDS.keySet().removeIf(shot -> shot.isRemoved() || shot.level != level);
    }

    private static Vec3 ear() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    private void loop(Entity shot, String boss, @Nullable String event, Supplier<Vec3> place) {
        SoundEvent loop = event == null ? null : BossSounds.of(boss, event);
        this.loops.play(loop, sound -> HeldSound.loop(sound, SoundSource.HOSTILE, () -> !shot.isRemoved()).at(place));
    }

    public static void tick(IceMissile missile) {
        of(missile).loop(missile, "frost_ancient", missile.hasBurst() ? null : "missile_loop", missile::position);
    }

    public static void tick(DrekiSpark spark) {
        ShotSounds sounds = of(spark);
        sounds.loop(spark, "dreki", !spark.hasBurst() ? "spark_loop" : spark.getNet() > 0.0F ? "net_loop" : null, spark::position);
        if (!spark.hasBurst() && sounds.past.isNow(spark.position(), spark.getDeltaMovement(), ear())) {
            Recordings.playAlong(BossSounds.of("dreki", "spark_pass"), SoundSource.HOSTILE, spark::position);
        }
    }

    public static void tick(HrolfFire fire) {
        ShotSounds sounds = of(fire);
        sounds.loop(fire, "hrolf", fire.hasBurst() ? null : "fire_loop", fire::position);
        if (!fire.hasBurst() && sounds.past.isNow(fire.position(), fire.getDeltaMovement(), ear())) {
            Recordings.playAlong(BossSounds.of("hrolf", "fire_pass"), SoundSource.HOSTILE, fire::position);
        }
    }

    public static void tick(HatefulFire fire) {
        ShotSounds sounds = of(fire);
        if (fire.isRunning()) {
            sounds.loop(fire, "hateful", isBesideAnother(fire) ? null : "flames_loop", fire::front);
            if (sounds.past.isNow(fire.front(), fire.heading().scale(HatefulFire.SPEED), ear())) {
                Recordings.playAlong(BossSounds.of("hateful", "flames_pass"), SoundSource.HOSTILE, fire::front);
            }
            return;
        }
        Vec3 burns = fire.burningNear(ear());
        if (burns != null) {
            sounds.burns = burns;
        }
        sounds.loop(fire, "hateful", burns == null ? null : "burns_loop", () -> sounds.burns);
    }

    private static boolean isBesideAnother(HatefulFire fire) {
        return !fire.level.getEntitiesOfClass(HatefulFire.class, fire.getBoundingBox().inflate(SIDE_BY_SIDE), other -> other.getId() < fire.getId() && other.isRunning() && other.getAge() == fire.getAge()).isEmpty();
    }
}
