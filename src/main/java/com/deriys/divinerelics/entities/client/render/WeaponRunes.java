package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ThrownLeviathanAxe;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.items.LeviathanAxe;
import com.deriys.divinerelics.items.Mjolnir;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps track of who holds a weapon with runes: they light up in the hand, burn as long as it is held or thrown and die down
 * once it is put away. Every kind of weapon has its own {@link Glow}, the colours and the movement of the runes.
 * An item model knows neither its holder nor the time, so {@link #prepare} is called while the model is being chosen, right
 * before it is drawn, and {@link #color} then answers for that same stack.
 */
@OnlyIn(Dist.CLIENT)
public final class WeaponRunes {
    public static final WeaponRunes MJOLNIR = new WeaponRunes(Mjolnir.class, ThrownMjolnir.class, RuneGlow.TINT_INDICES, RuneGlow::tint);
    public static final WeaponRunes LEVIATHAN_AXE = new WeaponRunes(LeviathanAxe.class, ThrownLeviathanAxe.class, LeviathanRuneGlow.TINT_INDICES, LeviathanRuneGlow::tint);
    private static final List<WeaponRunes> ALL = List.of(MJOLNIR, LEVIATHAN_AXE);
    private static final int OFFHAND_SLOT = -1;
    private static final int CATCH_TICKS = 10;
    private static int ticks;
    private final Class<? extends Item> weapon;
    private final Class<? extends Projectile> thrownWeapon;
    private final Glow glow;
    private final List<Grip> grips = new ArrayList<>();
    /** By player id: until when a weapon that appears in the hand counts as caught, with its runes still burning. */
    private final Map<Integer, Integer> catches = new HashMap<>();
    private ItemStack drawnStack = ItemStack.EMPTY;
    private float drawnPower;
    /** The colours of this frame; the same runes are drawn on both sides of the weapon, in the hand and in the hotbar. */
    private final int[] tints;
    private double tintsTime = -1.0D;
    private float tintsPower;

    private WeaponRunes(Class<? extends Item> weapon, Class<? extends Projectile> thrownWeapon, int tintIndices, Glow glow) {
        this.weapon = weapon;
        this.thrownWeapon = thrownWeapon;
        this.tints = new int[tintIndices];
        this.glow = glow;
    }

    @FunctionalInterface
    public interface Glow {
        /** The tint of one piece of the runes. Power is 0 for a weapon nobody uses and 1 for one that is held or thrown. */
        int tint(int tintIndex, float power, double seconds);
    }

    /** One weapon that is held, or was until a moment ago. */
    private static final class Grip {
        final int holderId;
        int slot;
        ItemStack stack;
        boolean held;
        float power;
        float oldPower;

        Grip(int holderId) {
            this.holderId = holderId;
        }

        float power(float partialTick) {
            return this.oldPower + (this.power - this.oldPower) * partialTick;
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ALL.forEach(WeaponRunes::forget);
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        ticks++;
        ALL.forEach(runes -> runes.tick(mc.level));
    }

    private void forget() {
        this.grips.clear();
        this.catches.clear();
        this.drawnStack = ItemStack.EMPTY;
    }

    private void tick(ClientLevel level) {
        this.grips.forEach(grip -> grip.held = false);
        this.catches.values().removeIf(until -> until < ticks);
        for (Player player : level.players()) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (this.weapon.isInstance(stack.getItem())) {
                    Grip grip = this.findOrCreate(player, stack, slot(player, hand));
                    grip.stack = stack;
                    grip.slot = slot(player, hand);
                    grip.held = true;
                }
            }
        }
        this.grips.removeIf(grip -> {
            grip.oldPower = grip.power;
            grip.power = grip.held ? Math.min(1.0F, grip.power + 1.0F / RuneGlow.FADE_IN_TICKS)
                    : Math.max(0.0F, grip.power - 1.0F / RuneGlow.FADE_OUT_TICKS);
            return !grip.held && grip.oldPower <= 0.0F;
        });
    }

    /** A thrown weapon is gone: if its owner holds it next, they caught it. */
    public static void onEntityRemoved(Entity entity) {
        for (WeaponRunes runes : ALL) {
            if (runes.thrownWeapon.isInstance(entity) && ((Projectile) entity).getOwner() instanceof Player player) {
                runes.catches.put(player.getId(), ticks + CATCH_TICKS);
            }
        }
    }

    /**
     * Remembers how brightly the runes of this stack burn, for the colours that are asked for next.
     *
     * @return whether they burn at all; the model without runes is drawn otherwise
     */
    public boolean prepare(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
        this.drawnStack = stack;
        this.drawnPower = this.power(stack, level, holder, seed);
        return this.drawnPower > 0.0F;
    }

    public int color(ItemStack stack, int tintIndex) {
        float power = stack == this.drawnStack ? this.drawnPower : this.power(stack, null, null, 0);
        double time = (ticks + Minecraft.getInstance().getFrameTime()) / 20.0D;
        if (time != this.tintsTime || power != this.tintsPower) {
            Arrays.fill(this.tints, -1);
            this.tintsTime = time;
            this.tintsPower = power;
        }
        if (this.tints[tintIndex] < 0) {
            this.tints[tintIndex] = this.glow.tint(tintIndex, power, time);
        }
        return this.tints[tintIndex];
    }

    private float power(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
        float partialTick = Minecraft.getInstance().getFrameTime();
        for (Grip grip : this.grips) {
            if (grip.stack == stack) {
                return grip.power(partialTick);
            }
        }
        if (holder instanceof Player player) {
            // The server may have replaced the held stack since the last tick.
            for (InteractionHand hand : InteractionHand.values()) {
                Grip grip = player.getItemInHand(hand) == stack ? this.find(player, slot(player, hand)) : null;
                if (grip != null) {
                    return grip.power(partialTick);
                }
            }
        } else if (holder != null) {
            return holder.getMainHandItem() == stack || holder.getOffhandItem() == stack ? 1.0F : 0.0F;
        } else if (level != null) {
            // Dropped and thrown weapons are drawn with the id of their entity as the seed.
            Entity entity = level.getEntity(seed);
            if (this.thrownWeapon.isInstance(entity)) {
                return 1.0F;
            }
            if (entity instanceof ItemEntity item && item.getItem() == stack) {
                return RuneGlow.powerAfterRelease(entity.tickCount + partialTick);
            }
        }
        return 0.0F;
    }

    private static int slot(Player player, InteractionHand hand) {
        return hand == InteractionHand.OFF_HAND ? OFFHAND_SLOT : player.getInventory().selected;
    }

    @Nullable
    private Grip find(Player player, int slot) {
        for (Grip grip : this.grips) {
            if (grip.holderId == player.getId() && grip.slot == slot) {
                return grip;
            }
        }
        return null;
    }

    /**
     * A weapon that changes hands or slots, or whose stack the server replaced, keeps its glow. A second one that the player
     * switches to starts dark.
     */
    private Grip findOrCreate(Player player, ItemStack stack, int slot) {
        Grip moved = null;
        for (Grip grip : this.grips) {
            if (grip.holderId != player.getId() || grip.held) {
                continue;
            }
            if (grip.stack == stack) {
                return grip;
            }
            if ((grip.slot == slot || ItemStack.matches(grip.stack, stack)) && !isCarried(player, grip.stack)) {
                moved = grip;
            }
        }
        if (moved == null) {
            moved = new Grip(player.getId());
            if (this.catches.containsKey(player.getId())) {
                moved.power = 1.0F;
            }
            this.grips.add(moved);
        }
        return moved;
    }

    private static boolean isCarried(Player player, ItemStack stack) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i) == stack) {
                return true;
            }
        }
        return false;
    }
}
