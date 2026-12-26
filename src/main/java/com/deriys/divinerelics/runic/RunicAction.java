package com.deriys.divinerelics.runic;

import net.minecraft.network.FriendlyByteBuf;

import javax.annotation.Nullable;

/**
 * Something a player does with their runes. Their own client decides it, the server checks it and tells everybody who can see the player. From then on each side works out
 * the attack for itself.
 *
 * @param attack which one, if one begins
 */
public record RunicAction(Type type, @Nullable RunicAttack attack) {
    public enum Type {
        BEGIN,
        /** The button that held the beam is up. */
        LET_GO,
        /** Only from the server: this can not be. */
        RESET
    }

    public static final RunicAction LET_GO = new RunicAction(Type.LET_GO, null);
    public static final RunicAction RESET = new RunicAction(Type.RESET, null);

    public static RunicAction begin(RunicAttack attack) {
        return new RunicAction(Type.BEGIN, attack);
    }

    public static RunicAction read(FriendlyByteBuf buf) {
        Type type = buf.readEnum(Type.class);
        return new RunicAction(type, type == Type.BEGIN ? buf.readEnum(RunicAttack.class) : null);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(this.type);
        if (this.type == Type.BEGIN) {
            buf.writeEnum(this.attack);
        }
    }
}
