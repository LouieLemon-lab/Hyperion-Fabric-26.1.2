package com.hyperion.mod.mixin.client;

import com.hyperion.mod.HyperionItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the Hyperion steady in your hand:
 * - after a right-click "use", vanilla lowers and re-raises the held item.
 *   Skipped only for the Wither Impact right-click;
 * - when you switch to it, it comes up once, over exactly one attack cooldown.
 *   Vanilla does the same but with your current attack speed, which the server
 *   only updates a moment after the switch, so the sword could start rising at
 *   fist speed, drop and rise again.
 * Everything else (other items, rowing a boat, etc.) is untouched.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private ItemStack mainHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void hyperion$skipReequipDip(InteractionHand hand, CallbackInfo ci) {
        if (HyperionItem.suppressNextReequip) {
            HyperionItem.suppressNextReequip = false;
            ci.cancel();
        }
    }

    /** Ticks since you selected the Hyperion. */
    @Unique private int hyperion$ticksHeld;
    /** The Hyperion is both selected and the item drawn in your hand. */
    @Unique private boolean hyperion$showing;
    /** It's still coming up after a switch. */
    @Unique private boolean hyperion$raising;

    @Inject(method = "tick", at = @At("TAIL"))
    private void hyperion$raiseOnce(CallbackInfo ci) {
        LocalPlayer player = this.minecraft.player;
        ItemStack held = player.getMainHandItem();
        boolean selected = held.getItem() instanceof HyperionItem;
        this.hyperion$ticksHeld = selected ? this.hyperion$ticksHeld + 1 : 0;
        // Until the previous item has gone down, and in boats, it's all vanilla.
        if (!selected || !(this.mainHandItem.getItem() instanceof HyperionItem) || player.isHandsBusy()) {
            this.hyperion$showing = false;
            this.hyperion$raising = false;
            return;
        }
        if (!this.hyperion$showing) {
            this.hyperion$showing = true;
            this.hyperion$raising = true;
            return;
        }
        if (!this.hyperion$raising) return;
        // Vanilla's curve: the cooldown progress cubed, moving at most 0.4 per tick. Never back down.
        float progress = Math.min(1.0f, this.hyperion$ticksHeld / hyperion$attackDelay(player));
        float target = progress * progress * progress;
        this.mainHandItem = held;
        this.mainHandHeight = Math.max(this.oMainHandHeight, Math.min(target, this.oMainHandHeight + 0.4f));
        // Hand back to vanilla only once its own timer has finished too, or it would drop again.
        if (this.mainHandHeight >= 1.0f && player.getItemSwapScale(1.0f) >= 1.0f) this.hyperion$raising = false;
    }

    /** Attack cooldown in ticks with the Hyperion, even before the server has sent its attack speed. */
    @Unique
    private static float hyperion$attackDelay(LocalPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        AttributeModifier weapon = speed == null ? null : speed.getModifier(Item.BASE_ATTACK_SPEED_ID);
        if (weapon != null && weapon.amount() == HyperionItem.ATTACK_SPEED_MODIFIER) {
            return player.getCurrentItemAttackStrengthDelay(); // includes Haste and Mining Fatigue
        }
        return (float) (20.0 / (Attributes.ATTACK_SPEED.value().getDefaultValue() + HyperionItem.ATTACK_SPEED_MODIFIER));
    }
}
