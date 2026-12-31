package com.deriys.divinerelics.blades;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * Something a player begins or breaks off with the Blades of Chaos. Their own client decides it, the server checks it and tells everybody who can see the player.
 * From then on each side works out the attack for itself, so there is one short message for a whole attack.
 *
 * @param tick   when a button was let go, in ticks since the attack began
 * @param target whom it is about, -1 for nobody
 * @param far    how far away the target is
 * @param place  where the player stands and, with the yaw, where the attack goes; only for attacks that do not turn with the player
 */
public record BladesAction(Type type, int tick, int target, double far, Vec3 place, float yaw) {
    public enum Type {
        /** The first of the five cuts. */
        CUTS,
        /** The next one follows. */
        CUT,
        /** No click came: the blades go back. */
        BACK,
        PULL,
        FLY,
        /** The hook finds nobody. */
        MISS,
        LET_GO,
        WHEEL,
        STRIKE,
        /** Let go too early: the wheel stops. */
        STOP,
        /** Only from the server: the second blade of a pull has cut. Its tick is 1 if that has hurt and kicked away the target, and 0 if a shield has stopped it. */
        SECOND,
        /** Only from the server: this can not be, the blades are ready. */
        RESET;

        private boolean hasTick() {
            return this == LET_GO || this == STRIKE || this == STOP || this == SECOND;
        }

        private boolean hasTarget() {
            return this == PULL || this == FLY || this == STRIKE;
        }

        private boolean hasPlace() {
            return this.hasTarget() || this == MISS;
        }
    }

    public static BladesAction of(Type type) {
        return new BladesAction(type, 0, -1, 0.0D, Vec3.ZERO, 0.0F);
    }

    public static BladesAction at(Type type, int tick) {
        return new BladesAction(type, tick, -1, 0.0D, Vec3.ZERO, 0.0F);
    }

    public static BladesAction read(FriendlyByteBuf buf) {
        Type type = buf.readEnum(Type.class);
        int tick = type.hasTick() ? buf.readVarInt() : 0;
        int target = type.hasTarget() ? buf.readVarInt() - 1 : -1;
        double far = type.hasTarget() ? buf.readFloat() : 0.0D;
        Vec3 place = type.hasPlace() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : Vec3.ZERO;
        return new BladesAction(type, tick, target, far, place, type.hasPlace() ? buf.readFloat() : 0.0F);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(this.type);
        if (this.type.hasTick()) {
            buf.writeVarInt(this.tick);
        }
        if (this.type.hasTarget()) {
            buf.writeVarInt(this.target + 1);
            buf.writeFloat((float) this.far);
        }
        if (this.type.hasPlace()) {
            buf.writeDouble(this.place.x);
            buf.writeDouble(this.place.y);
            buf.writeDouble(this.place.z);
            buf.writeFloat(this.yaw);
        }
    }
}
