package com.hyperion.mod.mixin;

import com.hyperion.mod.HyperionEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Your own ender pearl can't hit you while you hold the Hyperion.
 *
 * In vanilla a pearl that has left you can hit you on the way back. Wither
 * Impact can put you straight into a flying pearl's path, so it hit you and
 * teleported you to where it hit. Now it flies through you and lands as normal.
 */
@Mixin(Projectile.class)
public abstract class ProjectileMixin {
    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void hyperion$ownPearlPassesThrough(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        Projectile self = (Projectile) (Object) this;
        if (self instanceof ThrownEnderpearl
            && entity instanceof Player player
            && self.getOwner() == player
            && HyperionEvents.isHyperion(player.getMainHandItem())) {
            cir.setReturnValue(false);
        }
    }
}
