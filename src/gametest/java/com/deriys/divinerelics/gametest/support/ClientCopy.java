package com.deriys.divinerelics.gametest.support;

import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PlayMessages;

import java.util.List;

/**
 * What a player sees of an entity on their screen: a second copy of it that only knows what the server tells this player's
 * client, and that moves by itself between those messages, as every client does. If client and server disagree about how the
 * entity moves, the copy strays from the original and is put back by the next message; that is a jitter on the screen.
 */
public final class ClientCopy<E extends Entity> {
    private final List<Packet<?>> messages;
    private final int id;
    private final E copy;
    private int read;
    /** So many ticks the clock of this game is ahead of that of the server. While its entities move it is one behind: in a game it only goes on after them, on the server before them. */
    private int clockAhead;

    private ClientCopy(List<Packet<?>> messages, int read, int id, E copy) {
        this.messages = messages;
        this.read = read;
        this.id = id;
        this.copy = copy;
    }

    /** The copy on the screen of {@code viewer}, or {@code null} as long as the server has not told them about the entity. */
    public static <E extends Entity> ClientCopy<E> of(TestPlayer viewer, E entity) {
        return of(viewer.messages(), entity.getId(), entity.level);
    }

    /** The copy in this world that somebody has who reads these messages. */
    @SuppressWarnings("unchecked")
    static <E extends Entity> ClientCopy<E> of(List<Packet<?>> messages, int id, Level world) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof ClientboundAddEntityPacket added && added.getId() == id) {
                E copy = (E) added.getType().create(world);
                copy.recreateFromPacket(added);
                return new ClientCopy<>(messages, i + 1, id, copy);
            }
            PlayMessages.SpawnEntity spawned = messages.get(i) instanceof ClientboundCustomPayloadPacket custom ? spawnedByForge(custom) : null;
            if (spawned != null && spawned.getEntityId() == id) {
                E copy = (E) Registry.ENTITY_TYPE.byId(spawned.getTypeId()).create(world);
                copy.setId(spawned.getEntityId());
                copy.syncPacketPositionCodec(spawned.getPosX(), spawned.getPosY(), spawned.getPosZ());
                copy.absMoveTo(spawned.getPosX(), spawned.getPosY(), spawned.getPosZ(), spawned.getYaw() * 360 / 256.0F, spawned.getPitch() * 360 / 256.0F);
                copy.lerpMotion(spawned.getVelX() / 8000.0D, spawned.getVelY() / 8000.0D, spawned.getVelZ() / 8000.0D);
                return new ClientCopy<>(messages, i + 1, id, copy);
            }
        }
        return null;
    }

    /** Some entities of the mod are announced by a message of Forge, the first of its kinds, instead of Minecraft's own. */
    private static PlayMessages.SpawnEntity spawnedByForge(ClientboundCustomPayloadPacket custom) {
        FriendlyByteBuf data = new FriendlyByteBuf(custom.getData().copy());
        return custom.getIdentifier().toString().equals("fml:play") && data.readUnsignedByte() == 0 ? PlayMessages.SpawnEntity.decode(data) : null;
    }

    public E entity() {
        return this.copy;
    }

    /** After a stutter the clock of a game is wrong by so many ticks, until the server tells the time again, which it does once a second. */
    public void setClockAhead(int ticks) {
        this.clockAhead = ticks;
    }

    /** One tick of the client: first the messages that came in, then the entity's own movement. */
    public void tick() {
        Level level = this.copy.level;
        boolean before = level.isClientSide;
        long time = level.getGameTime();
        Arena.Reflect.set(level, Level.class, "isClientSide", true);
        this.setTime(level, time - 1 + this.clockAhead);
        try {
            for (; this.read < this.messages.size(); this.read++) {
                this.receive(this.messages.get(this.read));
            }
            this.copy.setOldPosAndRot();
            ++this.copy.tickCount;
            this.copy.tick();
        } finally {
            Arena.Reflect.set(level, Level.class, "isClientSide", before);
            this.setTime(level, time);
        }
    }

    private void setTime(Level level, long time) {
        ((ServerLevelData) level.getLevelData()).setGameTime(time);
    }

    /** The same as in Minecraft's ClientPacketListener. */
    private void receive(Packet<?> packet) {
        if (packet instanceof ClientboundMoveEntityPacket move && move.getEntity(this.copy.level) != null && move.getEntity(this.copy.level).getId() == this.id) {
            Vec3 place = this.copy.position();
            if (move.hasPosition()) {
                place = this.copy.getPositionCodec().decode(move.getXa(), move.getYa(), move.getZa());
                this.copy.getPositionCodec().setBase(place);
            }
            float yaw = move.hasRotation() ? move.getyRot() * 360 / 256.0F : this.copy.getYRot();
            float pitch = move.hasRotation() ? move.getxRot() * 360 / 256.0F : this.copy.getXRot();
            this.copy.lerpTo(place.x, place.y, place.z, yaw, pitch, 3, false);
        } else if (packet instanceof ClientboundTeleportEntityPacket teleport && teleport.getId() == this.id) {
            this.copy.syncPacketPositionCodec(teleport.getX(), teleport.getY(), teleport.getZ());
            this.copy.lerpTo(teleport.getX(), teleport.getY(), teleport.getZ(), teleport.getyRot() * 360 / 256.0F, teleport.getxRot() * 360 / 256.0F, 3, true);
        } else if (packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId() == this.id) {
            this.copy.lerpMotion(motion.getXa() / 8000.0D, motion.getYa() / 8000.0D, motion.getZa() / 8000.0D);
        } else if (packet instanceof ClientboundSetEntityDataPacket data && data.getId() == this.id && data.getUnpackedData() != null) {
            this.copy.getEntityData().assignValues(data.getUnpackedData());
        }
    }
}
