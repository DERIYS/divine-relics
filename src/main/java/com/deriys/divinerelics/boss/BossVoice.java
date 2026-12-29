package com.deriys.divinerelics.boss;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * Server: what a great boss shouts. It is not in the recordings of its attacks, so that they do not always sound the same: every attack has its moments for a shout, and chance decides each time
 * which one it is. It never shouts outside its attacks, and never two things at once.
 */
public final class BossVoice {
    /** Heard as far away as its attacks. */
    private static final float FAR = 2.0F;
    private static final DoubleSupplier ALWAYS = () -> 1.0D;

    /**
     * One thing it can shout.
     *
     * @param event of which there can be several recordings
     * @param lasts for so many ticks it does not shout anything else: as long as the longest recording
     */
    public record Shout(String event, int lasts) {
        public static Shout of(String event, double seconds) {
            return new Shout(event, BossMove.ticks(seconds));
        }
    }

    /**
     * @param tick   of the move, when the recording begins
     * @param chance how often it uses this moment, from 0 to 1
     * @param choice one of these, but not the same words twice in a row if there are others
     */
    public record Moment(BossMove move, int tick, DoubleSupplier chance, List<Shout> choice) {
        public static Moment of(BossMove move, double seconds, Shout... choice) {
            return new Moment(move, BossMove.ticks(seconds), ALWAYS, List.of(choice));
        }

        public Moment sometimes(DoubleSupplier chance) {
            return new Moment(this.move, this.tick, chance, this.choice);
        }

        boolean isAlwaysUsed() {
            return this.chance == ALWAYS;
        }

        /** What it shouts this time. */
        Shout choose(@Nullable Shout last, RandomSource random) {
            List<Shout> others = this.choice.stream().filter(shout -> !shout.equals(last)).toList();
            List<Shout> choice = others.isEmpty() ? this.choice : others;
            return choice.get(random.nextInt(choice.size()));
        }
    }

    private final MiniBoss boss;
    private final List<Moment> moments;
    /** The last one of several it could choose from. */
    @Nullable
    private Shout lastChosen;
    @Nullable
    private Shout now;
    private int until;

    BossVoice(MiniBoss boss, List<Moment> moments) {
        this.boss = boss;
        this.moments = moments;
    }

    /** Another move begins: what it shouted before is over, unless it still shouts. */
    void begins() {
        if (!this.isShouting()) {
            this.now = null;
        }
    }

    void during(BossMove move, int tick) {
        for (Moment moment : this.moments) {
            if (moment.move() == move && moment.tick() == tick && !this.isShouting() && this.boss.getRandom().nextDouble() < moment.chance().getAsDouble()) {
                Shout shout = moment.choose(this.lastChosen, this.boss.getRandom());
                if (moment.choice().size() > 1) {
                    this.lastChosen = shout;
                }
                this.shout(shout);
            }
        }
    }

    private boolean isShouting() {
        return this.now != null && this.boss.tickCount < this.until;
    }

    private void shout(Shout shout) {
        this.now = shout;
        this.until = this.boss.tickCount + shout.lasts();
        this.boss.level.playSound(null, this.boss, this.sound(shout), this.boss.getSoundSource(), FAR, 0.97F + 0.06F * this.boss.getRandom().nextFloat()); // it goes along with the boss
    }

    private SoundEvent sound(Shout shout) {
        return Objects.requireNonNull(BossSounds.of(this.boss.getBossName(), shout.event()), shout.event());
    }

    /** Its attack is broken off, and the shout sticks in its throat. */
    void breakOff() {
        if (this.now != null && this.boss.level instanceof ServerLevel level) { // also when it should be over: somebody's own recording may last longer
            level.getChunkSource().broadcast(this.boss, new ClientboundStopSoundPacket(this.sound(this.now).getLocation(), this.boss.getSoundSource()));
        }
        this.now = null;
    }
}
