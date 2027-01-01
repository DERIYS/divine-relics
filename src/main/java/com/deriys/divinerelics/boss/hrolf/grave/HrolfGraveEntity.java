package com.deriys.divinerelics.boss.hrolf.grave;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.ship.RisenShips;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.entities.client.boss.hrolf.GraveShow;
import com.deriys.divinerelics.init.DRBlockEntities;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.progression.Gathering;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.util.GeckoLibUtil;

/**
 * King Hrolf's grave: it sleeps until somebody brings the hilt of Skofnung, wakes, and bursts, and only then he is put into the world. Its pieces crumble, and nothing is left of it, so one grave
 * never has two of them. If he goes back, it stands there again and gives the hilt back.
 */
public class HrolfGraveEntity extends BlockEntity implements IAnimatable {
    /** Whoever is so close when it bursts is pushed away so far, without being hurt. */
    private static final double PUSHES = 4.0D;
    private static final double PUSHED = 5.2D;
    private static final double LIFTED = 0.45D;
    /** If something stands in its old place, it looks for another one so many blocks around and above or below. */
    private static final int AROUND = 4;
    private static final int ABOVE = 3;

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    /** Game time at which its state began: everybody sees it at the same moment of its animation. */
    private long since;
    /** Whether somebody has given a hilt for it. Whoever is in creative mode keeps theirs. */
    private boolean hasHilt;
    /** Where the middle of his ship is, counted from here, or null if the grave stands without one, as one from the creative menu does. */
    @Nullable
    private BlockPos ship;

    public HrolfGraveEntity(BlockPos pos, BlockState state) {
        super(DRBlockEntities.HROLF_GRAVE.get(), pos, state);
    }

    public GraveState getState() {
        return this.getBlockState().getValue(HrolfGrave.STATE);
    }

    public Direction getFacing() {
        return this.getBlockState().getValue(HrolfGrave.FACING);
    }

    /** Whether his ship lies under it. */
    public boolean hasShip() {
        return this.ship != null;
    }

    /** The ground in its middle. */
    public Vec3 getMiddle() {
        return Vec3.atBottomCenterOf(this.worldPosition);
    }

    /** How many ticks ago its state began. */
    public double getAge(float partialTick) {
        return this.level == null ? 0.0D : this.level.getGameTime() - this.since + partialTick;
    }

    // ---------------------------------------------------------------- what happens to it

    private void change(GraveState state) {
        if (this.level != null) {
            this.since = this.level.getGameTime();
            HrolfGrave.change(this.level, this.worldPosition, state);
            this.setChanged();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), HrolfGrave.UPDATE_CLIENTS);
        }
    }

    /** Somebody has put the hilt into it. */
    void wake(boolean hiltIsUsedUp) {
        this.hasHilt = hiltIsUsedUp;
        this.change(GraveState.WAKE);
        this.play("grave_wake");
    }

    private void burst() {
        this.change(GraveState.BURST);
        this.play("grave_burst");
        if (this.ship != null && this.level instanceof ServerLevel world) {
            RisenShips.rise(world, this.worldPosition.offset(this.ship), this.worldPosition, this.getFacing(), GraveState.WAKE.getTicks());
        }
        Hrolf hrolf = DREntityTypes.HROLF.get().create(this.level);
        if (hrolf != null) {
            Vec3 place = this.getMiddle();
            hrolf.moveTo(place.x, place.y, place.z, this.getFacing().toYRot(), 0.0F);
            hrolf.yBodyRot = hrolf.yHeadRot = this.getFacing().toYRot();
            hrolf.comesFrom(this.worldPosition, this.getFacing(), this.hasHilt);
            hrolf.begin(hrolf.findMove(BossMove.INTRO), null); // at once: he kneels as soon as one sees him, and looks where the stone has looked
            this.level.addFreshEntity(hrolf);
        }
        this.pushAway(hrolf);
    }

    private void pushAway(LivingEntity but) {
        Vec3 middle = this.getMiddle();
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(PUSHES, 3.0D, PUSHES), EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(other -> other != but && other.isAlive()))) {
            Vec3 way = victim.position().subtract(middle).multiply(1.0D, 0.0D, 1.0D);
            if (way.length() <= PUSHES) {
                Vec3 away = way.lengthSqr() < 1.0E-4D ? Vec3.atLowerCornerOf(this.getFacing().getNormal()) : way.normalize();
                ThorShieldKnockback.hurtAndThrow(victim, away.scale(PUSHED), LIFTED, 1.0D, OnShield.HOLDS, () -> true);
            }
        }
    }

    /**
     * He goes back: the stone stands there again. Nobody has to look for the hilt twice because of a fight they have lost.
     *
     * @param place    where it has stood
     * @param givesHilt whether somebody has given one for it
     */
    public static void rise(Level level, BlockPos place, Direction facing, boolean givesHilt) {
        BlockPos ship = level instanceof ServerLevel world ? RisenShips.sink(world, place) : null;
        BlockPos now = place;
        if (level.getBlockEntity(place) instanceof HrolfGraveEntity crumbling && !crumbling.getState().isWhole()) { // a whole one is another king's
            crumbling.hasHilt = false;
            crumbling.change(GraveState.ASLEEP);
        } else {
            now = BlockPos.findClosestMatch(place, AROUND, ABOVE, free -> isFree(level, free) && isFree(level, free.above()) && (free.equals(place) || !isFree(level, free.below()))).orElse(null);
            if (now != null) {
                now = now.immutable();
                HrolfGrave.build(level, now, facing);
            }
        }
        if (ship != null && now != null && level.getBlockEntity(now) instanceof HrolfGraveEntity grave) {
            grave.ship = ship.subtract(now);
            grave.setChanged();
        }
        if (givesHilt) {
            Vec3 before = Vec3.atBottomCenterOf(now == null ? place : now).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(1.4D));
            ItemEntity hilt = new ItemEntity(level, before.x, before.y + 0.4D, before.z, Gathering.whole(DRItems.SKOFNUNG_HILT.get()), 0.0D, 0.1D, 0.0D);
            hilt.setUnlimitedLifetime();
            level.addFreshEntity(hilt);
        }
    }

    private static boolean isFree(Level level, BlockPos place) {
        return level.isInWorldBounds(place) && level.getBlockState(place).getMaterial().isReplaceable();
    }

    private void play(String event) {
        BossSounds.play(this.level, this.getMiddle().add(0.0D, 1.0D, 0.0D), "hrolf", event, 3.0F);
    }

    void tick() {
        if (this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GraveShow.tick(this));
            return;
        }
        GraveState state = this.getState();
        if (state.getTicks() > 0 && this.getAge(0.0F) >= state.getTicks()) {
            if (state == GraveState.WAKE) {
                this.burst();
            } else if (state == GraveState.BURST) {
                this.change(GraveState.BROKEN);
            } else {
                this.level.setBlock(this.worldPosition.above(), Blocks.AIR.defaultBlockState(), HrolfGrave.UPDATE_CLIENTS | HrolfGrave.UPDATE_KNOWN_SHAPE); // or the lower one would break like any block that is dug out
                this.level.removeBlock(this.worldPosition, false);
            }
        }
    }

    // ---------------------------------------------------------------- saving, and what the clients know

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Since", this.since);
        tag.putBoolean("HasHilt", this.hasHilt);
        if (this.ship != null) {
            tag.putLong("Ship", this.ship.asLong());
        }
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        this.since = tag.getLong("Since");
        this.hasHilt = tag.getBoolean("HasHilt");
        this.ship = tag.contains("Ship") ? BlockPos.of(tag.getLong("Ship")) : null;
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---------------------------------------------------------------- animation

    /** Its pieces fly farther than one block. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(4.0D);
    }

    private <E extends IAnimatable> PlayState animate(AnimationEvent<E> event) {
        GraveState state = this.getState();
        String animation = "animation.grave." + state.getSerializedName();
        if (state.getTicks() > 0 && event.getController() instanceof SyncedAnimationController<?> controller) {
            controller.playSynced(animation, (int) this.since, Math.min(this.getAge(event.getPartialTick()), state.getTicks() - 0.1D));
        } else {
            event.getController().setAnimation(new AnimationBuilder().addAnimation(animation, ILoopType.EDefaultLoopTypes.LOOP));
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new SyncedAnimationController<>(this, "controller", 0, this::animate));
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
