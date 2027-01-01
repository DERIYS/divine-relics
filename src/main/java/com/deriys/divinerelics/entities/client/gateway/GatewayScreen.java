package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.GatewayChoiceC2SPacket;
import com.deriys.divinerelics.gateway.GatewayState;
import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.deriys.divinerelics.gateway.Realm;
import com.deriys.divinerelics.gateway.YggdrasilSeed;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;

/**
 * The menu of a Mystic Gateway: its door from close by. The nine realms lie on the ring, dim, for all of them are closed. In the middle glows the rune of the Valkyrie Peaks. A panel beside the door says what the rune
 * under the pointer means. Everything can also be reached with the keys.
 */
@OnlyIn(Dist.CLIENT)
public class GatewayScreen extends Screen {
    private static final ResourceLocation PICTURE = new ResourceLocation(DivineRelics.MODID, "textures/gui/mystic_gateway.png");
    private static final int PICTURE_SIZE = 512;
    private static final int DOOR_WIDE = 206;
    private static final int DOOR_HIGH = 212;
    private static final int PANEL = 104;
    private static final int GAP = 6;
    /** The middle of each rune on the door, in the order of the realms. */
    private static final int[][] RUNES = {{103, 27}, {154, 45}, {181, 92}, {171, 146}, {130, 180}, {76, 180}, {35, 146}, {25, 92}, {52, 45}, {103, 106}};
    /** The size of a rune of the nine, how far they are apart in the picture, and where they begin there: closed, under the pointer, and trying to wake. */
    private static final int RUNE = 35;
    private static final int NEXT_RUNE = 50;
    private static final int RUNES_TOP = 220;
    private static final int NEXT_ROW = 38;
    /** Hers is larger, and has only two pictures: as it is, and under the pointer. */
    private static final int HER_RUNE = 49;
    private static final int HER_LEFT = 220;
    private static final int NEXT_HERS = 70;
    /** Beside every rune there is so much room for the signs of the pointer. */
    private static final int SIGNS = 7;
    private static final int SHORT_ANSWERS = 3;
    private static final double ANSWER_LASTS = 80.0D;
    private static final boolean[] FLICKERS = {true, false, true, true, false, true, false, true, false, false, true, false, false};
    private static final double FARTHEST = 7.0D;

    private static final int TITLE = 0xE6ECF6;
    private static final int TEXT = 0x8F9BB0;
    private static final int STATE = 0xC3CBD9;
    private static final int SAID = 0xFFD9A0;

    private final BlockPos gateway;
    @Nullable
    private Realm near;
    @Nullable
    private Realm chosen;
    private double chosenAt;
    private int answers;
    private boolean usesKeys;
    private int ticks;

    public GatewayScreen(BlockPos gateway) {
        super(Component.translatable("block.divinerelics.mystic_gateway"));
        this.gateway = gateway;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Somebody else may have opened the door meanwhile, or the player has been pushed away. */
    @Override
    public void tick() {
        this.ticks++;
        boolean stands = this.minecraft.level.getBlockEntity(this.gateway) instanceof MysticGatewayEntity entity && entity.getState() == GatewayState.WHOLE;
        if (!stands || !this.minecraft.player.isAlive() || !YggdrasilSeed.isInHand(this.minecraft.player) || !this.minecraft.player.position().closerThan(Vec3.atBottomCenterOf(this.gateway), FARTHEST)) {
            this.onClose();
        }
    }

    private int left() {
        return (this.width - DOOR_WIDE - GAP - PANEL) / 2;
    }

    private int top() {
        return Math.max(4, (this.height - DOOR_HIGH - 14) / 2);
    }

    private static int size(Realm realm) {
        return realm == Realm.VALKYRIE_PEAKS ? HER_RUNE : RUNE;
    }

    // ---------------------------------------------------------------- what one sees

    @Override
    public void render(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        this.fillGradient(poseStack, 0, 0, this.width, this.height, 0xBF101010, 0xD1101010);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, PICTURE);
        RenderSystem.enableBlend();
        int left = this.left();
        int top = this.top();
        blit(poseStack, left, top, 0, 0, DOOR_WIDE, DOOR_HIGH, PICTURE_SIZE, PICTURE_SIZE);
        double since = this.ticks + partialTick - this.chosenAt;
        for (Realm realm : Realm.values()) {
            this.drawRune(poseStack, realm, left, top, since);
        }
        this.drawPanel(poseStack, left + DOOR_WIDE + GAP, top + 6, since);
        drawCenteredString(poseStack, this.font, Component.translatable("gui.divinerelics.mystic_gateway.keys"), this.width / 2, top + DOOR_HIGH + 4, TEXT);
        super.render(poseStack, mouseX, mouseY, partialTick);
    }

    private void drawRune(PoseStack poseStack, Realm realm, int left, int top, double since) {
        int[] place = RUNES[realm.ordinal()];
        int size = size(realm);
        int x = left + place[0] - size / 2 - SIGNS;
        int y = top + place[1] - size / 2;
        boolean isNear = realm == this.near;
        if (realm == Realm.VALKYRIE_PEAKS) {
            blit(poseStack, x, y, HER_LEFT + (isNear ? NEXT_HERS : 0), 0, size + 2 * SIGNS, size, PICTURE_SIZE, PICTURE_SIZE);
        } else {
            boolean isAnswering = realm == this.chosen && since < 2.0D * FLICKERS.length;
            boolean isLit = isAnswering && FLICKERS[(int) (since / 2.0D)];
            int trembles = isAnswering && since < 10.0D ? (int) Math.round(1.6D * Math.exp(-since * 0.35D) * Math.sin(since * 3.0D)) : 0;
            blit(poseStack, x + trembles, y, realm.ordinal() * NEXT_RUNE, RUNES_TOP + (isLit ? 2 : isNear ? 1 : 0) * NEXT_ROW, size + 2 * SIGNS, size, PICTURE_SIZE, PICTURE_SIZE);
        }
        if (isNear && this.usesKeys) { // the mouse has its pointer
            this.drawCorners(poseStack, left + place[0], top + place[1], size / 2 + 2, realm == Realm.VALKYRIE_PEAKS ? 0xFFFFE296 : 0xFF96D0FF);
        }
    }

    private void drawCorners(PoseStack poseStack, int x, int y, int far, int color) {
        for (int right = -1; right <= 1; right += 2) {
            for (int down = -1; down <= 1; down += 2) {
                int cornerX = x + right * far;
                int cornerY = y + down * far;
                fill(poseStack, Math.min(cornerX, cornerX - 4 * right), cornerY, Math.max(cornerX, cornerX - 4 * right) + 1, cornerY + 1, color);
                fill(poseStack, cornerX, Math.min(cornerY, cornerY - 4 * down), cornerX + 1, Math.max(cornerY, cornerY - 4 * down) + 1, color);
            }
        }
    }

    /** The name of the realm, whether it is open, and a line about it. */
    private void drawPanel(PoseStack poseStack, int x, int y, double since) {
        int high = DOOR_HIGH - 14;
        int middle = x + PANEL / 2;
        fill(poseStack, x, y, x + PANEL, y + high, 0xDB141824);
        this.renderOutline(poseStack, x, y, PANEL, high);
        boolean isSaid = this.near != null && this.near == this.chosen && since < ANSWER_LASTS;
        int below = this.write(poseStack, this.near == null ? this.title : Component.translatable(key(this.near)), middle, y + 9, TITLE);
        this.drawLine(poseStack, middle, below + 2, 0xFF7F8EA8);
        if (this.near == null) {
            this.write(poseStack, Component.translatable("gui.divinerelics.mystic_gateway.hint"), middle, below + 12, TEXT);
            return;
        }
        int size = size(this.near);
        boolean isHers = this.near == Realm.VALKYRIE_PEAKS;
        boolean isLit = isSaid && since < 26.0D && (int) (since / 2.0D) % 3 == 0;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, PICTURE);
        blit(poseStack, middle - size / 2, below + 10, isHers ? HER_LEFT + SIGNS : this.near.ordinal() * NEXT_RUNE + SIGNS, isHers ? 0 : RUNES_TOP + (isLit ? 2 : 0) * NEXT_ROW, size, size, PICTURE_SIZE, PICTURE_SIZE);
        int next = this.write(poseStack, Component.translatable("gui.divinerelics.mystic_gateway." + (this.near.isOpen() ? "open" : "closed")), middle, below + 18 + size, isSaid || isHers ? SAID : STATE);
        this.drawLine(poseStack, middle, next + 3, 0xFF4A566D);
        this.write(poseStack, isSaid ? Component.translatable("gui.divinerelics.mystic_gateway.answer_" + (this.answers - 1) % SHORT_ANSWERS) : Component.translatable(key(this.near) + ".about"), middle, next + 12, TEXT);
    }

    private static String key(Realm realm) {
        return "realm.divinerelics." + realm.getName();
    }

    private void renderOutline(PoseStack poseStack, int x, int y, int wide, int high) {
        this.hLine(poseStack, x, x + wide - 1, y, 0xFF55617A);
        this.hLine(poseStack, x, x + wide - 1, y + high - 1, 0xFF55617A);
        this.vLine(poseStack, x, y, y + high, 0xFF55617A);
        this.vLine(poseStack, x + wide - 1, y, y + high, 0xFF55617A);
    }

    private void drawLine(PoseStack poseStack, int middle, int y, int color) {
        fill(poseStack, middle - PANEL / 2 + 8, y, middle + PANEL / 2 - 8, y + 1, color);
        fill(poseStack, middle - 1, y - 1, middle + 2, y + 2, color);
    }

    /** Several lines if they are needed. @return how far down it reaches */
    private int write(PoseStack poseStack, Component text, int middle, int y, int color) {
        int now = y;
        for (FormattedCharSequence line : this.font.split(text, PANEL - 14)) {
            this.font.drawShadow(poseStack, line, middle - this.font.width(line) / 2.0F, now, color);
            now += 10;
        }
        return now;
    }

    // ---------------------------------------------------------------- what one does

    @Nullable
    private Realm at(double x, double y) {
        for (Realm realm : Realm.values()) {
            double dx = x - this.left() - RUNES[realm.ordinal()][0];
            double dy = y - this.top() - RUNES[realm.ordinal()][1];
            if (Math.sqrt(dx * dx + dy * dy) < size(realm) / 2.0D + 1.0D) {
                return realm;
            }
        }
        return null;
    }

    private void choose(@Nullable Realm realm) {
        if (realm == null || realm == this.chosen && this.ticks - this.chosenAt < 5.0D) {
            return;
        }
        this.near = realm;
        this.chosen = realm;
        this.chosenAt = this.ticks;
        this.answers++;
        DRMessages.sendToServer(new GatewayChoiceC2SPacket(this.gateway, realm));
        if (realm.isOpen()) {
            this.onClose();
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        this.near = this.at(x, y);
        this.usesKeys = false;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            this.choose(this.at(x, y));
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> this.choose(this.near);
            case GLFW.GLFW_KEY_RIGHT -> this.go(1, 0);
            case GLFW.GLFW_KEY_LEFT -> this.go(-1, 0);
            case GLFW.GLFW_KEY_DOWN -> this.go(0, 1);
            case GLFW.GLFW_KEY_UP -> this.go(0, -1);
            case GLFW.GLFW_KEY_TAB -> {
                int count = Realm.values().length;
                int now = this.near == null ? count - 1 : this.near.ordinal();
                this.goTo(Realm.values()[((this.near == null ? now : now + (hasShiftDown() ? -1 : 1)) + count) % count]);
            }
            default -> {
                return super.keyPressed(key, scanCode, modifiers);
            }
        }
        return true;
    }

    private void goTo(Realm realm) {
        this.near = realm;
        this.usesKeys = true;
    }

    /** To the nearest rune in this direction. */
    private void go(int right, int down) {
        if (this.near == null) {
            this.goTo(Realm.VALKYRIE_PEAKS);
            return;
        }
        int[] from = RUNES[this.near.ordinal()];
        Realm best = this.near;
        double nearest = Double.MAX_VALUE;
        for (Realm realm : Realm.values()) {
            double x = RUNES[realm.ordinal()][0] - from[0];
            double y = RUNES[realm.ordinal()][1] - from[1];
            double along = x * right + y * down;
            double aside = Math.abs(x * down) + Math.abs(y * right);
            double far = Math.hypot(along, aside * 1.8D);
            if (along > 6.0D && aside < along * 2.6D && far < nearest) {
                nearest = far;
                best = realm;
            }
        }
        this.goTo(best);
    }
}
