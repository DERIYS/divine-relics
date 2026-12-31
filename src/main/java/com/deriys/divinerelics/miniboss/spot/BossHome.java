package com.deriys.divinerelics.miniboss.spot;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.miniboss.MiniBossSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.function.Predicate;

/** What a boss knows about the {@link BossSpot} it has come out of. Bosses from a spawn egg have none, and stay where they are. */
public final class BossHome {
    /** Everybody counts for one that sleeps, also those who only look. They see it from so far. */
    static final Predicate<Entity> LOOKS_AT_IT = player -> true;
    static final double SEEN = 48.0D;
    /** It does not vanish as soon as somebody takes a step back. */
    private static final double STILL_SEEN = 64.0D;

    private final BlockPos place;
    private final double wakes;
    private final double range;
    private final BossCompany company;

    /**
     * @param wakes so close somebody has to come to wake it
     * @param range so far from there the fight may go
     * @param now   the game time
     */
    BossHome(BlockPos place, double wakes, double range, long now) {
        this.place = place;
        this.wakes = wakes;
        this.range = range;
        this.company = new BossCompany(now);
    }

    @Nullable
    private BossSpotEntity find(Level level) {
        return level.getBlockEntity(this.place) instanceof BossSpotEntity spot ? spot : null;
    }

    /** Whether somebody has come so close that it wakes. */
    public boolean isVisited(MiniBoss boss) {
        Vec3 middle = Vec3.atBottomCenterOf(this.place);
        return boss.level.getDifficulty() != Difficulty.PEACEFUL && boss.level.getNearestPlayer(middle.x, middle.y, middle.z, this.wakes, BossCompany.FIGHTS) != null;
    }

    /** From now on only those count whom it can fight. */
    public void wakes(MiniBoss boss) {
        this.company.meets(boss.level.getGameTime());
    }

    /** Whether it has to go: nobody is left whom it could fight there, or nobody who could see it sleep, or its place has another one by now. */
    public boolean calls(MiniBoss boss) {
        BossSpotEntity spot = boss.level.isLoaded(this.place) ? this.find(boss.level) : null;
        if (boss.isAsleep()) { // somebody who has just arrived does not see it go
            this.company.looksRound(boss.level, Vec3.atBottomCenterOf(this.place), STILL_SEEN, LOOKS_AT_IT);
        }
        return spot != null && !spot.isOut(boss) || this.company.isGone(boss.level, Vec3.atBottomCenterOf(this.place), boss.isAsleep() ? STILL_SEEN : this.range,
                BossMove.ticks(MiniBossSettings.GOES_BACK_AFTER.get()), boss.isAsleep() ? LOOKS_AT_IT : BossCompany.FIGHTS);
    }

    /** It has gone without having been beaten. */
    public void takesBack(MiniBoss boss) {
        BossSpotEntity spot = this.find(boss.level);
        if (spot != null && spot.isOut(boss)) {
            spot.waits();
        }
    }

    /** It dies. Only if players have beaten it that counts for its place; otherwise it comes again, as soon as this one is gone. */
    public void lostIt(MiniBoss boss, boolean isBeaten) {
        BossSpotEntity spot = this.find(boss.level);
        if (spot != null && spot.isOut(boss)) {
            if (isBeaten) {
                spot.isBeaten();
            } else {
                spot.rests(boss.getDeathTime() + BossCompany.LOOKS);
            }
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Place", NbtUtils.writeBlockPos(this.place));
        tag.putDouble("Wakes", this.wakes);
        tag.putDouble("Range", this.range);
        tag.putLong("LastCompany", this.company.getLast());
        return tag;
    }

    public static BossHome load(CompoundTag tag) {
        return new BossHome(NbtUtils.readBlockPos(tag.getCompound("Place")), tag.getDouble("Wakes"), tag.getDouble("Range"), tag.getLong("LastCompany"));
    }
}
