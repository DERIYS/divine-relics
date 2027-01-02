package com.deriys.divinerelics.entities.client.motosignir;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;

/**
 * Keeps the player at this computer from sprinting for one tick, on land and under water. The game begins to sprint in the middle of a tick and moves the player right after that, so the sprint cannot be taken
 * away again in time. Instead the game must not notice what it would begin for: the key, and that somebody goes forwards twice in a row. How fast they walk is not touched.
 */
@OnlyIn(Dist.CLIENT)
final class NoSprint {
    /** As long as this runs, going forwards once more begins a sprint. */
    private static Field twice;
    private static boolean isKeyHidden;

    private NoSprint() {
    }

    /** After the keys have been read, and before the game decides. */
    static void hold(LocalPlayer player) {
        player.setSprinting(false);
        try {
            if (twice == null) {
                twice = ObfuscationReflectionHelper.findField(LocalPlayer.class, "f_108583_");
            }
            twice.setInt(player, 0);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        Options options = Minecraft.getInstance().options;
        KeyMapping key = options.keySprint;
        if (key.isDown()) {
            key.setDown(options.toggleSprint().get()); // a key that toggles is let go by pressing it once more
            isKeyHidden = !key.isDown();
        }
    }

    /** At the end of the same tick: whoever still holds the key sprints as soon as they can. */
    static void letGo() {
        if (isKeyHidden) {
            isKeyHidden = false;
            Minecraft.getInstance().options.keySprint.setDown(true);
        }
    }
}
