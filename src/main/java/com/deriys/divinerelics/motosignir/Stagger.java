package com.deriys.divinerelics.motosignir;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * What the wave of Motosignir does to a player: they stagger, most of all at once, and it wears off bit by bit. Here on the server that is how slow they are. What they see and hear of it is up to their own
 * game, see {@link com.deriys.divinerelics.entities.client.motosignir.OwnStagger}. Both go by {@link #left}.
 */
public final class Stagger {
    /** With more than this left of it nobody can sprint. */
    private static final double SPRINTS_AGAIN = 0.5D;
    /** Everybody nearby is told about every change of the speed, so it is not changed in every tick. */
    private static final int STEP = 4;
    /** The server lets them sprint so many ticks before their own game does. If it is behind, the two would otherwise contradict each other. */
    private static final int LETS_GO_EARLIER = 8;
    private static final UUID SLOWER = UUID.fromString("b0a4c1f2-7c1e-4a53-9a0e-5d2f6c8e3b17");

    private final ServerPlayer who;
    private final AttributeInstance speed;
    private final int lasts;
    /** As long as the player has this very one, nothing has begun anew. */
    private AttributeModifier slower;
    private int age;

    private Stagger(ServerPlayer who, AttributeInstance speed, int lasts) {
        this.who = who;
        this.speed = speed;
        this.lasts = lasts;
    }

    /** How much is left of it after so many ticks: 1 at first, 0 at the end. It falls quickly in the beginning and gently in the end. */
    public static double left(double age, double lasts) {
        double rest = lasts <= 0.0D ? 0.0D : Mth.clamp(1.0D - age / lasts, 0.0D, 1.0D);
        return rest * Math.sqrt(rest);
    }

    /** Whether the player's own game keeps them from sprinting after so many ticks. */
    public static boolean isTooMuchToSprint(double age, double lasts) {
        return left(age, lasts) > SPRINTS_AGAIN;
    }

    static boolean isSprintTakenBack(double age, double lasts) {
        return isTooMuchToSprint(age + LETS_GO_EARLIER, lasts);
    }

    /** Which share of their speed somebody has after so many ticks. @param slowness how much they lose at first */
    static double share(double age, double lasts, double slowness) {
        return 1.0D - slowness * left(age, lasts);
    }

    /**
     * In the air the game does not look at the speed: whoever hops would get round the slowness.
     *
     * @param usual how far they steer themselves there in a tick, without what throws or carries them
     */
    public static float inTheAir(float usual, double share) {
        return (float) (usual * share);
    }

    /** Which share of their speed this one has right now; 1 if they don't stagger. Their own game knows it as well, because the server tells it everything that changes a speed. */
    public static float share(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier slower = speed == null ? null : speed.getModifier(SLOWER);
        return slower == null ? 1.0F : 1.0F + (float) slower.getAmount();
    }

    /** One that still goes on ends, and this one begins at its strongest. @return for how many ticks; 0 if the settings say that nobody staggers */
    static int begin(ServerPlayer who) {
        int ticks = DivineRelicsCommonConfig.MOTOSIGNIR_STAGGER_TIME.get();
        AttributeInstance speed = who.getAttribute(Attributes.MOVEMENT_SPEED);
        if (ticks == 0 || speed == null) {
            return 0;
        }
        Stagger stagger = new Stagger(who, speed, ticks);
        stagger.slowDown();
        Lasting.start(new Wielder(who), stagger::tick, stagger::end);
        return ticks;
    }

    private boolean tick() {
        if (!this.goesOn()) {
            return false;
        }
        this.age++;
        if (!this.who.isAlive() || this.age >= this.lasts) {
            this.end();
            return false;
        }
        if (this.who.isSprinting() && isSprintTakenBack(this.age, this.lasts)) {
            this.who.setSprinting(false);
        }
        if (this.age % STEP == 0) {
            this.slowDown();
        }
        return true;
    }

    private boolean goesOn() {
        return this.speed.getModifier(SLOWER) == this.slower;
    }

    private void slowDown() {
        this.slower = new AttributeModifier(SLOWER, "Staggers from Motosignir", share(this.age, this.lasts, DivineRelicsCommonConfig.MOTOSIGNIR_STAGGER_SLOWNESS.get()) - 1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.speed.removeModifier(SLOWER);
        this.speed.addTransientModifier(this.slower);
    }

    private void end() {
        if (this.goesOn()) {
            this.speed.removeModifier(SLOWER);
        }
    }
}
