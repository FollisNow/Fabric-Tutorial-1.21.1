package net.follis.goldenscarabmod.screen.custom;

import net.follis.goldenscarabmod.block.entity.custom.GoldPressBlockEntity;
import net.follis.goldenscarabmod.screen.ModScreenHandlers;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class GoldPressScreenHandler extends ScreenHandler {
    /** Buttons 0..7 cycle a selector: slot * 2 + (0 = next, 1 = previous). */
    public static final int BUTTON_CREATE = 8;

    private final @Nullable GoldPressBlockEntity station;
    private final PropertyDelegate props;
    private final PlayerEntity player;

    // client side: the delegate is filled in by the server's property updates
    public GoldPressScreenHandler(int syncId, PlayerInventory inventory, BlockPos pos) {
        this(syncId, inventory, inventory.player.getWorld().getBlockEntity(pos),
                new ArrayPropertyDelegate(GoldPressBlockEntity.PROPERTY_COUNT));
    }

    public GoldPressScreenHandler(int syncId, PlayerInventory inventory, BlockEntity blockEntity, PropertyDelegate props) {
        super(ModScreenHandlers.GOLD_PRESS_SCREEN_HANDLER, syncId);
        this.player = inventory.player;   // new line
        this.station = blockEntity instanceof GoldPressBlockEntity s ? s : null;
        this.props = props;
        addProperties(props);
    }

    /** Selection complete and not already building; outside creative, every item must also be in the containers. */
    public boolean canCreate() {
        if (station == null || station.isCrafting()) return false;
        for (int i = 0; i < GoldPressBlockEntity.SLOTS.length; i++) if (station.getSelected(i) == null) return false;
        if (player.isCreative()) return true;
        List<GoldPressBlockEntity.Need> needs = station.currentNeeds();
        if (needs.size() > GoldPressBlockEntity.MAX_ROWS) return false;
        for (int i = 0; i < needs.size(); i++) if (have(i) < needs.get(i).count()) return false;
        return true;
    }

    public @Nullable GoldPressBlockEntity station() { return station; }
    public int progress() { return props.get(0); }
    public int maxProgress() { return props.get(1); }
    public int have(int row) { return props.get(2 + row); }

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {
        if (station == null) return false;
        if (id == BUTTON_CREATE) { station.startCraft(player.isCreative()); return true; }
        if (id >= 0 && id < GoldPressBlockEntity.SLOTS.length * 2) {
            station.cycle(id / 2, id % 2 == 0 ? 1 : -1);
            return true;
        }
        return false;
    }

    @Override public ItemStack quickMove(PlayerEntity player, int slot) { return ItemStack.EMPTY; }

    @Override
    public boolean canUse(PlayerEntity player) {
        return station != null && !station.isRemoved()
                && player.squaredDistanceTo(Vec3d.ofCenter(station.getPos())) <= 64.0;
    }
}