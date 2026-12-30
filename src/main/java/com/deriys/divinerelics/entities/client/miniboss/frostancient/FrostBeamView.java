package com.deriys.divinerelics.entities.client.miniboss.frostancient;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.frostancient.FrostBeam;
import com.deriys.divinerelics.miniboss.frostancient.IcyGround;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import static com.deriys.divinerelics.entities.client.miniboss.frostancient.FrostEffects.*;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** What one sees of the beam out of the Frost Ancient's core. */
@OnlyIn(Dist.CLIENT)
final class FrostBeamView {
    /** The wide band of frost around it. */
    private static final double WIDTH = 0.46D;

    private final FrostAncient boss;
    /** When the movement began whose beam is being drawn. */
    private int drawn = -1;

    FrostBeamView(FrostAncient boss) {
        this.boss = boss;
    }

    /** As long as it is there. */
    void tick(int tick) {
        if (this.drawn != this.boss.getMoveStart()) { // also for somebody who only sees him now
            this.drawn = this.boss.getMoveStart();
            this.draw();
        }
        this.meets(tick);
    }

    /** Drawn after him because it comes out of his chest. It ends at once when something throws him out of it. */
    private void draw() {
        double seed = this.boss.getId() % 50;
        RunicEffects.light(FrostBeam.ENDS - FrostBeam.BEGINS + 3.0D, 0.0D, (canvas, age, part) -> {
            double tick = this.boss.getMoveTick(canvas.partialTick);
            if (this.boss.getMove() != FrostAncientMoves.BEAM || tick > FrostBeam.ENDS + 0.5D || this.boss.isRemoved()) {
                return;
            }
            // Not where his chest was drawn last: he may be outside the picture, and his beam in it.
            float yaw = Mth.rotLerp(canvas.partialTick, this.boss.yBodyRotO, this.boss.yBodyRot);
            Vec3 from = FrostBeam.from(this.boss.getPosition(canvas.partialTick), yaw, tick);
            Vec3 to = from.lerp(FrostBeam.end(this.boss.level, this.boss, from, FrostBeam.way(yaw, tick, this.boss.getBeamTilt())), Curves.smooth(age / 3.0D));
            Vec3 middle = from.lerp(to, 0.5D);
            // It must not fill the picture of whoever stands in it.
            double near = canvas.view.eye.distanceTo(nearest(from, to, canvas.view.eye));
            double power = Mth.lerp(Curves.smooth((near - 0.3D) / 0.9D), 0.35D, 1.0D);
            canvas.band(new Vec3[]{from, middle, to}, along -> WIDTH, along -> power, seed, FireColors.FROST, 14.0D);
            frostBeam(canvas, from, to, false);
            frostBeamLight(canvas, from, to, false);
        });
    }

    /** The point of a line that is closest to a place. */
    private static Vec3 nearest(Vec3 from, Vec3 to, Vec3 place) {
        Vec3 way = to.subtract(from);
        return from.add(way.scale(Mth.clamp(place.subtract(from).dot(way) / Math.max(1.0E-6D, way.lengthSqr()), 0.0D, 1.0D)));
    }

    /** What it does where it ends, and to whoever is in it. */
    private void meets(int tick) {
        Vec3 from = FrostBeam.from(this.boss.position(), this.boss.yBodyRot, tick);
        Vec3 way = FrostBeam.way(this.boss.yBodyRot, tick, this.boss.getBeamTilt());
        Vec3 to = FrostBeam.end(this.boss.level, this.boss, from, way);
        Vec3 ground = onGround(to);
        boolean low = to.y - ground.y < 0.4D;
        dash(to, new Vec3(both() * 0.16D, 0.12D + 0.14D * some(), both() * 0.16D), Tone.FROST.color(tick), 8.0D, 0.02D, 1.5D);
        if (tick % 2 == 0) {
            shard(to, new Vec3(both() * 0.14D, 0.14D + 0.14D * some(), both() * 0.14D));
            mist(to, new Vec3(both() * 0.1D, 0.03D, both() * 0.1D), 0.35D);
            if (low) {
                puffs(ground, 2, 0.13D);
            }
            AABB room = new AABB(from, to).inflate(1.0D);
            for (LivingEntity met : this.boss.level.getEntitiesOfClass(LivingEntity.class, room, met -> met != this.boss && met.getBoundingBox().inflate(0.2D).clip(from, to).isPresent())) {
                Vec3 place = met.getBoundingBox().inflate(0.2D).clip(from, to).orElse(to);
                sparkBall(place, 0.6D, 9, Tone.FROST, way.scale(-1.0D), 6.0D);
                shard(place, any(0.12D));
            }
        }
        if (FrostBeam.laysIceAt(tick)) {
            freezeGround(to, IcyGround.OF_BEAM);
        }
        if (tick % 5 == 0) {
            RunicEffects.sound(from, SoundEvents.POWDER_SNOW_PLACE, 1.4D, 1.3D);
            RunicEffects.sound(to, SoundEvents.GLASS_BREAK, 0.35D, 1.5D);
        }
    }
}
