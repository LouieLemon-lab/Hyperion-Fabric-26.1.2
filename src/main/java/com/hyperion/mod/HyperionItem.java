package com.hyperion.mod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

public class HyperionItem extends Item {
    /** Added to the player's base 4 attacks per second, so 1.6 per second. */
    public static final double ATTACK_SPEED_MODIFIER = -2.4;

    public HyperionItem(Properties properties) {
        super(properties
            // Netherite sword mining/weapon rules. Damage/speed are replaced just below.
            .sword(ToolMaterial.NETHERITE, 3.0f, -2.4f)
            // Unbreakable: never takes damage and shows no durability bar.
            .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
            .attributes(attributes())
            .enchantable(22));
    }

    /**
     * Melee damage HyperionEvents.MELEE_DAMAGE (the player's 1 fist damage + the rest
     * from the sword). Attack speed -2.4 = 1.6 attacks per second.
     */
    private static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
            .add(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(BASE_ATTACK_DAMAGE_ID, HyperionEvents.MELEE_DAMAGE - 1.0, AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED,
                new AttributeModifier(BASE_ATTACK_SPEED_ID, ATTACK_SPEED_MODIFIER, AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.MAINHAND)
            .build();
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal("Hyperion").withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (HyperionEvents.tryStartCooldown(serverPlayer)) {
                HyperionEvents.doWitherImpact(serverPlayer);
            }
        } else if (level.isClientSide()) {
            // Tells the client mixin to skip the item "re-equip" dip for this use.
            suppressNextReequip = true;
        }
        // CONSUME = the click counts as used (off-hand isn't triggered) but with
        // no arm swing, for you and for other players.
        return InteractionResult.CONSUME;
    }

    /** Client-only flag, read and cleared by ItemInHandRendererMixin. */
    public static boolean suppressNextReequip = false;
}
