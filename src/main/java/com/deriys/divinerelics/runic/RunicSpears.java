package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.StuckSpearsS2CPacket;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.items.DraupnirSpear;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The spears that runic attacks leave behind. They are the same ones that are thrown, so the blow on the ground makes them explode as well. But they do not count when it is
 * about how many a player may throw.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class RunicSpears {
    private static final String LEFT = "RunicSpears";
    /** The game lets a body lie for 20 ticks. One less, and a spear that is just about to explode does not lose its place. */
    private static final int BODY_VANISHES = 19;

    private record Left(Wielder wielder, ItemStack spear) {
    }

    /** In whom runic attacks have left spears. */
    private static final Map<LivingEntity, List<Left>> VICTIMS = new WeakHashMap<>();

    private RunicSpears() {
    }

    /** A whole spear right through somebody. */
    public static void pierce(Wielder wielder, ItemStack spear, LivingEntity target, Vec3 way) {
        leaveIn(wielder, spear, target, way.add(0.0D, -0.1D, 0.0D).normalize(), StuckSpear.Form.WHOLE);
    }

    /** A spear that was stabbed into somebody. */
    public static void stick(Wielder wielder, ItemStack spear, LivingEntity target, Vec3 way) {
        leaveIn(wielder, spear, target, way, StuckSpear.Form.FOLDED);
    }

    private static void leaveIn(Wielder wielder, ItemStack stack, LivingEntity target, Vec3 way, StuckSpear.Form form) {
        if (!(stack.getItem() instanceof DraupnirSpear spear) || target.isRemoved()) {
            return;
        }
        target.getCapability(StuckSpearsProvider.STUCK_SPEARS).ifPresent(stuck -> {
            makeRoom(wielder.level(), stack, spear, target.getUUID());
            Vec3 middle = target.position().add(0.0D, target.getBbHeight() * (0.55D + 0.1D * wielder.both()), 0.0D);
            ThrownDraupnirSpear.stick(target, stuck, middle.subtract(way.scale(2.0D)), way, 360.0F * wielder.random().nextFloat(), form);
            DRMessages.sendToTrackingEntityAndSelf(new StuckSpearsS2CPacket(target.getId(), stuck.getSpears()), target);
            spear.addThrownSpear(stack, target.getUUID());
            Left left = new Left(wielder, stack);
            if (target.isAlive()) {
                VICTIMS.computeIfAbsent(target, key -> new ArrayList<>()).add(left);
            } else {
                waitForTheEnd(left, target); // this very blow has killed them
            }
        });
    }

    /** A spear that stands in the ground. */
    public static void plant(Wielder wielder, ItemStack stack, Vec3 place, Vec3 way) {
        if (stack.getItem() instanceof DraupnirSpear spear && RunicSettings.SPEARS_LEFT.get() > 0) {
            ThrownDraupnirSpear planted = ThrownDraupnirSpear.planted(wielder.level(), wielder.player(), stack, place, way);
            makeRoom(wielder.level(), stack, spear, planted.getUUID());
            wielder.level().addFreshEntity(planted);
            spear.addThrownSpear(stack, planted.getUUID());
        }
    }

    /** There is one more, and the oldest one that a runic attack has left vanishes if there are too many. Which ones those are is written down in the weapon. */
    private static void makeRoom(ServerLevel level, ItemStack stack, DraupnirSpear spear, UUID next) {
        List<UUID> all = spear.getThrownSpears(stack);
        List<UUID> stillThere = new ArrayList<>(all);
        List<UUID> ours = new ArrayList<>();
        ListTag written = stack.getOrCreateTag().getList(LEFT, Tag.TAG_STRING);
        for (int i = 0; i < written.size(); i++) {
            UUID one = UUID.fromString(written.getString(i));
            if (stillThere.remove(one)) { // or it has exploded
                ours.add(one);
            }
        }
        while (!ours.isEmpty() && ours.size() >= RunicSettings.SPEARS_LEFT.get()) {
            UUID oldest = ours.remove(0);
            all.remove(oldest);
            Entity there = level.getEntity(oldest);
            if (there != null) {
                DraupnirSpear.takeOut(there);
            }
        }
        spear.setThrownSpears(stack, all);
        ours.add(next);
        ListTag now = new ListTag();
        ours.forEach(one -> now.add(StringTag.valueOf(one.toString())));
        stack.getOrCreateTag().put(LEFT, now);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        VICTIMS.clear();
    }

    /**
     * Whoever dies keeps the spears that runic attacks have left in them, and these can still explode there, until the body vanishes. Then they stand in the ground in its
     * place.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dying = event.getEntity();
        List<Left> spears = dying.level.isClientSide ? null : VICTIMS.remove(dying);
        if (spears != null) {
            spears.forEach(left -> waitForTheEnd(left, dying));
        }
    }

    private static void waitForTheEnd(Left left, LivingEntity dying) {
        Lasting.start(left.wielder, () -> {
            if (dying.deathTime < BODY_VANISHES && !dying.isRemoved()) {
                return true;
            }
            letGo(left, dying);
            return false;
        });
    }

    private static void letGo(Left left, LivingEntity dead) {
        if (left.spear.getItem() instanceof DraupnirSpear spear) {
            List<UUID> all = spear.getThrownSpears(left.spear);
            if (all.remove(dead.getUUID())) { // or it has exploded before
                spear.setThrownSpears(left.spear, all);
                DraupnirSpear.takeOut(dead);
                Wielder wielder = left.wielder;
                Vec3 place = dead.position().add(wielder.both() * 0.3D, 0.0D, wielder.both() * 0.3D);
                plant(wielder, left.spear, wielder.onGround(place), new Vec3(wielder.both() * 0.35D, -1.0D, wielder.both() * 0.35D).normalize());
            }
        }
    }
}
