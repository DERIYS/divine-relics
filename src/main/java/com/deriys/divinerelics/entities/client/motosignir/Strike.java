package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.motosignir.SoundWave;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.lang.ref.WeakReference;

/** One strike of Motosignir as a client sees it. The own player's begins with the click; how far the wave gets is known as soon as the server has answered. */
@OnlyIn(Dist.CLIENT)
final class Strike {
    /** So long the fork still shines after it is ready again. */
    private static final int SHINES_ON = 24;

    /** Entities count as equal if they have the same number, and after dying or in another world that is a new one. */
    private final WeakReference<Player> player;
    final InteractionHand hand;
    private int ticks;
    private float radius;
    private int cooldown;
    private boolean isAnswered;
    private boolean isReleased;

    Strike(Player player, InteractionHand hand) {
        this.player = new WeakReference<>(player);
        this.hand = hand;
    }

    boolean isOf(Player player) {
        return this.player.get() == player;
    }

    void answer(float radius, int cooldown) {
        this.radius = radius;
        this.cooldown = cooldown;
        this.isAnswered = true;
    }

    boolean waitsForAnswer() {
        return !this.isAnswered;
    }

    float radius() {
        return this.radius;
    }

    /** One tick later. */
    void tick() {
        this.ticks++;
    }

    /** Whether the fork rings out and the wave starts right now. If the server takes long to answer, that is later. */
    boolean releases() {
        if (this.isReleased || !this.isAnswered || this.ticks < SoundWave.STRIKES) {
            return false;
        }
        this.isReleased = true;
        return true;
    }

    /** Whether the fork hits the forearm in the pictures after this tick, no matter whether the server has answered. */
    boolean lands() {
        return this.age(0.0F) == SoundWave.STRIKES;
    }

    /** How many ticks the click is ago. */
    double age(float partialTick) {
        return Math.max(0.0D, this.ticks - 1.0D + partialTick);
    }

    boolean isMoving(float partialTick) {
        return this.age(partialTick) < ForkMove.LENGTH;
    }

    /** Whether nothing can be seen of it any more. */
    boolean isForgotten() {
        return this.ticks > ForkMove.LENGTH && this.ticks > this.cooldown + SHINES_ON;
    }

    ForkGlow glow(float partialTick) {
        return this.isAnswered ? ForkGlow.after(this.age(partialTick), this.cooldown) : ForkGlow.after(Math.min(this.age(partialTick), SoundWave.STRIKES), Double.MAX_VALUE);
    }
}
