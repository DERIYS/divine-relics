package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.IceSheet;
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

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** A beam of ice out of the axe, as long as the button is held. It stops at the first enemy in its way, freezes them, and ends with a blast. */
public final class WrathOfTheFrostAncient extends Strike {
    public static final int BEGINS = 20;
    public static final double REACH = 12.0D;
    /** Every so often the ground freezes over where the beam ends, if it gets close to it. */
    public static final int FREEZES_GROUND = 6;
    public static final double CLOSE_TO_GROUND = 0.3D;
    public static final IceSheet ICE_AT_THE_END = IceSheet.round(1.05D, 60.0D);
    public static final IceSheet ICE_AT_FEET = IceSheet.round(1.3D, 56.0D);
    public static final IceSheet ICE_OF_THE_BLAST = IceSheet.round(1.9D, 80.0D);
    /** The blast freezes the ground only if it is not higher above it. */
    public static final double BLAST_ABOVE_GROUND = 2.4D;
    private static final int PULSE = 5;
    private static final double WIDE = 0.4D;
    private static final double INTO_THE_BODY = 0.2D;
    /** After so many ticks in the beam somebody is frozen solid. */
    private static final int COLD_ENOUGH = 34;
    private static final int FREEZES = 45;

    private static final int NOBODY = -1;

    private final Map<Integer, Integer> cold = new HashMap<>();
    private int met = NOBODY;

    /** Whom the beam meets first. */
    @Nullable
    private LivingEntity target() {
        LivingEntity target = BladesTargets.aim(this.player, REACH, WIDE);
        int id = target == null ? NOBODY : target.getId();
        if (id != this.met) {
            this.met = id;
            this.wielder.tell(new RunicEvent(RunicEvent.Kind.BEAM_MEETS, id, this.feet(), Vec3.ZERO, 0));
        }
        return target;
    }

    /**
     * How far the beam gets, until it meets somebody or a wall.
     *
     * @param met whom the server says it meets. They may have stepped aside since
     */
    public static double reach(Player player, @Nullable LivingEntity met) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double wall = player.level.clip(new ClipContext(eye, eye.add(look.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation().distanceTo(eye);
        if (met == null || !met.isAlive()) {
            return wall;
        }
        AABB body = met.getBoundingBox();
        if (body.contains(eye)) {
            return INTO_THE_BODY;
        }
        Vec3 end = eye.add(look.scale(REACH + 1.0D));
        double beside = body.getCenter().subtract(eye).dot(look); // the beam only touches them
        return body.clip(eye, end).map(place -> place.distanceTo(eye) + INTO_THE_BODY).orElse(beside > 0.0D && body.inflate(WIDE).clip(eye, end).isPresent() ? beside : wall);
    }

    @Override
    public void tick(int time) {
        if (time >= BEGINS && time <= RunicAct.BEAM_ENDS) {
            boolean pulse = time > BEGINS + 1 && (time - BEGINS) % PULSE == 0;
            Vec3 look = this.player.getLookAngle();
            LivingEntity target = this.target();
            if (time % FREEZES_GROUND == 2) {
                this.freezeGround(this.player.getEyePosition().add(look.scale(reach(this.player, target))), ICE_AT_THE_END, CLOSE_TO_GROUND);
            }
            if (target == null) {
                return;
            }
            int chill = this.cold.merge(target.getId(), 1, Integer::sum);
            if (pulse) {
                Vec3 push = Frozen.isFrozen(target) ? Vec3.ZERO : look.multiply(0.07D, 0.0D, 0.07D);
                if (this.wielder.hit(target, RunicSettings.WRATH_BEAM.get(), Wielder.Element.FROST, push)) {
                    Frozen.slow(target, 40);
                    if (chill >= COLD_ENOUGH) {
                        this.wielder.freeze(target, FREEZES);
                    }
                    this.wielder.tell(RunicEvent.Kind.BEAM_HITS, target, look, 0);
                    ICE_AT_FEET.lay(this.wielder, this.wielder.onGround(target.position()), look);
                }
            }
        } else if (time == RunicAct.BEAM_ENDS + 1) {
            this.blast();
        }
    }

    private void freezeGround(Vec3 place, IceSheet ice, double highest) {
        Vec3 ground = this.wielder.onGround(place);
        if (place.y - ground.y < highest) {
            ice.lay(this.wielder, ground, this.ahead());
        }
    }

    private void blast() {
        Vec3 look = this.player.getLookAngle();
        LivingEntity target = this.target();
        Vec3 place = target == null ? this.player.getEyePosition().add(look.scale(Math.min(9.0D, reach(this.player, null)))) : target.position().add(0.0D, target.getBbHeight() * 0.55D, 0.0D);
        this.wielder.tell(RunicEvent.Kind.BEAM_BLAST, place, look, 0);
        this.freezeGround(place, ICE_OF_THE_BLAST, BLAST_ABOVE_GROUND);
        if (target != null && this.wielder.hit(target, RunicSettings.WRATH_BLAST.get(), Wielder.Element.FROST, new Vec3(look.x * 0.34D, 0.22D, look.z * 0.34D))) {
            Frozen.slow(target, 60);
            this.wielder.freeze(target, FREEZES);
        }
    }
}
