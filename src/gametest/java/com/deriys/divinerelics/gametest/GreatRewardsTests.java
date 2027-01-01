package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.core.networking.packets.WingBeatC2SPacket;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.progression.reward.BerserkersWrath;
import com.deriys.divinerelics.runic.RuneStone;
import com.deriys.divinerelics.runic.Runes;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** What Sigrun and King Hrolf leave: the Valkyrie Wings and Berserker's Wrath. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class GreatRewardsTests {
    private static final String BATCH = "great_rewards";

    /**
     * WHAT: Sigrun leaves everybody who has fought her the Valkyrie Wings and King Hrolf his charm, but only once, and each a heavy rune that the player lacks, for a weapon they carry first.
     * WHY: WR-23.
     * HOW: A player with a Draupnir Spear that knows only its first attack beats each of them twice.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void greatBosses_leaveWingsAndWrath(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer victor = arena.player("Victor", 0, 0, 6);
        victor.hold(Runes.forged(DRItems.DRAUPNIR_SPEAR.get()));
        int runes = 0;
        for (EntityType<? extends MiniBoss> type : List.of(DREntityTypes.SIGRUN.get(), DREntityTypes.HROLF.get())) {
            Item reward = type == DREntityTypes.SIGRUN.get() ? DRItems.VALKYRIE_WINGS.get() : DRItems.BERSERKERS_WRATH.get();
            for (int i = 0; i < 2; i++) {
                MiniBoss boss = MiniBossTests.still(arena, type, 0, -6);
                CompoundTag tag = boss.saveWithoutId(new CompoundTag());
                tag.putInt("Phase", type == DREntityTypes.HROLF.get() ? Hrolf.LATE : tag.getInt("Phase")); // his wrath is behind him, before that no blow kills him
                boss.load(tag);
                ProgressionTests.strikes(victor, boss, 100000.0F);
                arena.expect(boss.isDeadOrDying(), "Set-up: " + boss.getBossName() + " should be dead");
                boss.discard();
                runes++;
                arena.expect(victor.getInventory().countItem(reward) == 1, "After victory " + (i + 1) + " the player has " + victor.getInventory().countItem(reward) + " of " + reward);
                arena.expect(victor.getInventory().countItem(DRItems.RUNE_STONE.get()) == runes, "The player should have " + runes + " runes, has " + victor.getInventory().countItem(DRItems.RUNE_STONE.get()));
            }
        }
        List<RunicAttack> first = victor.getInventory().items.stream().map(RuneStone::on).filter(attack -> attack != null && attack.weapon == RunicAttack.Weapon.DRAUPNIR_SPEAR).toList();
        arena.expect(first.size() == 2 && victor.getInventory().items.stream().map(RuneStone::on).allMatch(attack -> attack == null || attack.heavy), "Both heavy runes of the spear should be among them, and no light one, but there are " + first);
        arena.succeed();
    }

    /**
     * WHAT: A right-click puts the Valkyrie Wings on. With them a player glides, and the wings never wear out. They beat once when asked, and again only after they have rested.
     * WHY: WR-24.
     * HOW: A falling player puts them on, opens them and sends the message of a beat twice: one beat may be heard. Without wings nothing may be heard. After 6 seconds they beat again, and the wings are as new.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void wings_beatOnceInAWhile(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer flyer = arena.player("Flyer", 0, 12, 0);
        flyer.setNoGravity(true);
        ItemStack wings = new ItemStack(DRItems.VALKYRIE_WINGS.get());
        flyer.sendToServer(new WingBeatC2SPacket());
        arena.expect(!flyer.heard(SoundEvents.ENDER_DRAGON_FLAP), "Somebody without wings beats them");
        flyer.hold(wings);
        flyer.rightClick();
        arena.expect(flyer.getItemBySlot(EquipmentSlot.CHEST).is(DRItems.VALKYRIE_WINGS.get()) && flyer.getMainHandItem().isEmpty(), "A right-click does not put the wings on");
        arena.expect(flyer.inventoryMenu.getSlot(6).mayPlace(new ItemStack(DRItems.VALKYRIE_WINGS.get())), "The wings do not fit into the slot for the chest");
        Vec3 stays = flyer.position();
        arena.everyTick(() -> {
            flyer.setPos(stays);
            flyer.setOnGround(false);
            if (!flyer.isFallFlying()) {
                flyer.startFallFlying();
            }
        });
        arena.after(5, () -> {
            arena.expect(flyer.isFallFlying(), "The wings do not carry anybody");
            flyer.sendToServer(new WingBeatC2SPacket());
            arena.expect(flyer.heard(SoundEvents.ENDER_DRAGON_FLAP), "The wings do not beat");
            flyer.clearMailbox();
        });
        arena.after(60, () -> {
            flyer.sendToServer(new WingBeatC2SPacket());
            arena.expect(!flyer.heard(SoundEvents.ENDER_DRAGON_FLAP), "The wings beat again after less than three seconds");
        });
        arena.after(127, () -> {
            flyer.sendToServer(new WingBeatC2SPacket());
            arena.expect(flyer.heard(SoundEvents.ENDER_DRAGON_FLAP), "The wings do not beat after they have rested");
            arena.expect(flyer.isFallFlying() && !flyer.getItemBySlot(EquipmentSlot.CHEST).isDamaged(), "The wings wear out, or close by themselves");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever carries Berserker's Wrath rages when their health falls low: they hit 1.3 times as hard and are not thrown about, for 10 seconds. Then it rests, also after they have died. Without it nobody rages.
     * WHY: WR-25.
     * HOW: A player strikes a husk, is hurt to 4 of 20 health and strikes again; then something pushes them. After the rage they are hurt once more, die and are hurt again. Another player is hurt without the charm.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void wrath_ragesWhenHealthIsLow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer berserker = arena.player("Berserker", 0, 0, 0);
        TestPlayer other = arena.player("Calm", 6, 0, 0);
        Husk husk = arena.dummy(0, 0, 2, 1000);
        berserker.hold(Items.STICK);
        berserker.getInventory().setItem(9, new ItemStack(DRItems.BERSERKERS_WRATH.get()));
        float calm = ProgressionTests.strikes(berserker, husk, 10.0F);
        berserker.hurt(DamageSource.OUT_OF_WORLD, 8.0F);
        arena.expect(!BerserkersWrath.isRaging(berserker), "They rage with 12 of 20 health");
        berserker.invulnerableTime = 0;
        berserker.hurt(DamageSource.OUT_OF_WORLD, 8.0F);
        other.hurt(DamageSource.OUT_OF_WORLD, 16.0F);
        arena.expect(BerserkersWrath.isRaging(berserker), "They do not rage with 4 of 20 health");
        arena.expect(!BerserkersWrath.isRaging(other), "Somebody without the charm rages");
        arena.expectNear(ProgressionTests.strikes(berserker, husk, 10.0F) / calm, 1.3D, 0.01D, "So many times as hard they strike in their rage");
        berserker.setDeltaMovement(Vec3.ZERO);
        berserker.knockback(2.0D, 1.0D, 0.0D);
        other.knockback(2.0D, 1.0D, 0.0D);
        arena.expect(berserker.getDeltaMovement().horizontalDistance() < 1.0E-6D && other.getDeltaMovement().horizontalDistance() > 0.5D, "In their rage nobody should throw them about");
        arena.after(210, () -> {
            arena.expect(!BerserkersWrath.isRaging(berserker), "The rage lasts longer than 10 seconds");
            berserker.setHealth(20.0F);
            berserker.invulnerableTime = 0;
            berserker.hurt(DamageSource.OUT_OF_WORLD, 16.0F);
            arena.expect(!BerserkersWrath.isRaging(berserker), "It does not rest after the rage");
            berserker.invulnerableTime = 0;
            berserker.hurt(DamageSource.OUT_OF_WORLD, 1000.0F);
            TestPlayer risen = berserker.respawn(arena.at(0, 0, 0));
            risen.getInventory().setItem(9, new ItemStack(DRItems.BERSERKERS_WRATH.get()));
            risen.hurt(DamageSource.OUT_OF_WORLD, 16.0F);
            arena.expect(!BerserkersWrath.isRaging(risen) && BerserkersWrath.rest(risen) > 3000, "After a death it is ready at once");
            arena.succeed();
        });
    }
}
