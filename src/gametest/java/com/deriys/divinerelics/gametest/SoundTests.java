package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.entities.entity.WalkingDead;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.deriys.divinerelics.miniboss.dreki.DrekiMoves;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import com.deriys.divinerelics.recall.ReturningWeapon;
import com.deriys.divinerelics.sound.RelicSound;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Which sound the server sends for what happens. How the loops come and go on a player's own computer is checked by HeldSoundTest and WeaponSoundsTest, the recordings by SoundFilesTest. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class SoundTests {
    private static final String BATCH = "sounds";

    /** How often this player has heard a sound from closer than 5 blocks to a place. The tests next door can be heard as well. */
    private static long heard(TestPlayer player, SoundEvent sound, Vec3 place) {
        long fixed = player.packets(ClientboundSoundPacket.class).stream().filter(packet -> packet.getSound() == sound && place.closerThan(new Vec3(packet.getX(), packet.getY(), packet.getZ()), 5.0D)).count();
        long moving = player.packets(ClientboundSoundEntityPacket.class).stream().filter(packet -> packet.getSound() == sound && player.level.getEntity(packet.getId()) != null
                && place.closerThan(player.level.getEntity(packet.getId()).position(), 5.0D)).count();
        return fixed + moving;
    }

    private static void expectHeard(Arena arena, TestPlayer player, SoundEvent sound, Vec3 place, long times) {
        long heard = heard(player, sound, place);
        arena.expect(heard == times, sound.getLocation().getPath() + " was heard " + heard + " times instead of " + times);
    }

    /**
     * WHAT: Every sound of the mod has its place in sounds.json, so that a recording only has to be put into the folder.
     * WHY: SO-5.
     * HOW: The sounds the game knows and the entries of sounds.json must be the same.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 20)
    public static void sounds_allHaveTheirEntry(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        try (Reader reader = Files.newBufferedReader(ModList.get().getModFileById("divinerelics").getFile().findResource("assets", "divinerelics", "sounds.json"))) {
            JsonObject entries = JsonParser.parseReader(reader).getAsJsonObject();
            List<String> known = ForgeRegistries.SOUND_EVENTS.getKeys().stream().filter(name -> name.getNamespace().equals("divinerelics")).map(ResourceLocation::getPath).toList();
            for (String name : known) {
                arena.expect(entries.has(name), name + " is missing in sounds.json");
            }
            for (String name : entries.keySet()) {
                arena.expect(known.contains(name), "The game does not know " + name + " from sounds.json");
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        arena.succeed();
    }

    // ---------------------------------------------------------------- thrown weapons

    private static <W extends AbstractArrow> W thrown(Arena arena, TestPlayer owner, ItemStack stack, BiFunction<TestPlayer, ItemStack, W> weapon, Vec3 from, Vec3 way) {
        W thrown = weapon.apply(owner, stack);
        thrown.setPos(from);
        thrown.shoot(way.x, way.y, way.z, 1.5F, 0.0F);
        thrown.setNoGravity(true);
        return arena.add(thrown);
    }

    /** Three walls and a ceiling beside each other, and somebody who hears what is thrown at them. */
    private static void throwAtEverything(GameTestHelper helper, ItemStack stack, BiFunction<TestPlayer, ItemStack, AbstractArrow> weapon, SoundEvent ground, SoundEvent wall, SoundEvent ceiling, SoundEvent wood) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("Thrower", 0, 0, -6);
        int[] lanes = {-9, -3, 3, 9}; // all of them close enough to be heard
        for (int i = -1; i <= 1; i++) {
            for (int j = 0; j <= 3; j++) {
                arena.setBlock(lanes[1] + i, j, 4, Blocks.STONE);
                arena.setBlock(lanes[3] + i, j, 4, Blocks.OAK_PLANKS);
                arena.setBlock(lanes[2] + i, 6, j - 1, Blocks.STONE);
            }
        }
        TestPlayer far = arena.player("Far", 0, 0, -22);
        Vec3 ahead = new Vec3(0, 0, 1);
        thrown(arena, owner, stack, weapon, arena.at(lanes[0], 3, 0), new Vec3(0, -1, 0.1D));
        thrown(arena, owner, stack, weapon, arena.at(lanes[1], 1.6, 0), ahead);
        thrown(arena, owner, stack, weapon, arena.at(lanes[2], 2, 0), new Vec3(0, 1, 0.1D));
        thrown(arena, owner, stack, weapon, arena.at(lanes[3], 1.6, 0), ahead);
        arena.after(12, () -> {
            expectHeard(arena, owner, ground, arena.at(lanes[0], 0, 0), 1);
            expectHeard(arena, owner, wall, arena.at(lanes[1], 1.6, 4), 1);
            expectHeard(arena, owner, ceiling, arena.at(lanes[2], 6, 0), 1);
            expectHeard(arena, owner, wood, arena.at(lanes[3], 1.6, 4), 1);
            expectHeard(arena, far, wall, arena.at(lanes[1], 1.6, 4), 1); // 26 blocks away one still hears the weapon fly
            arena.succeed();
        });
    }

    /**
     * WHAT: One hears whether the hammer hits the ground, a wall or a ceiling.
     * WHY: SO-7.
     * HOW: Four hammers are thrown at the ground, a stone wall, a ceiling and a wall of planks. For something so heavy wood is a wall like any other.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_hammerTellsWhatItHits(GameTestHelper helper) {
        throwAtEverything(helper, new ItemStack(DRItems.MJOLNIR.get()), (owner, stack) -> new ThrownMjolnir(owner.level, owner, stack), DRSounds.MJOLNIR_IMPACT.get(),
                RelicSound.MJOLNIR_HIT_WALL.get(), RelicSound.MJOLNIR_HIT_CEILING.get(), RelicSound.MJOLNIR_HIT_WALL.get());
    }

    /**
     * WHAT: One hears whether the axe sticks in the ground, a wall, a ceiling or wood.
     * WHY: SO-7.
     * HOW: Four axes are thrown at the ground, a stone wall, a ceiling and a wall of planks.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_axeTellsWhatItHits(GameTestHelper helper) {
        throwAtEverything(helper, new ItemStack(DRItems.LEVIATHAN_AXE.get()), (owner, stack) -> new ThrownLeviathanAxe(owner.level, owner, stack), DRSounds.LEVIATHAN_AXE_IMPACT.get(),
                RelicSound.LEVIATHAN_HIT_WALL.get(), RelicSound.LEVIATHAN_HIT_CEILING.get(), RelicSound.LEVIATHAN_HIT_WOOD.get());
    }

    /**
     * WHAT: One hears whether the spear sticks in the ground, a wall, a ceiling or wood.
     * WHY: SO-7.
     * HOW: Four spears are thrown at the ground, a stone wall, a ceiling and a wall of planks.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_spearTellsWhatItHits(GameTestHelper helper) {
        throwAtEverything(helper, new ItemStack(DRItems.DRAUPNIR_SPEAR.get()), (owner, stack) -> new ThrownDraupnirSpear(owner.level, owner, stack), DRSounds.DRAUPNIR_SPEAR_LANDING.get(),
                RelicSound.DRAUPNIR_SPEAR_HIT_WALL.get(), RelicSound.DRAUPNIR_SPEAR_HIT_CEILING.get(), RelicSound.DRAUPNIR_SPEAR_HIT_WOOD.get());
    }

    /**
     * WHAT: The hammer bounces off, lands, is called with a snap at its owner's hand, breaks loose a moment later and is caught, and each of that is heard once.
     * WHY: SO-7, MJ-22.
     * HOW: A hammer is thrown at a stone wall and called back when it stands on the ground.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sounds_ofAHammerThatIsCalled(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("Owner", 0, 0, -6);
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 4; y++) {
                arena.setBlock(x, y, 6, Blocks.BEDROCK);
            }
        }
        owner.hold(DRItems.MJOLNIR.get());
        owner.face(arena.at(0, 1.6, 6));
        owner.holdRightClickFor(20, () -> arena.after(50, () -> {
            ThrownMjolnir hammer = arena.find(ThrownMjolnir.class).get(0);
            Vec3 place = hammer.position();
            arena.expect(hammer.isStuck(), "Set-up: the hammer should stand on the ground");
            expectHeard(arena, owner, RelicSound.MJOLNIR_LAND.get(), place, 1);
            owner.rightClickWithEmptyHand();
            arena.after(3, () -> {
                expectHeard(arena, owner, RelicSound.MJOLNIR_CALL.get(), owner.position(), 1);
                expectHeard(arena, owner, RelicSound.MJOLNIR_LOOSE.get(), place, 0);
            });
            arena.after(40, () -> {
                expectHeard(arena, owner, RelicSound.MJOLNIR_LOOSE.get(), place, 1);
                expectHeard(arena, owner, RelicSound.MJOLNIR_CATCH.get(), owner.position().add(0, 1, 0), 1);
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: The axe is called at its owner's hand, breaks loose, breaks a block that is in its way and hits somebody on its way back, and each of that is heard.
     * WHY: SO-7, LA-11.
     * HOW: An axe is thrown at a stone wall. A wall of glass without a way around it and a husk come between it and its owner before it is called.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sounds_ofAnAxeThatIsCalled(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("Owner", 0, 0, -6);
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 4; y++) {
                arena.setBlock(x, y, 6, Blocks.STONE);
            }
        }
        owner.hold(DRItems.LEVIATHAN_AXE.get());
        owner.face(arena.at(0, 1.6, 6));
        owner.holdRightClickFor(20, () -> arena.after(20, () -> {
            Vec3 place = arena.find(ThrownLeviathanAxe.class).get(0).position();
            for (int x = -9; x <= 9; x++) {
                for (int y = 0; y <= 8; y++) {
                    arena.setBlock(x, y, 3, Blocks.GLASS);
                }
            }
            Husk husk = arena.dummy(0, 0, -1, 200);
            owner.rightClickWithEmptyHand();
            arena.after(50, () -> {
                expectHeard(arena, owner, RelicSound.LEVIATHAN_CALL.get(), owner.position(), 1);
                expectHeard(arena, owner, RelicSound.LEVIATHAN_LOOSE.get(), place, 1);
                arena.expect(count(arena, owner, RelicSound.LEVIATHAN_BREAK.get()) >= 1, "one does not hear the glass break");
                expectHeard(arena, owner, RelicSound.LEVIATHAN_HIT_BACK.get(), husk.position(), 1);
                arena.expect(count(arena, owner, RelicSound.LEVIATHAN_HIT_ENEMY.get()) == 0, "on its way back it sounds like on its way out");
                expectHeard(arena, owner, DRSounds.LEVIATHAN_AXE_CATCH.get(), owner.position().add(0, 1, 0), 1);
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Whom the charged axe freezes solid is heard to freeze on the players' own computers, together with the ice they see there; the sounds of an ordinary hit are not heard as well. If only the legs of a player freeze, one hears the
     * axe hit and bounce off as usual, but not the frost of an ordinary throw. Whoever cannot be frozen sounds as always.
     * WHY: LA-22.
     * HOW: Three charged axes are thrown at a husk, a player and an iron golem.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_ofAChargedAxe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("Thrower", 0, 0, -8);
        LivingEntity[] targets = {arena.dummy(-8, 0, 2, 100), arena.player("Target", 0, 0, 2), arena.passive(EntityType.IRON_GOLEM, 8, 0, 2)};
        for (LivingEntity target : targets) {
            ThrownLeviathanAxe axe = new ThrownLeviathanAxe(owner.level, owner, new ItemStack(DRItems.LEVIATHAN_AXE.get()));
            axe.setCharged(true);
            axe.setPos(target.position().add(0, 1, -4));
            axe.shoot(0, 0, 1, 1.5F, 0.0F);
            arena.add(axe);
        }
        arena.after(12, () -> {
            for (int i = 0; i < targets.length; i++) {
                arena.expect(targets[i].getHealth() < targets[i].getMaxHealth(), "Set-up: the axe should have hit " + targets[i].getName().getString());
                expectHeard(arena, owner, RelicSound.LEVIATHAN_HIT_ENEMY.get(), targets[i].position(), i == 0 ? 0 : 1);
                expectHeard(arena, owner, RelicSound.LEVIATHAN_FREEZE.get(), targets[i].position(), i == 2 ? 1 : 0);
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Called out of the ice, the axe is heard to hit whoever else stands in its way, also right beside the frozen creature.
     * WHY: LA-22, SO-7.
     * HOW: As soon as one husk is frozen, another one is put right in front of it, so that the axe goes through it in its first moment.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_ofAnAxeCalledOutOfTheIce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("Thrower", 0, 0, -8);
        Husk frozen = arena.dummy(0, 0, 2, 100);
        ThrownLeviathanAxe axe = new ThrownLeviathanAxe(owner.level, owner, new ItemStack(DRItems.LEVIATHAN_AXE.get()));
        axe.setCharged(true);
        axe.setPos(frozen.position().add(0, 1, -4));
        axe.shoot(0, 0, 1, 1.5F, 0.0F);
        arena.add(axe);
        arena.when(() -> axe.ice().isHolding(), () -> arena.after(5, () -> {
            Husk beside = arena.dummy(0, 0, 1.5, 100);
            axe.call();
            arena.after(15, () -> {
                arena.expect(beside.getHealth() < beside.getMaxHealth(), "Set-up: the axe should have hit the other husk on its way back");
                expectHeard(arena, owner, RelicSound.LEVIATHAN_HIT_BACK.get(), beside.position(), 1);
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: A weapon that comes back by itself, because its owner is too far away, is called like any other: one hears it once at their hand, and the hammer waits for the snap.
     * WHY: SO-21, MJ-22.
     * HOW: Two players throw the hammer and the axe at a wall and are put 90 blocks above it, then 110. Neither of them calls. Up there nothing must be heard at first, then the call, and three ticks later the hammer
     * must not be on its way yet. Until the weapon is back the call must not be heard again.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void sounds_ofWeaponsThatComeBackByThemselves(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] back = {0};
        Map.of(DRItems.MJOLNIR.get(), RelicSound.MJOLNIR_CALL.get(), DRItems.LEVIATHAN_AXE.get(), RelicSound.LEVIATHAN_CALL.get()).forEach((item, call) -> {
            boolean isHammer = item == DRItems.MJOLNIR.get();
            int x = isHammer ? -8 : 8;
            TestPlayer owner = arena.player(isHammer ? "Hammer" : "Axe", x, 0, -6);
            for (int beside = -2; beside <= 2; beside++) {
                for (int y = 0; y <= 4; y++) {
                    arena.setBlock(x + beside, y, 6, Blocks.BEDROCK);
                }
            }
            owner.hold(item);
            owner.face(arena.at(x, 1.6, 6));
            owner.holdRightClickFor(20, () -> arena.after(50, () -> {
                ReturningWeapon weapon = arena.find(ReturningWeapon.class).stream().filter(thrown -> thrown.getOwner() == owner).findFirst().orElseThrow();
                owner.setNoGravity(true); // hovers
                owner.setPos(arena.at(x, 90, -6));
                arena.after(5, () -> {
                    expectHeard(arena, owner, call, owner.position(), 0);
                    owner.setPos(arena.at(x, 110, -6));
                    arena.after(3, () -> {
                        expectHeard(arena, owner, call, owner.position(), 1);
                        arena.expect(weapon.isCalled() && weapon.isReturning() != isHammer, "the axe should be on its way at once, and the hammer only after the snap");
                    });
                    arena.when(weapon::isRemoved, () -> {
                        expectHeard(arena, owner, call, owner.position(), 1);
                        arena.expect(owner.getInventory().contains(new ItemStack(item)), "Set-up: the weapon should have come back");
                        if (++back[0] == 2) {
                            arena.succeed();
                        }
                    });
                });
            }));
        });
    }

    // ---------------------------------------------------------------- bosses

    /**
     * WHAT: Every time Thor calls his hammer back one hears his snap, once for each throw, in the moment in which it turns back, and from far away as well.
     * WHY: SO-21.
     * HOW: Thor throws twice at a dummy. The player stands almost 30 blocks away from him, where an ordinary sound is not heard any more.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void sounds_ofThorWhoCallsHisHammer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = ThorFightTests.puppet(arena, 0, -14);
        Husk target = arena.dummy(0, 0, 6, 1000);
        TestPlayer player = arena.player("Listener", 14, 0, 12);
        ThorSummoningTests.tough(player);
        int[] thrown = {0};
        arena.everyTick(() -> arena.find(ThrownMjolnir.class).stream().filter(hammer -> hammer.getOwner() == thor && thor.waitsForMjolnir())
                .forEach(hammer -> expectHeard(arena, player, RelicSound.MJOLNIR_CALL.get(), thor.position(), hammer.isReturning() ? thrown[0] : thrown[0] - 1)));
        Runnable[] throwsIt = {null};
        throwsIt[0] = () -> {
            thrown[0]++;
            thor.startAttack(ThorAttackState.MJOLNIR_THROW, target);
            arena.when(thor::waitsForMjolnir, () -> arena.when(() -> !thor.waitsForMjolnir(), () -> {
                expectHeard(arena, player, RelicSound.MJOLNIR_CALL.get(), thor.position(), thrown[0]);
                if (thrown[0] == 2) {
                    arena.succeed();
                } else {
                    arena.after(40, throwsIt[0]);
                }
            }));
        };
        arena.after(5, throwsIt[0]);
    }

    /**
     * WHAT: The Hateful and Thor cry out louder when they lose much health at once.
     * WHY: SO-9.
     * HOW: Each of them is struck lightly and hard.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_ofBadlyHurtBosses(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = MiniBossTests.still(arena, DREntityTypes.HATEFUL.get(), -6, 0);
        ThorEntity thor = arena.calmThor(6, 0, 0);
        TestPlayer player = arena.player("Listener", 0, 0, 6);
        arena.after(2, () -> {
            for (LivingEntity boss : List.of(hateful, thor)) {
                SoundEvent hurt = boss == thor ? RelicSound.THOR_HURT.get() : BossSounds.of("hateful", "hurt");
                SoundEvent heavy = boss == thor ? RelicSound.THOR_HURT_HEAVY.get() : BossSounds.of("hateful", "hurt_heavy");
                boss.hurt(DamageSource.OUT_OF_WORLD, 2.0F);
                expectHeard(arena, player, hurt, boss.position(), 1);
                expectHeard(arena, player, heavy, boss.position(), 0);
                boss.invulnerableTime = 0;
                boss.hurt(DamageSource.OUT_OF_WORLD, 30.0F);
                expectHeard(arena, player, hurt, boss.position(), 1);
                expectHeard(arena, player, heavy, boss.position(), 1);
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: As far as an attack of Thor reaches, and always within 16 blocks, at least 60 percent of its loudness is left.
     * WHY: TH-27.
     * HOW: Seven Thors each begin another attack. How far Minecraft lets a sound be heard follows from the volume it is sent with; the reach of the attacks comes from the settings.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_ofThorsAttacksStayLoudWithinHisReach(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Listener", 0, 0, 0);
        Map<ThorAttackState, Double> attacks = new EnumMap<>(Map.of(ThorAttackState.MELEE_ATTACK, 16.0D, ThorAttackState.LEG_ATTACK, 16.0D,
                ThorAttackState.CLAP_ATTACK, Math.max(16.0D, DivineRelicsCommonConfig.THOR_CLAP_RADIUS.get()), ThorAttackState.GROUND_ATTACK, Math.max(16.0D, DivineRelicsCommonConfig.THOR_GROUND_RADIUS.get()),
                ThorAttackState.MJOLNIR_THROW, DivineRelicsCommonConfig.THOR_FOLLOW_RANGE.get(), ThorAttackState.SHOCKWAVE, DivineRelicsCommonConfig.THOR_SHOCKWAVE_RANGE.get(),
                ThorAttackState.LIGHTNING_ATTACK, DivineRelicsCommonConfig.THOR_SHOCKWAVE_RANGE.get()));
        Map<ThorAttackState, ThorEntity> thors = new EnumMap<>(ThorAttackState.class);
        Husk target = arena.dummy(0, 0, 12, 1000);
        attacks.keySet().forEach(attack -> {
            ThorEntity thor = arena.calmThor(-12 + 4 * thors.size(), 0, -12);
            thors.put(attack, thor);
        });
        arena.after(2, () -> thors.forEach((attack, thor) -> thor.startAttack(attack, target)));
        arena.after(10, () -> { // before the first of them hits
            thors.forEach((attack, thor) -> {
                List<ClientboundSoundPacket> heard = player.packets(ClientboundSoundPacket.class).stream().filter(packet -> packet.getSound().getLocation().getPath().startsWith("thor_")
                        && packet.getSound().getLocation().getPath().endsWith("_attack") && new Vec3(packet.getX(), packet.getY(), packet.getZ()).closerThan(thor.position(), 2.0D)).toList();
                arena.expect(heard.size() == 1, attack + " should be heard once, but was heard " + heard.size() + " times");
                double left = 1.0D - attacks.get(attack) / (16.0D * heard.get(0).getVolume());
                arena.expect(left > 0.59D, "Of " + attack + " only " + Math.round(100.0D * left) + " percent are left after " + attacks.get(attack) + " blocks");
                thor.discard();
            });
            arena.succeed();
        });
    }

    /**
     * WHAT: Players are told about the hammer and the axe over the whole way they fly.
     * WHY: SO-11. A client only plays the sounds of a weapon that it knows of.
     * HOW: Compares how far away players get to know about them with how far they fly.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 20)
    public static void sounds_ofHammerAndAxeLastOverTheirWholeWay(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (EntityType<?> weapon : List.of(DREntityTypes.THROWN_MJOLNIR.get(), DREntityTypes.THROWN_LEVIATHAN.get())) {
            arena.expect(16 * weapon.clientTrackingRange() >= ReturningWeapon.FARTHEST, weapon + " is only known within " + 16 * weapon.clientTrackingRange() + " blocks");
        }
        arena.succeed();
    }

    /**
     * WHAT: Whoever attacks somebody who slips aside under Bifrost Protection hears that clearly, once. Others hear it as well.
     * WHY: SO-13.
     * HOW: One wearer is struck by a player beside them, one is shot at by a player 28 blocks away, farther than Minecraft lets a sound be heard. Another player stands
     * beside each wearer. How much is left of the loudness follows from the volume and from the distance.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 40)
    public static void sounds_ofADodgeReachTheAttackerClearly(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (boolean shoots : new boolean[]{false, true}) {
            double x = shoots ? 8 : -8;
            TestPlayer wearer = arena.player(shoots ? "ShotAt" : "Struck", x, 0, -14);
            TestPlayer attacker = arena.player(shoots ? "Shooter" : "Fighter", x, 0, shoots ? 14 : -12);
            TestPlayer other = arena.player(shoots ? "Bystander1" : "Bystander2", x + 2, 0, -14);
            wearer.addEffect(new MobEffectInstance(DREffects.BIFROST_PROTECTION.get(), 200));
            arena.after(2, () -> wearer.hurt(shoots ? DamageSource.arrow(new Arrow(arena.level(), attacker), attacker) : DamageSource.playerAttack(attacker), 5.0F));
            arena.after(4, () -> {
                arena.expect(wearer.getHealth() == wearer.getMaxHealth(), "Set-up: the wearer should slip aside");
                for (TestPlayer listener : List.of(attacker, other)) {
                    List<ClientboundSoundPacket> heard = listener.packets(ClientboundSoundPacket.class).stream()
                            .filter(packet -> packet.getSound().getLocation().getPath().startsWith("heimdall_gauntlet_dodge") && Math.abs(packet.getX() - wearer.getX()) < 6.0D).toList();
                    arena.expect(heard.size() == 1, listener.getName().getString() + " should hear the dodge once, but heard it " + heard.size() + " times");
                    ClientboundSoundPacket sound = heard.get(0);
                    double left = 1.0D - new Vec3(sound.getX(), sound.getY(), sound.getZ()).distanceTo(attacker.getEyePosition()) / (16.0D * sound.getVolume());
                    arena.expect(listener == other || left >= 0.74D, "The attacker should hear at least 75 percent, but hears " + Math.round(100.0D * left));
                }
            });
        }
        arena.after(6, arena::succeed);
    }

    /**
     * WHAT: The server does not tie the sound of a Guardian Shield that opens to a place, where it would stay behind.
     * WHY: SO-16.
     * HOW: One player raises the shield in the main hand and one in the off hand, a third one stands beside them. Every game plays the sound itself, as soon as it shows the shield
     * open (ShieldSoundsTest), so nobody may be told about it by the server as well.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 40)
    public static void sounds_ofAnOpeningShieldDoNotStayBehind(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer listener = arena.player("Listener", 0, 0, 3);
        TestPlayer main = arena.player("MainHand", -2, 0, 0);
        TestPlayer off = arena.player("OffHand", 2, 0, 0);
        main.hold(DRItems.GUARDIAN_SHIELD.get());
        off.holdOffhand(DRItems.GUARDIAN_SHIELD.get());
        main.rightClick(InteractionHand.MAIN_HAND);
        off.rightClick(InteractionHand.OFF_HAND);
        arena.after(3, () -> {
            arena.expect(main.isUsingItem() && off.isUsingItem(), "Set-up: both should hold the shield up");
            for (TestPlayer player : List.of(listener, main, off)) {
                arena.expect(count(arena, player, DRSounds.GUARDIAN_SHIELD_OPEN.get()) == 0, "The sound stays behind where the shield was opened");
                arena.expect(!player.heard(DRSounds.GUARDIAN_SHIELD_OPEN.get()), "The sound is heard twice, from the server and from the game of " + player.getName().getString());
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: One hears the armor of a Draugr and of a Hel Walker when they walk, and their blade when it hits somebody. Hurt and dying they have voices of their own.
     * WHY: SO-24.
     * HOW: Each of them runs at a player. On the way its armor has to be heard. Its attack has to be heard before the first hit, and the blade once at whom it hits. Then it is struck twice, the second
     * time to death.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void sounds_ofDraugrAndHelWalkers(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] done = {0};
        speaks(arena, DREntityTypes.DRAUGR.get(), -12, List.of(DRSounds.DRAUGR_ATTACK.get()), DRSounds.DRAUGR_STEP.get(), DRSounds.DRAUGR_BLOW.get(), List.of(DRSounds.DRAUGR_HURT.get()), DRSounds.DRAUGR_DEATH.get(), () -> done[0]++);
        speaks(arena, DREntityTypes.HEL_WALKER.get(), 12, List.of(DRSounds.HEL_WALKER_ATTACK_1.get(), DRSounds.HEL_WALKER_ATTACK_2.get(), DRSounds.HEL_WALKER_ATTACK_3.get()),
                DRSounds.HEL_WALKER_STEP.get(), DRSounds.HEL_WALKER_BLOW.get(), List.of(DRSounds.HEL_WALKER_HIT_1.get(), DRSounds.HEL_WALKER_HIT_2.get(),
                DRSounds.HEL_WALKER_HIT_3.get(), DRSounds.HEL_WALKER_HIT_4.get(), DRSounds.HEL_WALKER_HIT_5.get()), DRSounds.HEL_WALKER_DEATH.get(), () -> done[0]++);
        arena.when(() -> done[0] == 2, arena::succeed);
    }

    private static void speaks(Arena arena, EntityType<? extends WalkingDead> type, double x, List<SoundEvent> attack, SoundEvent step, SoundEvent blow, List<SoundEvent> hurt, SoundEvent death, Runnable then) {
        TestPlayer player = arena.player("Listener" + x, x, 0, -4);
        WalkingDead walker = arena.spawn(type, x, 0, 4);
        arena.when(() -> player.getHealth() < player.getMaxHealth(), () -> {
            arena.expect(heard(player, step, player.position()) > 0, "one does not hear its armor as it comes");
            long attacks = attack.stream().mapToLong(cry -> heard(player, cry, walker.position())).sum();
            arena.expect(attacks >= 1, "one does not hear it attack");
            expectHeard(arena, player, blow, player.position(), 1);
            walker.invulnerableTime = 0;
            walker.hurt(DamageSource.OUT_OF_WORLD, 1.0F);
            long cries = hurt.stream().mapToLong(cry -> heard(player, cry, walker.position())).sum();
            arena.expect(cries == 1, "it cried out " + cries + " times when it was hurt once");
            walker.invulnerableTime = 0;
            walker.hurt(DamageSource.OUT_OF_WORLD, 1000.0F);
            expectHeard(arena, player, death, walker.position(), 1);
            then.run();
        });
    }

    /**
     * WHAT: Whoever loses much health at once is heard to be badly hurt. A move that is broken off is not heard any more.
     * WHY: SO-8, SO-9.
     * HOW: A Traveller is struck lightly and hard. Then he does one attack after another. As long as the next one only follows when the one before is far enough, both are heard. When it begins in the
     * middle of the one before, or when he is stunned, every game that hears him has to be told to stop the sound of the attack that was broken off.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void sounds_ofAMiniBossInPain(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller boss = MiniBossTests.still(arena, DREntityTypes.TRAVELLER.get(), 0, 0);
        TestPlayer player = arena.player("Listener", 0, 0, 6);
        SoundEvent attack = BossSounds.of("traveller", "sweep_attack");
        SoundEvent stunned = BossSounds.of("traveller", "spin_attack");
        int free = 2 + boss.findMove("sweep_attack").getFreeFrom() + 1;
        arena.after(2, () -> {
            boss.hurt(DamageSource.OUT_OF_WORLD, 2.0F);
            expectHeard(arena, player, BossSounds.of("traveller", "hurt"), boss.position(), 1);
            boss.invulnerableTime = 0;
            boss.hurt(DamageSource.OUT_OF_WORLD, 30.0F);
            expectHeard(arena, player, BossSounds.of("traveller", "hurt"), boss.position(), 1);
            expectHeard(arena, player, BossSounds.of("traveller", "hurt_heavy"), boss.position(), 1);
            boss.begin(boss.findMove("sweep_attack"), null);
        });
        arena.after(free, () -> {
            boss.begin(boss.findMove("slam_attack"), null);
            arena.expect(!isStopped(player, attack), "an attack was cut off although another one only follows it");
            boss.begin(boss.findMove("sweep_attack"), null);
        });
        arena.after(free + 5, () -> {
            boss.begin(boss.findMove("spin_attack"), null);
            arena.expect(isStopped(player, attack), "one still hears the attack that was broken off by another one");
        });
        arena.after(free + 10, () -> {
            boss.stagger();
            arena.expect(isStopped(player, stunned), "one still hears the attack out of which he was stunned");
            arena.succeed();
        });
    }

    private static boolean isStopped(TestPlayer player, SoundEvent sound) {
        return player.packets(ClientboundStopSoundPacket.class).stream().anyMatch(packet -> sound.getLocation().equals(packet.getName()));
    }

    /**
     * WHAT: What the mini bosses throw or send off is heard where it starts, where it meets somebody, and where it ends.
     * WHY: SO-7.
     * HOW: The Hateful sends her fire at a husk, the Frost Ancient his ice at another one and then, without anybody there, at the ground, and a charged Dreki spits at a third one, which stays in
     * the net of lightning.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void sounds_ofWhatMiniBossesThrow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Listener", -4.5, 0, -13);
        Hateful hateful = MiniBossTests.still(arena, DREntityTypes.HATEFUL.get(), -9, -10);
        FrostAncient ancient = MiniBossTests.still(arena, DREntityTypes.FROST_ANCIENT.get(), 0, -10);
        Dreki dreki = MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 9, -12);
        Husk burnt = arena.dummy(-9, 0, -5, 300);
        Husk chilled = arena.dummy(0, 0, -2, 300);
        Husk stung = arena.dummy(9, 0, -3, 300);
        arena.after(2, () -> {
            hateful.begin(hateful.findMove("wave"), burnt);
            ancient.begin(FrostAncientMoves.ICE_MISSILES, chilled);
            dreki.begin(DrekiMoves.SPIT, stung);
        });
        arena.after(80, () -> {
            expect(arena, player, "hateful", "flames_start", hateful, 1);
            arena.expect(heard(player, BossSounds.of("hateful", "flames_hit"), burnt.position()) >= 1, "the fire does not strike");
            arena.expect(count(arena, player, "hateful", "flames_end") == 3, "three tongues of fire go out, but " + count(arena, player, "hateful", "flames_end") + " are heard");
            expect(arena, player, "frost_ancient", "missile_launch", ancient, 2);
            long bursts = count(arena, player, "frost_ancient", "missile_hit"); // the first one throws the husk back, so not from where it is now
            arena.expect(bursts == 2, bursts + " of the two lumps of ice were heard bursting on the husk, and " + count(arena, player, "frost_ancient", "missile_wall") + " somewhere else");
            expect(arena, player, "dreki", "spark_launch", dreki, 1);
            expectHeard(arena, player, BossSounds.of("dreki", "spark_hit"), stung.position(), 1);
            chilled.discard();
            ancient.begin(FrostAncientMoves.ICE_MISSILES, null);
        });
        arena.after(150, () -> {
            arena.expect(count(arena, player, "frost_ancient", "missile_hit") == 2, "ice bursts on somebody who is not there");
            arena.succeed();
        });
    }

    /**
     * WHAT: King Hrolf shouts with his blows and is silent otherwise. Sometimes he shouts words before a great attack, never the same ones twice in a row. Whoever breaks his attack off does not hear
     * the end of his shout.
     * WHY: SO-19, SO-20, SO-8.
     * HOW: After his punch exactly one shout was heard, and none in the two seconds after it. He begins his falling blow 40 times: words were heard at least twice, but not always, and both of the two
     * that he can choose from. Then he is stunned in the middle of a long shout, and once more when a short one should just be over: whoever has made a longer recording must not hear its end either.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void sounds_ofAKingWhoShouts(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = MiniBossTests.still(arena, DREntityTypes.HROLF.get(), 0, 0);
        TestPlayer player = arena.player("Listener", 0, 0, 10);
        int punch = 2 + HrolfMoves.LEAP_FIST.getDuration();
        int falls = punch + 45;
        int cut = falls + 40 * 3 + 5;
        arena.after(2, () -> hrolf.begin(HrolfMoves.LEAP_FIST, null));
        arena.after(punch + 40, () -> {
            arena.expect(shouts(arena, player, "shout") == 1 && shouts(arena, player, "shout_long") == 0, "he shouted " + shouts(arena, player, "shout") + " times with his punch");
            arena.expect(shouts(arena, player, "cry_kneel") + shouts(arena, player, "cry_bow") + shouts(arena, player, "groan") == 0, "his punch needs no words");
        });
        for (int i = 0; i < 40; i++) {
            arena.after(falls + 3 * i, () -> hrolf.begin(HrolfMoves.SMOKE_FALL, null));
        }
        arena.after(cut, () -> {
            arena.expect(!isStopped(player, BossSounds.of("hrolf", "shout")), "what he shouted with his punch long ago was cut off now");
            long kneel = shouts(arena, player, "cry_kneel");
            long bow = shouts(arena, player, "cry_bow");
            arena.expect(kneel + bow >= 2 && kneel + bow < 40, "in 40 falling blows he shouted words " + (kneel + bow) + " times");
            arena.expect(Math.abs(kneel - bow) <= 1, "he said the same twice in a row: " + kneel + " times one thing and " + bow + " times the other one");
            hrolf.begin(HrolfMoves.SWORD_LEAP, null);
        });
        arena.after(cut + BossMove.ticks(1.9D), () -> {
            arena.expect(shouts(arena, player, "shout_long") == 1, "he is not shouting with the second cut");
            arena.expect(!isStopped(player, BossSounds.of("hrolf", "shout_long")), "his shout was cut off for no reason");
            hrolf.stagger();
            arena.expect(isStopped(player, BossSounds.of("hrolf", "shout_long")), "he goes on shouting although he was stunned");
            hrolf.begin(HrolfMoves.LEAP_FIST, null);
        });
        arena.after(cut + BossMove.ticks(1.9D) + BossMove.ticks(1.85D), () -> {
            arena.expect(shouts(arena, player, "shout") >= 2, "he does not shout with his punch");
            arena.expect(!isStopped(player, BossSounds.of("hrolf", "shout")), "that shout was cut off for no reason");
            hrolf.stagger();
            arena.expect(isStopped(player, BossSounds.of("hrolf", "shout")), "the end of a longer recording would still be heard");
            arena.succeed();
        });
    }

    /**
     * WHAT: Sigrun calls "Valhalla!" every time before her three plunges, and shouts with her blows. A blow that her shut wings stop sounds like that, and not as if she were hurt.
     * WHY: SO-19, SO-20, SO-5.
     * HOW: She plunges three times, twice in a row, and strikes once with a wing. Then a player strikes her shut wings from in front.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void sounds_ofSigrun(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun sigrun = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, 0);
        TestPlayer player = arena.player("Listener", 0, 0, 8);
        int plunges = SigrunMoves.PLUNGE_THRICE.getDuration() + 5;
        arena.after(2, () -> sigrun.begin(SigrunMoves.PLUNGE_THRICE, null));
        arena.after(2 + plunges, () -> {
            arena.expect(shouts(arena, player, "sigrun", "cry_valhalla") == 1, "she called Valhalla " + shouts(arena, player, "sigrun", "cry_valhalla") + " times");
            arena.expect(shouts(arena, player, "sigrun", "shout") == 1 && shouts(arena, player, "sigrun", "shout_long") == 1, "she is silent while she plunges");
            sigrun.begin(SigrunMoves.PLUNGE_THRICE, null);
        });
        arena.after(2 + 2 * plunges, () -> {
            arena.expect(shouts(arena, player, "sigrun", "cry_valhalla") == 2, "the second time she did not call it");
            sigrun.begin(SigrunMoves.GUARD, player);
        });
        arena.after(2 + 2 * plunges + 25, () -> {
            long hurt = heard(player, BossSounds.of("sigrun", "hurt"), sigrun.position());
            sigrun.hurt(DamageSource.playerAttack(player), 5.0F);
            expectHeard(arena, player, BossSounds.of("sigrun", "hurt_wings"), sigrun.position(), 1);
            expectHeard(arena, player, BossSounds.of("sigrun", "hurt"), sigrun.position(), hurt);
            arena.succeed();
        });
    }

    private static long shouts(Arena arena, TestPlayer player, String event) {
        return shouts(arena, player, "hrolf", event);
    }

    /** What a boss shouts goes along with it. */
    private static long shouts(Arena arena, TestPlayer player, String boss, String event) {
        SoundEvent sound = BossSounds.of(boss, event);
        return player.packets(ClientboundSoundEntityPacket.class).stream().filter(packet -> packet.getSound() == sound && player.level.getEntity(packet.getId()) != null
                && arena.bounds().contains(player.level.getEntity(packet.getId()).position())).count();
    }

    /**
     * WHAT: 16 blocks away one still hears at least three quarters of the loudness of a boss's attack, and of what it shouts in it, and 60 percent of its cries of pain.
     * WHY: SO-22.
     * HOW: Each of the six bosses is struck and attacks, Sigrun with her three plunges, before which she calls "Valhalla!". How far Minecraft lets a sound be heard follows from the volume it is sent with.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_ofBossesStandOutFromTheMusic(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Listener", 0, 0, 12);
        List<MiniBoss> bosses = List.of(MiniBossTests.still(arena, DREntityTypes.HATEFUL.get(), -15, 0), MiniBossTests.still(arena, DREntityTypes.TRAVELLER.get(), -9, 0),
                MiniBossTests.still(arena, DREntityTypes.FROST_ANCIENT.get(), -3, 0), MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 3, 0),
                MiniBossTests.still(arena, DREntityTypes.HROLF.get(), 9, 0), MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 15, 0));
        arena.after(2, () -> bosses.forEach(boss -> {
            boss.hurt(DamageSource.OUT_OF_WORLD, 2.0F);
            SoundEvent pain = BossSounds.of(boss.getBossName(), boss instanceof FrostAncient ? "hurt_stone" : "hurt"); // his core is shut
            staysLoud(arena, pain, 0.6D, soundsAt(player, boss, pain));
            boss.begin(attackOf(boss), null);
        }));
        arena.after(8, () -> {
            for (MiniBoss boss : bosses) {
                SoundEvent attack = BossSounds.of(boss.getBossName(), attackOf(boss).getName());
                staysLoud(arena, attack, 0.75D, soundsAt(player, boss, attack));
            }
            SoundEvent cry = BossSounds.of("sigrun", "cry_valhalla");
            staysLoud(arena, cry, 0.75D, player.packets(ClientboundSoundEntityPacket.class).stream().filter(packet -> packet.getSound() == cry && packet.getId() == bosses.get(5).getId()).map(ClientboundSoundEntityPacket::getVolume).toList());
            arena.succeed();
        });
    }

    private static BossMove attackOf(MiniBoss boss) {
        return boss instanceof Sigrun ? SigrunMoves.PLUNGE_THRICE : boss.getMoves().stream().filter(move -> move.getWeight() > 0).findFirst().orElseThrow();
    }

    /** The volumes with which the player was told about this sound at this boss. */
    private static List<Float> soundsAt(TestPlayer player, MiniBoss boss, SoundEvent sound) {
        return player.packets(ClientboundSoundPacket.class).stream().filter(packet -> packet.getSound() == sound && boss.position().closerThan(new Vec3(packet.getX(), packet.getY(), packet.getZ()), 5.0D))
                .map(ClientboundSoundPacket::getVolume).toList();
    }

    private static void staysLoud(Arena arena, SoundEvent sound, double share, List<Float> volumes) {
        arena.expect(volumes.size() == 1, sound.getLocation().getPath() + " should be heard once, not " + volumes.size() + " times");
        double left = 1.0D - 16.0D / (16.0D * volumes.get(0));
        arena.expect(left >= share - 1.0E-3D, sound.getLocation().getPath() + " keeps only " + Math.round(left * 100) + " percent of its loudness over 16 blocks");
    }

    /**
     * WHAT: The storm of King Hrolf has a longer recording after his wrath, because there are more circles in it then.
     * WHY: SO-8.
     * HOW: One hears the one before his wrath, and only the other one after it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void sounds_ofALongerStorm(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Listener", 0, 0, 10);
        Hrolf calm = MiniBossTests.still(arena, DREntityTypes.HROLF.get(), -8, 0);
        Hrolf wild = HrolfTests.late(arena, 8, 0);
        arena.after(2, () -> {
            calm.begin(HrolfMoves.STORM, null);
            wild.begin(HrolfMoves.STORM, null);
            expectHeard(arena, player, BossSounds.of("hrolf", "storm"), calm.position(), 1);
            expectHeard(arena, player, BossSounds.of("hrolf", "storm_long"), calm.position(), 0);
            expectHeard(arena, player, BossSounds.of("hrolf", "storm"), wild.position(), 0);
            expectHeard(arena, player, BossSounds.of("hrolf", "storm_long"), wild.position(), 1);
            wild.stagger();
            arena.expect(isStopped(player, BossSounds.of("hrolf", "storm_long")), "one still hears the storm out of which he was stunned");
            arena.succeed();
        });
    }

    private static void expect(Arena arena, TestPlayer player, String boss, String event, MiniBoss from, long times) {
        expectHeard(arena, player, BossSounds.of(boss, event), from.position().add(0, 1, 0), times);
    }

    private static long count(Arena arena, TestPlayer player, String boss, String event) {
        return count(arena, player, BossSounds.of(boss, event));
    }

    private static long count(Arena arena, TestPlayer player, SoundEvent sound) {
        return player.packets(ClientboundSoundPacket.class).stream().filter(packet -> packet.getSound() == sound && arena.bounds().contains(packet.getX(), packet.getY(), packet.getZ())).count();
    }
}
