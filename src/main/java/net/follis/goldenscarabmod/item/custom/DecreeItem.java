package net.follis.goldenscarabmod.item.custom;

import net.follis.goldenscarabmod.decree.DecreeType;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantTrait;
import net.minecraft.block.Block;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.text.Texts;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The item of a decree: a plain block item plus a tooltip that explains the decree while Shift is held. */
public class DecreeItem extends BlockItem {
    /** Lines of text per decree: lang keys decree.goldenscarabmod.<id>.info.1 .. info.INFO_LINES. */
    private static final int INFO_LINES = 3;
    private final DecreeType type;

    public DecreeItem(Block block, Settings settings, DecreeType type) {
        super(block, settings);
        this.type = type;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType tooltipType) {
        super.appendTooltip(stack, context, tooltip, tooltipType);
        if (!Screen.hasShiftDown()) {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.decree.hold_shift").formatted(Formatting.DARK_GRAY));
            return;
        }
        for (int i = 1; i <= INFO_LINES; i++) {
            tooltip.add(Text.translatable("decree.goldenscarabmod." + type.id() + ".info." + i).formatted(Formatting.GRAY));
        }
        if (!type.required().isEmpty()) {
            tooltip.add(Text.translatable("gui.goldenscarabmod.decree.needs", traits(type.required())).formatted(Formatting.GREEN));
        }
        if (!type.requiredAny().isEmpty()) {
            tooltip.add(Text.translatable("gui.goldenscarabmod.decree.needs_any", traits(type.requiredAny())).formatted(Formatting.GREEN));
        }
        if (!type.forbidden().isEmpty()) {
            tooltip.add(Text.translatable("gui.goldenscarabmod.decree.forbids", traits(type.forbidden())).formatted(Formatting.RED));
        }
        tooltip.add(Text.translatable("tooltip.goldenscarabmod.decree.configure").formatted(Formatting.DARK_GRAY));
        tooltip.add(Text.translatable("tooltip.goldenscarabmod.decree.container").formatted(Formatting.DARK_GRAY));
    }

    private static Text traits(Set<ServantTrait> set) {
        List<Text> names = new ArrayList<>();
        for (ServantTrait t : set) names.add(Text.translatable("trait.goldenscarabmod." + t.asString()));
        return Texts.join(names, Text.literal(", "));
    }
}
