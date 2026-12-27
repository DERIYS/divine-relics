package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.Motion;
import net.minecraft.util.Mth;

/** One runic attack of one player, from the first movement until the weapon is where it was before. */
public final class RunicAct implements BladesFight.Guest {
    /** The beam of the Wrath of the Frost Ancient lasts until this moment, or until the button is let go, but not shorter than until the first one. */
    public static final int BEAM_MAY_END = 30;
    public static final int BEAM_ENDS = 79;
    private static final double DEGREES_PER_TICK = 10.0D;

    private final RunicAttack attack;
    private double time;
    private double before;
    private boolean fresh = true;
    private float yaw;
    private float oldYaw;
    private boolean landed;
    private boolean brokenOff;

    RunicAct(RunicAttack attack, float yaw) {
        this.attack = attack;
        this.yaw = yaw;
        this.oldYaw = yaw;
    }

    public RunicAttack attack() {
        return this.attack;
    }

    /** In ticks since the attack began. */
    @Override
    public double time() {
        return this.time;
    }

    @Override
    public double before() {
        return this.before;
    }

    @Override
    public double duration() {
        return this.brokenOff ? 0.0D : this.attack.duration;
    }

    @Override
    public Motion motion() {
        return this.attack.motion();
    }

    /** Where the attack goes. It follows the player's eyes, but only as fast as something heavy can. */
    @Override
    public float yaw() {
        return this.yaw;
    }

    @Override
    public float yaw(float partialTick) {
        return Mth.rotLerp(partialTick, this.oldYaw, this.yaw);
    }

    /** What the player has begun is done: they can walk, run, jump, turn and hit again, while the weapon goes back. */
    @Override
    public boolean isFree(int early) {
        return this.landed || this.brokenOff || this.time >= this.attack.free - early;
    }

    /** Whether the attack takes part of the player's own movement away right now. They may have their feet free and their hands not. */
    public boolean holdsFeet() {
        return this.attack.holdsFeet() && !this.isFree();
    }

    /** The Huldra Charge has hit somebody, or stands in front of a wall: it does not go on. */
    public void lands() {
        this.landed = true;
    }

    /** It stops at once. */
    void breakOff() {
        this.brokenOff = true;
    }

    /** The button is let go: the beam ends. */
    void letGo() {
        if (this.attack == RunicAttack.WRATH_OF_THE_FROST_ANCIENT && this.time < BEAM_ENDS) {
            this.time = BEAM_ENDS;
            this.before = BEAM_ENDS;
        }
    }

    void tick(float playerYaw) {
        this.before = this.time;
        this.oldYaw = this.yaw;
        if (this.isFree()) {
            this.yaw = playerYaw;
        } else {
            float most = (float) (this.attack.turn * DEGREES_PER_TICK);
            this.yaw += Mth.clamp(Mth.wrapDegrees(playerYaw - this.yaw), -most, most);
        }
        if (this.fresh) {
            this.fresh = false;
        } else {
            this.time++;
        }
    }
}
