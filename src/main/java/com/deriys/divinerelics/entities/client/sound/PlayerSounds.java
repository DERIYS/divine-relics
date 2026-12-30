package com.deriys.divinerelics.entities.client.sound;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.shield.ShieldClient;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.DraupnirSpear;
import com.deriys.divinerelics.items.LeviathanAxe;
import com.deriys.divinerelics.items.Mjolnir;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** What lasts as long as a player does something with a relic: holds a weapon ready, flies with the hammer, falls behind the shield, or is protected by the Bifrost. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class PlayerSounds {
    private static final Map<Player, PlayerSounds> SOUNDS = new WeakHashMap<>();
    /** So fast, in blocks per tick, a flight with the hammer is as loud as it gets. */
    private static final float FASTEST = 2.6F;

    private final LoopTrack ready = new LoopTrack();
    private final LoopTrack hum = new LoopTrack();
    private final LoopTrack bifrost = new LoopTrack();
    private final LoopTrack fall = new LoopTrack();
    private final LoopTrack flight = new LoopTrack();
    @Nullable
    private Item holdsReady;
    private boolean isCharged;
    private boolean isProtected;
    private boolean gauntletRests;
    private boolean forkRests;
    private float wind;
    /** Entities count as equal if they have the same number: after dying or in another world this may be a new player. */
    private int age;

    private PlayerSounds() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        SOUNDS.keySet().removeIf(player -> player.isRemoved() || player.level != mc.level); // their loops know them, so nothing would ever forget them
        ShotSounds.forget(mc.level);
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        for (Player player : mc.level.players()) {
            PlayerSounds sounds = SOUNDS.get(player);
            if (sounds == null || player.tickCount < sounds.age) {
                SOUNDS.remove(player);
                SOUNDS.put(player, sounds = new PlayerSounds());
            }
            sounds.age = player.tickCount;
            sounds.tick(player, player == mc.player);
        }
    }

    private void tick(Player player, boolean own) {
        this.holdReady(player);
        this.hum.play(player.isAlive() && letsSpearsExplode(player) ? RelicSound.DRAUPNIR_SPEAR_HUM_LOOP.get() : null, event -> around(player, event));
        this.fall.play(ShieldClient.isFalling(player) ? RelicSound.GUARDIAN_SHIELD_FALL_LOOP.get() : null, event -> around(player, event));
        this.protect(player);
        if (own) {
            this.fly(player);
            this.gauntletRests = this.rests(player, DRItems.HEIMDALL_GAUNTLET.get(), this.gauntletRests, RelicSound.HEIMDALL_GAUNTLET_READY);
            this.forkRests = this.rests(player, DRItems.MOTOSIGNIR.get(), this.forkRests, RelicSound.MOTOSIGNIR_READY);
        }
    }

    private static HeldSound around(Player player, SoundEvent event) {
        return HeldSound.loop(event, SoundSource.PLAYERS, () -> !player.isRemoved()).at(() -> middle(player));
    }

    static Vec3 middle(Player player) {
        return player.position().add(0.0D, player.getBbHeight() * 0.6D, 0.0D);
    }

    /** First it is raised, then it is held for as long as the player likes. After a while the axe is charged. */
    private void holdReady(Player player) {
        Item before = this.holdsReady;
        this.holdsReady = player.isUsingItem() && player.isAlive() ? player.getUseItem().getItem() : null;
        RelicSound start = raised(this.holdsReady);
        if (start != null && before != this.holdsReady && Recordings.has(start.get())) {
            this.playWhileHeld(player, start);
        }
        boolean wasCharged = this.isCharged;
        this.isCharged = this.holdsReady instanceof LeviathanAxe && player.getTicksUsingItem() >= LeviathanAxe.CHARGED_AFTER;
        if (this.isCharged && !wasCharged) {
            this.playWhileHeld(player, RelicSound.LEVIATHAN_FROST_READY);
        }
        RelicSound loop = held(this.holdsReady, this.isCharged && Recordings.has(RelicSound.LEVIATHAN_FROST_READY_LOOP.get()));
        this.ready.play(loop == null ? null : loop.get(), event -> around(player, event));
    }

    private void playWhileHeld(Player player, RelicSound sound) {
        Item weapon = this.holdsReady;
        Minecraft.getInstance().getSoundManager().play(HeldSound.once(sound.get(), SoundSource.PLAYERS, () -> this.holdsReady == weapon && !player.isRemoved()).at(() -> middle(player)));
    }

    @Nullable
    static RelicSound raised(@Nullable Item weapon) {
        return weapon instanceof Mjolnir ? RelicSound.MJOLNIR_READY_START : weapon instanceof LeviathanAxe ? RelicSound.LEVIATHAN_READY_START
                : weapon instanceof DraupnirSpear ? RelicSound.DRAUPNIR_SPEAR_READY_START : null;
    }

    @Nullable
    static RelicSound held(@Nullable Item weapon, boolean frost) {
        return weapon instanceof Mjolnir ? RelicSound.MJOLNIR_READY_LOOP : weapon instanceof LeviathanAxe ? frost ? RelicSound.LEVIATHAN_FROST_READY_LOOP : RelicSound.LEVIATHAN_READY_LOOP
                : weapon instanceof DraupnirSpear ? RelicSound.DRAUPNIR_SPEAR_READY_LOOP : null;
    }

    /** From the strike on the ground until the last spear has exploded. */
    private static boolean letsSpearsExplode(Player player) {
        for (ItemStack stack : player.getHandSlots()) {
            if (stack.getItem() instanceof DraupnirSpear spear && stack.hasTag() && spear.getExplosionState(stack)) {
                return true;
            }
        }
        return false;
    }

    private void protect(Player player) {
        boolean before = this.isProtected;
        this.isProtected = player.isAlive() && player.hasEffect(DREffects.BIFROST_PROTECTION.get());
        this.bifrost.play(this.isProtected ? RelicSound.HEIMDALL_GAUNTLET_LOOP.get() : null, event -> around(player, event));
        if (before && !this.isProtected && player.isAlive()) {
            Recordings.play(RelicSound.HEIMDALL_GAUNTLET_ENDS.get(), SoundSource.PLAYERS, middle(player), 1.0D);
        }
    }

    /** The wind in the ears of whoever flies with the hammer: the faster, the louder. */
    private void fly(Player player) {
        HammerFlight flight = player.isRemoved() ? null : HammerFlight.of(player);
        float wanted = flight == null ? 0.0F : Mth.clamp((float) player.getDeltaMovement().length() / FASTEST, 0.0F, 1.0F) * 0.8F;
        this.wind += (wanted - this.wind) * 0.3F;
        this.flight.play(flight == null ? null : ofFlight(flight.kind()).get(), event -> HeldSound.loop(event, SoundSource.PLAYERS, () -> !player.isRemoved()).inTheEars()
                .loud(() -> this.wind).high(() -> 0.9D + 0.35D * this.wind));
    }

    static RelicSound ofFlight(HammerFlight.Kind kind) {
        return switch (kind) {
            case PULL -> RelicSound.MJOLNIR_PULL_LOOP;
            case SAIL -> RelicSound.MJOLNIR_SAIL_LOOP;
            case DIVE -> RelicSound.MJOLNIR_DIVE_LOOP;
        };
    }

    /** Only the owner hears that a relic can be used again. Returns whether it still has to rest. */
    private boolean rests(Player player, Item relic, boolean before, RelicSound sound) {
        boolean now = player.getCooldowns().isOnCooldown(relic);
        if (before && !now && player.isAlive() && player.getInventory().contains(new ItemStack(relic))) {
            Recordings.play(sound.get(), SoundSource.PLAYERS, middle(player), 1.0D);
        }
        return now;
    }
}
