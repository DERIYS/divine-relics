package com.deriys.divinerelics.motosignir;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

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

    public static boolean isTooMuchToSprint(double left) {
        return left > SPRINTS_AGAIN;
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
        if (this.who.isSprinting() && isTooMuchToSprint(left(this.age, this.lasts))) {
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
        this.slower = new AttributeModifier(SLOWER, "Staggers from Motosignir", -DivineRelicsCommonConfig.MOTOSIGNIR_STAGGER_SLOWNESS.get() * left(this.age, this.lasts), AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.speed.removeModifier(SLOWER);
        this.speed.addTransientModifier(this.slower);
    }

    private void end() {
        if (this.goesOn()) {
            this.speed.removeModifier(SLOWER);
        }
    }
}
