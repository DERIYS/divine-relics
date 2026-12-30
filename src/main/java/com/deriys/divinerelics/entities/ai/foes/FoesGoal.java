package com.deriys.divinerelics.entities.ai.foes;

import net.minecraft.world.entity.ai.goal.Goal;

import java.util.function.Supplier;

/** Lets a boss look around twice a second for everybody who fights it, and go on with another one at once if somebody is gone. It belongs to the goals that look for enemies: a boss without those only goes for whom it is told to. */
public final class FoesGoal extends Goal {
    private static final int PAUSE = 10;

    private final Supplier<Foes> foes;
    private int untilLook;

    /** @param foes asked late, because a mob gets its goals before anything else of it is there */
    public FoesGoal(Supplier<Foes> foes) {
        this.foes = foes;
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public void start() {
        this.untilLook = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (--this.untilLook <= 0) {
            this.untilLook = PAUSE;
            this.foes.get().look();
        }
        this.foes.get().replaceWhoeverIsGone();
    }
}
