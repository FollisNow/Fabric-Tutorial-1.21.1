package net.follis.goldenscarabmod.block.entity.custom;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.follis.goldenscarabmod.block.custom.DecreeBlock;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.decree.DecreeType;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.screen.custom.DecreeScreenHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** The settings of one placed decree. They are edited in DecreeScreen (right-click the plate). */
public class DecreeBlockEntity extends BlockEntity implements ExtendedScreenHandlerFactory<BlockPos> {
    public static final int MIN_PRIORITY = -5, MAX_PRIORITY = 5;
    public static final int MAX_AREA_XZ = 12, MAX_AREA_Y = 8;
    public static final int FILTER_SIZE = 9;
    /** priority, area x, y, z, colour id (-1 = none), option bits, flags (1 = private, 2 = block list). */
    public static final int PROPERTY_COUNT = 7;

    private @Nullable DyeColor color;
    private int priority = 0;
    private final int[] area = { 5, 3, 5 };          // half-extents around the plate: x, y, z
    private int options;
    private boolean locked, blacklist;
    private @Nullable UUID owner;
    private long suspendedUntil;
    private final SimpleInventory filter = new SimpleInventory(FILTER_SIZE);   // ghost items: only the item type counts

    public final PropertyDelegate delegate = new PropertyDelegate() {
        @Override public int get(int i) {
            return switch (i) {
                case 0 -> priority;
                case 1, 2, 3 -> area[i - 1];
                case 4 -> color == null ? -1 : color.getId();
                case 5 -> options;
                case 6 -> (locked ? 1 : 0) | (blacklist ? 2 : 0);
                default -> 0;
            };
        }
        @Override public void set(int i, int value) {}
        @Override public int size() { return PROPERTY_COUNT; }
    };

    public DecreeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DECREE_BE, pos, state);
        this.options = type().defaultOptions();
        filter.addListener(inv -> markDirty());
    }

    public DecreeType type() { return ((DecreeBlock) getCachedState().getBlock()).type(); }
    public Direction facing() { return DecreeBlock.facingOf(getCachedState()); }
    public BlockPos supportPos() { return pos.offset(facing().getOpposite()); }
    /**
     * What a servant heads for to use the container: the container block itself, the one the plate is stuck to. The
     * pathfinder then picks whichever neighbouring cell it can really reach (the same way Breaker goes for a block),
     * and the task counts as arrived once the servant is within reach of the block (see DecreeReach).
     */
    public Vec3d targetPoint() { return Vec3d.ofCenter(supportPos()); }

    /** The container the plate is stuck to, seen from the plate's side. */
    public @Nullable Storage<ItemVariant> storage() {
        return world == null ? null : ItemStorage.SIDED.find(world, supportPos(), facing());
    }

    public Box area() { return new Box(pos).expand(area[0], area[1], area[2]); }
    public int priority() { return priority; }
    public @Nullable DyeColor color() { return color; }
    public boolean option(int i) { return (options >> i & 1) != 0; }
    public SimpleInventory filterInventory() { return filter; }

    // ---- filter: up to nine item types, as allow list or block list; an empty list lets everything through ----

    public boolean hasFilter() {
        for (int i = 0; i < FILTER_SIZE; i++) if (!filter.getStack(i).isEmpty()) return true;
        return false;
    }

    public boolean matchesItem(ItemStack stack) {
        boolean any = false, hit = false;
        for (int i = 0; i < FILTER_SIZE; i++) {
            ItemStack f = filter.getStack(i);
            if (f.isEmpty()) continue;
            any = true;
            if (f.isOf(stack.getItem())) { hit = true; break; }
        }
        if (!any) return true;
        return blacklist ? !hit : hit;
    }

    public boolean matchesBlock(Block block) { return matchesItem(new ItemStack(block.asItem())); }

    // ---- who may work here ----

    public boolean isActiveFor(GoldenServantEntity servant) {
        if (world == null || world.getTime() < suspendedUntil) return false;
        // a coloured decree serves servants of that colour and uncoloured ones; an uncoloured decree serves everyone
        return color == null || servant.getColor() == null || color == servant.getColor();
    }

    /** Tasks that cannot finish (a full chest...) switch the decree off for a while instead of looping. */
    public void suspend(World world, int ticks) { suspendedUntil = world.getTime() + ticks; }

    public void setOwner(UUID owner) { this.owner = owner; markDirty(); }

    public boolean canConfigure(PlayerEntity player) {
        return !locked || owner == null || owner.equals(player.getUuid()) || player.isCreative();
    }

    // ---- changes made from the screen (server side) ----

    public void changePriority(int delta) { priority = MathHelper.clamp(priority + delta, MIN_PRIORITY, MAX_PRIORITY); markDirty(); }
    public void changeArea(int axis, int delta) {
        area[axis] = MathHelper.clamp(area[axis] + delta, 1, axis == 1 ? MAX_AREA_Y : MAX_AREA_XZ);
        markDirty();
    }
    public void setColor(@Nullable DyeColor c) { color = c; markDirty(); }
    public void toggleOption(int i) { options ^= 1 << i; markDirty(); }
    public void toggleLock() { locked = !locked; markDirty(); }
    public void toggleBlacklist() { blacklist = !blacklist; markDirty(); }

    // ---- screen ----

    @Override public BlockPos getScreenOpeningData(ServerPlayerEntity player) { return pos; }
    @Override public Text getDisplayName() { return Text.translatable(getCachedState().getBlock().getTranslationKey()); }

    @Override
    public @Nullable ScreenHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity player) {
        return new DecreeScreenHandler(syncId, inventory, this, type(), delegate, filter);
    }

    // ---- save ----

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup);
        nbt.putInt("Priority", priority);
        nbt.putIntArray("Area", area);
        nbt.putInt("Options", options);
        nbt.putBoolean("Locked", locked);
        nbt.putBoolean("Blacklist", blacklist);
        if (color != null) nbt.putInt("Color", color.getId());
        if (owner != null) nbt.putUuid("Owner", owner);
        NbtList list = new NbtList();
        for (int i = 0; i < FILTER_SIZE; i++) {
            ItemStack s = filter.getStack(i);
            if (s.isEmpty()) continue;
            NbtCompound c = (NbtCompound) s.encode(lookup);
            c.putByte("Slot", (byte) i);
            list.add(c);
        }
        nbt.put("Filter", list);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        priority = nbt.contains("Priority") ? nbt.getInt("Priority") : 0;
        int[] a = nbt.getIntArray("Area");
        if (a.length == 3) System.arraycopy(a, 0, area, 0, 3);
        if (nbt.contains("Options")) options = nbt.getInt("Options");
        locked = nbt.getBoolean("Locked");
        blacklist = nbt.getBoolean("Blacklist");
        color = nbt.contains("Color") ? DyeColor.byId(nbt.getInt("Color")) : null;
        owner = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
        filter.clear();
        for (NbtElement e : nbt.getList("Filter", NbtElement.COMPOUND_TYPE)) {
            NbtCompound c = (NbtCompound) e;
            int slot = c.getByte("Slot");
            if (slot >= 0 && slot < FILTER_SIZE) ItemStack.fromNbt(lookup, c).ifPresent(s -> filter.setStack(slot, s));
        }
    }
}