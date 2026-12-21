package net.follis.goldenscarabmod.screen.custom;

import net.follis.goldenscarabmod.block.custom.DecreeBlock;
import net.follis.goldenscarabmod.block.entity.custom.DecreeBlockEntity;
import net.follis.goldenscarabmod.decree.DecreeType;
import net.follis.goldenscarabmod.screen.ModScreenHandlers;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/**
 * Server and client side of the decree screen. Every setting change is a button click handled in onButtonClick;
 * the nine filter slots are "ghost" slots: clicking one with an item copies the item type into it (nothing is taken
 * from the player), clicking with an empty cursor clears it.
 */
public class DecreeScreenHandler extends ScreenHandler {
    // button ids
    public static final int PRIORITY = 0;      // 0 = down, 1 = up
    public static final int AREA = 2;          // 2..7: axis * 2 + (0 = smaller, 1 = bigger)
    public static final int COLOR = 8;         // 8..23 = dye 0..15, 24 = any colour
    public static final int LOCK = 25;
    public static final int LIST_MODE = 26;
    public static final int OPTION = 30;       // 30 + option index

    private final @Nullable DecreeBlockEntity decree;
    private final DecreeType type;
    private final PropertyDelegate props;

    // client side: the delegate and the filter slots are filled in by the server's updates
    public DecreeScreenHandler(int syncId, PlayerInventory inventory, BlockPos pos) {
        this(syncId, inventory, inventory.player.getWorld().getBlockEntity(pos),
                ((DecreeBlock) inventory.player.getWorld().getBlockState(pos).getBlock()).type(),
                new ArrayPropertyDelegate(DecreeBlockEntity.PROPERTY_COUNT),
                new SimpleInventory(DecreeBlockEntity.FILTER_SIZE));
    }

    public DecreeScreenHandler(int syncId, PlayerInventory inventory, @Nullable BlockEntity blockEntity,
                               DecreeType type, PropertyDelegate props, Inventory filter) {
        super(ModScreenHandlers.DECREE_SCREEN_HANDLER, syncId);
        this.decree = blockEntity instanceof DecreeBlockEntity d ? d : null;
        this.type = type;
        this.props = props;
        addProperties(props);

        for (int i = 0; i < DecreeBlockEntity.FILTER_SIZE; i++) {       // slots 0..8
            addSlot(new GhostSlot(filter, i, 178 + (i % 3) * 18, 54 + (i / 3) * 18));   // above inventory columns 6..8
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 70 + col * 18, 158 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 70 + col * 18, 216));
    }

    public DecreeType type() { return type; }
    public int priority() { return props.get(0); }
    public int area(int axis) { return props.get(1 + axis); }
    public int colorId() { return props.get(4); }      // -1 = any
    public boolean option(int i) { return (props.get(5) >> i & 1) != 0; }
    public boolean locked() { return (props.get(6) & 1) != 0; }
    public boolean blacklist() { return (props.get(6) & 2) != 0; }

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {
        if (decree == null || !decree.canConfigure(player)) return false;
        if (id == PRIORITY || id == PRIORITY + 1) decree.changePriority(id == PRIORITY ? -1 : 1);
        else if (id >= AREA && id < AREA + 6) decree.changeArea((id - AREA) / 2, (id - AREA) % 2 == 0 ? -1 : 1);
        else if (id >= COLOR && id <= COLOR + 16) decree.setColor(id == COLOR + 16 ? null : DyeColor.byId(id - COLOR));
        else if (id == LOCK) decree.toggleLock();
        else if (id == LIST_MODE) decree.toggleBlacklist();
        else if (id >= OPTION && id < OPTION + type.options().size()) decree.toggleOption(id - OPTION);
        else return false;
        return true;
    }

    @Override
    public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity player) {
        if (slotIndex >= 0 && slotIndex < DecreeBlockEntity.FILTER_SIZE) {
            if (actionType == SlotActionType.PICKUP && (decree == null || decree.canConfigure(player))) {
                ItemStack cursor = getCursorStack();
                Slot slot = slots.get(slotIndex);
                slot.setStack(cursor.isEmpty() ? ItemStack.EMPTY : cursor.copyWithCount(1));
                slot.markDirty();
            }
            return;
        }
        super.onSlotClick(slotIndex, button, actionType, player);
    }

    @Override public ItemStack quickMove(PlayerEntity player, int slot) { return ItemStack.EMPTY; }

    @Override
    public boolean canUse(PlayerEntity player) {
        return decree != null && !decree.isRemoved()
                && player.squaredDistanceTo(Vec3d.ofCenter(decree.getPos())) <= 64.0;
    }

    private static final class GhostSlot extends Slot {
        GhostSlot(Inventory inventory, int index, int x, int y) { super(inventory, index, x, y); }
        @Override public boolean canInsert(ItemStack stack) { return false; }
        @Override public boolean canTakeItems(PlayerEntity player) { return false; }
    }
}