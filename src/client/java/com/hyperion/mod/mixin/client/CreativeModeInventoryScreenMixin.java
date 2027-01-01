package com.hyperion.mod.mixin.client;

import com.hyperion.mod.HyperionItem;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * In the creative inventory's search and survival pages, vanilla inserts the
 * name of the tab an item belongs to ("Combat") into its tooltip. Leave that
 * line out for the Hyperion, so its tooltip looks the same everywhere.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
    @Inject(method = "getTooltipFromContainerItem", at = @At("RETURN"), cancellable = true)
    private void hyperion$removeTabName(ItemStack stack, CallbackInfoReturnable<List<Component>> cir) {
        if (!(stack.getItem() instanceof HyperionItem)) return;
        List<Component> lines = new ArrayList<>(cir.getReturnValue());
        // Index 0 is the item's own pink name; only look at the lines after it.
        for (int i = lines.size() - 1; i >= 1; i--) {
            String line = lines.get(i).getString();
            if (CreativeModeTabs.allTabs().stream().anyMatch(tab -> tab.getDisplayName().getString().equals(line))) lines.remove(i);
        }
        cir.setReturnValue(lines);
    }
}
