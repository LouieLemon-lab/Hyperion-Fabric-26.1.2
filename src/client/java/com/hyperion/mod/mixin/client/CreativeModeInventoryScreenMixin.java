package com.hyperion.mod.mixin.client;

import com.hyperion.mod.HyperionItem;
import com.hyperion.mod.HyperionMod;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * In the creative inventory, vanilla inserts the creative tab's name (also
 * "Hyperion") under the item name. Drop that line for the Hyperion so its
 * name only shows once.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
    @Inject(method = "getTooltipFromContainerItem", at = @At("RETURN"), cancellable = true)
    private void hyperion$removeTabName(ItemStack stack, CallbackInfoReturnable<List<Component>> cir) {
        if (!(stack.getItem() instanceof HyperionItem)) return;
        String tabName = HyperionMod.HYPERION_TAB.getDisplayName().getString();
        List<Component> lines = new ArrayList<>(cir.getReturnValue());
        // Index 0 is the item's own pink name; only remove later copies.
        for (int i = lines.size() - 1; i >= 1; i--) {
            if (lines.get(i).getString().equals(tabName)) lines.remove(i);
        }
        cir.setReturnValue(lines);
    }
}
