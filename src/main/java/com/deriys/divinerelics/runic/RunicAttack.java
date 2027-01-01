package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.blades.Attack;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.runic.strikes.ArtilleryOfTheAncients;
import com.deriys.divinerelics.runic.strikes.BreathOfThamur;
import com.deriys.divinerelics.runic.strikes.CycloneOfChaos;
import com.deriys.divinerelics.runic.strikes.EyeOfTheStorm;
import com.deriys.divinerelics.runic.strikes.FallenStar;
import com.deriys.divinerelics.runic.strikes.FingerOfRuin;
import com.deriys.divinerelics.runic.strikes.HeliosFlare;
import com.deriys.divinerelics.runic.strikes.HuldraCharge;
import com.deriys.divinerelics.runic.strikes.HuntOfMjolnir;
import com.deriys.divinerelics.runic.strikes.IvaldisAnvil;
import com.deriys.divinerelics.runic.strikes.MeteoricSlam;
import com.deriys.divinerelics.runic.strikes.NemeanCrush;
import com.deriys.divinerelics.runic.strikes.RiftOfThrudheim;
import com.deriys.divinerelics.runic.strikes.StrikeOfTheUtgard;
import com.deriys.divinerelics.runic.strikes.ThrustOfAThousandSoldiers;
import com.deriys.divinerelics.runic.strikes.Thunderclap;
import com.deriys.divinerelics.runic.strikes.ThundersDrum;
import com.deriys.divinerelics.runic.strikes.WrathOfTheFrostAncient;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** The runic attacks of the relics: for every weapon as many light ones as heavy ones. All moments are in ticks since the attack began. */
public enum RunicAttack {
    WRATH_OF_THE_FROST_ANCIENT(Weapon.LEVIATHAN_AXE, false, 0.35D, 0.55D, 81, 96, RunicKeys::wrathOfTheFrostAncient, RunicKeys.WRATH_OF_THE_FROST_ANCIENT_AHEAD, WrathOfTheFrostAncient::new),
    STRIKE_OF_THE_UTGARD(Weapon.LEVIATHAN_AXE, false, 0.35D, 0.4D, 36, 60, RunicKeys::strikeOfTheUtgard, RunicKeys.STRIKE_OF_THE_UTGARD_AHEAD, StrikeOfTheUtgard::new),
    IVALDIS_ANVIL(Weapon.LEVIATHAN_AXE, true, 0.0D, 0.25D, 48, 76, RunicKeys::ivaldisAnvil, RunicKeys.IVALDIS_ANVIL_AHEAD, IvaldisAnvil::new),
    BREATH_OF_THAMUR(Weapon.LEVIATHAN_AXE, true, 0.0D, 0.35D, 98, 114, RunicKeys::breathOfThamur, null, BreathOfThamur::new),
    HULDRA_CHARGE(Weapon.DRAUPNIR_SPEAR, false, 0.0D, 0.25D, 20, 46, RunicKeys::huldraCharge, RunicKeys.HULDRA_CHARGE_AHEAD, HuldraCharge::new),
    THRUST_OF_A_THOUSAND_SOLDIERS(Weapon.DRAUPNIR_SPEAR, false, 0.2D, 0.5D, 47, 68, RunicKeys::thrustOfAThousandSoldiers, RunicKeys.THRUST_OF_A_THOUSAND_SOLDIERS_AHEAD, ThrustOfAThousandSoldiers::new),
    ARTILLERY_OF_THE_ANCIENTS(Weapon.DRAUPNIR_SPEAR, true, 0.3D, 0.5D, 34, 52, RunicKeys::artilleryOfTheAncients, null, ArtilleryOfTheAncients::new),
    FINGER_OF_RUIN(Weapon.DRAUPNIR_SPEAR, true, 0.0D, 0.3D, 47, 76, RunicKeys::fingerOfRuin, RunicKeys.FINGER_OF_RUIN_AHEAD, FingerOfRuin::new),
    CYCLONE_OF_CHAOS(Weapon.BLADES_OF_CHAOS, false, 0.4D, 0.5D, 62, 76, RunicKeys::cycloneOfChaos, null, CycloneOfChaos::new),
    HELIOS_FLARE(Weapon.BLADES_OF_CHAOS, false, 0.4D, 0.6D, 32, 56, RunicKeys::heliosFlare, RunicKeys.HELIOS_FLARE_AHEAD, HeliosFlare::new),
    NEMEAN_CRUSH(Weapon.BLADES_OF_CHAOS, true, 0.0D, 0.2D, 36, 64, RunicKeys::nemeanCrush, RunicKeys.NEMEAN_CRUSH_AHEAD, NemeanCrush::new),
    METEORIC_SLAM(Weapon.BLADES_OF_CHAOS, true, 0.0D, 0.15D, 48, 80, RunicKeys::meteoricSlam, RunicKeys.METEORIC_SLAM_AHEAD, MeteoricSlam::new),
    THUNDERS_DRUM(Weapon.MJOLNIR, false, 0.25D, 0.6D, 41, 62, RunicKeys::thundersDrum, null, ThundersDrum::new),
    RIFT_OF_THRUDHEIM(Weapon.MJOLNIR, true, 0.0D, 0.35D, 32, 70, RunicKeys::riftOfThrudheim, null, RiftOfThrudheim::new),
    HUNT_OF_MJOLNIR(Weapon.MJOLNIR, false, null, 18.0D, 45, 62, RunicKeys::huntOfMjolnir, null, HuntOfMjolnir::new),
    FALLEN_STAR(Weapon.MJOLNIR, true, new double[][]{{0, 0.15D}, {17, 0.55D}, {46, 1.0D}}, 0.8D, 59, 76, RunicKeys::fallenStar, null, FallenStar::new),
    THUNDERCLAP(Weapon.MJOLNIR, false, 0.2D, 0.5D, 17, 46, RunicKeys::thunderclap, null, Thunderclap::new),
    EYE_OF_THE_STORM(Weapon.MJOLNIR, true, new double[][]{{0, 0.0D}, {21, 0.4D}, {60, 0.0D}}, 0.6D, 68, 90, RunicKeys::eyeOfTheStorm, null, EyeOfTheStorm::new);

    /** The relics that have runic attacks. */
    public enum Weapon {
        LEVIATHAN_AXE(() -> DRItems.LEVIATHAN_AXE.get()),
        DRAUPNIR_SPEAR(() -> DRItems.DRAUPNIR_SPEAR.get()),
        BLADES_OF_CHAOS(() -> DRItems.BLADES_OF_CHAOS.get()),
        MJOLNIR(() -> DRItems.MJOLNIR.get());

        private final Supplier<Item> item;

        Weapon(Supplier<Item> item) {
            this.item = item;
        }

        /** Which of them this is, or {@code null}. */
        @Nullable
        public static Weapon of(ItemStack stack) {
            return stack.isEmpty() ? null : Arrays.stream(values()).filter(weapon -> stack.is(weapon.item.get())).findFirst().orElse(null);
        }

        public Item item() {
            return this.item.get();
        }

        public Component title() {
            return Component.translatable(this.item().getDescriptionId());
        }

        /** The attacks of this weapon that are light, or the ones that are heavy. */
        public List<RunicAttack> attacks(boolean heavy) {
            return Arrays.stream(RunicAttack.values()).filter(attack -> attack.weapon == this && attack.heavy == heavy).toList();
        }
    }

    public final Weapon weapon;
    public final boolean heavy;
    /** How much of their speed the player keeps from which moment on, or {@code null} if they walk, run and jump as always. */
    @Nullable
    private final double[][] slow;
    /** In these ticks the direction of the attack can follow the player's eyes by at most ten times as many degrees each: 18 is at once. */
    public final double turn;
    /** From here on the player can do whatever they like, while the weapon is still on its way back. */
    public final int free;
    public final int duration;
    private final Supplier<Attack> keys;
    @Nullable
    private final double[][] ahead;
    private final Supplier<Strike> strike;
    @Nullable
    private Motion motion;

    RunicAttack(Weapon weapon, boolean heavy, double slow, double turn, int free, int duration, Supplier<Attack> keys, @Nullable double[][] ahead, Supplier<Strike> strike) {
        this(weapon, heavy, new double[][]{{0, slow}}, turn, free, duration, keys, ahead, strike);
    }

    RunicAttack(Weapon weapon, boolean heavy, @Nullable double[][] slow, double turn, int free, int duration, Supplier<Attack> keys, @Nullable double[][] ahead, Supplier<Strike> strike) {
        this.weapon = weapon;
        this.heavy = heavy;
        this.slow = slow;
        this.turn = turn;
        this.free = free;
        this.duration = duration;
        this.keys = keys;
        this.ahead = ahead;
        this.strike = strike;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("runic_attack.divinerelics." + this.id());
    }

    /** How much of their speed the player keeps at a moment, as long as the attack holds them. */
    public double slow(double tick) {
        if (this.slow == null) {
            return 1.0D;
        }
        double slow = this.slow[0][1];
        for (double[] step : this.slow) {
            slow = tick >= step[0] ? step[1] : slow;
        }
        return slow;
    }

    /** Whether the player can not walk, run and jump as always until its work is done. */
    boolean holdsFeet() {
        return this.slow != null;
    }

    /** How long it has to rest, in ticks. */
    public int cooldown() {
        return RunicSettings.cooldown(this);
    }

    /** Works out all the movements beforehand, so that nobody's picture stands still when an attack is seen for the first time. May be called from any thread. */
    public static void prepare() {
        for (RunicAttack attack : values()) {
            attack.motion();
        }
    }

    /** What it looks like. Worked out the first time somebody asks. */
    public synchronized Motion motion() {
        if (this.motion == null) {
            this.motion = new Motion(this.keys.get(), null);
        }
        return this.motion;
    }

    /** The poses, before they become a movement. */
    Attack keys() {
        return this.keys.get();
    }

    /** How far the attack takes the player ahead between two moments, in blocks. */
    public double ahead(double from, double until) {
        return this.ahead == null ? 0.0D : ahead(this.ahead, until) - ahead(this.ahead, from);
    }

    private static double ahead(double[][] keys, double tick) {
        for (int i = 1; i < keys.length; i++) {
            if (tick < keys[i][0]) {
                double part = Curves.smooth((tick - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]));
                return keys[i - 1][1] + (keys[i][1] - keys[i - 1][1]) * part;
            }
        }
        return keys[keys.length - 1][1];
    }

    Strike newStrike() {
        return this.strike.get();
    }
}
