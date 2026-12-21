package net.follis.goldenscarabmod.block.entity.custom;

import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.ArrayList;
import java.util.List;

public class BugEggBlockEntity extends BlockEntity {
    public static final int MAX_EGGS = 6;
    /** xs, s, m, l, xl */
    private static final int[] WIDTHS = {3, 3, 4, 4, 4};
    private static final int[] HEIGHTS = {3, 4, 5, 6, 7};

    public record Egg(int size, int x, int z, Identifier type) {}

    private final List<Egg> eggs = new ArrayList<>();

    public BugEggBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BUG_EGG_BE, pos, state);
    }

    public List<Egg> getEggs() {
        return this.eggs;
    }

    public boolean isFull() {
        return this.eggs.size() >= MAX_EGGS;
    }

    /** Server side only. Picks a random size and a free spot (1 pixel apart from the others). */
    public boolean addEgg(EntityType<?> type, Random random) {
        if (this.isFull() || this.world == null) return false;
        for (int attempt = 0; attempt < 200; attempt++) {
            // if the nest is crowded, fall back to the smallest egg
            int size = attempt < 150 ? random.nextInt(WIDTHS.length) : 0;
            int w = WIDTHS[size];
            int x = 1 + random.nextInt(15 - w);
            int z = 1 + random.nextInt(15 - w);
            boolean overlaps = this.eggs.stream().anyMatch(e ->
                    x <= e.x() + WIDTHS[e.size()] && e.x() <= x + w
                            && z <= e.z() + WIDTHS[e.size()] && e.z() <= z + w);
            if (overlaps) continue;

            this.eggs.add(new Egg(size, x, z, Registries.ENTITY_TYPE.getId(type)));
            this.markDirty();
            this.world.updateListeners(this.pos, this.getCachedState(), this.getCachedState(), Block.NOTIFY_LISTENERS);
            return true;
        }
        return false;
    }

    public VoxelShape getShape() {
        VoxelShape shape = VoxelShapes.empty();
        for (Egg e : this.eggs) {
            int w = WIDTHS[e.size()];
            shape = VoxelShapes.union(shape,
                    Block.createCuboidShape(e.x(), 0, e.z(), e.x() + w, HEIGHTS[e.size()], e.z() + w));
        }
        return shape;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        NbtList list = new NbtList();
        for (Egg egg : this.eggs) {
            NbtCompound tag = new NbtCompound();
            tag.putInt("Size", egg.size());
            tag.putInt("X", egg.x());
            tag.putInt("Z", egg.z());
            tag.putString("Type", egg.type().toString());
            list.add(tag);
        }
        nbt.put("Eggs", list);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        this.eggs.clear();
        NbtList list = nbt.getList("Eggs", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size() && i < MAX_EGGS; i++) {
            NbtCompound tag = list.getCompound(i);
            Identifier type = Identifier.tryParse(tag.getString("Type"));
            if (type == null) continue;
            this.eggs.add(new Egg(MathHelper.clamp(tag.getInt("Size"), 0, WIDTHS.length - 1),
                    tag.getInt("X"), tag.getInt("Z"), type));
        }
    }

    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return this.createNbt(registries);
    }
}
