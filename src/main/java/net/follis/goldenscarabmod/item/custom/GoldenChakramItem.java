package net.follis.goldenscarabmod.item.custom;

import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.follis.goldenscarabmod.entity.custom.GoldenChakramProjectileEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ProjectileItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Position;
import net.minecraft.world.World;

import java.util.List;

public class GoldenChakramItem extends SwordItem implements ProjectileItem {
    // ---- Tuning: Throw ----
    public static final float THROW_SPEED = 1.4F;
    public static final int THROW_COOLDOWN_TICKS = 8;
    public static final float THROWN_DAMAGE = 2.0F; // 1 heart per hit (before enchantments)
    
    public GoldenChakramItem(ToolMaterial toolMaterial, SwordItem.Settings settings) {
        super(toolMaterial, settings);
    }

    @Override
    public Text getName() {
        return Text.translatable(this.getTranslationKey()).formatted(Formatting.GOLD);
    }

    @Override
    public Text getName(ItemStack stack) {
        return Text.translatable(this.getTranslationKey(stack)).formatted(Formatting.GOLD);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);

        // Shift + right-click: cycle the mode instead of throwing.
        if (user.isSneaking()) {
            if (!world.isClient) {
                ChakramMode next = ChakramMode.fromStack(stack).next();
                next.applyTo(stack);
                user.sendMessage(Text.translatable("message.goldenscarabmod.chakram.mode_changed", next.getDisplayName())
                        .formatted(Formatting.GOLD), true); // action bar
                world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_ITEM_PICKUP,
                        SoundCategory.PLAYERS, 0.6F, 1.4F);
            }
            return TypedActionResult.success(stack, world.isClient());
        }

        world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_SNOWBALL_THROW,
                SoundCategory.PLAYERS, 0.8F, 0.6F / (world.getRandom().nextFloat() * 0.4F + 0.8F));

        if (!world.isClient) {
            GoldenChakramProjectileEntity chakram = new GoldenChakramProjectileEntity(world, user, stack, THROWN_DAMAGE);
            chakram.setVelocity(user, user.getPitch(), user.getYaw(), 0.0F, THROW_SPEED, 0.0F);
            world.spawnEntity(chakram);
        }

        user.incrementStat(Stats.USED.getOrCreateStat(this));
        user.getItemCooldownManager().set(this, THROW_COOLDOWN_TICKS);
        stack.decrementUnlessCreative(1, user);

        return TypedActionResult.success(stack, world.isClient());
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.goldenscarabmod.golden_chakram.mode",
                ChakramMode.fromStack(stack).getDisplayName()).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.goldenscarabmod.golden_chakram.cycle_hint")
                .formatted(Formatting.DARK_GRAY));
        super.appendTooltip(stack, context, tooltip, type);
    }



    @Override
    public boolean canBeEnchantedWith(ItemStack stack, RegistryEntry<Enchantment> enchantment, EnchantingContext context) {
        return super.canBeEnchantedWith(stack, enchantment, context);
    }

    @Override
    public ProjectileEntity createEntity(World world, Position pos, ItemStack stack, Direction direction) {
        return new GoldenChakramProjectileEntity(world, pos.getX(), pos.getY(), pos.getZ(), stack, THROWN_DAMAGE);
    }
}