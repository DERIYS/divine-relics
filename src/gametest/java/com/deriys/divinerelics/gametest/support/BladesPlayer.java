package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.blades.BladesControl;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.BladesFlight;
import com.deriys.divinerelics.blades.BladesServer;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.blades.Timing;
import com.deriys.divinerelics.core.networking.packets.BladesActionC2SPacket;
import com.deriys.divinerelics.core.networking.packets.BladesActionS2CPacket;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The client of a player who holds the Blades of Chaos: it presses the buttons and runs the same code as the real game, which then sends its messages to the server
 * through the real network code.
 */
public final class BladesPlayer implements BladesControl.Eyes {
    private final Arena arena;
    private final TestPlayer player;
    private final BladesFight fight = new BladesFight(false);
    private final BladesControl control;
    private boolean left;
    private boolean right;
    private boolean wasRight;
    private boolean sneaks;
    private int clicks;
    private int heard;

    private BladesPlayer(Arena arena, TestPlayer player) {
        this.arena = arena;
        this.player = player;
        this.control = new BladesControl(this.fight, action -> player.sendToServer(new BladesActionC2SPacket(action)));
        player.hold(DRItems.BLADES_OF_CHAOS.get());
        arena.everyTick(this::tick);
    }

    public static BladesPlayer of(Arena arena, TestPlayer player) {
        return new BladesPlayer(arena, player);
    }

    private void tick() {
        var messages = this.player.messages(BladesActionS2CPacket.class);
        for (; this.heard < messages.size(); this.heard++) {
            if (messages.get(this.heard).playerId() == this.player.getId()) { // the client also hears what others do
                this.fight.follow(messages.get(this.heard).action());
            }
        }
        this.control.tick(new BladesControl.Buttons(this.left, this.clicks, this.right, this.right && !this.wasRight, this.sneaks), this);
        this.wasRight = this.right;
        this.clicks = 0;
        Vec3 before = this.player.getDeltaMovement();
        BladesFlight.moveOwn(this.player, this.fight.act());
        if (!before.equals(this.player.getDeltaMovement())) {
            this.player.movesItself();
        }
    }

    @Override
    public BladesControl.Aim aim(double reach) {
        LivingEntity target = BladesTargets.aim(this.player, reach);
        if (target == null) {
            return null;
        }
        Vec3 way = target.position().subtract(this.player.position());
        return new BladesControl.Aim(target.getId(), BladesTargets.farAway(this.player, target), BladesTargets.isHeavy(target), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F);
    }

    @Override
    public Vec3 place() {
        return this.player.position();
    }

    @Override
    public float yaw() {
        return this.player.getYRot();
    }

    // ---------------------------------------------------------------- what a test can do

    /** One click with the left button. */
    public void click() {
        this.clicks++;
    }

    /** So many cuts in a row: clicks as long as there should be more of them. */
    public void cut(int number, Runnable afterwards) {
        this.clicks++;
        int[] clicked = {1};
        boolean[] done = {false};
        this.arena.everyTick(() -> {
            if (done[0]) {
                return;
            }
            if (clicked[0] < number && this.fight.act() != null && this.fight.act().cut() == clicked[0] && this.fight.act().time() > Timing.cutEnd(clicked[0]) - 3.0D) {
                this.clicks++;
                clicked[0]++;
            }
            if (clicked[0] == number && this.fight.act() == null && this.clicks == 0) {
                done[0] = true;
                this.arena.after(3, afterwards); // the server may be a little behind
            }
        });
    }

    /** Presses the right button and holds it for some ticks, or until the attack is over. */
    public void holdRight(int ticks, boolean sneaking, Runnable afterwards) {
        this.sneaks = sneaking;
        this.right = true;
        this.arena.after(ticks, () -> {
            this.right = false;
            this.arena.when(() -> this.fight.act() == null, () -> {
                this.sneaks = false;
                this.arena.after(3, afterwards);
            });
        });
    }

    /** Holds the button for the whole attack and lets go when the blades are ready again. */
    public void hook(Runnable afterwards) {
        this.right = true;
        this.arena.after(3, () -> this.arena.when(() -> this.fight.act() == null, () -> {
            this.right = false;
            this.arena.after(3, afterwards);
        }));
    }

    public BladesFight fight() {
        return this.fight;
    }

    /** What the server thinks the blades are doing. */
    public BladesFight onServer() {
        return BladesServer.of(this.player);
    }

    /** Sends something that an honest client would not send now. */
    public void cheat(BladesAction action) {
        this.player.sendToServer(new BladesActionC2SPacket(action));
    }
}
