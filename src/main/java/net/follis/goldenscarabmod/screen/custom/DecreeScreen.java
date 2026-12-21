package net.follis.goldenscarabmod.screen.custom;

import com.mojang.blaze3d.systems.RenderSystem;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.decree.DecreeType;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantTrait;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.text.Texts;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The decree's settings. The frame, the panels and every slot background are baked into decree_gui.png.
 * Layout, all in GUI units:
 *   requirements strip across the top, then three panels: priority and area (left), colour picker (middle),
 *   filter (right, its 3 x 3 slots sit exactly above inventory columns 6 to 8), then the decree's options,
 *   then your inventory. The whole thing is 300 x 238, which fits the smallest size Auto GUI scale allows.
 * The PNG can have any resolution as long as it keeps the 300:238 ratio (300x238, 600x476, 1200x952...).
 */
public class DecreeScreen extends HandledScreen<DecreeScreenHandler> {
    public static final Identifier GUI_TEXTURE =
            Identifier.of(GoldenScarabMod.MOD_ID, "textures/gui/decree/decree_gui.png");

    private static final int GUI_W = 300, GUI_H = 238;
    private static final int GOLD = 0xFFE8B923, WHITE = 0xFFFFFFFF, GREEN = 0xFF55FF55, RED = 0xFFFF5555;

    // requirements strip
    private static final int REQ_X = 8, REQ_Y = 16, REQ_WIDTH = 284, REQ_LINES = 2, REQ_LINE_H = 10;

    // priority and area: label, [-] value [+]
    private static final int ROW_Y = 42, ROW_STEP = 15, ROW_H = 12;
    private static final int LABEL_X = 8, MINUS_X = 54, VALUE_X = 80, PLUS_X = 94, STEP_W = 12;

    // colour picker: 4 x 4 dyes, then a wide "any" bar
    private static final int COLOR_LABEL_X = 118, COLOR_LABEL_Y = 41;
    private static final int SW_X = 118, SW_Y = 52, SW_SIZE = 12, SW_STEP = 14;
    private static final int ANY_X = 118, ANY_Y = 109, ANY_W = 54, ANY_H = 10;
    private static final int ANY = 16;   // swatch index of "any"

    // filter: the slots are placed by the handler; label and buttons here
    private static final int FILTER_LABEL_X = 180, FILTER_LABEL_Y = 41;
    private static final int LIST_X = 236, LIST_Y = 54, LIST_W = 34, LIST_H = 14;
    private static final int LOCK_X = 236, LOCK_Y = 72, LOCK_W = 48, LOCK_H = 14;

    // options: two per row
    private static final int OPT_X = 8, OPT_Y = 126, OPT_W = 140, OPT_H = 14, OPT_COL = 146, OPT_ROW = 16;

    private ButtonWidget lockButton, listButton;
    private final List<ButtonWidget> optionButtons = new ArrayList<>();

    public DecreeScreen(DecreeScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = GUI_W;
        this.backgroundHeight = GUI_H;
    }

    @Override
    protected void init() {
        super.init();   // computes x and y from backgroundWidth/Height
        optionButtons.clear();
        stepper(0, DecreeScreenHandler.PRIORITY);
        for (int axis = 0; axis < 3; axis++) stepper(axis + 1, DecreeScreenHandler.AREA + axis * 2);

        listButton = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> press(DecreeScreenHandler.LIST_MODE))
                .dimensions(x + LIST_X, y + LIST_Y, LIST_W, LIST_H).build());
        lockButton = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> press(DecreeScreenHandler.LOCK))
                .dimensions(x + LOCK_X, y + LOCK_Y, LOCK_W, LOCK_H).build());
        for (int i = 0; i < handler.type().options().size(); i++) {
            final int index = i;
            optionButtons.add(addDrawableChild(ButtonWidget.builder(Text.empty(), b -> press(DecreeScreenHandler.OPTION + index))
                    .dimensions(x + OPT_X + (i % 2) * OPT_COL, y + OPT_Y + (i / 2) * OPT_ROW, OPT_W, OPT_H).build()));
        }
        refreshLabels();
    }

    private void stepper(int row, int firstId) {
        int top = y + ROW_Y + row * ROW_STEP;
        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> press(firstId)).dimensions(x + MINUS_X, top, STEP_W, ROW_H).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> press(firstId + 1)).dimensions(x + PLUS_X, top, STEP_W, ROW_H).build());
    }

    private void press(int id) {
        client.interactionManager.clickButton(handler.syncId, id);
    }

    private void refreshLabels() {
        lockButton.setMessage(Text.translatable(handler.locked() ? "gui.goldenscarabmod.decree.private" : "gui.goldenscarabmod.decree.public"));
        listButton.setMessage(Text.translatable(handler.blacklist() ? "gui.goldenscarabmod.decree.list_block" : "gui.goldenscarabmod.decree.list_allow"));
        List<String> options = handler.type().options();
        for (int i = 0; i < optionButtons.size(); i++) {
            Text name = Text.translatable("decree.goldenscarabmod.option." + handler.type().id() + "." + options.get(i));
            optionButtons.get(i).setMessage(Text.empty().append(name).append(": ")
                    .append(Text.translatable(handler.option(i) ? "gui.goldenscarabmod.on" : "gui.goldenscarabmod.off")));
        }
    }

    @Override
    protected void handledScreenTick() {
        super.handledScreenTick();
        refreshLabels();
    }

    @Override protected void drawForeground(DrawContext context, int mouseX, int mouseY) {}

    // ---- swatches: index 0..15 = dye, 16 = any ----

    /** Screen-space rectangle { x, y, width, height } of a swatch. */
    private int[] swatchRect(int i) {
        if (i == ANY) return new int[] { x + ANY_X, y + ANY_Y, ANY_W, ANY_H };
        return new int[] { x + SW_X + (i % 4) * SW_STEP, y + SW_Y + (i / 4) * SW_STEP, SW_SIZE, SW_SIZE };
    }

    private int swatchAt(double mx, double my) {
        for (int i = 0; i <= ANY; i++) {
            int[] r = swatchRect(i);
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int swatch = swatchAt(mx, my);
        if (swatch >= 0 && button == 0) {
            press(DecreeScreenHandler.COLOR + swatch);
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    // ---- drawing ----

    private static Text traitList(Set<ServantTrait> traits) {
        List<Text> names = new ArrayList<>();
        for (ServantTrait t : traits) names.add(Text.translatable("trait.goldenscarabmod." + t.asString()));
        return Texts.join(names, Text.literal(", "));
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        // The WHOLE png is stretched onto the GUI rectangle, so its resolution doesn't matter.
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        context.drawTexture(GUI_TEXTURE, x, y, backgroundWidth, backgroundHeight, 0f, 0f, 1, 1, 1, 1);
        RenderSystem.disableBlend();

        TextRenderer font = textRenderer;
        context.drawText(font, title, x + 8, y + 5, GOLD, true);

        // requirements: what a servant needs to obey this decree
        DecreeType type = handler.type();
        List<Text> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (!type.required().isEmpty()) { lines.add(Text.translatable("gui.goldenscarabmod.decree.needs", traitList(type.required()))); colors.add(GREEN); }
        if (!type.requiredAny().isEmpty()) { lines.add(Text.translatable("gui.goldenscarabmod.decree.needs_any", traitList(type.requiredAny()))); colors.add(GREEN); }
        if (!type.forbidden().isEmpty()) { lines.add(Text.translatable("gui.goldenscarabmod.decree.forbids", traitList(type.forbidden()))); colors.add(RED); }
        if (lines.isEmpty()) { lines.add(Text.translatable("gui.goldenscarabmod.decree.no_requirements")); colors.add(0xFFAAAAAA); }
        int drawn = 0;
        for (int i = 0; i < lines.size() && drawn < REQ_LINES; i++) {
            for (OrderedText wrapped : font.wrapLines(lines.get(i), REQ_WIDTH)) {
                if (drawn >= REQ_LINES) break;
                context.drawText(font, wrapped, x + REQ_X, y + REQ_Y + drawn * REQ_LINE_H, colors.get(i), true);
                drawn++;
            }
        }

        // priority and area
        int p = handler.priority();
        row(context, 0, Text.translatable("gui.goldenscarabmod.decree.priority"), (p > 0 ? "+" : "") + p);
        row(context, 1, Text.translatable("gui.goldenscarabmod.decree.area_x"), String.valueOf(handler.area(0)));
        row(context, 2, Text.translatable("gui.goldenscarabmod.decree.area_y"), String.valueOf(handler.area(1)));
        row(context, 3, Text.translatable("gui.goldenscarabmod.decree.area_z"), String.valueOf(handler.area(2)));

        // colour picker
        context.drawText(font, Text.translatable("gui.goldenscarabmod.decree.color"), x + COLOR_LABEL_X, y + COLOR_LABEL_Y, WHITE, true);
        for (int i = 0; i <= ANY; i++) {
            int[] r = swatchRect(i);
            if ((i == ANY ? -1 : i) == handler.colorId()) context.fill(r[0] - 1, r[1] - 1, r[0] + r[2] + 1, r[1] + r[3] + 1, WHITE);
            context.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], i == ANY ? 0xFF777777 : 0xFF000000 | DyeColor.byId(i).getEntityColor());
        }
        context.drawCenteredTextWithShadow(font, Text.translatable("message.goldenscarabmod.decree.any"),
                x + ANY_X + ANY_W / 2, y + ANY_Y + 1, WHITE);

        context.drawText(font, Text.translatable("gui.goldenscarabmod.decree.filter"), x + FILTER_LABEL_X, y + FILTER_LABEL_Y, WHITE, true);
    }

    private void row(DrawContext context, int row, Text label, String value) {
        int top = y + ROW_Y + row * ROW_STEP;
        context.drawText(textRenderer, label, x + LABEL_X, top + 2, WHITE, true);
        context.drawCenteredTextWithShadow(textRenderer, value, x + VALUE_X, top + 2, GOLD);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
        int swatch = swatchAt(mouseX, mouseY);
        if (swatch >= 0) {
            Text name = swatch == ANY ? Text.translatable("message.goldenscarabmod.decree.any")
                    : Text.translatable("color.minecraft." + DyeColor.byId(swatch).getName());
            context.drawTooltip(textRenderer, name, mouseX, mouseY);
        }
    }
}
