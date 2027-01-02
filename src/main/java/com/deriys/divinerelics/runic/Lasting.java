package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.DivineRelics;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;

/** What goes on by itself on the server after a runic attack, or a strike of Motosignir, has set it off: waves, a whirlwind, falling stones. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Lasting {
    /** @param ends is called when the player who set it off is gone before it is over */
    private record One(Wielder wielder, BooleanSupplier tick, Runnable ends) {
        private boolean goesOn() {
            if (this.wielder.isGone()) {
                this.ends.run();
                return false;
            }
            return this.tick.getAsBoolean();
        }
    }

    private static final List<One> RUNNING = new ArrayList<>();
    private static final List<One> NEW = new ArrayList<>();

    private Lasting() {
    }

    /** @param tick is called once in every tick, from the next one on, until it returns {@code false} or the player is gone */
    public static void start(Wielder wielder, BooleanSupplier tick) {
        start(wielder, tick, () -> {
        });
    }

    /** @param ends is called when the player is gone before it is over */
    public static void start(Wielder wielder, BooleanSupplier tick, Runnable ends) {
        NEW.add(new One(wielder, tick, ends));
    }

    /** Does something once, so many ticks from now. */
    public static void after(Wielder wielder, int ticks, Runnable what) {
        int[] left = {Math.max(1, ticks)};
        start(wielder, () -> {
            if (--left[0] > 0) {
                return true;
            }
            what.run();
            return false;
        });
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        for (Iterator<One> running = RUNNING.iterator(); running.hasNext(); ) {
            if (!running.next().goesOn()) {
                running.remove();
            }
        }
        RUNNING.addAll(NEW); // whatever begins while others are running waits for the next tick
        NEW.clear();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RUNNING.clear();
        NEW.clear();
    }
}
