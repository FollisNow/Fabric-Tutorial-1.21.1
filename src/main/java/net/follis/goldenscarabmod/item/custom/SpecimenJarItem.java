package net.follis.goldenscarabmod.item.custom;

import net.follis.goldenscarabmod.component.ModDataComponentTypes;
import net.follis.goldenscarabmod.entity.custom.*;
import net.follis.goldenscarabmod.item.custom.AbstractEntityJarItem.BugData;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.UUID;

public class SpecimenJarItem extends BlockItem {
    public SpecimenJarItem(Block block, Settings settings) {
        super(block, settings);
    }

    @Override
    public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
        if (!entity.isAlive() || !entity.getType().isIn(EntityTypeTags.ARTHROPOD)
                || user.getStackInHand(hand).contains(ModDataComponentTypes.CAPTURED_BUG)) {
            return ActionResult.PASS;
        }
        if (!user.getWorld().isClient) {
            entity.stopRiding();
            entity.removeAllPassengers();
            ItemStack held = user.getStackInHand(hand);
            held.set(ModDataComponentTypes.CAPTURED_BUG, BugData.of(entity));
            addCocoon(held, entity);
            user.getWorld().playSound(null, entity.getBlockPos(), SoundEvents.BLOCK_BEEHIVE_ENTER,
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
            entity.discard();
        }
        return ActionResult.success(user.getWorld().isClient);
    }

    /** Empty: any right click places the jar. Full: right click frees the bug, sneak + right click places it. */
    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        PlayerEntity player = context.getPlayer();
        ItemStack stack = context.getStack();
        BugData bug = stack.get(ModDataComponentTypes.CAPTURED_BUG);
        if (player == null || bug == null || player.isSneaking()) return super.useOnBlock(context);

        if (context.getWorld() instanceof ServerWorld world) {
            BlockPos pos = context.getBlockPos();
            if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
                pos = pos.offset(context.getSide());
            }
            if (!spawnBug(world, bug, pos)) return ActionResult.FAIL;
            stack.remove(ModDataComponentTypes.CAPTURED_BUG);
            stack.remove(ModDataComponentTypes.COCOON);
        }
        return ActionResult.success(context.getWorld().isClient);
    }

    public static boolean spawnBug(ServerWorld world, BugData bug, BlockPos pos) {
        Entity entity = bug.loadEntity(world);
        if (entity == null) return false;
        // copied jars (creative / pick block) would otherwise reuse the same UUID
        if (world.getEntity(entity.getUuid()) != null) entity.setUuid(UUID.randomUUID());
        entity.refreshPositionAndAngles(pos, entity.getYaw(), entity.getPitch());
        if (entity instanceof MothEntity moth) moth.setRoosting(false);
        if (!world.spawnEntity(entity)) return false;
        world.playSound(null, pos, SoundEvents.BLOCK_BEEHIVE_EXIT, SoundCategory.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    public static void addCocoon(ItemStack stack, Entity entity) {
        if (entity instanceof LarvaeEntity larvae) {
            List<CocoonMaterial> segments = larvae.getCocoonSegments();
            if (segments.stream().anyMatch(m -> m != null)) {
                stack.set(ModDataComponentTypes.COCOON,
                        CaddisflyCocoonItem.CocoonData.fromEntitySegments(segments));
            }
        }
    }

    @Override
    public Text getName(ItemStack stack) {
        return Text.translatable(this.getTranslationKey(stack)).formatted(Formatting.GOLD);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        if (stack.contains(ModDataComponentTypes.CAPTURED_BUG)) {
            BugTooltips.appendFigurine(tooltip, stack, context.getRegistryLookup());
        } else {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.specimen_jar.empty").formatted(Formatting.GRAY));
        }
        super.appendTooltip(stack, context, tooltip, type);
    }
}