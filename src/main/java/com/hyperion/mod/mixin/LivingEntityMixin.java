package com.hyperion.mod.mixin;

import com.hyperion.mod.HyperionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks into incoming damage (server-side damage goes through hurtServer in 26.x):
 * - cancels fall damage for players still protected after Wither Impact;
 * - applies the +25% vs Wither mobs.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void hyperion$cancelFallDamage(ServerLevel level, DamageSource source, float amount,
                                           CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (source.is(DamageTypeTags.IS_FALL) && HyperionEvents.isFallProtected(self)) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float hyperion$modifyIncomingDamage(float amount, ServerLevel level, DamageSource source) {
        return HyperionEvents.modifyIncomingDamage((LivingEntity) (Object) this, source, amount);
    }
}