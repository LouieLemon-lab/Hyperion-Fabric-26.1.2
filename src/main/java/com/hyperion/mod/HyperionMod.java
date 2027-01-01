package com.hyperion.mod;

import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;

public class HyperionMod implements ModInitializer {
    public static final String MOD_ID = "hyperion";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceKey<Item> HYPERION_KEY =
        ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "hyperion"));

    public static final HyperionItem HYPERION_ITEM = Registry.register(
        BuiltInRegistries.ITEM,
        HYPERION_KEY,
        new HyperionItem(new Item.Properties().setId(HYPERION_KEY)));

    @Override
    public void onInitialize() {
        // The static field above registers the item when this class loads.
        // Creative inventory: the last slot of the Combat tab (own late phase = after other mods' items).
        Identifier last = Identifier.fromNamespaceAndPath(MOD_ID, "last");
        var combatTab = CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT);
        combatTab.addPhaseOrdering(Event.DEFAULT_PHASE, last);
        combatTab.register(last, output -> output.accept(HYPERION_ITEM));
        HyperionRecipe.register();
        ServerTickEvents.END_SERVER_TICK.register(HyperionEvents::tickFallProtection);
        // Test flag (-Dhyperion.mixinAudit=true): apply every mixin at server start,
        // so a mixin that no longer matches the game's code fails straight away.
        if (Boolean.getBoolean("hyperion.mixinAudit")) {
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
                LOGGER.info("Hyperion mixin audit finished");
            });
        }
        // Test flag (-Dhyperion.selfTest=true): run the teleport self-test on the test server.
        if (Boolean.getBoolean("hyperion.selfTest")) {
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(HyperionSelfTest::run);
        }
        LOGGER.info("Hyperion mod loaded!");
    }
}
