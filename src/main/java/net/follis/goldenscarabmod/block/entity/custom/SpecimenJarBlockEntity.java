package net.follis.goldenscarabmod.block.entity.custom;

import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.component.ModDataComponentTypes;
import net.follis.goldenscarabmod.item.custom.AbstractEntityJarItem.BugData;
import net.follis.goldenscarabmod.item.custom.SpecimenJarItem;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.ComponentMap;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

public class SpecimenJarBlockEntity extends BlockEntity {
    @Nullable
    private BugData bug;
    /** Client-side copy used only for rendering. */
    @Nullable
    private Entity renderEntity;

    public SpecimenJarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPECIMEN_JAR_BE, pos, state);
    }

    @Nullable
    public BugData getBug() {
        return this.bug;
    }

    @Nullable
    public Entity getRenderEntity() {
        if (this.renderEntity == null && this.bug != null && this.world != null) {
            this.renderEntity = this.bug.loadEntity(this.world);
        }
        return this.renderEntity;
    }

    public void releaseBug() {
        if (this.bug == null || !(this.world instanceof ServerWorld serverWorld)) return;
        BlockPos above = this.pos.up();
        BlockPos target = serverWorld.getBlockState(above).getCollisionShape(serverWorld, above).isEmpty()
                ? above : this.pos;
        // keep the bug if it could not be spawned
        if (!SpecimenJarItem.spawnBug(serverWorld, this.bug, target)) return;
        this.bug = null;
        this.markDirty();
        serverWorld.updateListeners(this.pos, this.getCachedState(), this.getCachedState(), 3);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        // always written: an empty update packet is ignored by the client
        nbt.putBoolean("HasBug", this.bug != null);
        if (this.bug != null) nbt.put("Bug", this.bug.getNbt());
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        this.bug = nbt.getBoolean("HasBug") ? new BugData(NbtComponent.of(nbt.getCompound("Bug"))) : null;
        this.renderEntity = null;
    }

    // item -> block
    @Override
    protected void readComponents(ComponentsAccess components) {
        super.readComponents(components);
        this.bug = components.get(ModDataComponentTypes.CAPTURED_BUG);
        components.get(ModDataComponentTypes.COCOON); // consumed: rebuilt from the bug
        this.renderEntity = null;
    }

    // block -> item
    @Override
    protected void addComponents(ComponentMap.Builder builder) {
        super.addComponents(builder);
        if (this.bug == null) return;
        builder.add(ModDataComponentTypes.CAPTURED_BUG, this.bug);
        if (this.world != null) {
            ItemStack temp = new ItemStack(this.getCachedState().getBlock());
            SpecimenJarItem.addCocoon(temp, this.bug.loadEntity(this.world));
            builder.add(ModDataComponentTypes.COCOON, temp.get(ModDataComponentTypes.COCOON));
        }
    }

    @Override
    public void removeFromCopiedStackNbt(NbtCompound nbt) {
        nbt.remove("HasBug");
        nbt.remove("Bug");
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
