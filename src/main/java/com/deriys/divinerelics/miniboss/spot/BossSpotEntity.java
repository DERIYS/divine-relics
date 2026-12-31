package com.deriys.divinerelics.miniboss.spot;

import com.deriys.divinerelics.init.DRBlockEntities;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Lets its boss lie there asleep when somebody comes who could see it, and takes it back when nobody is left, see {@link BossHome}. It never has two of them. Once the boss is beaten the place is gone, or rests
 * for a while if it is one that has to serve everybody, such as the only arena of its world.
 * <p>
 * The file of a structure says which boss it is: {@code Boss} is its id, {@code Wakes} how close somebody has to come to wake it, {@code Range} how far from here the fight may go, and {@code Returns} for how many
 * minutes of game time the place rests, if it is not to be gone.
 */
public class BossSpotEntity extends BlockEntity {
    private static final double USUAL_WAKES = 14.0D;
    private static final double USUAL_RANGE = 40.0D;
    private static final int TICKS_A_MINUTE = 1200;
    /** If somebody has been so near for so many ticks and it is nowhere, it is lost, for instance after a crash. */
    private static final int LOST = 200;
    private static final double MISSED = 24.0D;

    private String boss = "";
    private double wakes = USUAL_WAKES;
    private double range = USUAL_RANGE;
    private int returns;
    /** The one that is out. */
    @Nullable
    private UUID out;
    /** Before this game time nobody comes. */
    private long restsUntil;
    private int missing;

    public BossSpotEntity(BlockPos pos, BlockState state) {
        super(DRBlockEntities.BOSS_SPOT.get(), pos, state);
    }

    void tick(ServerLevel level) {
        if ((level.getGameTime() + this.worldPosition.asLong()) % BossCompany.LOOKS != 0 || level.getGameTime() < this.restsUntil) {
            return;
        }
        Vec3 middle = Vec3.atBottomCenterOf(this.worldPosition);
        if (level.getNearestPlayer(middle.x, middle.y, middle.z, this.out == null ? BossHome.SEEN : MISSED, BossHome.LOOKS_AT_IT) == null) {
            return;
        }
        if (this.out == null) {
            this.lay(level, middle);
        } else {
            Entity boss = level.getEntity(this.out);
            this.missing = boss == null || !level.isPositionEntityTicking(boss.blockPosition()) ? this.missing + BossCompany.LOOKS : 0;
            if (this.missing > LOST) {
                this.waits();
            }
        }
    }

    /** Puts it there asleep. */
    private void lay(ServerLevel level, Vec3 middle) {
        Entity entity = EntityType.byString(this.boss).map(type -> type.create(level)).orElse(null);
        if (!(entity instanceof MiniBoss sleeper)) {
            return;
        }
        float yaw = this.getBlockState().getValue(BossSpot.FACING).toYRot();
        sleeper.moveTo(middle.x, middle.y, middle.z, yaw, 0.0F);
        sleeper.yBodyRot = sleeper.yHeadRot = yaw;
        sleeper.sleepsAt(new BossHome(this.worldPosition, this.wakes, this.range, level.getGameTime()));
        if (level.addFreshEntity(sleeper)) {
            this.missing = 0;
            this.out = sleeper.getUUID();
            this.setChanged();
        }
    }

    boolean isOut(MiniBoss boss) {
        return boss.getUUID().equals(this.out);
    }

    /** It is back, and lies there again when somebody comes. */
    void waits() {
        this.out = null;
        this.setChanged();
    }

    /** For so many ticks nobody lies there. */
    void rests(int ticks) {
        this.restsUntil = this.level.getGameTime() + ticks;
        this.waits();
    }

    void isBeaten() {
        if (this.returns > 0) {
            this.rests(this.returns * TICKS_A_MINUTE);
        } else {
            this.level.removeBlock(this.worldPosition, false);
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Boss", this.boss);
        tag.putDouble("Wakes", this.wakes);
        tag.putDouble("Range", this.range);
        tag.putInt("Returns", this.returns);
        tag.putLong("RestsUntil", this.restsUntil);
        if (this.out != null) {
            tag.putUUID("Out", this.out);
        }
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        this.boss = tag.getString("Boss");
        this.wakes = tag.contains("Wakes") ? tag.getDouble("Wakes") : USUAL_WAKES;
        this.range = tag.contains("Range") ? tag.getDouble("Range") : USUAL_RANGE;
        this.returns = tag.getInt("Returns");
        this.restsUntil = tag.getLong("RestsUntil");
        this.out = tag.hasUUID("Out") ? tag.getUUID("Out") : null;
    }
}
