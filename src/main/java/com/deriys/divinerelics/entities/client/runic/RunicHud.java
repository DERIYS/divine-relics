package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.entities.client.blades.BladesHud;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicControl;
import com.deriys.divinerelics.runic.RunicFight;
import com.deriys.divinerelics.runic.Runes;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.jetbrains.annotations.Nullable;

/** Two small stones next to the hotbar with the runes in the weapon: the light attack and the heavy one. They are dark as long as the attack has to rest and fill up from below. */
@OnlyIn(Dist.CLIENT)
public final class RunicHud {
    /** The runes that Minecraft writes above its enchanting table. */
    private static final Style RUNES = Style.EMPTY.withFont(new ResourceLocation("minecraft", "alt"));
    private static final int SIGN = 16;
    private static final int LETTERS = 26;
    private static final int APART = 3;
    private static final int STONE = 0xFF202228;
    private static final int EMPTY = 0x60202228;
    private static final int RIM = 0xFF4A4D56;
    private static final int RIM_HEAVY = 0xFF8C8F99;
    private static final int RESTING = 0xFF5A5C62;
    private static final int REFUSED = 0xFFB0402E;

    private RunicHud() {
    }

    public static void render(ForgeGui gui, PoseStack poseStack, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        RunicControl control = RunicClient.control();
        if (control == null || mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        int x = width / 2 + BladesHud.BESIDE_THE_HOTBAR + BladesHud.beside(mc, mc.player) + (RunicAttack.Weapon.of(stack) == RunicAttack.Weapon.BLADES_OF_CHAOS ? 2 * (SIGN + APART) + 4 : 0);
        for (int i = 0; i < 2; i++) {
            sign(poseStack, mc.font, x + i * (SIGN + APART), height - 21, Runes.in(stack, i == 1), control, partialTick);
        }
    }

    private static int color(RunicAttack attack) {
        return switch (attack.weapon) {
            case LEVIATHAN_AXE -> 0xFF8CD9FF;
            case DRAUPNIR_SPEAR -> 0xFFFFD675;
            case BLADES_OF_CHAOS -> 0xFFFF9A3C;
            case MJOLNIR -> 0xFF9CEBFF;
        };
    }

    /** Another one for every attack. */
    private static char letter(RunicAttack attack) {
        int number = attack.ordinal() * 2;
        return (char) ('a' + (number < LETTERS ? number : number - LETTERS + 1));
    }

    private static void sign(PoseStack poseStack, Font font, int x, int y, @Nullable RunicAttack attack, RunicControl control, float partialTick) {
        if (attack == null) { // a place for a rune that has still to be found
            GuiComponent.fill(poseStack, x + 1, y + 1, x + SIGN - 1, y + SIGN - 1, EMPTY);
            return;
        }
        RunicFight fight = control.fight();
        int wait = fight.wait(attack);
        boolean refused = control.wasJustRefused() && wait > 0;
        double left = wait <= 0 ? 0.0D : Mth.clamp((wait - partialTick) / fight.wholeWait(attack), 0.0D, 1.0D);
        int rim = refused ? REFUSED : attack.heavy ? RIM_HEAVY : RIM;
        GuiComponent.fill(poseStack, x + 1, y, x + SIGN - 1, y + SIGN, rim); // a stone has no sharp corners
        GuiComponent.fill(poseStack, x, y + 1, x + SIGN, y + SIGN - 1, rim);
        GuiComponent.fill(poseStack, x + 1, y + 1, x + SIGN - 1, y + SIGN - 1, STONE);
        int full = (int) Math.round((SIGN - 2) * (1.0D - left));
        if (left > 0.0D) {
            GuiComponent.fill(poseStack, x + 1, y + SIGN - 1 - full, x + SIGN - 1, y + SIGN - 1, 0xFF33363F);
        }
        Component rune = Component.literal(String.valueOf(letter(attack))).withStyle(RUNES);
        font.draw(poseStack, rune, x + (SIGN - font.width(rune)) / 2.0F + 0.5F, y + 4.0F, left > 0.0D ? RESTING : color(attack));
    }
}
