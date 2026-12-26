package com.deriys.divinerelics.capabilities.stuck_spears;

import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * A Draupnir spear stuck in an entity. Everything is stored in the entity's body frame (x = its left, y = up, z = the
 * way it faces, origin at its feet), so the spear turns along with the body.
 */
public class StuckSpear {
    /** How long a stuck spear is. */
    public enum Form {
        /** It was thrown: it comes at its full length and becomes short when it hits. */
        FOLDS,
        /** It was stabbed in: it is short from the first moment, or it would look as if it had been thrown. */
        FOLDED,
        /** It went right through and keeps its full length. */
        WHOLE
    }

    /** Scale the spear model is drawn at: the same as in the air, so a spear gets shorter when it hits, but not smaller. */
    public static final float RENDER_SCALE = 1.0F;
    /** Height of the tip in the thrown_draupnir_spear_item model (the blade points up), relative to the model's centre. */
    public static final float MODEL_TIP_Y = 20.0F / 16.0F - 0.5F;
    /** Length of the drawn spear, from the glowing end (y = -1px in the model) to the tip. */
    public static final float LENGTH = (20.0F + 1.0F) / 16.0F * RENDER_SCALE;
    /** How much of the spear always stays outside the hitbox, so it never disappears inside a large mob. */
    public static final float MIN_VISIBLE_LENGTH = 0.45F;
    /** Deepest the tip may go: never further than leaves {@link #MIN_VISIBLE_LENGTH} sticking out. */
    public static final float MAX_DEPTH = LENGTH - MIN_VISIBLE_LENGTH;
    /** How much of a spear that goes right through somebody comes out behind them. */
    public static final float OUT_AT_THE_BACK = 0.85F;
    /** Where particles come out of a stuck spear: its back end, as with spears landed in blocks. */
    public static final float PARTICLE_DISTANCE_FROM_TIP = LENGTH;

    /** Where the spear entered the entity. */
    public final double x;
    public final double y;
    public final double z;
    /** The spear's flight direction at the impact (a unit vector); the tip points this way. */
    public final float dirX;
    public final float dirY;
    public final float dirZ;
    /** How far the tip sits past the entry point, inside the entity. */
    public final float depth;
    /** Twist around the spear's own axis, in degrees. */
    public final float roll;
    public final Form form;

    public StuckSpear(double x, double y, double z, float dirX, float dirY, float dirZ, float depth, float roll) {
        this(x, y, z, dirX, dirY, dirZ, depth, roll, Form.FOLDS);
    }

    public StuckSpear(double x, double y, double z, float dirX, float dirY, float dirZ, float depth, float roll, Form form) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.dirX = dirX;
        this.dirY = dirY;
        this.dirZ = dirZ;
        this.depth = depth;
        this.roll = roll;
        this.form = form;
    }

    public boolean isWhole() {
        return this.form == Form.WHOLE;
    }

    /**
     * The {@link #roll} at which a spear sits in its target exactly as it was turned in the air.
     *
     * @param spin      how far the flying spear had turned around its shaft
     * @param flightYaw the yaw it flew at, as projectiles have it
     */
    public static float rollInFlight(float spin, float flightYaw, float bodyYaw) {
        return Mth.wrapDegrees(spin + flightYaw - 90.0F + bodyYaw);
    }

    /** Where the model's centre goes (body frame) so that its tip ends up {@link #depth} past the entry point. */
    public Vec3 modelOrigin() {
        return this.pointFromTip(RENDER_SCALE * MODEL_TIP_Y);
    }

    /** The point {@code distance} back from the tip along the spear, in the body frame. */
    public Vec3 pointFromTip(double distance) {
        double along = this.depth - distance;
        return new Vec3(this.x + this.dirX * along, this.y + this.dirY * along, this.z + this.dirZ * along);
    }

    /** Converts a point of an entity's body frame (see this class) to world coordinates. */
    public static Vec3 bodyToWorld(Vec3 bodyPoint, Vec3 entityPosition, float bodyYawDegrees) {
        return bodyPoint.yRot(-bodyYawDegrees * ((float) Math.PI / 180.0F)).add(entityPosition);
    }

    /** How far a dying body has fallen over, in degrees, as the game's own renderers turn it. */
    public static float fallen(LivingEntity entity, float partialTick) {
        float whole = entity instanceof Spider || entity instanceof Silverfish || entity instanceof Endermite ? 180.0F : 90.0F;
        return entity.deathTime <= 0 ? 0.0F : whole * Math.min(1.0F, Mth.sqrt((entity.deathTime + partialTick - 1.0F) / 20.0F * 1.6F));
    }

    /** Where a point of a standing body is when it has fallen over that far. Both in the body frame. */
    public static Vec3 whenFallen(Vec3 bodyPoint, float fallen) {
        return bodyPoint.zRot(fallen * Mth.DEG_TO_RAD);
    }

    /** Turns the model (tip up) to point along the flight direction, after twisting it around its own axis. */
    public Quaternion modelRotation() {
        Quaternion rotation;
        if (this.dirY > 0.9999F) {
            rotation = Quaternion.ONE.copy();
        } else if (this.dirY < -0.9999F) {
            rotation = Vector3f.XP.rotationDegrees(180.0F);
        } else {
            // Around (up x direction), by the angle between the two. Normalised here: Vector3f.normalize() is only an
            // approximation, which would slightly scale the model as well.
            float horizontal = (float) Math.sqrt(this.dirX * this.dirX + this.dirZ * this.dirZ);
            Vector3f axis = new Vector3f(this.dirZ / horizontal, 0.0F, -this.dirX / horizontal);
            rotation = axis.rotation((float) Math.acos(this.dirY));
        }
        rotation.mul(Vector3f.YP.rotationDegrees(this.roll));
        return rotation;
    }

    /** By value: every change resends all of an entity's spears, and the client has to recognise the ones it had. */
    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof StuckSpear spear
                && this.x == spear.x && this.y == spear.y && this.z == spear.z
                && this.dirX == spear.dirX && this.dirY == spear.dirY && this.dirZ == spear.dirZ
                && this.depth == spear.depth && this.roll == spear.roll && this.form == spear.form;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.x, this.y, this.z, this.dirX, this.dirY, this.dirZ, this.depth, this.roll, this.form);
    }
}
