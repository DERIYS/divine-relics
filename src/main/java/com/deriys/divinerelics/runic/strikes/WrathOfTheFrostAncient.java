package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.RunicAct;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A beam of ice out of the axe, as long as the button is held. It goes through everybody in line, freezes them, and ends with a blast. */
public final class WrathOfTheFrostAncient extends Strike {
    public static final int BEGINS = 20;
    public static final double REACH = 12.0D;
    private static final int PULSE = 5;
    private static final double WIDE = 0.4D;
    /** After so many ticks in the beam somebody is frozen solid. */
    private static final int COLD_ENOUGH = 34;
    private static final int FREEZES = 45;

    private final Map<Integer, Integer> cold = new HashMap<>();

    /** How far the beam gets, until a wall. */
    public static double reach(Player player) {
        Vec3 eye = player.getEyePosition();
        return player.level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation().distanceTo(eye);
    }

    @Override
    public void tick(int x) {
        if (x >= BEGINS && x <= RunicAct.BEAM_ENDS) {
            boolean pulse = x > BEGINS + 1 && (x - BEGINS) % PULSE == 0;
            Vec3 look = this.player.getLookAngle();
            for (LivingEntity target : this.inTheBeam()) {
                int chill = this.cold.merge(target.getId(), 1, Integer::sum);
                if (pulse) {
                    Vec3 push = Frozen.isFrozen(target) ? Vec3.ZERO : look.multiply(0.07D, 0.0D, 0.07D);
                    if (this.wielder.hit(target, RunicSettings.WRATH_BEAM.get(), Wielder.Element.FROST, push)) {
                        Frozen.slow(target, 40);
                        if (chill >= COLD_ENOUGH) {
                            this.wielder.freeze(target, FREEZES);
                        }
                        this.wielder.tell(RunicEvent.Kind.BEAM_HITS, target, look, 0);
                    }
                }
            }
        } else if (x == RunicAct.BEAM_ENDS + 1) {
            this.blast();
        }
    }

    private void blast() {
        Vec3 look = this.player.getLookAngle();
        List<LivingEntity> targets = this.inTheBeam();
        Vec3 place = targets.isEmpty() ? this.player.getEyePosition().add(look.scale(Math.min(9.0D, reach(this.player)))) : targets.get(0).position().add(0.0D, targets.get(0).getBbHeight() * 0.55D, 0.0D);
        this.wielder.tell(RunicEvent.Kind.BEAM_BLAST, place, look, 0);
        for (LivingEntity target : targets) {
            if (this.wielder.hit(target, RunicSettings.WRATH_BLAST.get(), Wielder.Element.FROST, new Vec3(look.x * 0.34D, 0.22D, look.z * 0.34D))) {
                Frozen.slow(target, 60);
                this.wielder.freeze(target, FREEZES);
            }
        }
    }

    /** Everybody the beam goes through, the nearest first. */
    private List<LivingEntity> inTheBeam() {
        Vec3 eye = this.player.getEyePosition();
        Vec3 end = eye.add(this.player.getLookAngle().scale(reach(this.player)));
        AABB room = new AABB(eye, end).inflate(1.0D);
        return this.player.level.getEntitiesOfClass(LivingEntity.class, room, target -> this.wielder.canHit(target) && isMet(target.getBoundingBox().inflate(WIDE, 0.2D, WIDE), eye, end))
                .stream().sorted((a, b) -> Double.compare(a.distanceToSqr(this.player), b.distanceToSqr(this.player))).toList();
    }

    private static boolean isMet(AABB box, Vec3 from, Vec3 to) {
        return box.contains(from) || box.clip(from, to).isPresent();
    }
}
