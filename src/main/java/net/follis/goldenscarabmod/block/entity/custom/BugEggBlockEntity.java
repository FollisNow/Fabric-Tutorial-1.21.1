package net.follis.goldenscarabmod.block.entity.custom;

import net.follis.goldenscarabmod.block.custom.BugEggBlock;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class BugEggBlockEntity extends BlockEntity {
    public static final int MAX_EGGS = 6;
    /** Time before an egg hatches, in ticks (random between the two). */
    public static final int HATCH_MIN_TICKS = 6000;
    public static final int HATCH_MAX_TICKS = 12000;
    /** Hatchlings that can be babies (PassiveEntity) are spawned as babies. */
    public static final boolean HATCH_AS_BABY = true;

    /** xs, s, m, l, xl */
    private static final int[] WIDTHS = {3, 3, 4, 4, 4};
    private static final int[] HEIGHTS = {3, 4, 5, 6, 7};

    /** x, z, size: position and shape in the "floor" frame. hatchAt: nest age (ticks) at which it hatches. */
    public record Egg(int size, int x, int z, Identifier type, int hatchAt) {}

    private final List<Egg> eggs = new ArrayList<>();
    private int age;
    @Nullable
    private VoxelShape shape;

    public BugEggBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BUG_EGG_BE, pos, state);
    }

    public List<Egg> getEggs() {
        return this.eggs;
    }

    public boolean isFull() {
        return this.eggs.size() >= MAX_EGGS;
    }

    private Direction facing() {
        return this.getCachedState().get(BugEggBlock.FACING);
    }

    // =====================================================================
    // Geometry (eggs are modelled standing on a floor, then rotated to the support side)
    // =====================================================================

    /** Rotates a point (in pixels, 0..16) from the floor frame to the frame of a nest attached on {@code facing}. */
    public static double[] transform(Direction facing, double x, double y, double z) {
        x -= 8;
        y -= 8;
        z -= 8;
        double nx, ny, nz;
        switch (facing) {
            case UP -> { nx = x; ny = -y; nz = -z; }
            case NORTH -> { nx = x; ny = -z; nz = y; }
            case SOUTH -> { nx = x; ny = z; nz = -y; }
            case WEST -> { nx = y; ny = -x; nz = z; }
            case EAST -> { nx = -y; ny = x; nz = z; }
            default -> { nx = x; ny = y; nz = z; }
        }
        return new double[]{nx + 8, ny + 8, nz + 8};
    }

    /** minX, minY, minZ, maxX, maxY, maxZ in pixels, in block space. */
    private double[] box(Egg egg) {
        int w = WIDTHS[egg.size()];
        double[] a = transform(this.facing(), egg.x(), 0, egg.z());
        double[] b = transform(this.facing(), egg.x() + w, HEIGHTS[egg.size()], egg.z() + w);
        return new double[]{Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]),
                Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])};
    }

    public static VoxelShape rotatedBox(Direction facing, double x1, double y1, double z1,
                                        double x2, double y2, double z2) {
        double[] a = transform(facing, x1, y1, z1);
        double[] b = transform(facing, x2, y2, z2);
        return Block.createCuboidShape(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]),
                Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2]));
    }

    /** Outline and collision shape: the union of all eggs (cached, it is asked for a lot). */
    public VoxelShape getShape() {
        if (this.shape == null) {
            VoxelShape result = VoxelShapes.empty();
            for (Egg egg : this.eggs) {
                double[] b = this.box(egg);
                result = VoxelShapes.union(result, Block.createCuboidShape(b[0], b[1], b[2], b[3], b[4], b[5]));
            }
            this.shape = result;
        }
        return this.shape;
    }

    /** The egg closest to a point given in pixels inside the block (0..16). */
    @Nullable
    public Egg getEggNear(Vec3d pixelPoint) {
        Egg best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Egg egg : this.eggs) {
            double[] b = this.box(egg);
            double dx = Math.max(Math.max(b[0] - pixelPoint.x, 0), pixelPoint.x - b[3]);
            double dy = Math.max(Math.max(b[1] - pixelPoint.y, 0), pixelPoint.y - b[4]);
            double dz = Math.max(Math.max(b[2] - pixelPoint.z, 0), pixelPoint.z - b[5]);
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = egg;
            }
        }
        return best;
    }

    // =====================================================================
    // Adding / removing / hatching (server side)
    // =====================================================================

    /** Picks a random size and a free spot (1 pixel apart from the others). */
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

            int hatchAt = this.age + HATCH_MIN_TICKS + random.nextInt(HATCH_MAX_TICKS - HATCH_MIN_TICKS + 1);
            this.eggs.add(new Egg(size, x, z, Registries.ENTITY_TYPE.getId(type), hatchAt));
            this.changed();
            return true;
        }
        return false;
    }

    private void changed() {
        this.shape = null;
        this.markDirty();
        if (this.world != null) {
            this.world.updateListeners(this.pos, this.getCachedState(), this.getCachedState(), Block.NOTIFY_LISTENERS);
        }
    }

    /** Removes one egg; the whole block disappears with the last one (nothing is dropped). */
    private void removeEgg(Egg egg) {
        this.eggs.remove(egg);
        this.changed();
        if (this.eggs.isEmpty() && this.world != null) {
            this.world.breakBlock(this.pos, false);
        }
    }

    /** Called when an entity tramples the nest: the egg closest to it breaks. */
    public void trampleEgg(Vec3d entityPos) {
        if (!(this.world instanceof ServerWorld world)) return;
        Vec3d local = entityPos.subtract(this.pos.getX(), this.pos.getY(), this.pos.getZ()).multiply(16);
        Egg egg = this.getEggNear(local);
        if (egg == null) return;
        world.playSound(null, this.pos, SoundEvents.ENTITY_TURTLE_EGG_BREAK, SoundCategory.BLOCKS,
                0.7F, 0.9F + world.random.nextFloat() * 0.2F);
        world.syncWorldEvent(2001, this.pos, Block.getRawIdFromState(this.getCachedState()));
        this.removeEgg(egg);
    }

    private void hatch(ServerWorld world, Egg egg) {
        EntityType<?> type = Registries.ENTITY_TYPE.get(egg.type());
        double[] b = this.box(egg);
        double x = this.pos.getX() + (b[0] + b[3]) / 32.0;
        double y = this.pos.getY() + (b[1] + b[4]) / 32.0;
        double z = this.pos.getZ() + (b[2] + b[5]) / 32.0;
        BlockState state = this.getCachedState();

        world.playSound(null, this.pos, SoundEvents.ENTITY_TURTLE_EGG_HATCH, SoundCategory.BLOCKS,
                0.7F, 0.9F + world.random.nextFloat() * 0.2F);
        world.syncWorldEvent(2001, this.pos, Block.getRawIdFromState(state));
        this.removeEgg(egg); // first, so the baby does not spawn inside the egg

        Entity entity = type.create(world);
        if (entity == null) return;
        entity.refreshPositionAndAngles(x, y, z, world.random.nextFloat() * 360.0F, 0.0F);
        if (entity instanceof MobEntity mob) {
            mob.initialize(world, world.getLocalDifficulty(BlockPos.ofFloored(x, y, z)), SpawnReason.TRIGGERED, null);
        }
        if (HATCH_AS_BABY && entity instanceof PassiveEntity passive) passive.setBreedingAge(-24000);
        world.spawnEntity(entity);
    }

    public static void serverTick(World world, BlockPos pos, BlockState state, BugEggBlockEntity nest) {
        nest.age++;
        if (nest.age % 20 != 0 || nest.eggs.isEmpty() || !(world instanceof ServerWorld serverWorld)) return;
        nest.markDirty();
        for (Egg egg : new ArrayList<>(nest.eggs)) {
            if (nest.age >= egg.hatchAt()) nest.hatch(serverWorld, egg);
        }
    }

    // =====================================================================
    // NBT / sync
    // =====================================================================

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putInt("Age", this.age);
        NbtList list = new NbtList();
        for (Egg egg : this.eggs) {
            NbtCompound tag = new NbtCompound();
            tag.putInt("Size", egg.size());
            tag.putInt("X", egg.x());
            tag.putInt("Z", egg.z());
            tag.putString("Type", egg.type().toString());
            tag.putInt("HatchAt", egg.hatchAt());
            list.add(tag);
        }
        nbt.put("Eggs", list);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        this.age = nbt.getInt("Age");
        this.eggs.clear();
        this.shape = null;
        NbtList list = nbt.getList("Eggs", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size() && i < MAX_EGGS; i++) {
            NbtCompound tag = list.getCompound(i);
            Identifier type = Identifier.tryParse(tag.getString("Type"));
            if (type == null) continue;
            int hatchAt = tag.contains("HatchAt") ? tag.getInt("HatchAt") : this.age + HATCH_MIN_TICKS;
            this.eggs.add(new Egg(MathHelper.clamp(tag.getInt("Size"), 0, WIDTHS.length - 1),
                    tag.getInt("X"), tag.getInt("Z"), type, hatchAt));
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
