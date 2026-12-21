package net.follis.goldenscarabmod.screen.custom;

import com.mojang.blaze3d.systems.RenderSystem;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.entity.custom.GoldPressBlockEntity;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.*;
import net.follis.goldenscarabmod.entity.servant.ServantIcons;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class GoldPressScreen extends HandledScreen<GoldPressScreenHandler> {
    public static final Identifier GUI_TEXTURE =
            Identifier.of(GoldenScarabMod.MOD_ID, "textures/gui/gold_press/gold_press_gui.png");

    // ------------------------------------------------------------------
    // LAYOUT. Every number below is in "GUI units" (what the screen sees at GUI scale 1),
    // NOT in PNG pixels. The PNG can have any resolution as long as it keeps the 336:180 (28:15)
    // ratio: 336x180, 672x360, 1344x720, ... they all map onto this same layout.
    // ------------------------------------------------------------------
    private static final int GUI_W = 336, GUI_H = 180;

    /** A clickable selector. slot = index in GoldPressBlockEntity.SLOTS (0 material, 1 head, 2 arms, 3 legs). */
    private record Hotspot(int slot, int x, int y, int w, int h) {}

    private static final Hotspot[] HOTSPOTS = {
            new Hotspot(0, 76, 72, 20, 20),    // chest = material
            new Hotspot(1, 76, 30, 20, 20),    // head
            new Hotspot(2, 128, 50, 16, 16),   // right hand = arms
            new Hotspot(2, 19, 63, 16, 16),    // left hand  = arms (same part, so it shows the same icon)
            new Hotspot(3, 60, 124, 52, 20)    // legs (wide)
    };
    private static final int ICON_PAD = 2;     // empty border kept around an icon inside its slot

    // cost list: fills down a column of ROWS_PER_COL cells, then moves to the next column
    private static final int LIST_X = 177, LIST_Y = 25, CELL_W = 32, CELL_H = 17, ROWS_PER_COL = 7;
    private static final int COST_LABEL_X = 179, COST_LABEL_Y = 11;

    private static final int BTN_X = 179, BTN_Y = 155, BTN_W = 60, BTN_H = 16;   // "assemble"
    private static final int BAR_X = 179, BAR_Y = 147, BAR_W = 60, BAR_H = 5;    // progress trough in the PNG

    // stats panel (third panel of the PNG, x 249..330)
    private static final int STATS_LEFT = 256, STATS_RIGHT = 323;   // text area: left edge and right edge
    private static final int STAT_ROWS_Y = 11, STAT_ROW_H = 11;     // five rows: 11, 22, 33, 44, 55
    private static final int STAT_ICON = 9, STAT_TEXT_GAP = 4;      // icon size in GUI units, space before the value
    private static final String[] STAT_KEYS = { "health", "armor", "attack", "speed", "carry" };
    private static final Identifier[] STAT_ICONS = new Identifier[STAT_KEYS.length];
    static {
        for (int i = 0; i < STAT_KEYS.length; i++) {
            STAT_ICONS[i] = Identifier.of(GoldenScarabMod.MOD_ID, "textures/gui/gold_press/stat_" + STAT_KEYS[i] + ".png");
        }
    }
    private static final int TRAITS_TITLE_Y = 76;                   // under the divider baked into the PNG (y = 70)
    private static final int TRAIT_LINES_Y = 88, TRAIT_LINE_H = 10, MAX_TRAIT_LINES = 8;

    private static final int WHITE = 0xFFFFFFFF, GREEN = 0xFF55FF55, RED = 0xFFFF5555;

    private ButtonWidget create;

    public GoldPressScreen(GoldPressScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = GUI_W;
        this.backgroundHeight = GUI_H;
    }

    @Override
    protected void init() {
        super.init();   // computes x and y from backgroundWidth/Height
        create = addDrawableChild(ButtonWidget.builder(Text.translatable("gui.goldenscarabmod.create"),
                        b -> client.interactionManager.clickButton(handler.syncId, GoldPressScreenHandler.BUTTON_CREATE))
                .dimensions(x + BTN_X, y + BTN_Y, BTN_W, BTN_H).build());
    }

    @Override
    protected void handledScreenTick() {
        super.handledScreenTick();
        create.active = handler.canCreate();
    }

    // No title / "Inventory" label: this GUI has no player inventory.
    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {}

    // ---- input: click a selector to cycle forward, right-click or scroll to go back ----

    private Hotspot hotspotAt(double mx, double my) {
        for (Hotspot h : HOTSPOTS) {
            if (mx >= x + h.x() && mx < x + h.x() + h.w() && my >= y + h.y() && my < y + h.y() + h.h()) return h;
        }
        return null;
    }

    private void cycle(int slot, boolean next) {
        client.interactionManager.clickButton(handler.syncId, slot * 2 + (next ? 0 : 1));
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        Hotspot h = hotspotAt(mx, my);
        if (h != null && (button == 0 || button == 1)) { cycle(h.slot(), button == 0); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        Hotspot hs = hotspotAt(mx, my);
        if (hs != null && v != 0) { cycle(hs.slot(), v < 0); return true; }
        return super.mouseScrolled(mx, my, h, v);
    }

    // ---- drawing ----

    private Optional<Registry<ServantPart>> registry() {
        return Optional.ofNullable(client.world).flatMap(w -> w.getRegistryManager().getOptional(ServantRegistries.PART));
    }

    private int cellX(int i) { return x + LIST_X + (i / ROWS_PER_COL) * CELL_W; }
    private int cellY(int i) { return y + LIST_Y + (i % ROWS_PER_COL) * CELL_H; }

    private static Text traitName(ServantTrait t) {
        return Text.translatable("trait." + GoldenScarabMod.MOD_ID + "." + t.asString());
    }

    /** Draws an icon scaled to fit inside a slot, keeping its aspect ratio. */
    private void drawIcon(DrawContext context, ServantIcons.Icon icon, Hotspot h) {
        int boxW = h.w() - ICON_PAD * 2, boxH = h.h() - ICON_PAD * 2;
        float scale = Math.min((float) boxW / icon.width(), (float) boxH / icon.height());
        int dw = Math.max(1, Math.round(icon.width() * scale));
        int dh = Math.max(1, Math.round(icon.height() * scale));
        int dx = x + h.x() + (h.w() - dw) / 2;
        int dy = y + h.y() + (h.h() - dh) / 2;
        // region = texture = 1x1 means "the whole image", whatever its real size.
        context.drawTexture(icon.texture(), dx, dy, dw, dh, 0f, 0f, 1, 1, 1, 1);
    }

    /** One stat line: icon, then the value; green above the base servant and red below it. */
    private void drawStat(DrawContext context, int row, double value, double base) {
        int ty = y + STAT_ROWS_Y + row * STAT_ROW_H;
        String text = value == Math.rint(value) ? String.valueOf((long) value) : String.format("%.2f", value);
        int color = value > base + 1.0E-9 ? GREEN : value < base - 1.0E-9 ? RED : WHITE;
        // region = texture = 1x1 means "the whole image", whatever its real size.
        context.drawTexture(STAT_ICONS[row], x + STATS_LEFT, ty, STAT_ICON, STAT_ICON, 0f, 0f, 1, 1, 1, 1);
        context.drawText(textRenderer, text, x + STATS_LEFT + STAT_ICON + STAT_TEXT_GAP, ty + 1, color, true);
    }

    /** Stats and merged traits of the servant the current selection would build. */
    private void drawStats(DrawContext context, GoldPressBlockEntity station, Registry<ServantPart> reg) {
        List<ServantPart> parts = new ArrayList<>();
        for (int i = 0; i < GoldPressBlockEntity.SLOTS.length; i++) {
            Identifier id = station.getSelected(i);
            ServantPart part = id == null ? null : reg.get(id);
            if (part != null) parts.add(part);
        }
        GoldenServantEntity.Totals t = GoldenServantEntity.totals(parts);

        drawStat(context, 0, t.health(), GoldenServantEntity.BASE_HEALTH);
        drawStat(context, 1, t.armor(), 0);
        drawStat(context, 2, t.damage(), GoldenServantEntity.BASE_DAMAGE);
        drawStat(context, 3, t.speed(), GoldenServantEntity.BASE_SPEED);
        drawStat(context, 4, t.carry(), 0);

        context.drawText(textRenderer, Text.translatable("gui.goldenscarabmod.traits"),
                x + STATS_LEFT, y + TRAITS_TITLE_Y, WHITE, true);
        List<ServantTrait> traits = new ArrayList<>(t.traits());
        if (traits.isEmpty()) {
            context.drawText(textRenderer, Text.translatable("gui.goldenscarabmod.no_traits").formatted(Formatting.DARK_GRAY),
                    x + STATS_LEFT, y + TRAIT_LINES_Y, WHITE, false);
            return;
        }
        boolean overflow = traits.size() > MAX_TRAIT_LINES;
        int shown = overflow ? MAX_TRAIT_LINES - 1 : traits.size();
        for (int i = 0; i < shown; i++) {
            context.drawText(textRenderer, traitName(traits.get(i)), x + STATS_LEFT,
                    y + TRAIT_LINES_Y + i * TRAIT_LINE_H, 0xFFE8B923, true);
        }
        if (overflow) {
            context.drawText(textRenderer,
                    Text.translatable("gui.goldenscarabmod.more_traits", traits.size() - shown).formatted(Formatting.GRAY),
                    x + STATS_LEFT, y + TRAIT_LINES_Y + shown * TRAIT_LINE_H, WHITE, true);
        }
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        // Background: the WHOLE png is stretched onto the GUI rectangle, so its resolution doesn't matter.
        // Blending is needed for any transparent pixel in the png.
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        context.drawTexture(GUI_TEXTURE, x, y, backgroundWidth, backgroundHeight, 0f, 0f, 1, 1, 1, 1);
        RenderSystem.disableBlend();

        GoldPressBlockEntity station = handler.station();
        Optional<Registry<ServantPart>> reg = registry();
        if (station == null || reg.isEmpty()) return;

        // selected parts, in their slots
        for (Hotspot h : HOTSPOTS) {
            Identifier id = station.getSelected(h.slot());
            ServantPart part = id == null ? null : reg.get().get(id);
            Optional<ServantIcons.Icon> icon = part == null ? Optional.empty() : ServantIcons.of(part, id);
            if (icon.isPresent()) {
                drawIcon(context, icon.get(), h);
            } else {
                context.drawCenteredTextWithShadow(textRenderer, "?", x + h.x() + h.w() / 2, y + h.y() + h.h() / 2 - 4, 0xAAAAAA);
            }
        }

        // "cost:" label
        context.drawText(textRenderer, Text.translatable("gui.goldenscarabmod.cost"),
                x + COST_LABEL_X, y + COST_LABEL_Y, WHITE, true);

        // cost list: icon + needed amount; darkened with a red amount when the containers lack it
        List<GoldPressBlockEntity.Need> needs = station.currentNeeds();
        for (int i = 0; i < Math.min(needs.size(), GoldPressBlockEntity.MAX_ROWS); i++) {
            int cx = cellX(i), cy = cellY(i);
            GoldPressBlockEntity.Need need = needs.get(i);
            boolean enough = handler.have(i) >= need.count();
            context.drawItem(new ItemStack(need.item()), cx, cy);
            if (!enough) {
                context.getMatrices().push();
                context.getMatrices().translate(0, 0, 200);
                context.fill(cx, cy, cx + 16, cy + 16, 0xA0202020);
                context.getMatrices().pop();
            }
            context.drawText(textRenderer, String.valueOf(need.count()), cx + 19, cy + 4,
                    enough ? WHITE : RED, true);
        }

        // build progress, inside the trough baked into the png
        if (station.isCrafting() && handler.maxProgress() > 0) {
            int w = (BAR_W - 2) * handler.progress() / handler.maxProgress();
            context.fill(x + BAR_X + 1, y + BAR_Y + 1, x + BAR_X + 1 + w, y + BAR_Y + BAR_H - 1, 0xFFE8B923);
        }

        drawStats(context, station, reg.get());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);   // background, buttons, then foreground
        drawMouseoverTooltip(context, mouseX, mouseY);

        GoldPressBlockEntity station = handler.station();
        if (station == null) return;

        Hotspot h = hotspotAt(mouseX, mouseY);
        if (h != null) {
            context.fill(x + h.x(), y + h.y(), x + h.x() + h.w(), y + h.y() + h.h(), 0x40FFFFFF);   // hover highlight
            Identifier id = station.getSelected(h.slot());
            ServantPart part = id == null ? null : registry().map(r -> r.get(id)).orElse(null);

            List<Text> lines = new ArrayList<>();
            lines.add(Text.translatable("slot.goldenscarabmod." + GoldPressBlockEntity.SLOTS[h.slot()].asString())
                    .formatted(Formatting.GOLD));
            lines.add(id == null ? Text.literal("-")
                    : Text.translatable("servant_part." + id.getNamespace() + "." + id.getPath()));
            if (part != null) {
                if (part.traits().isEmpty()) {
                    lines.add(Text.translatable("gui.goldenscarabmod.no_traits").formatted(Formatting.DARK_GRAY));
                } else {
                    for (ServantTrait trait : part.traits()) {
                        MutableText line = Text.literal("- ").formatted(Formatting.DARK_GRAY);
                        lines.add(line.append(traitName(trait).copy().formatted(Formatting.GRAY)));
                    }
                }
            }
            context.drawTooltip(textRenderer, lines, mouseX, mouseY);
        }

        // stat icons have no label, so hovering one names it
        for (int i = 0; i < STAT_KEYS.length; i++) {
            int ty = y + STAT_ROWS_Y + i * STAT_ROW_H;
            if (mouseX >= x + STATS_LEFT && mouseX < x + STATS_RIGHT && mouseY >= ty && mouseY < ty + STAT_ICON) {
                context.drawTooltip(textRenderer, Text.translatable("stat." + GoldenScarabMod.MOD_ID + "." + STAT_KEYS[i]),
                        mouseX, mouseY);
            }
        }

        List<GoldPressBlockEntity.Need> needs = station.currentNeeds();
        for (int i = 0; i < Math.min(needs.size(), GoldPressBlockEntity.MAX_ROWS); i++) {
            int cx = cellX(i), cy = cellY(i);
            if (mouseX >= cx && mouseX < cx + 16 && mouseY >= cy && mouseY < cy + 16) {
                context.drawItemTooltip(textRenderer, new ItemStack(needs.get(i).item(), needs.get(i).count()), mouseX, mouseY);
            }
        }
    }
}