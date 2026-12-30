package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import com.deriys.divinerelics.util.GroundRun;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** The hammer is ripped up out of the ground, and Thor's own shockwave runs straight on. It strikes everybody once and leaves nothing behind. */
public final class RiftOfThrudheim extends Strike {
    public static final int RIPS = 28;
    public static final double HALF_WIDTH = 1.35D;
    private static final double AHEAD = 1.3D;
    private static final double TALL = 2.2D;
    /** So far from its beginning the wave strikes. After that it only runs out. */
    private static final double REACH = 22.0D;
    private static final int HOLDS = 26;
    private static final int BURNS = 50;

    /**
     * The front of the wave. It runs at full strength for a while, then like a wave on the shore: slower and lower. The server and every client move it by the same rules over the
     * same blocks, so nothing has to be sent while it runs.
     */
    public static final class Front {
        private static final int FULL = 16;
        private static final int OUT = 13;
        /** For how many ticks it runs if nothing stops it. */
        public static final int LASTS = FULL + OUT;
        private static final double SLOWS = 0.60D;
        private static final double STEP = 0.5D;

        private final GroundRun run = new GroundRun();
        private final Vec3 way;
        private Vec3 place;
        private int age;

        public Front(Vec3 place, Vec3 way) {
            this.place = place;
            this.way = way;
        }

        /** How far it has come after so many ticks, in blocks. */
        private static double far(int age) {
            double out = Mth.clamp(age - FULL, 0, OUT);
            return Math.min(age, FULL) + out - SLOWS * out * out / (2.0D * OUT);
        }

        /** @return whether it still runs after this tick */
        public boolean tick(Level level) {
            double far = far(this.age + 1) - far(this.age);
            this.age++;
            int steps = Math.max(1, Mth.ceil(far / STEP));
            for (int i = 0; i < steps; i++) {
                Vec3 next = this.run.step(level, this.place, this.way.scale(far / steps));
                if (next == null) {
                    return false;
                }
                this.place = next;
            }
            return this.age < LASTS;
        }

        public Vec3 place() {
            return this.place;
        }

        public Vec3 way() {
            return this.way;
        }

        /** Whether it was a wall that stopped it. */
        public boolean isAtWall() {
            return this.run.isAtWall();
        }

        /** How far it has run out, from 0 to 1. */
        public double over() {
            return Mth.clamp((double) (this.age - FULL) / OUT, 0.0D, 1.0D);
        }

        private boolean strikes() {
            return far(this.age) <= REACH;
        }
    }

    /** Where the hammer leaves the ground and the wave begins. */
    public static Vec3 place(Player player, float yaw) {
        return groundAhead(player, Wielder.ahead(yaw), AHEAD);
    }

    @Override
    public void tick(int time) {
        if (time == RIPS) {
            Front front = new Front(place(this.player, this.act.yaw()), this.ahead());
            Set<Integer> struck = new HashSet<>();
            this.wielder.tell(RunicEvent.Kind.RIFT_RUNS, front.place(), front.way(), 0);
            Lasting.start(this.wielder, () -> this.run(front, struck));
        }
    }

    private boolean run(Front front, Set<Integer> struck) {
        Vec3 before = front.place();
        boolean goesOn = front.tick(this.wielder.level());
        if (front.strikes()) {
            for (LivingEntity target : GroundRun.passed(this.wielder.level(), before, front.place(), front.way(), HALF_WIDTH, TALL,
                    target -> !struck.contains(target.getId()) && this.wielder.canHit(target) && this.wielder.reaches(front.place(), target))) {
                struck.add(target.getId());
                if (this.wielder.hit(target, RunicSettings.RIFT_WAVE.get(), Wielder.Element.LIGHTNING, front.way().scale(0.62D).add(0.0D, 0.46D, 0.0D))) {
                    this.wielder.zap(target, HOLDS, BURNS);
                    this.wielder.tell(RunicEvent.Kind.RIFT_HITS, target, front.way(), 0);
                }
            }
        }
        return goesOn;
    }
}
