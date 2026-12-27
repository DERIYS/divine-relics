package com.deriys.divinerelics.blades;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * What the Blades of Chaos of one player are doing. The server has one for everybody who uses them, and so has every client that sees them. They all follow the same
 * {@link BladesAction}s; who may do what is up to {@link BladesControl} on the player's own client and {@link BladesServer} on the server.
 */
public final class BladesFight {
    public enum Kind {
        CUTS, PULL, FLY, MISS, WHEEL,
        /** Something that is not up to the blades themselves, see {@link Guest}. */
        GUEST
    }

    /** An attack that the blades perform but do not decide about: a runic one. */
    public interface Guest {
        Motion motion();

        double time();

        double before();

        double duration();

        float yaw();

        float yaw(float partialTick);

        /**
         * Whether the player can do something else again, while the blades are still on their way back.
         *
         * @param early how many ticks before that it counts already
         */
        boolean isFree(int early);

        default boolean isFree() {
            return this.isFree(0);
        }
    }

    /** How far a target may be away from a hook, and how close it counts at least. */
    public static final double REACH = 14.0D;
    private static final double NEAREST = 2.4D;
    /** Half of the charge comes from cuts that hit, the other half from more of them or from a pull. */
    private static final float PER_CUT = 0.1F;
    private static final float HALF = 0.5F;
    private static final float PER_HOOK = 0.2F;
    /** How the fire goes out when the blades hurt nobody any more: in ten steps, 5 seconds in all. */
    private static final int DYING_STEPS = 10;
    private static final int DYING_STEP_TICKS = 10;
    /** This many of the five have to hit for a finished streak to count as a whole one. */
    private static final int ENOUGH_HITS = 3;
    /** How fast a blade goes on for a moment after it has cut into somebody. */
    private static final double CAUGHT = 0.34D;
    private static final int OVERTIME = 40;

    /** Whether this one counts the charge. The clients only show what the server tells them. */
    private final boolean counts;
    @Nullable
    private Act act;
    private int idle;
    private int hookWait;
    private int wheelWait;
    private float cuts;
    private float pulls;
    private float streak;
    private float pending;
    /** For how many ticks the blades have not hurt anybody. */
    private int sinceHurt;

    public BladesFight(boolean counts) {
        this.counts = counts;
    }

    /** One attack, from the first movement until the blades are ready again. */
    public static final class Act {
        public final Kind kind;
        private double time;
        private double before;
        private boolean fresh = true;
        private int pause;
        // the five cuts
        private int cut = 1;
        private boolean back;
        private boolean finished;
        private int caught;
        /** One bit for each cut that has hit somebody. */
        private int landed;
        private int waited;
        // hook, wheel
        private int target = -1;
        private double far;
        private int letGo;
        private boolean stopped;
        @Nullable
        private Vec3 place;
        private float yaw;
        @Nullable
        private final Guest guest;

        private Act(Kind kind) {
            this(kind, null);
        }

        private Act(Kind kind, @Nullable Guest guest) {
            this.kind = kind;
            this.guest = guest;
        }

        /** In ticks since the attack began. */
        public double time() {
            return this.time;
        }

        /** The same a tick ago. */
        public double before() {
            return this.before;
        }

        /** Whether this moment came in the last tick. */
        public boolean passed(double tick) {
            return this.before < tick && this.time >= tick;
        }

        public int cut() {
            return this.cut;
        }

        /** The streak is over, the blades are on their way back. */
        public boolean isGoingBack() {
            return this.back;
        }

        public boolean isHook() {
            return this.kind == Kind.PULL || this.kind == Kind.FLY;
        }

        public int target() {
            return this.target;
        }

        public double far() {
            return this.far;
        }

        /** When the button was let go, 0 if it was not yet. */
        public int letGo() {
            return this.letGo;
        }

        /** The wheel was let go too early. */
        public boolean isStopped() {
            return this.stopped;
        }

        /** The wheel strikes, and nothing can stop it any more. */
        public boolean isStriking() {
            return this.kind == Kind.WHEEL && this.letGo > 0 && !this.stopped;
        }

        /**
         * The blow has landed, or will not come any more: from now on the player can walk, run, jump and turn as they like, while the blades go back into their ready position.
         * Only the five cuts take the player along to the end.
         */
        public boolean isFree() {
            return switch (this.kind) {
                case GUEST -> this.guest.isFree();
                case CUTS -> false;
                case PULL, FLY -> this.isUnhooked(0);
                case MISS -> this.time >= Timing.MISS_COMES_BACK;
                case WHEEL -> this.letGo > 0 && (this.stopped || this.time >= Timing.strikes(this.letGo));
            };
        }

        /** The second blade of a hook has cut, or the button was let go: nothing keeps the player from the next attack. */
        private boolean isUnhooked(int early) {
            return this.isHook() && this.time >= (this.letGo > 0 ? this.letGo : Timing.secondCuts(this.kind == Kind.FLY, this.far)) - early;
        }

        /** Where the attack goes out from if it does not turn with the player. */
        @Nullable
        public Vec3 place() {
            return this.place;
        }

        public float yaw() {
            return this.guest == null ? this.yaw : this.guest.yaw();
        }

        /** The same between two ticks. */
        public float yaw(float partialTick) {
            return this.guest == null ? this.yaw : this.guest.yaw(partialTick);
        }

        /** The target moves, and the player keeps facing it. */
        public void face(Vec3 from, Vec3 to) {
            if (from.distanceToSqr(to) > 0.25D) {
                this.yaw = (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
            }
        }

        public double duration() {
            return switch (this.kind) {
                case GUEST -> this.guest.duration();
                case CUTS -> !this.back || this.cut >= Timing.CUTS ? Timing.ALL_CUTS : Timing.cutEnd(this.cut) + Timing.BLADES_BACK;
                case PULL, FLY -> Timing.hookDuration(this.kind == Kind.FLY, this.far, this.letGo);
                case MISS -> Timing.MISS;
                case WHEEL -> this.letGo <= 0 ? Timing.LONGEST_SPIN + OVERTIME : this.stopped ? Timing.stopDuration(this.letGo) : Timing.strikeDuration(this.letGo);
            };
        }

        /** The movement that belongs to it. */
        public Motion motion() {
            return switch (this.kind) {
                case GUEST -> this.guest.motion();
                case CUTS -> Motions.cuts(this.back ? this.cut : Timing.CUTS);
                case PULL -> Motions.pull(this.far, this.letGo);
                case FLY -> Motions.fly(this.far, this.letGo);
                case MISS -> Motions.miss();
                case WHEEL -> this.letGo <= 0 ? Motions.spin() : this.stopped ? Motions.wheelStopped(this.letGo) : Motions.wheel(this.letGo, this.target >= 0);
            };
        }

        void tick() {
            if (this.guest != null) { // it has gone on already
                this.before = this.guest.before();
                this.time = this.guest.time();
                return;
            }
            this.before = this.time;
            if (this.fresh) {
                this.fresh = false;
                return;
            }
            if (this.pause > 0) {
                this.pause--;
                return;
            }
            double pace = 1.0D;
            if (this.caught > 0) {
                this.caught--;
                pace = CAUGHT;
            }
            if (this.kind == Kind.CUTS && !this.back && this.cut < Timing.CUTS && this.time + pace >= Timing.cutEnd(this.cut)) {
                double end = Timing.cutEnd(this.cut); // swings out a little while it waits for the next click
                this.time = Math.max(end, Math.min(end + 0.7D, this.time + 0.14D));
                this.waited++;
            } else {
                this.time += pace;
                this.waited = 0;
            }
        }
    }

    // ---------------------------------------------------------------- questions

    /** {@code null} while the blades are ready. */
    @Nullable
    public Act act() {
        return this.act;
    }

    /** Whether nothing that the blades do keeps the player from something new. */
    public boolean isReady(int early) {
        return this.act == null || this.act.guest != null && this.act.guest.isFree(early) || this.act.isUnhooked(early);
    }

    /** Whether the hook does not have to wait, not even for its own blade that is still on the way back. */
    boolean mayHook(int early) {
        return this.hookWait <= early && (this.act == null || !this.act.isHook());
    }

    /** The same for a runic attack, which may also follow right after the last blow of another attack. */
    public boolean isReadyForRunes(int leeway) {
        return this.isReady(leeway) || this.act.isFree() || this.act.time >= this.act.duration() - leeway;
    }

    /** The blades perform a runic attack. Whatever they did before is over. */
    public void perform(Guest guest) {
        this.makeRoom();
        this.begin(new Act(Kind.GUEST, guest));
    }

    /** For how many ticks the blades have been ready. */
    int idle() {
        return this.idle;
    }

    public int hookWait() {
        return this.hookWait;
    }

    public int wheelWait() {
        return this.wheelWait;
    }

    public static int hookCooldown() {
        return DivineRelicsCommonConfig.BLADES_OF_CHAOS_HOOK_COOLDOWN.get();
    }

    public static int wheelCooldown() {
        return DivineRelicsCommonConfig.BLADES_OF_CHAOS_WHEEL_COOLDOWN.get();
    }

    /** The five cuts are waiting for a click, for so many ticks. */
    int waitedForClick() {
        return this.act == null ? 0 : this.act.waited;
    }

    /** Whether the next cut may begin in this tick. */
    boolean isCutOver() {
        return this.act != null && this.act.kind == Kind.CUTS && !this.act.fresh && this.act.time + (this.act.caught > 0 ? CAUGHT : 1.0D) >= Timing.cutEnd(this.act.cut);
    }

    // ---------------------------------------------------------------- what happens

    /** Follows an action without asking whether it is allowed. */
    public void follow(BladesAction action) {
        switch (action.type()) {
            case CUTS -> {
                this.makeRoom();
                this.begin(new Act(Kind.CUTS));
            }
            case CUT -> {
                if (this.act != null && this.act.kind == Kind.CUTS && this.act.cut < Timing.CUTS) {
                    this.act.back = false;
                    this.act.cut++;
                    this.act.waited = 0;
                }
            }
            case BACK -> {
                if (this.act != null && this.act.kind == Kind.CUTS) {
                    this.act.back = true;
                    this.act.time = Math.max(this.act.time, Timing.cutEnd(this.act.cut));
                    this.streak = 0.0F;
                }
            }
            case PULL, FLY, MISS -> {
                Act hook = new Act(action.type() == BladesAction.Type.PULL ? Kind.PULL : action.type() == BladesAction.Type.FLY ? Kind.FLY : Kind.MISS);
                hook.target = action.target();
                hook.far = Mth.clamp(Motions.rounded(action.far()), NEAREST, REACH + 0.6D);
                hook.place = action.place();
                hook.yaw = action.yaw();
                if (this.act != null && this.act.isHook()) { // the server knows better whether the target is a heavy one
                    hook.time = this.act.time;
                    hook.before = this.act.before;
                    hook.fresh = false;
                }
                this.begin(hook);
            }
            case LET_GO -> {
                if (this.act != null && this.act.isHook()) {
                    this.act.letGo = Math.max(1, action.tick());
                    this.pending = 0.0F;
                }
            }
            case WHEEL -> {
                this.makeRoom();
                this.begin(new Act(Kind.WHEEL));
            }
            case STRIKE, STOP -> {
                if (this.act != null && this.act.kind == Kind.WHEEL) {
                    this.act.letGo = Mth.clamp(action.tick(), 1, Timing.LONGEST_SPIN);
                    this.act.time = this.act.letGo;
                    this.act.before = Math.min(this.act.before, this.act.time);
                    this.act.stopped = action.type() == BladesAction.Type.STOP;
                    if (!this.act.stopped) {
                        this.act.target = action.target();
                        this.act.place = action.place();
                        this.act.yaw = action.yaw();
                    }
                }
            }
            case RESET -> this.cancel();
        }
    }

    private void begin(Act act) {
        this.act = act;
        this.idle = 0;
    }

    /** One tick. */
    public void tick() {
        this.hookWait = Math.max(0, this.hookWait - 1);
        this.wheelWait = Math.max(0, this.wheelWait - 1);
        this.dieDown();
        if (this.act == null) {
            this.idle++;
            return;
        }
        this.act.tick();
        if (this.act.kind == Kind.CUTS && this.act.cut == Timing.CUTS && !this.act.finished && this.act.time >= Timing.cutEnd(Timing.CUTS)) {
            this.act.finished = true;
            this.act.back = true;
            if (this.counts) {
                this.cuts = Math.min(1.0F, this.cuts + (Integer.bitCount(this.act.landed) >= ENOUGH_HITS ? HALF : this.streak));
                this.streak = 0.0F;
            }
        }
        if (this.act.time >= this.act.duration()) {
            this.finish();
        }
    }

    /** The blades are ready again. Only now the waiting time begins, and only for this attack. */
    void finish() {
        if (this.act == null) {
            return;
        }
        if (this.act.isHook() || this.act.kind == Kind.MISS) {
            this.hookWait = hookCooldown();
        } else if (this.act.kind == Kind.WHEEL && !this.act.stopped) {
            this.wheelWait = wheelCooldown();
        }
        this.act = null;
        this.pending = 0.0F;
        this.idle = 0;
    }

    /** Another attack takes over. A hook rests as long as if its blades had come back first, or the next one would come sooner with a click in between. */
    private void makeRoom() {
        int back = this.act != null && this.act.isHook() ? Math.max(0, Mth.ceil(this.act.duration() - this.act.time)) : 0;
        this.finish();
        if (back > 0) {
            this.hookWait += back;
        }
    }

    /** Everything stops at once, for example because the player holds something else now. */
    public void cancel() {
        this.streak = 0.0F;
        this.finish();
    }

    // ---------------------------------------------------------------- hits, and the charge

    /** A cut has hit somebody: the blade is held back for a moment. Only the first one it hits does that. */
    public boolean cutHits(int cut) {
        if (this.act == null || (this.act.landed & 1 << cut) != 0) {
            return false;
        }
        this.hurtSomebody();
        this.act.landed |= 1 << cut;
        this.act.caught = cut == Timing.CUTS ? 2 : 1;
        if (this.counts) {
            this.streak = Math.min(HALF, this.streak + PER_CUT);
        }
        return true;
    }

    void hookHits() {
        this.hurtSomebody();
        this.pending = Math.min(PER_HOOK, HALF - this.pulls);
    }

    /** The second blade has hit. Pulls make up one half of the charge at most. */
    public void secondHits() {
        this.hurtSomebody();
        if (this.counts) {
            this.pending = 0.0F;
            this.pulls = HALF;
        }
        if (this.act != null && this.act.isHook()) {
            this.act.pause = 1;
        }
    }

    /** The blades have hurt somebody, with a cut, the hook or an explosion: the fire has new food. */
    void hurtSomebody() {
        this.sinceHurt = 0;
    }

    /** Without new hits the fire goes out, evenly in {@link #DYING_STEPS} steps, however much of it there was. A wheel that is turning keeps what is left. */
    private void dieDown() {
        int keeps = DivineRelicsCommonConfig.BLADES_OF_CHAOS_CHARGE_TIME.get();
        boolean isTurning = this.act != null && this.act.kind == Kind.WHEEL && !this.act.stopped;
        if (!isTurning || this.sinceHurt < keeps) {
            this.sinceHurt++;
        }
        int dying = this.sinceHurt - keeps;
        if (!this.counts || keeps <= 0 || isTurning || dying <= 0 || dying % DYING_STEP_TICKS != 0) {
            return;
        }
        int stepsLeft = Math.max(0, DYING_STEPS - dying / DYING_STEP_TICKS);
        float left = stepsLeft / (stepsLeft + 1.0F);
        this.cuts *= left;
        this.pulls *= left;
        this.streak *= left;
    }

    /** How far the fire has climbed up the blades, from 0 to 1. */
    public float charge() {
        return Math.min(1.0F, this.cuts + this.pulls + this.streak + this.pending);
    }

    /** Full: two times five cuts, or five cuts and one pull. */
    public boolean isCharged() {
        return this.cuts + this.pulls > 0.999F;
    }

    /** The player was hit, or the wheel has used it up. */
    void loseCharge() {
        this.cuts = 0.0F;
        this.pulls = 0.0F;
        this.streak = 0.0F;
        this.pending = 0.0F;
    }

    /** On the clients, which only show it. */
    public void showCharge(float charge, boolean full) {
        this.loseCharge();
        this.cuts = full ? 1.0F : Math.min(charge, 0.99F);
    }
}
