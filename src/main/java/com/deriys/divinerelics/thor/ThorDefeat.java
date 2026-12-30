package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.init.DREntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;

/**
 * Thor does not die. The last blow brings him down on one knee, he gets up, says "Consider your blood debt paid", walks away, says "Be seeing ya" over his shoulder, and shoots up into
 * the sky. For the game he is dead all that time, so nobody can fight him any more.
 * <p>
 * The server says how it begins and when. Everything else follows from that on both sides: his movement, his voice, which way he turns, and where he leaves the ground, which is where
 * his things are left behind.
 */
public final class ThorDefeat {
    /** How it begins. After {@link #GETS_UP} all of them are the same. */
    public enum Way {
        NONE(""),
        /** Struck while he stands on the ground: he stumbles, and his knee gives way. */
        STANDING("defeat"),
        /** He is still down on his knee from his arrival, and stays there. */
        KNEELING("defeat_on_one_knee"),
        /** Struck in the air. The rest waits until he is on the ground. */
        FALLING("defeat_in_the_air"),
        LANDED("defeat_landing");

        private static final Way[] VALUES = values();
        private final String animation;

        Way(String animation) {
            this.animation = animation;
        }
    }

    // His movement is laid on the recording of his voice, thor_death_sound: ticks since both began (blockbench/remodel/thor_death).
    /** Mjölnir leaps from his belt into his hand and holds him up. */
    private static final int DRAWS_MJOLNIR = 9;
    /** So long everybody stays on his knee. */
    private static final double GETS_UP = 36.8D;
    /** If it was flying, he calls it once more, and catches it when the music is loudest. */
    private static final int MJOLNIR_SETS_OFF = 53;
    private static final int CATCHES_MJOLNIR = 70;
    /** Then his snap is heard: it sets off when that is over. */
    private static final int CALLS_MJOLNIR = MJOLNIR_SETS_OFF - ThrownMjolnir.AFTER_THE_SNAP + 1;
    /** He jumps off, and is gone in the clouds. */
    public static final int LEAVES = 242;
    public static final int GONE = 258;
    /** A bit later for the server, so that everybody has seen it. */
    private static final int REMOVED = GONE + 10;
    /** He flies away there, seen from where he looks: behind his left shoulder. */
    private static final float FLIES = -142.0F;
    /** So long he falls at most, in ticks: below the world there is no ground. */
    private static final int LONGEST_FALL = 100;
    /** Whoever comes so many ticks later sees the rest of it, but does not hear his voice: a recording can only begin at its beginning. */
    private static final int LATE = 10;
    /** Whom a client has known for longer than this has not just come into view. He himself and what the server knows about him come one after the other. */
    private static final int KNOWN = 5;
    /** So many ticks before his movement his voice begins: what the game plays is heard 0.05 to 0.06 seconds later (measured in the game), and he has to move with what is heard. */
    private static final int VOICE_AHEAD = 1;
    /** That is why everything is seen so many ticks after the server has said how it begins. The server waits as long, or his things would lie there before he jumps off. */
    private static final int SEEN_LATER = 1 + VOICE_AHEAD;
    /** On a client he comes down a moment after the server has said so. */
    private static final int LANDS_LATER = 2;
    /** Where his left hand is when he catches Mjölnir: ahead, to the right, up. */
    private static final double[] HAND = {1.41D, -1.01D, 2.27D};
    /** So far away he looks for somebody to talk to if nobody has beaten him, in blocks. */
    private static final double HEARD = 64.0D;

    private final ThorEntity thor;
    private final DefeatStance stance = new DefeatStance();
    private Way way = Way.NONE;
    /** Whether Mjölnir was not with him. */
    private boolean withoutMjolnir;
    /** Whom he talks to, or -1. */
    private int partner = -1;
    /** The game time at which it began on the server. */
    private int start;
    /** Client: his age at that moment, if it had been seen from the beginning. */
    private int startAge;
    private boolean isSeenFromTheBeginning;
    /** Client: the movement that is being shown. */
    private String shown = "";

    /** Server: with what he was beaten, as long as his things have not been left behind. */
    @Nullable
    private DamageSource blow;
    private boolean isBeatenByPlayer;
    /** Server: the storm of the fight is still there. */
    private boolean storm;
    /** Server: he comes out of a saved world, where nobody waits for the rest any more. */
    private boolean isOver;
    /** Server: how he flies on if he was struck in the air. */
    private Vec3 falls = Vec3.ZERO;

    public ThorDefeat(ThorEntity thor) {
        this.thor = thor;
    }

    // ---------------------------------------------------------------- the server

    /** The last blow. @param kneels whether he is still down on his knee from his arrival */
    public void begin(DamageSource blow, boolean kneels) {
        this.withoutMjolnir = !this.thor.hasMjolnir();
        this.partner = this.findPartner(blow.getEntity());
        this.storm = true;
        this.falls = this.thor.getDeltaMovement();
        this.stance.begin(this.thor.yBodyRot);
        this.begin(kneels ? Way.KNEELING : this.thor.isOnGround() || this.isSwimming() ? Way.STANDING : Way.FALLING);
        if (this.withoutMjolnir && this.thor.hammer().findThrown() instanceof ThrownMjolnir hammer) {
            hammer.fallDown();
        }
    }

    private void begin(Way way) {
        this.way = way;
        this.start = (int) this.thor.level.getGameTime();
        CompoundTag tag = new CompoundTag();
        tag.putByte("Way", (byte) way.ordinal());
        tag.putInt("Start", this.start);
        tag.putInt("Partner", this.partner);
        tag.putBoolean("WithoutMjolnir", this.withoutMjolnir);
        this.thor.syncDefeat(tag);
    }

    /** He leaves something behind, but only when he goes. */
    public void owesLoot(DamageSource blow) {
        this.blow = blow;
        this.isBeatenByPlayer = blow.getEntity() instanceof Player;
    }

    public boolean owesLoot() {
        return this.blow != null;
    }

    private int findPartner(@Nullable Entity victor) {
        if (victor instanceof Player) {
            return victor.getId();
        }
        Player nearest = this.thor.level.getNearestPlayer(this.thor, HEARD);
        return nearest != null ? nearest.getId() : victor instanceof LivingEntity && victor != this.thor ? victor.getId() : -1;
    }

    private boolean isSwimming() {
        return this.thor.isInWater() || this.thor.isInLava();
    }

    /** Every tick, on both sides. */
    public void tick() {
        if (this.thor.level.isClientSide) {
            if (this.isOn()) {
                this.turn();
            }
            return;
        }
        if (!this.isOn()) { // he comes out of a saved world
            this.isOver = true;
        }
        if (this.isOver) {
            this.thor.remove(Entity.RemovalReason.KILLED);
            return;
        }
        int tick = (int) this.thor.level.getGameTime() - this.start - SEEN_LATER;
        if (this.way == Way.FALLING) {
            if (tick >= 0 && !this.withoutMjolnir) {
                this.thor.setHasMjolnirInHands(true);
            }
            this.falls = new Vec3(this.falls.x * 0.91D, Math.min(this.falls.y, this.thor.getDeltaMovement().y), this.falls.z * 0.91D); // as Minecraft lets everybody fly on, but nobody pushes him any more
            this.thor.setDeltaMovement(this.falls);
            if (tick > -SEEN_LATER && (this.thor.isOnGround() || this.isSwimming() || tick >= LONGEST_FALL)) {
                this.begin(Way.LANDED);
                tick = -SEEN_LATER;
            }
        } else {
            Vec3 movement = this.thor.getDeltaMovement();
            this.thor.setDeltaMovement(0.0D, Math.min(0.0D, movement.y), 0.0D); // no blow and no water moves him any more
        }
        this.turn();
        this.thor.setYRot(this.stance.yaw());
        if (this.way == Way.FALLING) {
            return;
        }
        if (tick >= DRAWS_MJOLNIR && !this.withoutMjolnir) {
            this.thor.setHasMjolnirInHands(true);
        }
        if (this.thor.waitsForMjolnir()) {
            this.tickMjolnir(tick);
        }
        if (tick >= LEAVES) {
            this.leave();
        }
        if (tick >= REMOVED) {
            this.thor.remove(Entity.RemovalReason.KILLED);
        }
    }

    private void tickMjolnir(int tick) {
        Entity hammer = this.thor.hammer().findThrown();
        if (tick >= CATCHES_MJOLNIR) {
            this.thor.hammer().catchIt(hammer);
        } else if (tick >= CALLS_MJOLNIR && hammer instanceof ThrownMjolnir mjolnir) {
            mjolnir.call();
        }
    }

    /** How many ticks Mjölnir has to come back, once it has set off. */
    public int ticksUntilCatch() {
        return CATCHES_MJOLNIR - MJOLNIR_SETS_OFF - 1;
    }

    /** Whether his hammer lies there because he is beaten, or is on its way to him for the last time. */
    public boolean isWaitingForMjolnir() {
        return this.isOn() && !this.isOver && this.thor.waitsForMjolnir();
    }

    /** Where he catches it. */
    public Vec3 catchingHand() {
        return this.stance.place(HAND[0], HAND[1], HAND[2], this.thor.position());
    }

    /** He jumps off: what he owes stays there, and the storm goes with him. */
    private void leave() {
        this.endStorm();
        this.leaveLoot(this.takeOff());
    }

    private void leaveLoot(Vec3 place) {
        if (this.blow != null) {
            DamageSource source = this.blow;
            this.blow = null; // first, or it would be left behind twice if somebody removes him because of that
            this.thor.dropLootAt(place, source, this.isBeatenByPlayer);
        }
    }

    /** The place on the ground from which he shoots up into the sky, or this side of a wall that is in between. */
    public Vec3 takeOff() {
        Vec3 feet = this.thor.position();
        Vec3 place = this.stance.body(LEAVES / 20.0D, feet);
        Vec3 chest = feet.add(0.0D, 1.3D, 0.0D);
        BlockHitResult wall = this.thor.level.clip(new ClipContext(chest, new Vec3(place.x, chest.y, place.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.thor));
        if (wall.getType() != HitResult.Type.MISS) {
            place = wall.getLocation().add(chest.subtract(wall.getLocation()).multiply(1.0D, 0.0D, 1.0D).normalize().scale(0.3D));
        }
        return new Vec3(place.x, feet.y + this.stance.shift(1.0F).y + 0.1D, place.z);
    }

    private void endStorm() {
        if (this.storm && this.thor.level instanceof ServerLevel level) {
            this.storm = false;
            if (level.getEntities(DREntityTypes.THOR.get(), LivingEntity::isAlive).isEmpty()) { // it may be that of another one by now
                level.setWeatherParameters(0, 0, false, false);
            }
        }
    }

    /** Somebody removes him before he has left. */
    public void onRemoved(Entity.RemovalReason reason) {
        if (this.isOn() && reason.shouldDestroy() && !this.thor.level.isClientSide) {
            this.leave();
        }
    }

    /** The place where he is is not loaded any more. His things wait for whoever comes back, but the storm must not rage for ever. */
    public void onUnloaded() {
        if (this.isOn()) {
            this.endStorm();
        }
    }

    public void save(CompoundTag tag) {
        if (this.isOn()) {
            CompoundTag defeat = new CompoundTag();
            defeat.putBoolean("OwesLoot", this.owesLoot());
            defeat.putBoolean("BeatenByPlayer", this.isBeatenByPlayer);
            defeat.putBoolean("Storm", this.storm);
            tag.put("Defeat", defeat);
        }
    }

    /** Nobody waits for the rest of it any more: he is gone in the next tick, and what he owes lies there. */
    public void load(CompoundTag tag) {
        if (tag.contains("Defeat", Tag.TAG_COMPOUND)) {
            CompoundTag defeat = tag.getCompound("Defeat");
            this.way = Way.STANDING;
            this.isOver = true;
            this.stance.begin(this.thor.getYRot());
            this.blow = defeat.getBoolean("OwesLoot") ? DamageSource.GENERIC : null;
            this.isBeatenByPlayer = defeat.getBoolean("BeatenByPlayer");
            this.storm = defeat.getBoolean("Storm");
        }
    }

    // ---------------------------------------------------------------- the clients

    /** The server has said how it goes on. */
    public void follow(CompoundTag tag) {
        Way next = Way.VALUES[Mth.clamp(tag.getByte("Way"), 0, Way.VALUES.length - 1)];
        if (next == Way.NONE) {
            return;
        }
        int late = (int) this.thor.level.getGameTime() - tag.getInt("Start");
        // Whoever has seen him before hears of it at once. If that seems late, it is only because the server has been slow, and the time of the world here has run ahead of it.
        this.isSeenFromTheBeginning = this.thor.tickCount > KNOWN || late <= LATE;
        // His voice begins in the next tick. From then on nothing counts but his age here: the time of the world jumps now and then.
        this.startAge = this.thor.tickCount + (!this.isSeenFromTheBeginning ? SEEN_LATER - late : SEEN_LATER + (next == Way.LANDED ? LANDS_LATER : 0));
        if (!this.isOn()) {
            this.stance.begin(this.thor.yBodyRot);
        }
        this.way = next;
        this.partner = tag.getInt("Partner");
        this.withoutMjolnir = tag.getBoolean("WithoutMjolnir");
    }

    /** Whether his voice begins in this tick, on a client. */
    public boolean beginsToSpeak() {
        return this.isOn() && this.way != Way.FALLING && this.isSeenFromTheBeginning && this.thor.tickCount == this.startAge - VOICE_AHEAD;
    }

    /** Which movement belongs to this moment, and from which of its ticks on it has to be played. */
    public void animate(SyncedAnimationController<?> controller, float partialTick) {
        double tick = 20.0D * this.seconds(partialTick);
        Way now = this.wayAt(partialTick);
        if (tick < 0.0D && now != Way.FALLING) {
            return; // whatever he was doing goes on until then, or he would be ahead of his voice to the end
        }
        boolean joins = tick >= GETS_UP && now != Way.FALLING;
        String animation = (joins ? Way.STANDING : now).animation;
        if (this.withoutMjolnir && (joins || now == Way.STANDING || now == Way.LANDED)) {
            animation += "_without_mjolnir";
        }
        if (animation.equals(this.shown)) {
            return;
        }
        // Whoever was on his knee is in the same pose there. He comes down on it so fast that hips and legs have to follow at once.
        boolean goesOn = joins && !this.shown.isEmpty();
        controller.setFading(goesOn ? Fading.QUICK : now == Way.LANDED ? Fading.LANDING : Fading.OUT_OF_THE_FIGHT);
        this.shown = animation;
        controller.playFrom(new AnimationBuilder().addAnimation("animation.thor." + animation, now == Way.FALLING ? ILoopType.EDefaultLoopTypes.LOOP : ILoopType.EDefaultLoopTypes.PLAY_ONCE), Math.max(0.0D, tick));
    }

    /** What was swinging carries on for a while when he is struck: arms and hammer longest, legs least. */
    private enum Fading implements SyncedAnimationController.Fading {
        OUT_OF_THE_FIGHT(10.0D, 8.0D, 6.0D), LANDING(4.0D, 4.0D, 1.2D), QUICK(2.0D, 2.0D, 2.0D);

        private final double arms;
        private final double trunk;
        private final double legs;

        Fading(double arms, double trunk, double legs) {
            this.arms = arms;
            this.trunk = trunk;
            this.legs = legs;
        }

        private static boolean isArm(String bone) {
            return bone.contains("arm") || bone.contains("hand") || bone.contains("grip") || bone.contains("plate");
        }

        private static boolean isTrunk(String bone) {
            return bone.equals("upper") || bone.equals("neck") || bone.equals("head");
        }

        @Override
        public double ticks(String bone) {
            return isArm(bone) ? this.arms : isTrunk(bone) ? this.trunk : this.legs;
        }

        @Override
        public double fastest(String bone) {
            return isArm(bone) ? 0.62D : isTrunk(bone) ? 0.42D : 0.3D;
        }
    }

    /** Whether Mjölnir was flying when he was beaten, so that he has to call it. */
    public boolean isWithoutMjolnir() {
        return this.withoutMjolnir;
    }

    /** Where he is drawn, seen from the place where he was struck. */
    public Vec3 place(float partialTick) {
        return this.isOn() ? this.stance.shift(partialTick).add(this.flight(partialTick)) : Vec3.ZERO;
    }

    /** Where the middle of his body is. */
    public Vec3 body(float partialTick) {
        return this.stance.body(this.seconds(partialTick), this.thor.getPosition(partialTick)).add(this.flight(partialTick));
    }

    private Vec3 flight(float partialTick) {
        return ThorFall.rise(this.ticksSinceLeaving(partialTick), this.flightYaw());
    }

    public float flightYaw() {
        return this.stance.yaw() + FLIES;
    }

    /** Less than 0 as long as he is on the ground. */
    public double ticksSinceLeaving(float partialTick) {
        return this.isOn() && this.way != Way.FALLING ? 20.0D * this.seconds(partialTick) - LEAVES : Double.NEGATIVE_INFINITY;
    }

    public boolean isGone(float partialTick) {
        return this.ticksSinceLeaving(partialTick) >= GONE - LEAVES;
    }

    /** Where his voice comes from. */
    public Vec3 mouth() {
        return this.stance.eyes(this.seconds(0.0F), this.thor.position()).add(this.flight(0.0F));
    }

    // ---------------------------------------------------------------- both

    public boolean isOn() {
        return this.way != Way.NONE;
    }

    /** How far his movement is, in seconds. For a client it begins when that sees it begin, so that he moves with his voice. */
    public double seconds(float partialTick) {
        return ((this.thor.level.isClientSide ? this.thor.tickCount - this.startAge : (int) this.thor.level.getGameTime() - this.start - SEEN_LATER) + partialTick) / 20.0D;
    }

    /** How he was beaten. A client still sees him fall for a moment when he has landed. */
    public Way wayAt(float partialTick) {
        return this.way == Way.LANDED && this.seconds(partialTick) < 0.0D ? Way.FALLING : this.way;
    }

    public DefeatStance stance() {
        return this.stance;
    }

    /** The eyes of whoever has beaten him, or of whoever is nearest if they are not there any more. */
    @Nullable
    private Vec3 partnerEyes() {
        Entity partner = this.partner < 0 ? null : this.thor.level.getEntity(this.partner);
        if (partner == null || !partner.isAlive() || partner.isSpectator()) {
            partner = this.thor.level.getNearestPlayer(this.thor, HEARD);
        }
        return partner == null ? null : partner.getEyePosition();
    }

    private void turn() {
        double seconds = this.seconds(0.0F);
        Way now = this.wayAt(0.0F);
        if (now == Way.FALLING) {
            this.stance.fall(this.thor.position(), this.partnerEyes());
        } else {
            this.stance.tick(seconds, now == Way.STANDING, this.thor.position(), this.partnerEyes(), this::groundAt);
        }
    }

    /** What he can stand on there, at most a block higher or lower than where he was struck. Water does not carry him. */
    private double groundAt(Vec3 place) {
        Vec3 above = new Vec3(place.x, this.thor.getY() + 1.05D, place.z);
        BlockHitResult ground = this.thor.level.clip(new ClipContext(above, above.subtract(0.0D, 2.1D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.thor));
        return ground.getType() == HitResult.Type.MISS || ground.isInside() ? Double.NaN : ground.getLocation().y;
    }
}
