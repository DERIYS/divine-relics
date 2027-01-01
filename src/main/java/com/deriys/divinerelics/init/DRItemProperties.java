package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.render.WeaponRunes;
import com.deriys.divinerelics.items.DwarvenCompass;
import com.deriys.divinerelics.runic.RuneStone;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public class DRItemProperties {
    public static void addCustomItemProperties() {
        makeUsing(DRItems.GUARDIAN_SHIELD.get(), "blocking");
        makeUsing(DRItems.DRAUPNIR_SPEAR.get(), "using");
        makeUsing(DRItems.MJOLNIR.get(), "using");
        makeLit(DRItems.MJOLNIR.get(), WeaponRunes.MJOLNIR);
        makeUsing(DRItems.LEVIATHAN_AXE.get(), "using");
        makeLit(DRItems.LEVIATHAN_AXE.get(), WeaponRunes.LEVIATHAN_AXE);
        ItemProperties.register(DRItems.RUNE_STONE.get(), new ResourceLocation(DivineRelics.MODID, "rune"), (stack, level, holder, seed) -> RuneStone.picture(stack) / 8.0F);
        makeDwarvenCompassAngle((DwarvenCompass) DRItems.DWARVEN_COMPASS.get());
    }

    /** 1 while somebody holds the button with this item. @param name what the item's model calls that */
    private static void makeUsing(Item item, String name) {
        ItemProperties.register(item, new ResourceLocation(name), (stack, level, player, number) ->
                player != null && player.isUsingItem() && player.getUseItem() == stack ? 1.0F : 0.0F);
    }

    private static void makeLit(Item item, WeaponRunes runes) {
        ItemProperties.register(item, new ResourceLocation(DivineRelics.MODID, "lit"), (stack, level, holder, seed) ->
                runes.prepare(stack, level, holder, seed) ? 1.0F : 0.0F);
    }

    private static void makeDwarvenCompassAngle(DwarvenCompass compass) {
        // null (no target yet / search running) makes the needle spin instead of pointing at (0, 0); targets from
        // another dimension also spin, like a lodestone compass.
        ItemProperties.register(compass, new ResourceLocation("angle"), new CompassItemPropertyFunction((level, itemStack, entity) -> DwarvenCompass.getTarget(itemStack)));
    }
}
