package com.hyperion.mod.mixin;

import com.hyperion.mod.HyperionItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Vanilla anvils let creative-mode players put any enchantment on any item.
 * For the Hyperion, turn that bypass off so only enchantments the sword
 * supports (the vanilla sword set) can be applied, in creative or survival.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    @Redirect(
        method = "createResult",
        at = @At(value = "INVOKE",
                 target = "Lnet/minecraft/world/entity/player/Player;hasInfiniteMaterials()Z",
                 ordinal = 0))
    private boolean hyperion$noCreativeEnchantBypass(Player player) {
        if (((AnvilMenu) (Object) this).getSlot(0).getItem().getItem() instanceof HyperionItem) {
            return false;
        }
        return player.hasInfiniteMaterials();
    }
}
