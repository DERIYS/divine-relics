package com.deriys.divinerelics.entities.client.ice;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * One moment of somebody's movements.
 *
 * @param steps  how far they have walked, as the game counts it for the legs, and how wide their steps are
 * @param strike how far they are in a blow
 */
@OnlyIn(Dist.CLIENT)
record StillPose(int age, float steps, float width, float body, float head, float pitch, float strike) {
    static StillPose of(LivingEntity somebody, float partialTick) {
        return new StillPose(somebody.tickCount, somebody.animationPosition - somebody.animationSpeed * (1.0F - partialTick), Math.min(1.0F, Mth.lerp(partialTick, somebody.animationSpeedOld, somebody.animationSpeed)),
                Mth.rotLerp(partialTick, somebody.yBodyRotO, somebody.yBodyRot), Mth.rotLerp(partialTick, somebody.yHeadRotO, somebody.yHeadRot), Mth.lerp(partialTick, somebody.xRotO, somebody.getXRot()),
                somebody.getAttackAnim(partialTick));
    }

    /** The same after walking so much farther. */
    StillPose after(float steps) {
        return new StillPose(this.age, this.steps + steps, this.width, this.body, this.head, this.pitch, this.strike);
    }

    /** Standing on both feet and looking straight ahead. @param turned where to */
    static StillPose standing(LivingEntity somebody, float turned) {
        return new StillPose(somebody.tickCount, 0.0F, 0.0F, turned, turned, 0.0F, 0.0F);
    }

    /** They have this pose while something is done, and are neither hurt nor dying then. It has to be drawn at the end of a tick: with 1 as the part of it that is over. */
    void during(LivingEntity somebody, Runnable what) {
        int age = somebody.tickCount;
        int hurt = somebody.hurtTime;
        int death = somebody.deathTime;
        float[] before = {somebody.animationPosition, somebody.animationSpeed, somebody.animationSpeedOld, somebody.yBodyRot, somebody.yBodyRotO, somebody.yHeadRot, somebody.yHeadRotO, somebody.getXRot(), somebody.xRotO,
                somebody.attackAnim, somebody.oAttackAnim};
        somebody.tickCount = this.age;
        somebody.hurtTime = 0;
        somebody.deathTime = 0;
        set(somebody, this.steps, this.width, this.width, this.body, this.body, this.head, this.head, this.pitch, this.pitch, this.strike, this.strike);
        try {
            what.run();
        } finally {
            somebody.tickCount = age;
            somebody.hurtTime = hurt;
            somebody.deathTime = death;
            set(somebody, before);
        }
    }

    private static void set(LivingEntity somebody, float... values) {
        somebody.animationPosition = values[0];
        somebody.animationSpeed = values[1];
        somebody.animationSpeedOld = values[2];
        somebody.yBodyRot = values[3];
        somebody.yBodyRotO = values[4];
        somebody.yHeadRot = values[5];
        somebody.yHeadRotO = values[6];
        somebody.setXRot(values[7]);
        somebody.xRotO = values[8];
        somebody.attackAnim = values[9];
        somebody.oAttackAnim = values[10];
    }
}
