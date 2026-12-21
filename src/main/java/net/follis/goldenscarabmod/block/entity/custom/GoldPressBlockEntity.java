package net.follis.goldenscarabmod.block.entity.custom;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.follis.goldenscarabmod.block.custom.GoldPressBlock;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.*;
import net.follis.goldenscarabmod.screen.custom.GoldPressScreenHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class GoldPressBlockEntity extends BlockEntity implements ExtendedScreenHandlerFactory<BlockPos> {
    public static final ServantSlot[] SLOTS = { ServantSlot.MATERIAL, ServantSlot.HEAD, ServantSlot.ARMS, ServantSlot.LEGS };
    public static final int CRAFT_TICKS = 100;
    public static final int MAX_ROWS = 12;                   // distinct items one build may need
    public static final int PROPERTY_COUNT = 2 + MAX_ROWS;   // [progress, max, have x MAX_ROWS]

    public record Need(Item item, int count) {}

    private final Identifier[] selected = new Identifier[SLOTS.length];   // null = first available part
    private final Identifier[] crafting = new Identifier[SLOTS.length];
    private long craftStart = -1;
    private final int[] have = new int[MAX_ROWS];
    private boolean haveDirty = true;

    public final PropertyDelegate delegate = new PropertyDelegate() {
        @Override public int get(int i) {
            if (i == 0) return progress();
            if (i == 1) return CRAFT_TICKS;
            return i - 2 < MAX_ROWS ? have[i - 2] : 0;
        }
        @Override public void set(int i, int value) {}
        @Override public int size() { return PROPERTY_COUNT; }
    };

    public GoldPressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GOLD_PRESS_BE, pos, state);
    }

    // ---- parts and costs (client and server) ----

    private Optional<Registry<ServantPart>> registry() {
        return world == null ? Optional.empty() : world.getRegistryManager().getOptional(ServantRegistries.PART);
    }

    public static List<Identifier> partsOf(Registry<ServantPart> reg, ServantSlot slot) {
        return reg.getIds().stream().filter(id -> reg.get(id).slot() == slot)
                .sorted(Comparator.comparing(Identifier::toString)).toList();
    }

    public @Nullable Identifier getSelected(int slotIndex) {
        Optional<Registry<ServantPart>> reg = registry();
        if (reg.isEmpty()) return null;
        List<Identifier> list = partsOf(reg.get(), SLOTS[slotIndex]);
        if (selected[slotIndex] != null && list.contains(selected[slotIndex])) return selected[slotIndex];
        return list.isEmpty() ? null : list.get(0);
    }

    private Identifier[] currentSelection() {
        Identifier[] a = new Identifier[SLOTS.length];
        for (int i = 0; i < a.length; i++) a[i] = getSelected(i);
        return a;
    }

    /** The summed recipe of the given parts: repeated items are merged into one line. */
    public static List<Need> needs(Registry<ServantPart> reg, Identifier[] parts) {
        Map<Item, Integer> sum = new HashMap<>();
        for (Identifier id : parts) {
            ServantPart p = id == null ? null : reg.get(id);
            if (p != null) p.recipe().forEach(c -> sum.merge(c.item(), c.count(), Integer::sum));
        }
        return sum.entrySet().stream()
                .sorted(Comparator.comparing(e -> Registries.ITEM.getId(e.getKey()).toString()))
                .map(e -> new Need(e.getKey(), e.getValue())).toList();
    }

    public List<Need> currentNeeds() {
        return registry().map(reg -> needs(reg, currentSelection())).orElse(List.of());
    }

    public boolean isCrafting() { return craftStart >= 0; }
    public long craftStart() { return craftStart; }
    public Identifier[] craftingParts() { return crafting; }

    public int progress() {
        return craftStart < 0 || world == null ? 0 : (int) MathHelper.clamp(world.getTime() - craftStart, 0, CRAFT_TICKS);
    }

    // ---- server actions ----

    public void cycle(int slotIndex, int dir) {
        if (isCrafting()) return;
        registry().ifPresent(reg -> {
            List<Identifier> list = partsOf(reg, SLOTS[slotIndex]);
            if (list.isEmpty()) return;
            int i = Math.max(0, list.indexOf(getSelected(slotIndex)));
            selected[slotIndex] = list.get(Math.floorMod(i + dir, list.size()));
            haveDirty = true;
            markDirty();
        });
    }

    /** The containers on the block's left and right. */
    private List<Storage<ItemVariant>> neighbours() {
        List<Storage<ItemVariant>> out = new ArrayList<>(2);
        Direction facing = getCachedState().get(GoldPressBlock.FACING);
        for (Direction side : new Direction[] { facing.rotateYClockwise(), facing.rotateYCounterclockwise() }) {
            Storage<ItemVariant> s = ItemStorage.SIDED.find(world, pos.offset(side), side.getOpposite());
            if (s != null) out.add(s);
        }
        return out;
    }

    private static long countOf(List<Storage<ItemVariant>> stores, Item item) {
        long total = 0;
        for (Storage<ItemVariant> s : stores)
            for (StorageView<ItemVariant> v : s)
                if (!v.isResourceBlank() && v.getResource().isOf(item)) total += v.getAmount();
        return total;
    }

    /** Extracts up to {@code amount} of an item from the containers; returns how much is still missing. */
    private static long extractFrom(List<Storage<ItemVariant>> stores, Item item, long amount, Transaction tx) {
        long left = amount;
        for (Storage<ItemVariant> s : stores) {
            List<ItemVariant> variants = new ArrayList<>();
            for (StorageView<ItemVariant> v : s)
                if (!v.isResourceBlank() && v.getResource().isOf(item)) variants.add(v.getResource());
            for (ItemVariant variant : variants) {
                if (left <= 0) return 0;
                left -= s.extract(variant, left, tx);
            }
        }
        return Math.max(left, 0);
    }

    private void refreshHave() {
        haveDirty = false;
        List<Need> needs = currentNeeds();
        List<Storage<ItemVariant>> stores = neighbours();
        for (int i = 0; i < MAX_ROWS; i++) {
            have[i] = i < needs.size() ? (int) Math.min(countOf(stores, needs.get(i).item()), needs.get(i).count()) : 0;
        }
    }

    public void startCraft(boolean free) {
        if (!(world instanceof ServerWorld sw) || isCrafting()) return;
        Identifier[] sel = currentSelection();
        for (Identifier id : sel) if (id == null) return;

        if (!free) {
            List<Need> needs = currentNeeds();
            if (needs.size() > MAX_ROWS) return;

            // All or nothing: leaving the transaction without commit() puts everything back.
            List<Storage<ItemVariant>> stores = neighbours();
            try (Transaction tx = Transaction.openOuter()) {
                for (Need need : needs) {
                    if (extractFrom(stores, need.item(), need.count(), tx) > 0) return;
                }
                tx.commit();
            }
        }

        System.arraycopy(sel, 0, crafting, 0, sel.length);
        craftStart = sw.getTime();
        haveDirty = true;
        markDirty();
        sw.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 1.0F, 0.8F);
    }

    public void tick() {
        if (!(world instanceof ServerWorld sw)) return;
        if (craftStart >= 0 && sw.getTime() >= craftStart + CRAFT_TICKS) finishCraft(sw);
        if (haveDirty || sw.getTime() % 10 == 0) refreshHave();
    }

    private void finishCraft(ServerWorld sw) {
        GoldenServantEntity servant = ModEntities.GOLDEN_SERVANT.create(sw);
        if (servant != null) {
            for (int i = 0; i < SLOTS.length; i++) if (crafting[i] != null) servant.setPart(SLOTS[i], crafting[i]);
            servant.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    sw.random.nextFloat() * 360.0F, 0.0F);
            sw.spawnEntity(servant);
            sw.playSound(null, pos, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1.0F, 1.2F);
        }
        craftStart = -1;
        Arrays.fill(crafting, null);
        markDirty();
    }

    // ---- save and sync ----

    @Override
    public void markDirty() {
        super.markDirty();
        if (world != null && !world.isClient) {
            world.updateListeners(pos, getCachedState(), getCachedState(), Block.NOTIFY_LISTENERS);
        }
    }

    private static void writeIds(NbtCompound nbt, String key, Identifier[] ids) {
        NbtCompound c = new NbtCompound();
        for (int i = 0; i < SLOTS.length; i++) if (ids[i] != null) c.putString(SLOTS[i].asString(), ids[i].toString());
        nbt.put(key, c);
    }

    private static void readIds(NbtCompound nbt, String key, Identifier[] ids) {
        Arrays.fill(ids, null);
        NbtCompound c = nbt.getCompound(key);
        for (int i = 0; i < SLOTS.length; i++) {
            if (c.contains(SLOTS[i].asString(), NbtElement.STRING_TYPE)) ids[i] = Identifier.tryParse(c.getString(SLOTS[i].asString()));
        }
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup);
        writeIds(nbt, "Selected", selected);
        if (craftStart >= 0) {
            nbt.putLong("CraftStart", craftStart);
            writeIds(nbt, "Crafting", crafting);
        }
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        readIds(nbt, "Selected", selected);
        craftStart = nbt.contains("CraftStart") ? nbt.getLong("CraftStart") : -1;
        readIds(nbt, "Crafting", crafting);
        haveDirty = true;
    }

    @Override public @Nullable Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }
    @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup lookup) { return createNbt(lookup); }

    // ---- GUI ----

    @Override public BlockPos getScreenOpeningData(ServerPlayerEntity player) { return pos; }
    @Override public Text getDisplayName() { return Text.translatable("container.goldenscarabmod.gold_press"); }

    @Override
    public @Nullable ScreenHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity player) {
        return new GoldPressScreenHandler(syncId, inventory, this, delegate);
    }
}