package com.deriys.divinerelics.progression.crater;

import com.deriys.divinerelics.init.DRBlockEntities;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.spot.BossCompany;
import com.deriys.divinerelics.progression.Fighters;
import com.deriys.divinerelics.progression.ProgressionSettings;
import com.deriys.divinerelics.progression.Victories;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The fight for a crystal of the Bifröst. Its light calls three waves of Draugr and Hel Walkers. Whoever dies or goes too far away is out. Everybody who is left in the end gets a crystal of their own, once from
 * each crater; whoever has just lost their connection gets theirs later. If nobody is left, or if it takes too long, it sinks back into the stone for a while. All of it is saved, and goes on when somebody comes back to a world that was closed in the middle.
 */
public class CrystalEntity extends BlockEntity {
    private static final int WAVES = 3;
    /** So many ticks pass before each wave. */
    private static final int BREATH = 60;
    private static final double NEAREST = 7.0D;
    private static final double FARTHEST = 15.0D;
    private static final int TRIES = 30;
    private static final int TICKS_A_MINUTE = 1200;
    private static final int SETTLES = 100;

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("block.divinerelics.bifrost_crystal.calls"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
    /** Who holds out here. */
    private final Set<UUID> fighters = new LinkedHashSet<>();
    /** When each of them was here last. */
    private final Fighters seen = new Fighters();
    private final Set<UUID> dead = new HashSet<>();
    /** Who has got their crystal from here. */
    private final Set<UUID> takers = new HashSet<>();
    /** Counted from 1. */
    private int wave;
    private int sent;
    /** For so many ticks nothing else has happened. */
    private int since;
    /** How long the whole fight has lasted. */
    private int lasts;
    /** For so many ticks nobody of them has been left. */
    private int quiet;
    private long asleepUntil;
    /** For so many ticks everybody who holds out here has had no connection. */
    private int alone;
    /** So many ticks it has been loaded: until then those it has called may not all be there yet. */
    private int loaded;

    public CrystalEntity(BlockPos pos, BlockState state) {
        super(DRBlockEntities.BIFROST_CRYSTAL.get(), pos, state);
    }

    private CrystalState getState() {
        return this.getBlockState().getValue(BifrostCrystal.STATE);
    }

    private void become(CrystalState state) {
        this.level.setBlock(this.worldPosition, this.getBlockState().setValue(BifrostCrystal.STATE, state), Block.UPDATE_ALL);
        this.setChanged();
    }

    // ---------------------------------------------------------------- how it begins

    void touchedBy(ServerPlayer player) {
        if (this.getState() == CrystalState.CALLS) {
            return;
        }
        String refuses = this.getState() == CrystalState.ASLEEP ? "asleep" : this.takers.contains(player.getUUID()) ? "taken" : this.level.getDifficulty() == Difficulty.PEACEFUL ? "peaceful" : !BossCompany.FIGHTS.test(player) ? "creative" : null;
        if (refuses != null) {
            player.displayClientMessage(Component.translatable("block.divinerelics.bifrost_crystal." + refuses), true);
            return;
        }
        this.fighters.clear();
        this.dead.clear();
        for (ServerPlayer one : ((ServerLevel) this.level).players()) {
            if (this.holdsOut(one)) {
                this.fighters.add(one.getUUID());
            }
        }
        this.wave = 0;
        this.since = 0;
        this.lasts = 0;
        this.loaded = SETTLES;
        this.become(CrystalState.CALLS);
        this.level.playSound(null, this.worldPosition, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 2.0F, 0.5F);
        this.level.playSound(null, this.worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 3.0F, 0.7F);
        this.tell(Component.translatable("block.divinerelics.bifrost_crystal.begins").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private boolean holdsOut(Player player) {
        double range = ProgressionSettings.CRYSTAL_RANGE.get();
        return player.level == this.level && BossCompany.FIGHTS.test(player) && player.blockPosition().distSqr(this.worldPosition) <= range * range;
    }

    private void tell(Component message) {
        this.present().forEach(player -> player.sendSystemMessage(message));
    }

    private Collection<ServerPlayer> present() {
        return ((ServerLevel) this.level).players().stream().filter(player -> this.fighters.contains(player.getUUID())).toList();
    }

    // ---------------------------------------------------------------- how it goes on

    void tick(ServerLevel level) {
        if (this.getState() == CrystalState.ASLEEP && level.getGameTime() >= this.asleepUntil) {
            this.become(CrystalState.WHOLE);
        }
        if (this.getState() != CrystalState.CALLS) {
            return;
        }
        this.loaded++;
        this.setChanged();
        for (UUID fighter : Set.copyOf(this.fighters)) { // whoever has lost their connection may still come back while the others hold out
            Player player = level.getServer().getPlayerList().getPlayer(fighter);
            if (player != null && !this.holdsOut(player)) {
                this.fighters.remove(fighter);
                player.sendSystemMessage(Component.translatable("block.divinerelics.bifrost_crystal.lost").withStyle(ChatFormatting.RED));
            }
        }
        this.showBar();
        this.alone = this.present().isEmpty() ? this.alone + 1 : 0;
        if (this.alone > 0 && this.alone < TICKS_A_MINUTE && !this.fighters.isEmpty()) {
            return; // it waits for them
        }
        this.since++;
        this.present().forEach(player -> this.seen.fights(player.getUUID(), level.getGameTime()));
        if (this.present().isEmpty() || level.getDifficulty() == Difficulty.PEACEFUL) {
            this.fails(level);
        } else if (++this.lasts > ProgressionSettings.CRYSTAL_LIMIT.get() * TICKS_A_MINUTE) {
            this.tell(Component.translatable("block.divinerelics.bifrost_crystal.too_long").withStyle(ChatFormatting.RED));
            this.fails(level);
        } else if (this.wave == 0 ? this.since >= BREATH : this.goesOn(level)) {
            if (this.wave == WAVES) {
                this.isWon();
            } else {
                this.send(level);
            }
        }
    }

    /** Whether the next wave comes, or the last one is over. The next one does not wait for ever for somebody who is hiding, but nothing is won as long as one of them is left. */
    private boolean goesOn(ServerLevel level) {
        long left = this.dead.stream().map(level::getEntity).filter(one -> one != null && one.isAlive()).count();
        this.bar.setProgress(Mth.clamp((float) left / Math.max(1, this.sent), 0.0F, 1.0F));
        if (left > 0) {
            this.quiet = 0;
            return this.wave < WAVES && this.since >= ProgressionSettings.CRYSTAL_NEXT.get() * 20;
        }
        return this.loaded >= SETTLES && ++this.quiet >= BREATH;
    }

    boolean calls(Entity one) {
        return this.getState() == CrystalState.CALLS && this.dead.contains(one.getUUID());
    }

    private void send(ServerLevel level) {
        this.wave++;
        this.since = 0;
        this.quiet = 0;
        this.sent = 0;
        int many = ProgressionSettings.CRYSTAL_WAVE.get() + this.wave - 1 + ProgressionSettings.CRYSTAL_MORE.get() * (this.present().size() - 1);
        for (int i = 0; i < many; i++) {
            EntityType<? extends Mob> type = level.random.nextBoolean() ? DREntityTypes.DRAUGR.get() : DREntityTypes.HEL_WALKER.get();
            Mob one = this.rises(level, type);
            if (one != null) {
                this.dead.add(one.getUUID());
                this.sent++;
            }
        }
        if (this.sent == 0) { // no room for them anywhere: nobody gets round a wave that way
            this.wave--;
            return;
        }
        level.playSound(null, this.worldPosition, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    /** One of them comes out of the ground at a place round the crystal where it has room. */
    @Nullable
    private Mob rises(ServerLevel level, EntityType<? extends Mob> type) {
        for (int i = 0; i < TRIES; i++) {
            double angle = level.random.nextDouble() * Mth.TWO_PI;
            double away = Mth.lerp(level.random.nextDouble(), NEAREST, FARTHEST);
            BlockPos place = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.worldPosition.offset(Math.cos(angle) * away, 0.0D, Math.sin(angle) * away));
            if (Math.abs(place.getY() - this.worldPosition.getY()) > FARTHEST || !level.getFluidState(place.below()).isEmpty() || !level.noCollision(type.getAABB(place.getX() + 0.5D, place.getY(), place.getZ() + 0.5D))) {
                continue;
            }
            Mob one = type.create(level);
            if (one == null) {
                return null;
            }
            one.moveTo(place.getX() + 0.5D, place.getY(), place.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
            one.finalizeSpawn(level, level.getCurrentDifficultyAt(place), MobSpawnType.EVENT, null, null);
            one.setPersistenceRequired();
            CalledDead.call(one, this.worldPosition);
            this.present().stream().min((a, b) -> Double.compare(a.distanceToSqr(one), b.distanceToSqr(one))).ifPresent(one::setTarget);
            level.addFreshEntity(one);
            level.broadcastEntityEvent(one, EntityEvent.POOF);
            return one;
        }
        return null;
    }

    private void showBar() {
        Collection<ServerPlayer> present = this.present();
        for (ServerPlayer watcher : Set.copyOf(this.bar.getPlayers())) {
            if (!present.contains(watcher)) {
                this.bar.removePlayer(watcher);
            }
        }
        present.forEach(this.bar::addPlayer);
    }

    // ---------------------------------------------------------------- how it ends

    private void isWon() {
        for (UUID winner : this.seen.lately(this.level.getGameTime())) {
            if (this.fighters.contains(winner) && this.takers.add(winner)) {
                Victories.crystalWon(this.level.getServer(), winner, this.level, this.worldPosition);
            }
        }
        this.level.playSound(null, this.worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 0.8F);
        this.over(CrystalState.WHOLE);
    }

    private void fails(ServerLevel level) {
        for (UUID one : this.dead) {
            Entity left = level.getEntity(one);
            if (left != null) {
                level.broadcastEntityEvent(left, EntityEvent.POOF);
                left.discard();
            }
        }
        this.asleepUntil = level.getGameTime() + (long) ProgressionSettings.CRYSTAL_SLEEP.get() * TICKS_A_MINUTE;
        this.over(CrystalState.ASLEEP);
    }

    private void over(CrystalState state) {
        this.bar.removeAllPlayers();
        this.fighters.clear();
        this.dead.clear();
        this.wave = 0;
        this.become(state);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        this.bar.removeAllPlayers(); // it is shown again as soon as it ticks again
    }

    // ---------------------------------------------------------------- saving

    private static ListTag save(Set<UUID> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(NbtUtils.createUUID(id)));
        return list;
    }

    private static void load(CompoundTag tag, String name, Set<UUID> ids) {
        ids.clear();
        tag.getList(name, Tag.TAG_INT_ARRAY).forEach(id -> ids.add(NbtUtils.loadUUID(id)));
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Fighters", save(this.fighters));
        tag.put("Seen", this.seen.save());
        tag.put("Dead", save(this.dead));
        tag.put("Takers", save(this.takers));
        tag.putInt("Wave", this.wave);
        tag.putInt("Sent", this.sent);
        tag.putInt("Since", this.since);
        tag.putInt("Lasts", this.lasts);
        tag.putLong("AsleepUntil", this.asleepUntil);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        load(tag, "Fighters", this.fighters);
        this.seen.load(tag.getCompound("Seen"));
        load(tag, "Dead", this.dead);
        load(tag, "Takers", this.takers);
        this.wave = tag.getInt("Wave");
        this.sent = tag.getInt("Sent");
        this.since = tag.getInt("Since");
        this.lasts = tag.getInt("Lasts");
        this.asleepUntil = tag.getLong("AsleepUntil");
    }
}
