package com.deriys.divinerelics.miniboss.dreki;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.NotNull;

/** A part of the Dreki that one can hit where one sees it: the box of the whole animal only covers its trunk. */
public final class DrekiPart extends PartEntity<Dreki> {
    private final DrekiBody.Place place;
    private final EntityDimensions size;

    DrekiPart(Dreki dreki, DrekiBody.Place place, float width, float height) {
        super(dreki);
        this.place = place;
        this.size = EntityDimensions.fixed(width, height);
        this.refreshDimensions();
    }

    /** Throat and belly have no thick hide. */
    public boolean isSoft() {
        return this.place == DrekiBody.Place.THROAT || this.place == DrekiBody.Place.BELLY;
    }

    public DrekiBody.Place getPlace() {
        return this.place;
    }

    /** Every tick: follows the movement of the body. */
    void follow() {
        this.setOldPosAndRot();
        Vec3 middle = this.getParent().whereIs(this.place, 1.0F);
        this.setPos(middle.x, middle.y - this.size.height / 2.0D, middle.z);
    }

    @Override
    public boolean isPickable() {
        return this.getParent().isPickable();
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        return !this.isInvulnerableTo(source) && this.getParent().hurt(this, source, amount);
    }

    @Override
    public @NotNull InteractionResult interact(@NotNull Player player, @NotNull InteractionHand hand) {
        return this.getParent().interact(player, hand);
    }

    @Override
    public boolean is(@NotNull Entity entity) {
        return this == entity || this.getParent() == entity;
    }

    @Override
    public @NotNull EntityDimensions getDimensions(@NotNull Pose pose) {
        return this.size;
    }

    @Override
    public boolean canRiderInteract() {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
    }
}
