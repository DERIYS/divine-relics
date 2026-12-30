package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.particle.FrostParticle;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.FrostGround;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.leviathan.IceGrip;
import com.deriys.divinerelics.leviathan.Stance;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.runic.IceSheet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/**
 * A creature that a charged axe has frozen solid (LA-16 to LA-19), as every player sees it. While the ice holds it, its own renderer rests: it is drawn in the pose in which the cold
 * has caught it, together with the axe in it, and the ice around both.
 */
@OnlyIn(Dist.CLIENT)
final class FrozenBody {
    /** Walking runs out after the hit; a stop in the middle of a step would look like a mistake. */
    private static final double WALKS_ON = 7.0D;
    /** The last cracks before the ice falls off by itself show for so long. */
    private static final double TIRED = 50.0D;
    /** The server says how the ice ends in the same moment in which the creature is gone. If it does not, for so many ticks, the ice just falls off. */
    private static final int WAITS = 3;
    private static final double GROUND_MELTS = 40.0D;

    private final ThrownLeviathanAxe axe;
    private final IceGrip grip;
    private final LivingEntity creature;
    private final double size;
    @Nullable
    private StillPose hitIn;
    /** How far it still walks, as the game counts it for the legs. */
    private float walksOn;
    /** The pose in which it stays. */
    @Nullable
    private CapturedBody still;
    @Nullable
    private IceAround ice;
    private Vec3 feet;
    private int light;
    private int hurt;
    private boolean landed;
    private boolean called;
    @Nullable
    private FrostGround ground;
    private int waits;
    /** How and when the ice went, or {@code null} while it holds. */
    @Nullable
    private IceGrip.End end;
    private double endedAt;
    @Nullable
    private Stance last;

    FrozenBody(ThrownLeviathanAxe axe, LivingEntity creature) {
        this.axe = axe;
        this.grip = axe.ice();
        this.creature = creature;
        this.size = IceGrip.size(creature);
        this.feet = creature.position();
        this.hurt = creature.hurtTime;
        this.landed = !this.grip.flew();
    }

    boolean isOf(ThrownLeviathanAxe axe) {
        return this.axe == axe;
    }

    /** Whether the creature is drawn here and not by its own renderer. */
    boolean hides(LivingEntity somebody) {
        return this.end == null && this.creature == somebody && this.grip.age(0.0F) >= 0.0D;
    }

    LivingEntity creature() {
        return this.creature;
    }

    // ---------------------------------------------------------------- every tick

    /** @return whether there is still something to see of it */
    boolean tick(ClientLevel level) {
        if (this.end != null) {
            return this.ice != null && this.ice.tickPieces(BladesFire.now() - this.endedAt, this.size);
        }
        double age = this.grip.age(1.0F);
        if (!this.creature.isRemoved()) {
            this.feet = this.creature.position(); // it is looked for there, also when it was out of sight before
        }
        if (this.grip.end() != null) {
            this.finish(this.grip.end(), level);
            return true;
        }
        if (this.creature.isRemoved() || this.axe.isRemoved()) {
            if (++this.waits > WAITS) {
                this.finish(IceGrip.End.MELTS, level);
            }
            return true;
        }
        if (age < 0.0D || this.ice == null) {
            return true;
        }
        IceCast cast = this.ice.cast(age);
        if (!this.landed && this.creature.isOnGround()) {
            this.landed = true;
            iceBurst(this.creature.position().add(0.0D, 0.1D, 0.0D), this.size, 6);
            this.freezeGround();
        }
        if (this.creature.hurtTime > this.hurt && age > 4.0D) {
            this.isStruck(age);
        }
        this.hurt = this.creature.hurtTime;
        if (!this.called && this.axe.isReturning()) {
            this.called = true;
            gather(this.stance(1.0F).at(this.grip.wound()), Tone.FROST, 8, 0.9D * this.size);
        }
        if (cast != null && !cast.faces.isEmpty()) {
            this.breathe(age, this.stance(1.0F));
        }
        return true;
    }

    /** Splinters where the cold runs over the skin, and later cold air that sinks from the ice. */
    private void breathe(double age, Stance stance) {
        if (age < this.ice.isWholeAt()) {
            for (int i = 0; i < 4; i++) {
                IceCast.Face face = this.ice.any();
                if (Math.abs(face.away()[0] - this.ice.cold(age)) < 0.22D) {
                    Vec3 flies = stance.way(face.round()[0]).scale(0.05D + 0.07D * some()).add(0.0D, 0.06D, 0.0D);
                    if (some() < 0.5D) {
                        shard(stance.at(face.corners()[0]), flies);
                    } else {
                        flake(stance.at(face.corners()[0]), flies);
                    }
                }
            }
            return;
        }
        if (some() < 0.33D * BladesFire.amount()) {
            IceCast.Face face = this.ice.any();
            Vec3 out = stance.way(face.round()[0]);
            cold(stance.at(face.corners()[0]).add(out.scale(0.05D)), out.scale(0.012D).add(0.0D, -0.030D, 0.0D), (1.7D + 0.9D * some()) * Math.min(1.0D, this.size + 0.2D));
            if (some() < 0.6D && this.landed) {
                Vec3 way = around(some() * Mth.TWO_PI);
                cold(this.feet.add(way.scale(this.creature.getBbWidth() * 0.7D)).add(0.0D, 0.1D, 0.0D), way.scale(0.02D + 0.025D * some()), (2.0D + 1.2D * some()) * Math.min(1.0D, this.size + 0.2D));
            }
            if (some() < 0.35D) {
                flake(stance.at(face.corners()[0]).add(out.scale(0.1D)), new Vec3(both() * 0.01D, 0.012D, both() * 0.01D));
            }
        }
        if (some() < 0.12D) {
            this.glint(this.ice.any());
        }
    }

    /** Cold air of a size as in the bursts of the axe. */
    static void cold(Vec3 place, Vec3 speed, double size) {
        FrostParticle.add(DRParticles.FROST_MIST.get(), place, speed, (float) size);
    }

    /** A point of light that runs over the ice. */
    private void glint(IceCast.Face face) {
        RunicEffects.light(5.0D + 4.0D * some(), 0.0D, (canvas, age, part) -> {
            if (this.end != null) {
                return;
            }
            double strong = Math.sin(Math.PI * part);
            Stance stance = this.stance(canvas.partialTick);
            Vec3 place = stance.at(face.corners()[0]).add(stance.way(face.round()[0]).scale(0.03D));
            for (Vec3 way : new Vec3[]{canvas.view.left, canvas.view.left.reverse(), canvas.view.up, canvas.view.up.reverse()}) {
                canvas.dart(place.add(way.scale(0.11D * strong)), place, 0.011D, PURE, strong);
            }
            canvas.glow(place, 0.07D * strong, PURE, 0.6D * strong);
        });
    }

    /** Somebody hits the creature: chips fly, and the ice stays cracked there. */
    private void isStruck(double age) {
        LivingEntity by = this.creature.level.getNearestPlayer(this.creature.getX(), this.creature.getY(), this.creature.getZ(), 6.0D, somebody -> somebody != this.axe.getOwner() || somebody.distanceTo(this.creature) < 4.0D);
        Stance stance = this.stance(1.0F);
        Vec3 from = by == null ? any(1.0D).add(0.0D, this.creature.getBbHeight() * 0.5D, 0.0D) : stance.inside(by.getEyePosition());
        IceCast.Face face = this.ice.strike(age, from);
        if (face == null) {
            return;
        }
        Vec3 place = stance.at(face.corners()[0]);
        Vec3 out = stance.way(face.round()[0]);
        sparkBall(place, 0.5D, 9, Tone.FROST, out.scale(0.6D), 6.0D);
        for (int i = 0; i < many(9.0D); i++) {
            shard(place, out.scale(0.05D + 0.15D * some()).add(both() * 0.08D, 0.02D + 0.14D * some(), both() * 0.08D));
        }
        cold(place, out.scale(0.03D), 2.0D);
    }

    // ---------------------------------------------------------------- the hit and the end

    /** The pose is caught in the first picture after the hit: only then everybody knows how it is drawn. */
    private void beginsToFreeze(float partialTick) {
        this.hitIn = StillPose.of(this.creature, partialTick);
        // The game's own creatures walk by a number that one can count on, so for them one knows in advance how they will stand. All others stop at once.
        boolean walksByNumber = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(this.creature) instanceof LivingEntityRenderer<?, ?>;
        this.walksOn = walksByNumber ? (float) (this.creature.animationSpeed * WALKS_ON) : 0.0F;
        this.still = CapturedBody.of(this.creature, this.hitIn.after(this.walksOn * 0.5F));
        List<Skin> skin = this.still.skin(this.creature);
        Vec3 way = this.grip.movement().normalize();
        Vec3 wound = wound(skin, this.grip.wound(), way);
        this.grip.hitsAt(wound);
        double grows = 9.0D + 2.0D * this.size;
        this.ice = new IceAround(skin, wound, way, IceShape.around(this.creature.getBbWidth(), this.creature.getBbHeight(), !this.grip.flew(), this.axe.getId()), grows);
        if (this.grip.age(partialTick) < 5.0D) {
            this.showHit(this.stance(partialTick).at(wound), way);
        }
        if (this.landed) {
            this.freezeGround();
        }
    }

    /** Where the axe meets the skin. If it would go past an arm or between the legs, the nearest place that is there. */
    static Vec3 wound(List<Skin> skin, Vec3 hit, Vec3 way) {
        Vec3 from = hit.subtract(way.scale(3.0D));
        double nearest = Double.MAX_VALUE;
        Vec3 beside = hit;
        double least = Double.MAX_VALUE;
        for (Skin face : skin) {
            double far = face.meets(from, way);
            if (far >= 0.0D && far < nearest) {
                nearest = far;
            }
            Vec3 middle = face.middle();
            double aside = middle.subtract(from).cross(way).length() + 0.2D * middle.subtract(from).dot(way);
            if (aside < least) {
                least = aside;
                beside = middle;
            }
        }
        return nearest < 7.0D ? from.add(way.scale(nearest)) : beside;
    }

    private void showHit(Vec3 place, Vec3 way) {
        double wide = this.creature.getBbWidth();
        flare(place, 0.9D * this.size + 0.2D, COLD, 6.0D, 0.8D);
        sparkBall(place, 1.25D * this.size + 0.25D, 34, Tone.FROST, way.scale(-0.4D), 8.0D);
        wheel(place.add(way.scale(0.35D * wide)), way, 1.2D * this.size + 0.2D, Tone.FROST, 7.0D, 22);
        lights(this.feet, 2.2D, COLD, 14.0D, 0.5D);
        for (int i = 0; i < many(12.0D); i++) {
            shard(place.add(way.scale(wide * 0.7D)), way.scale(0.15D + 0.27D * some()).add(both() * 0.10D, 0.16D * some(), both() * 0.06D));
        }
        for (int i = 0; i < many(12.0D * this.size + 3.0D); i++) {
            Vec3 out = around(some() * Mth.TWO_PI);
            cold(this.feet.add(out.scale(wide * 0.55D)).add(0.0D, some() * this.creature.getBbHeight() * 0.8D, 0.0D), out.scale(0.03D + 0.07D * some()).add(0.0D, 0.01D, 0.0D), (2.6D + 1.6D * some()) * this.size);
        }
    }

    private void freezeGround() {
        this.ground = FrostGround.freeze(this.creature.position(), IceSheet.round(0.52D + this.creature.getBbWidth() * 0.62D, this.grip.lasts() + GROUND_MELTS), Vec3.ZERO);
    }

    private void finish(IceGrip.End how, ClientLevel level) {
        this.last = this.stance(1.0F);
        this.end = how;
        this.endedAt = BladesFire.now();
        if (this.ground != null) {
            this.ground.melt(GROUND_MELTS);
        }
        if (this.ice == null) {
            return;
        }
        boolean falls = how == IceGrip.End.MELTS;
        this.ice.breakUp(this.last, falls ? FlyingIce.Force.TIME : FlyingIce.Force.AXE, how == IceGrip.End.SHATTERS, this.grip.movement(), this.size, level);
        IceCast cast = this.ice.cast(this.grip.age(1.0F));
        if (cast == null || cast.faces.isEmpty()) {
            return;
        }
        if (falls) {
            for (int i = 0; i < many(12.0D); i++) {
                IceCast.Face face = this.ice.any();
                shard(this.last.at(face.corners()[0]), this.last.way(face.round()[0]).scale(0.04D).add(0.0D, 0.02D, 0.0D));
            }
        } else {
            this.showBreak(cast);
        }
    }

    private void showBreak(IceCast cast) {
        Vec3 middle = this.last.at(new Vec3(0.0D, (cast.low.y + cast.high.y) * 0.5D, 0.0D));
        Vec3 wound = this.last.at(this.grip.wound());
        Vec3 way = this.grip.movement().normalize();
        double tall = cast.high.y - cast.low.y;
        flare(wound, 1.2D * this.size + 0.2D, COLD, 6.0D, 0.8D);
        sparkBall(middle, 1.9D * this.size + 0.3D, 30, Tone.FROST, way.scale(-0.3D), 8.0D);
        wheel(wound, way, 1.2D * this.size + 0.2D, Tone.FROST, 7.0D, 16);
        lights(this.feet, 2.6D * this.size + 0.4D, COLD, 14.0D, 0.6D);
        for (int i = 0; i < many(40.0D * this.size + 8.0D); i++) {
            Vec3 place = this.last.at(this.ice.any().corners()[0]);
            Vec3 out = place.subtract(middle).multiply(1.0D, 0.0D, 1.0D).normalize().scale(0.10D + 0.24D * some()).add(both() * 0.05D, 0.02D + 0.20D * some(), both() * 0.05D);
            if (i % 5 == 0) {
                flake(place, out);
            } else {
                shard(place, out);
            }
        }
        for (int i = 0; i < many(13.0D * this.size + 3.0D); i++) {
            Vec3 out = around(some() * Mth.TWO_PI);
            cold(middle.add(out.scale(0.3D * this.size)).add(0.0D, (some() - 0.5D) * tall * 0.8D, 0.0D), out.scale(0.07D + 0.12D * some()).add(0.0D, 0.015D, 0.0D), (3.0D + 2.0D * some()) * this.size);
        }
        RunicEffects.shake(middle, 0.25D * this.size);
    }

    // ---------------------------------------------------------------- every picture

    private Stance stance(float partialTick) {
        if (this.last != null) {
            return this.last;
        }
        double called = this.grip.sinceCall(partialTick);
        Vec3 shaken = this.feet;
        if (called > 0.0D) { // it already trembles
            double time = BladesFire.now(partialTick);
            shaken = shaken.add(0.018D * Math.sin(time * 9.0D), 0.0D, 0.014D * Math.sin(time * 13.0D));
        }
        return this.grip.stance(shaken, this.grip.age(partialTick), called);
    }

    /** The creature itself and the axe in it. */
    void drawBody(IceFrame frame) {
        if (this.end != null) {
            return;
        }
        float partialTick = frame.partialTick();
        double age = this.grip.age(partialTick);
        if (!this.creature.isRemoved()) {
            this.feet = this.creature.getPosition(partialTick);
            this.light = Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(this.creature, partialTick);
        }
        if (age >= 0.0D) {
            if (this.ice == null) {
                this.beginsToFreeze(partialTick);
            }
            CapturedBody body = this.still;
            double walks = age / WALKS_ON;
            if (this.walksOn > 0.0F && walks < 1.0D && !this.creature.isRemoved()) {
                body = CapturedBody.of(this.creature, this.hitIn.after((float) (this.walksOn * (walks - Math.pow(walks, 3.0D) + Math.pow(walks, 4.0D) / 2.0D))));
            }
            int overlay = OverlayTexture.pack(0, OverlayTexture.v(this.creature.hurtTime > 0));
            body.draw(frame.game(), frame.view().pose, frame.view().eye, this.stance(partialTick), this.light, overlay, Curves.smooth(age / 6.0D));
            this.drawRest(frame);
        }
        this.drawAxe(frame);
    }

    /** Its shadow and its name. For those its own renderer has to run once more, but one does not see what it draws. */
    private void drawRest(IceFrame frame) {
        if (!this.creature.isRemoved()) {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            Vec3 place = this.feet.subtract(frame.view().eye);
            dispatcher.render(this.creature, place.x, place.y, place.z, this.creature.getYRot(), frame.partialTick(), frame.view().poseStack, CapturedBody.withoutBody(frame.game()), this.light);
        }
    }

    WeaponPose axePose(float partialTick) {
        return this.grip.pose(this.stance(partialTick), this.grip.age(partialTick));
    }

    private void drawAxe(IceFrame frame) {
        if (this.axe.isRemoved() || this.axe.returnFlight().path() != null) {
            return;
        }
        PoseStack poseStack = frame.view().poseStack;
        WeaponPose pose = this.axePose(frame.partialTick());
        Vec3 place = pose.position().subtract(frame.view().eye);
        poseStack.pushPose();
        poseStack.translate(place.x, place.y, place.z);
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(this.axe).render(this.axe, pose.yaw(), frame.partialTick(), poseStack, frame.game(),
                LevelRenderer.getLightColor(frame.level(), new BlockPos(pose.position().add(0.0D, 0.3D, 0.0D))));
        poseStack.popPose();
    }

    void drawIce(IceFrame frame) {
        if (this.ice == null) {
            return;
        }
        float partialTick = frame.partialTick();
        Stance stance = this.stance(partialTick);
        IceBrush brush = frame.brush();
        int icy = Canvas.icy(LevelRenderer.getLightColor(frame.level(), new BlockPos(this.feet.add(0.0D, this.creature.getBbHeight() * 0.5D, 0.0D))));
        if (this.end != null) {
            double since = BladesFire.now(partialTick) - this.endedAt + 1.0D;
            brush.lit(icy, this.end == IceGrip.End.MELTS ? 0.0D : 2.2D * Math.exp(-since / 2.2D));
            this.ice.drawPieces(brush, stance, since);
            return;
        }
        double age = this.grip.age(partialTick);
        double called = Math.max(0.0D, this.grip.sinceCall(partialTick)) / IceGrip.BREAKS_AFTER;
        // Cold light around the axe: calm while it sticks there, and rising when it is called.
        double glow = 0.55D * Curves.smooth(age / 6.0D) * (0.86D + 0.14D * Math.sin(BladesFire.now(partialTick) / 9.0D)) + 1.6D * Curves.smooth(called);
        brush.lit(icy, glow);
        this.ice.draw(brush, stance, age, true);
        Vec3 wound = stance.at(this.grip.wound());
        frame.light().glow(wound, (0.55D + 0.35D * called) * this.size, COLD, 0.42D * glow);
        double tired = this.called ? 0.0D : 1.0D - (this.grip.lasts() - age) / TIRED;
        this.ice.drawCracks(frame.buffers(), frame.view().pose, frame.view().eye, stance, age, called, Mth.clamp(tired, 0.0D, 1.0D), icy);
    }

    /** Everything that can be seen of it lies in here. */
    AABB box() {
        double wide = this.creature.getBbWidth() * 0.5D + 3.0D;
        return new AABB(this.feet, this.feet).inflate(wide, 0.0D, wide).expandTowards(0.0D, this.creature.getBbHeight() + 2.0D, 0.0D).expandTowards(0.0D, -2.0D, 0.0D);
    }
}
