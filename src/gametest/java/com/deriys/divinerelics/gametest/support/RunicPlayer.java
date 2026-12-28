package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.core.networking.packets.RunicActionC2SPacket;
import com.deriys.divinerelics.core.networking.packets.RunicActionS2CPacket;
import com.deriys.divinerelics.core.networking.packets.RunicChoiceC2SPacket;
import com.deriys.divinerelics.core.networking.packets.RunicEventS2CPacket;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.runic.RunicAct;
import com.deriys.divinerelics.runic.RunicAction;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicControl;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicFight;
import com.deriys.divinerelics.runic.RunicMovement;
import com.deriys.divinerelics.runic.RunicServer;
import com.deriys.divinerelics.runic.Runes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The client of a player who uses runic attacks: it presses the keys and runs the same code as the real game, which then sends its messages to the server through the real
 * network code.
 */
public final class RunicPlayer {
    private final Arena arena;
    private final TestPlayer player;
    private final RunicFight fight = new RunicFight();
    private final RunicControl control;
    private boolean light;
    private boolean heavy;
    private boolean holds;
    private int heard;

    private RunicPlayer(Arena arena, TestPlayer player) {
        this.arena = arena;
        this.player = player;
        this.control = new RunicControl(this.fight, action -> player.sendToServer(new RunicActionC2SPacket(action)));
        arena.everyTick(this::tick);
    }

    /** A player who holds the weapon of this attack, with the attack in it. */
    public static RunicPlayer of(Arena arena, TestPlayer player, RunicAttack attack) {
        RunicPlayer runic = new RunicPlayer(arena, player);
        runic.take(attack);
        return runic;
    }

    public ItemStack take(RunicAttack attack) {
        Item item = switch (attack.weapon) {
            case LEVIATHAN_AXE -> DRItems.LEVIATHAN_AXE.get();
            case DRAUPNIR_SPEAR -> DRItems.DRAUPNIR_SPEAR.get();
            case BLADES_OF_CHAOS -> DRItems.BLADES_OF_CHAOS.get();
            case MJOLNIR -> DRItems.MJOLNIR.get();
        };
        ItemStack weapon = this.player.getMainHandItem().is(item) ? this.player.getMainHandItem() : this.player.hold(item);
        this.choose(attack);
        return weapon;
    }

    /** Turns the mouse wheel until this attack is in the weapon. */
    public void choose(RunicAttack attack) {
        this.player.sendToServer(new RunicChoiceC2SPacket(attack));
    }

    private void tick() {
        var messages = this.player.messages(RunicActionS2CPacket.class);
        for (; this.heard < messages.size(); this.heard++) {
            if (messages.get(this.heard).playerId() == this.player.getId()) { // the client also hears what others do
                this.fight.follow(messages.get(this.heard).action(), this.player.getYRot());
            }
        }
        ItemStack weapon = this.player.getMainHandItem();
        this.control.tick(new RunicControl.Buttons(this.light, this.heavy, this.holds), Runes.in(weapon, false), Runes.in(weapon, true), RunicServer.canUse(this.player), this.player.getYRot());
        this.light = false;
        this.heavy = false;
        Vec3 before = this.player.position();
        RunicMovement.moveOwn(this.player, this.fight.act());
        if (!before.equals(this.player.position())) {
            this.player.movesItself();
        }
    }

    // ---------------------------------------------------------------- what a test can do

    /** Presses the keys for an attack that is in the weapon, and holds the button to its end. */
    public void begin(RunicAttack attack) {
        this.light = !attack.heavy;
        this.heavy = attack.heavy;
        this.holds = true;
    }

    /** The same, and does something when the weapon is back where it was. */
    public void perform(RunicAttack attack, Runnable afterwards) {
        this.begin(attack);
        this.arena.after(3, () -> this.arena.when(() -> this.fight.act() == null, () -> {
            this.holds = false;
            this.arena.after(3, afterwards);
        }));
    }

    public void letGo() {
        this.holds = false;
    }

    public RunicFight fight() {
        return this.fight;
    }

    /** What the server thinks the runes are doing. */
    public RunicFight onServer() {
        return RunicServer.of(this.player);
    }

    /** How many ticks ago the running attack began, or -1. */
    public int time() {
        RunicAct act = this.fight.act();
        return act == null ? -1 : (int) act.time();
    }

    /** Sends something that an honest client would not send now. */
    public void cheat(RunicAttack attack) {
        this.player.sendToServer(new RunicActionC2SPacket(RunicAction.begin(attack)));
    }

    /** What the server has told this client about its attacks, oldest first. */
    public List<RunicEvent> told(RunicEvent.Kind kind) {
        return this.player.messages(RunicEventS2CPacket.class).stream()
                .filter(message -> Arena.Reflect.<Integer>get(message, RunicEventS2CPacket.class, "playerId") == this.player.getId()) // not of those in the arena next door
                .map(RunicEventS2CPacket::event).filter(event -> event.kind() == kind).toList();
    }
}
