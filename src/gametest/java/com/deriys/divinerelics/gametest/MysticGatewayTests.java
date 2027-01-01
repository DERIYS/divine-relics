package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.core.networking.packets.GatewayChoiceC2SPacket;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.gateway.GatewayState;
import com.deriys.divinerelics.gateway.MysticGateway;
import com.deriys.divinerelics.gateway.Realm;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.peaks.ValkyriePeaks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The Mystic Gateway, the Yggdrasil Seed, and the way to Sigrun's world and back. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class MysticGatewayTests {
    private static final String BATCH = "mystic_gateway";
    private static final int ASSEMBLES = GatewayState.ASSEMBLING.getTicks();
    /** The world behind the door is filled in the background, at its own pace, while the test server rushes through its ticks. */
    private static final int LONG = 40000;

    /** One in the middle of the arena that looks south. */
    private static BlockPos gateway(Arena arena, GatewayState state) {
        BlockPos place = arena.block(0, 0, 0);
        MysticGateway.build(arena.level(), place, Direction.SOUTH, state);
        return place;
    }

    /** What it does; all of its nine blocks have to agree. */
    private static GatewayState state(Arena arena, BlockPos place) {
        GatewayState state = arena.level().getBlockState(place).getValue(MysticGateway.STATE);
        for (BlockPos pos : BlockPos.betweenClosed(place.offset(-1, 0, 0), place.offset(1, 2, 0))) {
            BlockState block = arena.level().getBlockState(pos);
            arena.expect(block.is(DRBlocks.MYSTIC_GATEWAY.get()) && block.getValue(MysticGateway.STATE) == state && MysticGateway.middle(block, pos).equals(place), "its blocks do not fit together: " + block);
        }
        return state;
    }

    private static TestPlayer visitor(Arena arena, String name, double x, Item item) {
        TestPlayer player = arena.player(name, x, 0, 3);
        player.look(180.0F, 0.0F);
        player.hold(item);
        return player;
    }

    private static boolean isInPeaks(TestPlayer player) {
        return ValkyriePeaks.isIn(player.level);
    }

    private static void stepIntoTheLight(Arena arena, TestPlayer player) {
        player.setPos(arena.at(0, 0, 0.4));
    }

    private static void stepIntoTheWayBack(TestPlayer player) {
        player.setPos(Vec3.atBottomCenterOf(ValkyriePeaks.WAY_BACK).add(0.0D, 0.0D, -0.4D));
    }

    /**
     * WHAT: The heap of stones builds itself up when somebody touches it with the seed, in 3.2 seconds, and stands as long as somebody is near. The seed is not used up. Without it only a message comes.
     * WHY: MG-1.
     * HOW: A player clicks with a stick and reads the message, then with the seed. After 3 seconds it still builds, a moment later all nine blocks are whole, and still are after another 10 seconds.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void mysticGateway_buildsItselfUpForTheSeed(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.BROKEN);
        TestPlayer player = visitor(arena, "Finder", 0, Items.STICK);
        player.rightClickBlock(place, Direction.SOUTH);
        arena.expect(state(arena, place) == GatewayState.BROKEN, "a stick woke it");
        ItemStack seed = player.hold(DRItems.YGGDRASIL_SEED.get());
        player.rightClickBlock(place.east(), Direction.SOUTH);
        arena.expect(state(arena, place) == GatewayState.ASSEMBLING, "the seed did not wake it");
        arena.after(2, () -> arena.expect(player.chat().stream().anyMatch(line -> line.contains("Something is missing")), "the player only reads " + player.chat()));
        arena.after(ASSEMBLES - 3, () -> arena.expect(state(arena, place) == GatewayState.ASSEMBLING, "it was whole too early"));
        arena.after(ASSEMBLES + 3, () -> arena.expect(state(arena, place) == GatewayState.WHOLE && seed.getCount() == 1, "it is " + state(arena, place) + ", and there are " + seed.getCount() + " seeds"));
        arena.after(ASSEMBLES + 203, () -> {
            arena.expect(state(arena, place) == GatewayState.WHOLE, "it did not stay whole");
            arena.succeed();
        });
    }

    /**
     * WHAT: The stones of a broken gateway lie scattered on the ground. Whoever clicks on the ground between them with the seed means the gateway, but not from farther away.
     * WHY: MG-1.
     * HOW: A click on the floor five blocks away does nothing, one two blocks away wakes it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void mysticGateway_wakesFromBetweenItsStones(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.BROKEN);
        TestPlayer player = visitor(arena, "Clumsy", 0, DRItems.YGGDRASIL_SEED.get());
        player.rightClickBlock(arena.block(0, -1, 5), Direction.UP);
        arena.expect(state(arena, place) == GatewayState.BROKEN, "it woke from five blocks away");
        player.rightClickBlock(arena.block(1, -1, 2), Direction.UP);
        arena.expect(state(arena, place) == GatewayState.ASSEMBLING, "it did not wake");
        arena.succeed();
    }

    /**
     * WHAT: The nine realms are closed. Without a seed in the main hand, from too far away, or while the gate still lies there, nobody opens the tenth one either, whatever their game claims.
     * WHY: MG-2.
     * HOW: Players send the choice of a realm byte for byte as their game would: every closed one with a seed, and hers without one, from 12 blocks away, and to a heap. The door may only open for the last choice, with the seed right in front of it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void mysticGateway_believesNoForgedChoice(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.BROKEN);
        TestPlayer player = visitor(arena, "Chooser", 0, DRItems.YGGDRASIL_SEED.get());
        TestPlayer cheat = visitor(arena, "Cheat", 1.5, Items.STICK);
        TestPlayer far = arena.player("Far", 0, 0, 12);
        far.hold(DRItems.YGGDRASIL_SEED.get());
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.expect(state(arena, place) == GatewayState.BROKEN, "a heap of stones opened");
        MysticGateway.build(arena.level(), place, Direction.SOUTH, GatewayState.WHOLE);
        for (Realm realm : Realm.values()) {
            if (realm != Realm.VALKYRIE_PEAKS) {
                player.sendToServer(new GatewayChoiceC2SPacket(place, realm));
            }
        }
        cheat.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        far.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        player.sendToServer(new GatewayChoiceC2SPacket(place.east(), Realm.VALKYRIE_PEAKS));
        arena.expect(state(arena, place) == GatewayState.WHOLE, "it opened for somebody it should not open for");
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.expect(state(arena, place) == GatewayState.OPENING, "it did not open for the seed");
        stepIntoTheLight(arena, player);
        arena.after(20, () -> {
            arena.expect(!isInPeaks(player), "somebody got through before the door was open");
            arena.succeed();
        });
    }

    /**
     * WHAT: When the door is open, everybody can walk through, also without a seed. They arrive in front of the second gateway, which leads each of them back to the one they have come through.
     * WHY: MG-3, MG-4.
     * HOW: One player with a seed opens it, a friend without one follows. Both have to stand near the arrival, step into the light behind them, and stand in front of their own gateway again. Once it is whole, nobody gets through its closed door.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_takesFriendsThereAndBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer owner = visitor(arena, "Owner", 0, DRItems.YGGDRASIL_SEED.get());
        TestPlayer friend = visitor(arena, "Friend", 1.5, Items.STICK);
        owner.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> {
            stepIntoTheLight(arena, owner);
            stepIntoTheLight(arena, friend);
        });
        arena.when(() -> isInPeaks(owner) && isInPeaks(friend), () -> {
            for (TestPlayer player : new TestPlayer[]{owner, friend}) {
                arena.expect(player.position().closerThan(ValkyriePeaks.ARRIVAL, 2.0D), "they arrive at " + player.position());
                arena.expect(!player.level.getBlockState(player.blockPosition().below()).isAir(), "there is no ground where they arrive");
            }
            arena.after(60, () -> {
                arena.expect(isInPeaks(owner) && isInPeaks(friend), "somebody was sent back at once");
                stepIntoTheWayBack(owner);
                stepIntoTheWayBack(friend);
            });
        });
        arena.when(() -> arena.time() > 100 && !isInPeaks(owner) && !isInPeaks(friend) && owner.isOnPortalCooldown(), () -> {
            for (TestPlayer player : new TestPlayer[]{owner, friend}) {
                Vec3 there = arena.relative(player.position());
                arena.expect(player.level == arena.level() && there.horizontalDistance() < 3.5D && there.z > 1.0D, "they came back to " + there);
            }
            arena.when(() -> state(arena, place) == GatewayState.WHOLE, () -> {
                stepIntoTheLight(arena, friend);
                arena.after(60, () -> {
                    arena.expect(!isInPeaks(friend), "somebody got through a closed door");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Whoever finds their gateway gone when they go back comes to where the world begins, and not into nothing.
     * WHY: MG-4.
     * HOW: A player goes through, the gateway is taken away, and the player steps into the way back.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_leadsHomeWithoutTheOldGate(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer player = visitor(arena, "Lost", 0, DRItems.YGGDRASIL_SEED.get());
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> stepIntoTheLight(arena, player));
        arena.when(() -> isInPeaks(player), () -> {
            arena.level().setBlockAndUpdate(place, Blocks.AIR.defaultBlockState());
            arena.after(60, () -> stepIntoTheWayBack(player));
            arena.after(65, () -> {
                BlockPos spawn = arena.level().getServer().overworld().getSharedSpawnPos();
                arena.expect(player.level == arena.level().getServer().overworld() && player.position().multiply(1, 0, 1).closerThan(new Vec3(spawn.getX() + 0.5D, 0, spawn.getZ() + 0.5D), 2.0D), "the player is at " + player.position());
                arena.expect(player.level.noCollision(player), "the player is stuck in the ground");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: A thrown hammer and a thrown axe come along when their owner goes through a gateway, there and back. They could not be called from the other side.
     * WHY: MG-5.
     * HOW: A player lets both lie in the arena and goes through: they have to be in the bag once each, and nothing may be left behind. The same on the way back.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_thrownWeaponsComeAlong(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer player = visitor(arena, "Thrower", 0, DRItems.YGGDRASIL_SEED.get());
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> {
            throwBoth(player);
            arena.after(8, () -> {
                arena.expect(player.getInventory().countItem(DRItems.MJOLNIR.get()) == 0 && player.getInventory().countItem(DRItems.LEVIATHAN_AXE.get()) == 0, "nothing was thrown");
                stepIntoTheLight(arena, player);
            });
        });
        arena.when(() -> isInPeaks(player), () -> {
            expectBoth(arena, player);
            arena.expect(arena.find(ThrownMjolnir.class).isEmpty() && arena.find(ThrownLeviathanAxe.class).isEmpty(), "a weapon stayed behind");
            arena.after(45, () -> {
                player.look(180.0F, 10.0F);
                player.getInventory().clearContent();
                throwBoth(player);
            });
            arena.after(55, () -> stepIntoTheWayBack(player));
            arena.after(60, () -> {
                arena.expect(!isInPeaks(player), "the player did not come back");
                expectBoth(arena, player);
                arena.succeed();
            });
        });
    }

    private static void throwBoth(TestPlayer player) {
        for (Item weapon : new Item[]{DRItems.MJOLNIR.get(), DRItems.LEVIATHAN_AXE.get()}) {
            ItemStack stack = player.hold(weapon);
            weapon.inventoryTick(stack, player.level, player, 0, true); // it belongs to them now
            player.rightClick();
            weapon.releaseUsing(stack, player.level, player, weapon.getUseDuration(stack) - 30);
            player.stopUsingItem();
        }
    }

    private static void expectBoth(Arena arena, TestPlayer player) {
        int hammers = player.getInventory().countItem(DRItems.MJOLNIR.get());
        int axes = player.getInventory().countItem(DRItems.LEVIATHAN_AXE.get());
        arena.expect(hammers == 1 && axes == 1, "the player has " + hammers + " hammers and " + axes + " axes");
    }

    /**
     * WHAT: When the only player has gone in, the gateway falls apart behind them. When they come back it builds itself up for them, stands as long as they are near, and falls apart again when they have gone.
     * WHY: MG-11.
     * HOW: A player goes in alone. Their gateway has to fall and then lie there as a heap. They come back: it has to build itself up by itself and stay whole while they stand 4 blocks away. Then they go 6 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_fallsApartBehindTheLastOne(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer player = visitor(arena, "Alone", 0, DRItems.YGGDRASIL_SEED.get());
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> stepIntoTheLight(arena, player));
        arena.when(() -> isInPeaks(player), () -> {
            arena.after(20, () -> arena.expect(state(arena, place) == GatewayState.OPEN, "a friend right behind would stand before a closed door: it is " + state(arena, place)));
            arena.after(70, () -> arena.expect(state(arena, place) == GatewayState.FALLING, "nobody is left, and it is " + state(arena, place)));
            arena.after(70 + GatewayState.FALLING.getTicks(), () -> {
                arena.expect(state(arena, place) == GatewayState.BROKEN, "it has fallen, and it is " + state(arena, place));
                stepIntoTheWayBack(player);
            });
            arena.after(75 + GatewayState.FALLING.getTicks(), () -> arena.expect(!isInPeaks(player) && arena.relative(player.position()).horizontalDistance() < 3.5D, "the player did not come back to the heap"));
            arena.after(110 + GatewayState.FALLING.getTicks(), () -> arena.expect(state(arena, place) == GatewayState.ASSEMBLING, "it does not welcome them, but is " + state(arena, place)));
            int whole = 120 + GatewayState.FALLING.getTicks() + ASSEMBLES;
            arena.after(whole, () -> player.setPos(arena.at(0, 0, 4)));
            arena.after(whole + 200, () -> {
                arena.expect(state(arena, place) == GatewayState.WHOLE, "somebody is near, and it is " + state(arena, place));
                player.setPos(arena.at(0, 0, 6));
            });
            arena.after(whole + 250, () -> {
                arena.expect(state(arena, place) == GatewayState.FALLING, "they have gone, and it is " + state(arena, place));
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: A gateway that was only built up falls apart as well when everybody has gone, although nobody has been through.
     * WHY: MG-11.
     * HOW: A player builds it up and stays 10 seconds beside it. It has to stand. Then they go away, and 2 seconds later it has to fall, but not at once.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 600)
    public static void mysticGateway_fallsApartUnused(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.BROKEN);
        TestPlayer player = visitor(arena, "Curious", 0, DRItems.YGGDRASIL_SEED.get());
        player.rightClickBlock(place, Direction.SOUTH);
        arena.after(ASSEMBLES + 200, () -> {
            arena.expect(state(arena, place) == GatewayState.WHOLE, "somebody is beside it, and it is " + state(arena, place));
            player.setPos(arena.at(0, 0, 8));
        });
        arena.after(ASSEMBLES + 225, () -> arena.expect(state(arena, place) == GatewayState.WHOLE, "after one second it is " + state(arena, place)));
        arena.after(ASSEMBLES + 250, () -> {
            arena.expect(state(arena, place) == GatewayState.FALLING, "nobody is near, and it is " + state(arena, place));
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever has built it up from farther away has half a minute to walk up to it. After that it falls, like every gateway that was left standing, in an older world or before a restart.
     * WHY: MG-11.
     * HOW: A whole gateway stands there, and nobody is near. It knows nothing of any visitor, as one from an older world. After 25 seconds it has to stand, after 33 it has to have begun to fall.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 800)
    public static void mysticGateway_waitsForTheFirstOne(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        arena.player("Far away", 0, 0, 12);
        arena.after(500, () -> arena.expect(state(arena, place) == GatewayState.WHOLE, "after 25 seconds it is " + state(arena, place)));
        arena.after(660, () -> {
            arena.expect(state(arena, place) == GatewayState.FALLING, "after 33 seconds it is " + state(arena, place));
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever stays near it keeps it standing for those who have gone in. Its door is open for 20 seconds all the same, and then closed. When they go as well, it falls apart.
     * WHY: MG-3, MG-11.
     * HOW: One goes in, the other one stands 5 blocks away, as far as one can click on it. The door has to be open after 19 seconds and closed after 21, and the gateway still whole 10 seconds later. Then the other one goes 9 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_waitsForWhoeverStaysNear(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer goes = visitor(arena, "Goes", 0, DRItems.YGGDRASIL_SEED.get());
        TestPlayer stays = visitor(arena, "Stays", 0, Items.STICK);
        stays.setPos(arena.at(0, 0, 5));
        goes.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> {
            stepIntoTheLight(arena, goes);
            arena.after(380, () -> arena.expect(state(arena, place) == GatewayState.OPEN && isInPeaks(goes), "after 19 seconds the door is " + state(arena, place)));
            arena.after(420, () -> {
                arena.expect(state(arena, place) == GatewayState.WHOLE, "after 21 seconds the door is " + state(arena, place));
                stepIntoTheLight(arena, stays);
            });
            arena.after(425, () -> {
                arena.expect(!isInPeaks(stays), "somebody got through a closed door");
                stays.setPos(arena.at(0, 0, 5));
            });
            arena.after(620, () -> {
                arena.expect(state(arena, place) == GatewayState.WHOLE, "somebody is near, and it is " + state(arena, place));
                stays.setPos(arena.at(0, 0, 9));
            });
            arena.after(670, () -> {
                arena.expect(state(arena, place) == GatewayState.FALLING, "everybody has gone, and it is " + state(arena, place));
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever throws the hammer in creative mode still has it, so it does not come along as a second one.
     * WHY: MG-5.
     * HOW: A creative player throws it and goes through. They have one hammer, and none is left behind.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_doublesNoHammer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer player = visitor(arena, "Creative", 0, DRItems.YGGDRASIL_SEED.get());
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> {
            player.setGameMode(GameType.CREATIVE);
            player.getInventory().clearContent();
            ItemStack hammer = player.hold(DRItems.MJOLNIR.get());
            hammer.getItem().inventoryTick(hammer, player.level, player, 0, true);
            player.rightClick();
            hammer.getItem().releaseUsing(hammer, player.level, player, hammer.getUseDuration() - 30);
            player.stopUsingItem();
            arena.after(8, () -> {
                arena.expect(arena.find(ThrownMjolnir.class).size() == 1 && player.getInventory().countItem(DRItems.MJOLNIR.get()) == 1, "Set-up: a creative player should throw the hammer and still have it");
                stepIntoTheLight(arena, player);
            });
        });
        arena.when(() -> isInPeaks(player), () -> {
            arena.expect(player.getInventory().countItem(DRItems.MJOLNIR.get()) == 1, "they have " + player.getInventory().countItem(DRItems.MJOLNIR.get()) + " hammers now");
            arena.expect(arena.find(ThrownMjolnir.class).isEmpty(), "the thrown one is still there");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever goes through the light so fast that they are in front of it in one tick and behind it in the next is on the other side all the same, on foot and in the air. A slow line looks the same to the
     * server. Whoever runs past the gateway stays here.
     * WHY: MG-3.
     * HOW: The games of three players tell the server that they have moved by 3.5 blocks at once: one straight through the door on the ground, one gliding, and one beside the gateway.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_missesNobodyWhoIsFast(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer opener = visitor(arena, "Opener", 5, DRItems.YGGDRASIL_SEED.get());
        TestPlayer runs = visitor(arena, "Runs", 0, Items.STICK);
        TestPlayer glides = visitor(arena, "Glides", 0, Items.STICK);
        TestPlayer passes = visitor(arena, "Passes", -4, Items.STICK);
        opener.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> {
            runs.standAt(arena.at(0.2, 0, 2));
            glides.standAt(arena.at(-0.2, 0.4, 2));
            passes.standAt(arena.at(-4, 0, 2));
            arena.after(5, () -> {
                arena.expect(!isInPeaks(runs) && !isInPeaks(glides), "somebody went through from two blocks before the door");
                glides.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
                glides.startFallFlying();
                runs.setPos(arena.at(0.2, 0, -1.5));
                glides.setPos(arena.at(-0.2, 0.4, -1.5));
                passes.setPos(arena.at(-4, 0, -1.5));
            });
            arena.after(8, () -> {
                arena.expect(isInPeaks(runs), "whoever ran was missed and is at " + arena.relative(runs.position()));
                arena.expect(isInPeaks(glides), "whoever flew was missed and is at " + arena.relative(glides.position()));
                arena.expect(!isInPeaks(passes) && !isInPeaks(opener), "somebody was taken who has not touched the light");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: On the other side the player's own game still knows the effects they have and what they may do, there and back.
     * WHY: MG-9.
     * HOW: A player with Night Vision goes through and back. Each time their game has to hear of the effect and of their abilities after it has heard of the new world.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_effectsComeAlong(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer player = visitor(arena, "Sees", 0, DRItems.YGGDRASIL_SEED.get());
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000));
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> {
            player.clearMailbox();
            stepIntoTheLight(arena, player);
        });
        arena.when(() -> isInPeaks(player), () -> {
            expectToldAgain(arena, player);
            arena.after(45, () -> {
                player.clearMailbox();
                stepIntoTheWayBack(player);
            });
            arena.after(50, () -> {
                arena.expect(!isInPeaks(player), "the player did not come back");
                expectToldAgain(arena, player);
                arena.succeed();
            });
        });
    }

    private static void expectToldAgain(Arena arena, TestPlayer player) {
        arena.expect(player.hasEffect(MobEffects.NIGHT_VISION), "the effect is gone");
        arena.expect(player.packets(ClientboundUpdateMobEffectPacket.class).stream().anyMatch(packet -> packet.getEffect() == MobEffects.NIGHT_VISION), "the player's game has not heard of the effect");
        arena.expect(!player.packets(ClientboundPlayerAbilitiesPacket.class).isEmpty(), "the player's game has not heard what they may do");
    }

    /**
     * WHAT: If everything around the old gateway is built up, one comes home to where the world begins, and not into a wall.
     * WHY: MG-4.
     * HOW: While a player is on the other side, stone is put all around the gateway. They step into the way back, and may not be stuck in anything.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = LONG)
    public static void mysticGateway_leadsIntoNoWall(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer player = visitor(arena, "Walled", 0, DRItems.YGGDRASIL_SEED.get());
        player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
        arena.when(() -> state(arena, place) == GatewayState.OPEN, () -> stepIntoTheLight(arena, player));
        arena.when(() -> isInPeaks(player), () -> {
            for (BlockPos pos : BlockPos.betweenClosed(place.offset(-3, 0, -4), place.offset(3, 3, 4))) {
                if (!arena.level().getBlockState(pos).is(DRBlocks.MYSTIC_GATEWAY.get())) {
                    arena.level().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
            }
            arena.after(45, () -> stepIntoTheWayBack(player));
            arena.after(50, () -> {
                arena.expect(!isInPeaks(player), "the player did not come back");
                arena.expect(player.level.noCollision(player), "the player is stuck at " + arena.relative(player.position()));
                arena.expect(arena.relative(player.position()).horizontalDistance() > 5.0D, "the player stands in the wall at " + arena.relative(player.position()));
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: A door that would lead to a place without a way back does not open, and says so. Whoever is there without a way back is brought home.
     * WHY: MG-10.
     * HOW: A creative player has broken the second gateway while somebody was there: that one has to be home a moment later. Then another one chooses the realm, and the door has to stay closed. At last the gateway is put back.
     */
    @GameTest(template = Arena.LARGE, batch = "mystic_gateway_without_a_way_back", timeoutTicks = LONG)
    public static void mysticGateway_leadsNowhereWithoutAWayBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        ServerLevel peaks = arena.level().getServer().getLevel(ValkyriePeaks.WORLD);
        CompoundTag wayBack = peaks.getBlockEntity(ValkyriePeaks.WAY_BACK).saveWithoutMetadata();
        TestPlayer left = visitor(arena, "Left behind", 5, Items.STICK);
        left.travelTo(peaks, ValkyriePeaks.ARRIVAL);
        peaks.setBlockAndUpdate(ValkyriePeaks.WAY_BACK, Blocks.AIR.defaultBlockState());
        arena.when(() -> !isInPeaks(left), () -> {
            arena.expect(left.level.noCollision(left), "they are stuck at " + left.position());
            TestPlayer player = visitor(arena, "Careful", 0, DRItems.YGGDRASIL_SEED.get());
            player.sendToServer(new GatewayChoiceC2SPacket(place, Realm.VALKYRIE_PEAKS));
            arena.everyTick(() -> arena.expect(state(arena, place) != GatewayState.OPEN, "the door opened"));
            arena.when(() -> state(arena, place) == GatewayState.WHOLE && player.chat().stream().anyMatch(line -> line.contains("finds nothing")), () -> {
                MysticGateway.build(peaks, ValkyriePeaks.WAY_BACK, Direction.NORTH, GatewayState.OPEN);
                peaks.getBlockEntity(ValkyriePeaks.WAY_BACK).load(wayBack);
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever dies keeps the seed, and only the seed: without it they could never get back to the things they have lost behind a gateway.
     * WHY: MG-6.
     * HOW: A player with a seed and a diamond dies and comes back. They have one seed, the diamond lies on the ground, and no seed does.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 60)
    public static void yggdrasilSeed_staysWithItsOwner(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Mortal", 0, 0, 0);
        player.hold(DRItems.YGGDRASIL_SEED.get());
        player.getInventory().add(new ItemStack(Items.DIAMOND));
        player.hurt(DamageSource.OUT_OF_WORLD, 1000.0F);
        arena.expect(player.isDeadOrDying(), "the player lives");
        arena.after(5, () -> {
            arena.expect(arena.itemsOnGround(DRItems.YGGDRASIL_SEED.get()) == 0 && arena.itemsOnGround(Items.DIAMOND) == 1, "the wrong things lie on the ground");
            TestPlayer again = player.respawn(arena.at(3, 0, 3));
            arena.expect(again.getInventory().countItem(DRItems.YGGDRASIL_SEED.get()) == 1, "they have " + again.getInventory().countItem(DRItems.YGGDRASIL_SEED.get()) + " seeds");
            again.hurt(DamageSource.OUT_OF_WORLD, 1000.0F);
            TestPlayer twice = again.respawn(arena.at(3, 0, 3));
            arena.expect(twice.getInventory().countItem(DRItems.YGGDRASIL_SEED.get()) == 1, "after the second time they have " + twice.getInventory().countItem(DRItems.YGGDRASIL_SEED.get()));
            arena.succeed();
        });
    }

    /**
     * WHAT: Nobody in survival mode can break a gateway, no explosion either. In creative mode all of it goes at once.
     * WHY: MG-7.
     * HOW: A pickaxe makes no progress and an explosion leaves it whole. Then a creative player breaks one corner, and all nine blocks have to be gone.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 60)
    public static void mysticGateway_cannotBeBroken(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockPos place = gateway(arena, GatewayState.WHOLE);
        TestPlayer player = visitor(arena, "Miner", 0, Items.NETHERITE_PICKAXE);
        arena.expect(arena.level().getBlockState(place).getDestroyProgress(player, arena.level(), place) <= 0.0F, "the pickaxe gets through");
        arena.level().explode(null, place.getX() + 0.5D, place.getY() + 1.0D, place.getZ() + 1.5D, 6.0F, Explosion.BlockInteraction.DESTROY);
        arena.expect(state(arena, place) == GatewayState.WHOLE, "the explosion changed it");
        player.setGameMode(GameType.CREATIVE);
        player.gameMode.destroyBlock(place.offset(1, 2, 0));
        for (BlockPos pos : BlockPos.betweenClosed(place.offset(-1, 0, 0), place.offset(1, 2, 0))) {
            arena.expect(!arena.level().getBlockState(pos).is(DRBlocks.MYSTIC_GATEWAY.get()), "a piece of it is still there");
        }
        arena.succeed();
    }
}
