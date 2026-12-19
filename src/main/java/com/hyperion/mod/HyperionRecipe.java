package com.hyperion.mod;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;

import java.util.List;

/**
 * The Hyperion crafting recipe (data/hyperion/recipe/hyperion.json) and its unlock.
 *
 * The unlock is done in code rather than with an advancement: every tick, any
 * player who doesn't know the recipe yet but is holding one of its ingredients
 * (data/hyperion/tags/item/recipe_ingredients.json) is given it. This uses the
 * same call vanilla's recipe advancements use, so the vanilla
 * "New Recipes Unlocked!" toast appears. Because nothing is stored as
 * "already done", old saves can never block it.
 */
public final class HyperionRecipe {

    public static final ResourceKey<Recipe<?>> RECIPE = ResourceKey.create(
        Registries.RECIPE, Identifier.fromNamespaceAndPath(HyperionMod.MOD_ID, "hyperion"));

    public static final TagKey<Item> INGREDIENTS = TagKey.create(
        Registries.ITEM, Identifier.fromNamespaceAndPath(HyperionMod.MOD_ID, "recipe_ingredients"));

    /** 2 seconds after joining before the unlock can happen (so its toast is seen). */
    private static final int JOIN_DELAY_TICKS = 40;

    private HyperionRecipe() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(HyperionRecipe::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            boolean loaded = server.getRecipeManager().byKey(RECIPE).isPresent();
            if (loaded) {
                HyperionMod.LOGGER.info("Hyperion recipe {} loaded", RECIPE.identifier());
            } else {
                HyperionMod.LOGGER.error("Hyperion recipe {} FAILED to load", RECIPE.identifier());
            }
        });
    }

    private static void tick(MinecraftServer server) {
        if (server.getRecipeManager().byKey(RECIPE).isEmpty()) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            // Wait until the player has been in the world for a moment: anything
            // awarded while they're still on the loading screen loses its toast.
            if (player.tickCount < JOIN_DELAY_TICKS) continue;
            if (player.getRecipeBook().contains(RECIPE)) continue;
            if (holdsIngredient(player)) {
                player.awardRecipesByKey(List.of(RECIPE));
            }
        }
    }

    /** True if any inventory slot, or the item on the cursor, is an ingredient. */
    private static boolean holdsIngredient(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(INGREDIENTS)) return true;
        }
        return player.containerMenu.getCarried().is(INGREDIENTS);
    }
}
