package com.hyperion.mod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.List;

public class HyperionClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, tooltip) -> {
            if (stack.getItem() instanceof HyperionItem) {
                buildTooltip(stack, tooltip);
            }
        });
    }

    private static void buildTooltip(ItemStack stack, List<Component> tooltip) {
        tooltip.clear();

        tooltip.add(stack.getStyledHoverName());
        // Damage stats straight under the name, like the original.
        tooltip.add(Component.literal("Damage: ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal("+" + formatDamage(HyperionEvents.MELEE_DAMAGE)).withStyle(ChatFormatting.RED)));
        tooltip.add(Component.literal("Ability Damage: ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal("+" + formatDamage(HyperionEvents.ABILITY_BASE_DAMAGE)).withStyle(ChatFormatting.RED)));
        tooltip.add(Component.empty());

        ItemEnchantments enchantments = stack.getEnchantments();
        if (!enchantments.isEmpty()) {
            for (var entry : enchantments.entrySet()) {
                Holder<Enchantment> holder = entry.getKey();
                int level = entry.getIntValue();
                tooltip.add(Enchantment.getFullname(holder, level).copy().withStyle(ChatFormatting.BLUE));
            }
            tooltip.add(Component.empty());
        }

        tooltip.add(Component.literal("Deals +").withStyle(ChatFormatting.GRAY)
            .append(Component.literal("25%").withStyle(ChatFormatting.RED))
            .append(Component.literal(" damage to Wither mobs.").withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("Scroll Abilities:").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal("Item Ability: Wither Impact ").withStyle(ChatFormatting.GOLD)
            .append(Component.literal("RIGHT CLICK").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)));
        tooltip.add(Component.literal("Teleport ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal("10 blocks").withStyle(ChatFormatting.GREEN))
            .append(Component.literal(" ahead of you,").withStyle(ChatFormatting.GRAY)));
        // Wrapped to ~40 characters so the box is narrower and taller.
        tooltip.add(Component.literal("then implode dealing ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal("a lot").withStyle(ChatFormatting.RED))
            .append(Component.literal(" of damage").withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("to nearby enemies.").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Also applies the wither shield scroll").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("ability granting an absorption shield").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("and regeneration for ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal("5 ").withStyle(ChatFormatting.YELLOW))
            .append(Component.literal("seconds.").withStyle(ChatFormatting.GRAY)));
    }

    /** 9.0 -> "9", 9.5 -> "9.5" (same as vanilla's attribute numbers). */
    private static String formatDamage(float value) {
        return value == Math.floor(value) ? String.valueOf((int) value) : String.valueOf(value);
    }
}
