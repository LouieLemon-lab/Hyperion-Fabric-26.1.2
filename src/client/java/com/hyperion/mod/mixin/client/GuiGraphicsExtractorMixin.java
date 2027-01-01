package com.hyperion.mod.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

/**
 * Mods such as Jade add an item's mod name to its tooltip, in the creative
 * search page right between the damage lines. Move it to the bottom of the
 * Hyperion's tooltip, after an empty line. Done as the tooltip is drawn,
 * because those mods add the name after every earlier step.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
    @Unique private static final String HYPERION$MOD_NAME = "Hyperion";
    /** A line only the Hyperion's tooltip has. */
    @Unique private static final String HYPERION$MARKER = "Scroll Abilities:";

    @ModifyVariable(
        method = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;)V",
        at = @At("HEAD"), argsOnly = true)
    private List<ClientTooltipComponent> hyperion$moveModNameToBottom(List<ClientTooltipComponent> lines) {
        int modName = -1;
        boolean isHyperion = false;
        // Index 0 is the item's own pink name; only look at the lines after it.
        for (int i = 1; i < lines.size(); i++) {
            String text = hyperion$textOf(lines.get(i));
            if (HYPERION$MARKER.equals(text)) isHyperion = true;
            else if (HYPERION$MOD_NAME.equals(text)) modName = i;
        }
        if (!isHyperion || modName < 0) return lines;

        List<ClientTooltipComponent> moved = new ArrayList<>(lines);
        ClientTooltipComponent name = moved.remove(modName);
        if (!"".equals(hyperion$textOf(moved.getLast()))) moved.add(new ClientTextTooltip(FormattedCharSequence.EMPTY));
        moved.add(name);
        return moved;
    }

    /** The plain text of a tooltip line, or null if it isn't text. */
    @Unique
    private static String hyperion$textOf(ClientTooltipComponent line) {
        if (!(line instanceof ClientTextTooltip)) return null;
        StringBuilder text = new StringBuilder();
        ((ClientTextTooltipAccessor) line).hyperion$getText().accept((index, style, codePoint) -> {
            text.appendCodePoint(codePoint);
            return true;
        });
        return text.toString();
    }
}
