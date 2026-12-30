package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.FrostGround;
import com.deriys.divinerelics.entities.client.sound.FrostSounds;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.leviathan.Foothold;
import com.deriys.divinerelics.leviathan.Stance;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.runic.IceSheet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/**
 * A player whose legs a charged axe has frozen to the ground (LA-21), as every player sees it. Players are moved by their own game: for the player at this computer this is also what
 * holds them. The body stays as it stands, and only the head turns, or the legs would turn in the ice.
 */
@OnlyIn(Dist.CLIENT)
final class FrozenLegs {
    /** The cold runs down from where the axe has hit. */
    private static final double RUNS_DOWN = 2.0D;
    private static final double GROWS = 8.0D;
    /** Standing in the middle of a step runs out within so many ticks. */
    private static final double STANDS_AFTER = 4.0D;
    /** No higher than this are legs and boots, in blocks. */
    private static final double HIPS = 0.72D;
    private static final double TIRED = 24.0D;
    private static final double SIZE = 1.0D;
    private static final float HEAD_TURNS = 80.0F;

    private final int axe;
    private final Player player;
    private final int lasts;
    private final double born = BladesFire.now();
    private final float turned;
    private final Foothold foothold;
    @Nullable
    private IceAround ice;
    @Nullable
    private FrostGround ground;
    private Vec3 feet;
    private boolean over;
    /** When that was, in ticks since the cold came. */
    private double overAfter;
    @Nullable
    private Stance last;

    FrozenLegs(ThrownLeviathanAxe axe, Player player, int lasts) {
        this.axe = axe.getId();
        this.player = player;
        this.lasts = lasts;
        this.feet = player.position();
        this.turned = player.yBodyRot;
        this.foothold = new Foothold(this.feet);
        Vec3 chest = this.feet.add(0.0D, 1.1D, 0.0D);
        for (int i = 0; i < many(26.0D); i++) {
            Vec3 out = around(some() * Mth.TWO_PI);
            Vec3 place = chest.add(out.scale(0.3D)).add(0.0D, -0.5D + 0.6D * some(), 0.0D);
            Vec3 down = out.scale(0.015D).add(0.0D, -0.10D - 0.14D * some(), 0.0D);
            if (i % 3 == 0) {
                flake(place, down);
            } else {
                FrozenBody.cold(place, down, 1.4D + some());
            }
        }
    }

    private double age(float partialTick) {
        return BladesFire.now(partialTick) - this.born;
    }

    boolean holds(Player somebody) {
        return !this.over && this.player == somebody;
    }

    /** They can neither walk nor jump, and no blow or explosion moves them, only a hammer that pulls them. This comes right before they move. Many weapons do something else for whoever sneaks. */
    void hold(Input input) {
        boolean sneaks = input.shiftKeyDown;
        Zapped.ZappedKeys.letGo(input);
        input.shiftKeyDown = sneaks;
        if (!HammerFlight.carries(this.player)) {
            this.player.setDeltaMovement(0.0D, Math.min(0.0D, this.player.getDeltaMovement().y), 0.0D);
        }
    }

    // ---------------------------------------------------------------- every tick

    /** @return whether there is still something to see of it */
    boolean tick(ClientLevel level) {
        double age = BladesFire.now() - this.born;
        if (this.over) {
            return this.ice != null && this.ice.tickPieces(age - this.overAfter, SIZE);
        }
        if (!this.player.isRemoved()) {
            this.feet = this.player.position();
        }
        if (age >= this.lasts || this.player.isRemoved() || !this.player.isAlive() || this.foothold.isLost(this.feet)) {
            this.tearLoose(level);
            return true;
        }
        this.standStill();
        if (this.ground == null && age >= RUNS_DOWN) {
            this.ground = FrostGround.freeze(this.player.position(), IceSheet.round(0.9D, this.lasts + 40.0D), Vec3.ZERO);
        }
        IceCast cast = this.ice == null ? null : this.ice.cast(age - RUNS_DOWN);
        if (cast == null || cast.faces.isEmpty()) {
            return true;
        }
        boolean tugs = this.lasts - age < 20.0D && (int) age % 4 == 0; // splinters jump off
        for (int i = 0; i < (age < this.ice.isWholeAt() ? 1 : tugs ? 3 : 0); i++) {
            IceCast.Face face = this.ice.any();
            shard(this.stance().at(face.corners()[0]), face.round()[0].scale(0.04D + 0.06D * some()).add(0.0D, 0.05D, 0.0D));
        }
        if ((int) age % 5 == 0) {
            Vec3 way = around(some() * Mth.TWO_PI);
            FrozenBody.cold(this.player.position().add(way.scale(0.35D)).add(0.0D, 0.12D, 0.0D), way.scale(0.025D), 1.4D + 0.8D * some());
        }
        return true;
    }

    private void standStill() {
        this.player.yBodyRot = this.turned;
        this.player.yBodyRotO = this.turned;
        this.player.animationSpeed = Math.min(this.player.animationSpeed, (float) Math.max(0.0D, 1.0D - (BladesFire.now() - this.born) / STANDS_AFTER));
        if (!this.player.isLocalPlayer()) {
            this.player.yHeadRot = this.headTurned(this.player.yHeadRot);
            this.player.yHeadRotO = this.headTurned(this.player.yHeadRotO);
        }
    }

    private float headTurned(float yaw) {
        return this.turned + Mth.clamp(Mth.wrapDegrees(yaw - this.turned), -HEAD_TURNS, HEAD_TURNS);
    }

    private void tearLoose(ClientLevel level) {
        this.last = this.stance();
        this.over = true;
        FrostSounds.legsComeLoose(this.feet);
        if (this.ground != null) {
            this.ground.melt(40.0D);
        }
        if (this.ice != null) {
            this.overAfter = BladesFire.now() - this.born;
            this.ice.breakUp(this.last, FlyingIce.Force.LEGS, false, new Vec3(0.0D, 0.0D, 1.0D), SIZE, level);
            iceBurst(this.feet.add(0.0D, 0.3D, 0.0D), 1.1D, 5);
            sparkBall(this.feet.add(0.0D, 0.35D, 0.0D), 0.8D, 12, Tone.FROST, new Vec3(0.0D, 0.4D, 0.0D), 6.0D);
        }
    }

    // ---------------------------------------------------------------- every picture

    private Stance stance() {
        return this.last != null ? this.last : Stance.leaning(this.feet, 0.0F, 0.0D, 0.0D);
    }

    void draw(IceFrame frame) {
        if (!this.player.isRemoved() && !this.over) {
            this.feet = this.player.getPosition(frame.partialTick());
        }
        if (this.ice == null && !this.over && !this.player.isRemoved()) {
            List<Skin> legs = CapturedBody.of(this.player, StillPose.standing(this.player, this.turned)).skin(this.player).stream().filter(FrozenLegs::isLeg).toList();
            if (!legs.isEmpty()) {
                this.ice = new IceAround(legs, Vec3.ZERO, new Vec3(0.0D, 0.0D, 1.0D), IceShape.aroundLegs(this.axe), GROWS);
            }
        }
        if (this.ice == null) {
            return;
        }
        Stance stance = this.stance();
        int light = Canvas.icy(LevelRenderer.getLightColor(frame.level(), new BlockPos(this.feet.add(0.0D, 0.5D, 0.0D))));
        frame.brush().lit(light, 0.0D);
        double age = this.age(frame.partialTick());
        if (this.over) {
            this.ice.drawPieces(frame.brush(), stance, age - this.overAfter + 1.0D);
            return;
        }
        // Nobody sees their own legs, so there is nothing inside of the ice around them either.
        boolean own = frame.view().isThrough(this.player);
        this.ice.draw(frame.brush(), stance, age - RUNS_DOWN, !own);
        if (!own) {
            this.ice.drawCracks(frame.buffers(), frame.view().pose, frame.view().eye, stance, age - RUNS_DOWN, 0.0D, Curves.smooth(1.0D - (this.lasts - age) / TIRED), light);
        }
    }

    private static boolean isLeg(Skin face) {
        for (Vec3 corner : face.corners()) {
            if (corner.y > HIPS) {
                return false;
            }
        }
        return true;
    }

    AABB box() {
        return new AABB(this.feet, this.feet).inflate(3.0D);
    }
}
