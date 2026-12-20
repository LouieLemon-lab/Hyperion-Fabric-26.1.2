package com.hyperion.mod.mixin;

import com.hyperion.mod.HyperionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Stops the false "Build limit is 319 blocks" message.
 *
 * Right after a teleport the server waits for the client to confirm its new
 * position. If a right-click on a block arrives in that gap, vanilla answers
 * with the build-limit message instead of doing anything. Wither Impact
 * teleports you every 0.1s, so spamming it while looking at blocks hit that
 * gap. While holding the Hyperion the message is skipped; the ability itself
 * still fires from the separate "use item" packet the client sends.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Redirect(method = "handleUseItemOn",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;sendBuildLimitMessage(ZI)V"),
        require = 1, allow = 8)
    private void hyperion$skipBuildLimitMessage(ServerPlayer player, boolean tooHigh, int limit) {
        if (HyperionEvents.isHyperion(player.getMainHandItem())) return;
        player.sendBuildLimitMessage(tooHigh, limit);
    }
}
