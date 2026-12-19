package com.hyperion.mod.mixin.client;

import com.hyperion.mod.HyperionItem;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After a right-click "use", vanilla lowers and re-raises the held item.
 * Skip that only for the Wither Impact right-click; everything else
 * (opening doors with the sword, swapping items, etc.) is untouched.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void hyperion$skipReequipDip(InteractionHand hand, CallbackInfo ci) {
        if (HyperionItem.suppressNextReequip) {
            HyperionItem.suppressNextReequip = false;
            ci.cancel();
        }
    }
}
