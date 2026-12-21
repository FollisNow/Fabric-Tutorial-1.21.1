package net.follis.goldenscarabmod.decree;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.follis.goldenscarabmod.block.entity.custom.DecreeBlockEntity;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.DoubleInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The static helpers behind King's Decrees, one nested class each:
 *  - DecreeReach: how close a servant must be to act on something;
 *  - DecreeStorage: small helpers over Fabric's item transfer API;
 *  - ContainerAnimation: opens and closes chest, barrel and shulker box lids like a player would;
 *  - DecreeIndex: which decrees are loaded in a world, plus the claims that keep two servants off the same target.
 */
public final class DecreeUtil {

    /** How close a servant must be to act on something: at most REACH blocks between its body and the target's box. */
    public static final class DecreeReach {
        public static final double REACH = 1.0;

        public static boolean within(LivingEntity entity, Box target) {
            Box a = entity.getBoundingBox();
            double dx = Math.max(0.0, Math.max(a.minX - target.maxX, target.minX - a.maxX));
            double dy = Math.max(0.0, Math.max(a.minY - target.maxY, target.minY - a.maxY));
            double dz = Math.max(0.0, Math.max(a.minZ - target.maxZ, target.minZ - a.maxZ));
            return dx * dx + dy * dy + dz * dz <= REACH * REACH;
        }

        private DecreeReach() {}
    }

    /** Small helpers over Fabric's item transfer API. */
    public static final class DecreeStorage {
        /** Would at least part of the stack fit? Nothing is changed. */
        public static boolean canInsert(Storage<ItemVariant> storage, ItemStack stack) {
            try (Transaction tx = Transaction.openOuter()) {
                return storage.insert(ItemVariant.of(stack), stack.getCount(), tx) > 0;   // no commit: rolled back
            }
        }

        /** Inserts as much of the stack as fits and shrinks the stack by that much. Returns how many went in. */
        public static int insert(Storage<ItemVariant> storage, ItemStack stack) {
            try (Transaction tx = Transaction.openOuter()) {
                long inserted = storage.insert(ItemVariant.of(stack), stack.getCount(), tx);
                if (inserted > 0) {
                    tx.commit();
                    stack.decrement((int) inserted);
                }
                return (int) inserted;
            }
        }

        private DecreeStorage() {}
    }

    /**
     * Opens and closes a container's lid the way a player would: chests (single and double, trapped too), barrels and
     * shulker boxes. Other containers (hoppers, furnaces...) have no animation and are left alone. Server side only.
     */
    public static final class ContainerAnimation {
        public static void open(World world, BlockPos pos) { set(world, pos, true); }

        /** Does nothing while a player still has this container open, so it never shuts on someone's screen. */
        public static void close(World world, BlockPos pos) {
            if (!watchedByPlayer(world, pos)) set(world, pos, false);
        }

        private static void set(World world, BlockPos pos, boolean open) {
            if (world.isClient) return;
            BlockState state = world.getBlockState(pos);
            Block block = state.getBlock();

            if (block instanceof BarrelBlock) {
                if (state.get(BarrelBlock.OPEN) != open) {
                    world.setBlockState(pos, state.with(BarrelBlock.OPEN, open), Block.NOTIFY_ALL);
                    sound(world, pos, open ? SoundEvents.BLOCK_BARREL_OPEN : SoundEvents.BLOCK_BARREL_CLOSE);
                }
            } else if (block instanceof ChestBlock) {
                lid(world, pos, state, open);
                if (state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {   // a double chest: both halves move
                    BlockPos other = pos.offset(ChestBlock.getFacing(state));
                    BlockState otherState = world.getBlockState(other);
                    if (otherState.isOf(block)) lid(world, other, otherState, open);
                }
                sound(world, pos, open ? SoundEvents.BLOCK_CHEST_OPEN : SoundEvents.BLOCK_CHEST_CLOSE);
            } else if (block instanceof ShulkerBoxBlock) {
                lid(world, pos, state, open);
                sound(world, pos, open ? SoundEvents.BLOCK_SHULKER_BOX_OPEN : SoundEvents.BLOCK_SHULKER_BOX_CLOSE);
            }
        }

        /** Block event 1 is "viewer count": any value above 0 holds the lid open, 0 lets it close. */
        private static void lid(World world, BlockPos pos, BlockState state, boolean open) {
            world.addSyncedBlockEvent(pos, state.getBlock(), 1, open ? 1 : 0);
        }

        private static void sound(World world, BlockPos pos, SoundEvent sound) {
            world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundCategory.BLOCKS,
                    0.5F, world.random.nextFloat() * 0.1F + 0.9F);
        }

        private static boolean watchedByPlayer(World world, BlockPos pos) {
            if (!(world.getBlockEntity(pos) instanceof Inventory inventory)) return false;
            for (PlayerEntity player : world.getPlayers()) {
                if (player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
                    Inventory seen = handler.getInventory();
                    if (seen == inventory || (seen instanceof DoubleInventory d && d.isPart(inventory))) return true;
                }
            }
            return false;
        }

        private ContainerAnimation() {}
    }

    /**
     * Three jobs, server side only:
     *  - which decrees are loaded in a world (servants look them up here);
     *  - claims, so two servants never go for the same item or block. A claim lapses by itself
     *    if its owner stops refreshing it (died, unloaded...), so nothing can stay stuck;
     *  - unreachable targets: what a servant gave up reaching is ignored by that servant for a while, so it does not
     *    pick the same dead end again and again.
     */
    public static final class DecreeIndex {
        private static final int CLAIM_TICKS = 40;
        private static final int UNREACHABLE_TICKS = 600;   // a servant ignores a target it could not reach for 30 seconds
        private static final Map<World, Set<DecreeBlockEntity>> BY_WORLD = new WeakHashMap<>();
        private static final Map<Object, Claim> CLAIMS = new HashMap<>();
        private static final Map<Unreachable, Long> UNREACHABLE = new HashMap<>();

        private record Claim(UUID owner, long until) {}
        private record Unreachable(UUID servant, Object target) {}
        private record BlockKey(RegistryKey<World> dimension, long pos) {}

        public static void register() {
            ServerLifecycleEvents.SERVER_STOPPED.register(server -> { CLAIMS.clear(); UNREACHABLE.clear(); });   // world time restarts
            ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, world) -> {
                if (be instanceof DecreeBlockEntity d) {
                    BY_WORLD.computeIfAbsent(world, w -> Collections.newSetFromMap(new IdentityHashMap<>())).add(d);
                }
            });
            ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, world) -> {
                if (be instanceof DecreeBlockEntity d) {
                    Set<DecreeBlockEntity> set = BY_WORLD.get(world);
                    if (set != null) set.remove(d);
                }
            });
        }

        public static List<DecreeBlockEntity> near(World world, Vec3d from, double range) {
            Set<DecreeBlockEntity> set = BY_WORLD.get(world);
            if (set == null) return new ArrayList<>();   // must stay mutable: the caller sorts it
            double r2 = range * range;
            List<DecreeBlockEntity> out = new ArrayList<>();
            for (DecreeBlockEntity d : set) {
                if (!d.isRemoved() && Vec3d.ofCenter(d.getPos()).squaredDistanceTo(from) <= r2) out.add(d);
            }
            return out;
        }

        // ---- claims: the key is an entity UUID or blockKey(...) ----

        public static Object blockKey(World world, BlockPos pos) { return new BlockKey(world.getRegistryKey(), pos.asLong()); }

        /** Takes or refreshes a claim. False if another servant holds it. */
        public static boolean claim(Object key, GoldenServantEntity servant) {
            long now = servant.getWorld().getTime();
            if (CLAIMS.size() > 256) CLAIMS.values().removeIf(c -> c.until() <= now);
            Claim c = CLAIMS.get(key);
            if (c != null && c.until() > now && !c.owner().equals(servant.getUuid())) return false;
            CLAIMS.put(key, new Claim(servant.getUuid(), now + CLAIM_TICKS));
            return true;
        }

        public static boolean claimedByOther(Object key, GoldenServantEntity servant) {
            Claim c = CLAIMS.get(key);
            return c != null && c.until() > servant.getWorld().getTime() && !c.owner().equals(servant.getUuid());
        }

        public static void release(Object key, GoldenServantEntity servant) {
            Claim c = CLAIMS.get(key);
            if (c != null && c.owner().equals(servant.getUuid())) CLAIMS.remove(key);
        }

        // ---- unreachable targets: the key is the same kind as for claims (entity UUID, blockKey(...)) ----

        /** This servant could not get to that target: it will ignore it for a while instead of trying again at once. */
        public static void markUnreachable(Object key, GoldenServantEntity servant) {
            long now = servant.getWorld().getTime();
            if (UNREACHABLE.size() > 256) UNREACHABLE.values().removeIf(until -> until <= now);
            UNREACHABLE.put(new Unreachable(servant.getUuid(), key), now + UNREACHABLE_TICKS);
        }

        public static boolean isUnreachable(Object key, GoldenServantEntity servant) {
            Long until = UNREACHABLE.get(new Unreachable(servant.getUuid(), key));
            return until != null && until > servant.getWorld().getTime();
        }

        private DecreeIndex() {}
    }

    private DecreeUtil() {}
}