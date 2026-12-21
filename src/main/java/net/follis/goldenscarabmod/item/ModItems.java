package net.follis.goldenscarabmod.item;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.block.ModBlocks;
import net.follis.goldenscarabmod.component.ModDataComponentTypes;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.item.custom.*;
import net.follis.goldenscarabmod.sound.ModSounds;
import net.follis.goldenscarabmod.util.BugRegistry;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public class ModItems {
    public static final Item PINK_GARNET = registerItem("pink_garnet", new Item(new Item.Settings()));
    public static final Item RAW_PINK_GARNET = registerItem("raw_pink_garnet", new Item(new Item.Settings()));

    public static final Item GOLD_CHAIN = registerItem("gold_chain",
            new AliasedBlockItem(ModBlocks.GOLD_CHAIN, new Item.Settings()));

    public static final Item CHISEL = registerItem("chisel", new ChiselItem(new Item.Settings().maxDamage(32)));
    public static final Item VISION_MONOCLE = registerItem("vision_monocle", new VisionMonocleItem(new Item.Settings().maxCount(1)));
    public static final Item ZAMPONA = registerItem("zampona", new Item(new Item.Settings().maxCount(1)));
    public static final Item CADDISFLY_COCOON = registerItem("caddisfly_cocoon", new CaddisflyCocoonItem(new Item.Settings()));
    public static final Item CADDISFLY_FLUTE = registerItem("caddisfly_flute", new CaddisflyFluteItem(new Item.Settings()));

    public static final Item CAULIFLOWER = registerItem("cauliflower", new Item(new Item.Settings().food(ModFoodComponents.CAULIFLOWER)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.cauliflower.tooltip"));
            super.appendTooltip(stack, context, tooltip, type);
        }
    });

    public static final Item GOLDEN_CARAT = registerItem("golden_carat",
            new AliasedBlockItem(ModBlocks.GOLDEN_CARAT_CROP, new Item.Settings().food(ModFoodComponents.GOLDEN_CARAT)) {
                @Override
                public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
                    tooltip.add(Text.translatable("tooltip.goldenscarabmod.golden_carat.tooltip"));
                    super.appendTooltip(stack, context, tooltip, type);
                }
            });

    public static final Item LOCUST_GOLD = registerItem("locust_gold", new Item(new Item.Settings().food(ModFoodComponents.LOCUST_GOLD)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.locust_gold.tooltip"));
            super.appendTooltip(stack, context, tooltip, type);
        }
    });
    public static final Item LOCUST_DREAM = registerItem("locust_dream", new Item(new Item.Settings().food(ModFoodComponents.LOCUST_DREAM)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.locust_dream.tooltip"));
            super.appendTooltip(stack, context, tooltip, type);
        }
    });
    public static final Item LOCUST_GRASSHOPPER = registerItem("locust_grasshopper", new Item(new Item.Settings().food(ModFoodComponents.LOCUST_GRASSHOPPER)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.locust_grasshopper.tooltip"));
            super.appendTooltip(stack, context, tooltip, type);
        }
    });
    public static final Item LOCUST_RED = registerItem("locust_red", new Item(new Item.Settings().food(ModFoodComponents.LOCUST_RED)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.locust_red.tooltip"));
            super.appendTooltip(stack, context, tooltip, type);
        }
    });

    public static final Item GOLDEN_GLOW_BERRIES = registerItem("golden_glow_berries", new Item(new Item.Settings().food(ModFoodComponents.GOLDEN_GLOW_BERRIES)));
    public static final Item GOLDEN_SWEET_BERRIES = registerItem("golden_sweet_berries", new Item(new Item.Settings().food(ModFoodComponents.GOLDEN_SWEET_BERRIES)));
    public static final Item GOLDEN_SPIDER_EYE = registerItem("golden_spider_eye", new Item(new Item.Settings().food(ModFoodComponents.GOLDEN_SPIDER_EYE)));


    public static final Item GRILLED_LOCUST = registerItem("grilled_locust", new Item(new Item.Settings().food(ModFoodComponents.GRILLED_LOCUST)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.goldenscarabmod.grilled_locust.tooltip"));
            super.appendTooltip(stack, context, tooltip, type);
        }
    });

    public static final Item STARLIGHT_ASHES = registerItem("starlight_ashes", new Item(new Item.Settings()));

    public static final Item PINK_GARNET_HAMMER = registerItem("pink_garnet_hammer",
            new HammerItem(ModToolMaterials.PINK_GARNET, new Item.Settings()
                    .attributeModifiers(PickaxeItem.createAttributeModifiers(ModToolMaterials.PINK_GARNET, 7, -3.4f))));

    public static final Item PINK_GARNET_HELMET = registerItem("pink_garnet_helmet",
            new ModArmorItem(ModArmorMaterials.PINK_GARNET_ARMOR_MATERIAL, ArmorItem.Type.HELMET, new Item.Settings()
                    .maxDamage(ArmorItem.Type.HELMET.getMaxDamage(15))));
    public static final Item PINK_GARNET_CHESTPLATE = registerItem("pink_garnet_chestplate",
            new ArmorItem(ModArmorMaterials.PINK_GARNET_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE, new Item.Settings()
                    .maxDamage(ArmorItem.Type.CHESTPLATE.getMaxDamage(15))));
    public static final Item PINK_GARNET_LEGGINGS = registerItem("pink_garnet_leggings",
            new ArmorItem(ModArmorMaterials.PINK_GARNET_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS, new Item.Settings()
                    .maxDamage(ArmorItem.Type.LEGGINGS.getMaxDamage(15))));
    public static final Item PINK_GARNET_BOOTS = registerItem("pink_garnet_boots",
            new ArmorItem(ModArmorMaterials.PINK_GARNET_ARMOR_MATERIAL, ArmorItem.Type.BOOTS, new Item.Settings()
                    .maxDamage(ArmorItem.Type.BOOTS.getMaxDamage(15))));

    public static final Item PINK_GARNET_HORSE_ARMOR = registerItem("pink_garnet_horse_armor",
            new AnimalArmorItem(ModArmorMaterials.PINK_GARNET_ARMOR_MATERIAL, AnimalArmorItem.Type.EQUESTRIAN, false, new Item.Settings().maxCount(1)));
    public static final Item KAUPEN_SMITHING_TEMPLATE = registerItem("kaupen_armor_trim_smithing_template",
            SmithingTemplateItem.of(Identifier.of(GoldenScarabMod.MOD_ID, "kaupen"), FeatureFlags.VANILLA));

    public static final Item KAUPEN_BOW = registerItem("kaupen_bow",
            new BowItem(new Item.Settings().maxDamage(500)));

    public static final Item BAR_BRAWL_MUSIC_DISC = registerItem("bar_brawl_music_disc",
            new Item(new Item.Settings().jukeboxPlayable(ModSounds.BAR_BRAWL_KEY).maxCount(1)));

    public static final Item CAULIFLOWER_SEEDS = registerItem("cauliflower_seeds",
            new AliasedBlockItem(ModBlocks.CAULIFLOWER_CROP, new Item.Settings()));

    public static final Item HONEY_BERRIES = registerItem("honey_berries",
            new AliasedBlockItem(ModBlocks.HONEY_BERRY_BUSH, new Item.Settings().food(ModFoodComponents.HONEY_BERRY)));

    public static final Item MANTIS_SPAWN_EGG = registerItem("mantis_spawn_egg",
            new SpawnEggItem(ModEntities.MANTIS, 0x9dc783, 0xbfaf5f, new Item.Settings()));

    public static final Item BEETLE_SPAWN_EGG = registerItem("beetle_spawn_egg",
            new SpawnEggItem(ModEntities.BEETLE, 0xf03232, 0x000000, new Item.Settings()));

    public static final Item SPIDERLING_SPAWN_EGG = registerItem("spiderling_spawn_egg",
            new SpawnEggItem(ModEntities.SPIDERLING, 0x4a3321, 0x2f2115, new Item.Settings()));

    public static final Item SCORPION_SPAWN_EGG = registerItem("scorpion_spawn_egg",
            new SpawnEggItem(ModEntities.SCORPION, 0xe62222, 0xff8648, new Item.Settings()));

    public static final Item MOTH_SPAWN_EGG = registerItem("moth_spawn_egg",
            new SpawnEggItem(ModEntities.MOTH, 0x35210a, 0xffd83e, new Item.Settings()));

    public static final Item LOCUST_SPAWN_EGG = registerItem("locust_spawn_egg",
            new SpawnEggItem(ModEntities.LOCUST, 0x84e76b, 0xa5f98d, new Item.Settings()));

    public static final Item LARVAE_SPAWN_EGG = registerItem("larvae_spawn_egg",
            new SpawnEggItem(ModEntities.LARVAE, 0xf7c431, 0x855b00, new Item.Settings()));

    public static final Item GOLDEN_SILVERFISH_SPAWN_EGG = registerItem("golden_silverfish_spawn_egg",
            new SpawnEggItem(ModEntities.GOLDEN_SILVERFISH, 0xab7f00, 0xfeffbd, new Item.Settings()));

    public static final Item AMETHYST_BEE_SPAWN_EGG = registerItem("amethyst_bee_spawn_egg",
            new SpawnEggItem(ModEntities.AMETHYST_BEE, 0xa678f1, 0xfecbe6, new Item.Settings()));

    public static final Item BOOKSKITO_SPAWN_EGG = registerItem("bookskito_spawn_egg",
            new SpawnEggItem(ModEntities.BOOKSKITO, 0x7f4d1c, 0xe5d09e, new Item.Settings()));

    public static final Item ANT_SPAWN_EGG = registerItem("ant_spawn_egg",
            new SpawnEggItem(ModEntities.ANT, 0x6a3a22, 0x4d1a00, new Item.Settings()));

    public static final Item GOLD_CARVER_SPAWN_EGG = registerItem("gold_carver_spawn_egg",
            new SpawnEggItem(ModEntities.GOLD_CARVER, 0xffd83e, 0x96f923, new Item.Settings()));

    public static final Item GOLD_PANNER_SPAWN_EGG = registerItem("gold_panner_spawn_egg",
            new SpawnEggItem(ModEntities.GOLD_PANNER, 0xffd83e, 0xffec4f, new Item.Settings()));

    public static final Item GOLD_CHANNELER_SPAWN_EGG = registerItem("gold_channeler_spawn_egg",
            new SpawnEggItem(ModEntities.GOLD_CHANNELER, 0xffd83e, 0xfeffbd, new Item.Settings()));

    public static final Item GOLD_BREEDER_SPAWN_EGG = registerItem("gold_breeder_spawn_egg",
            new SpawnEggItem(ModEntities.GOLD_BREEDER, 0xffd83e, 0xd380d3, new Item.Settings()));

    public static final Item GOLD_STALKER_SPAWN_EGG = registerItem("gold_stalker_spawn_egg",
            new SpawnEggItem(ModEntities.GOLD_STALKER, 0xffd83e, 0xd39632, new Item.Settings()));

    public static final Item GOLD_STATUE_SPAWN_EGG = registerItem("gold_statue_spawn_egg",
            new SpawnEggItem(ModEntities.GOLD_STATUE, 0xffd83e, 0xfffd90, new Item.Settings()));


    public static final Item TOMAHAWK = registerItem("tomahawk",
            new TomahawkItem(new Item.Settings().maxCount(16)));

    private static Item.Settings bugSettings(String entityId, int variantId) {
        return new Item.Settings().component(ModDataComponentTypes.CAPTURED_BUG,
                AbstractEntityJarItem.BugData.ofDefault(Identifier.of(entityId), variantId));
    }
//    private static Item.Settings bugSettingsWithSize(String entityId, int variantId) {
//        return new Item.Settings().component(ModDataComponentTypes.CAPTURED_BUG,
//                AbstractEntityJarItem.BugData.ofDefault(Identifier.of(entityId), variantId));
//    }
    public static final Item MOTH_ITEM = registerItem("moth_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":moth", 0)));
    public static final Item BEETLE_ITEM = registerItem("beetle_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":beetle", 0)));
    public static final Item LOCUST_ITEM = registerItem("locust_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":locust", 0)));
    public static final Item MANTIS_ITEM = registerItem("mantis_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":mantis", 0)));
    public static final Item SPIDERLING_ITEM = registerItem("spiderling_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":spiderling", 0)));
    public static final Item SCORPION_ITEM = registerItem("scorpion_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":scorpion", 0)));
    public static final Item LARVAE_ITEM = registerItem("larvae_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":larvae", 0)));
    public static final Item GOLDEN_SILVERFISH_ITEM = registerItem("golden_silverfish_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":golden_silverfish", 0)));
    public static final Item BOOKSKITO_ITEM = registerItem("bookskito_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":bookskito", 0)));
    public static final Item ANT_ITEM = registerItem("ant_item",
            new BugItem(bugSettings(GoldenScarabMod.MOD_ID + ":ant", 0)));
    public static final Item GENERIC_ARTHROPOD_FIGURINE = registerItem("generic_arthropod_figurine",
            new BugItem(bugSettings("minecraft:spider", 0)));

    public static final Item SPECIMEN_JAR = registerItem("specimen_jar",
            new SpecimenJarItem(ModBlocks.SPECIMEN_JAR, new Item.Settings().maxCount(1)));

    public static final Item BUG_EGG = registerItem("bug_egg",
            new BugEggItem(ModBlocks.BUG_EGG, new Item.Settings()));

    public static final Item SPECTRE_STAFF = registerItem("spectre_staff",
            new Item(new Item.Settings().maxCount(1)));

    public static final Item LORD_OF_THE_FLIES_STAFF = registerItem("lord_of_the_flies_staff",
            new FlyStaffItem(new Item.Settings().maxDamage(FlyStaffItem.MAX_CHARGES)));

    public static final Item LIGHT_STAFF = registerItem("light_staff",
            new LightStaffItem(new Item.Settings().maxCount(1)));

    public static final Item GOLDEN_SWORDS_STAFF = registerItem("golden_swords_staff",
            new GoldenSwordsStaffItem(new Item.Settings().maxCount(1)));

    public static final Item FIRE_RING_STAFF = registerItem("fire_ring_staff",
            new FireRingStaffItem(new Item.Settings().maxCount(1)));

    public static final Item BUG_NET = registerItem("bug_net",
            new Item(new Item.Settings().maxCount(1)){
                @Override
                public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {

                    if (user.getWorld().isClient) {
                        return super.useOnEntity(stack, user, entity, hand);
                    }

                    Item bugItem = BugRegistry.item(entity.getType());
                    if (bugItem == null && entity.getType().isIn(EntityTypeTags.ARTHROPOD)) {
                        bugItem = GENERIC_ARTHROPOD_FIGURINE;
                    }
                    if (bugItem == null) {
                        return super.useOnEntity(stack, user, entity, hand);
                    }

                    ItemStack figurine = BugItem.createFigurine(bugItem, entity);
                    Vec3d pos = entity.getPos();
                    World world = user.getWorld();
                    entity.discard();

                    if (figurine.isEmpty()) {
                        return null;
                    } else if (user.getWorld().isClient) {
                        return null;
                    } else {
                        ItemEntity itemEntity = new ItemEntity(world, pos.getX(), pos.getY(), pos.getZ(), figurine);
                        itemEntity.setThrower(user);
                        itemEntity.setToDefaultPickupDelay();
                        world.spawnEntity(itemEntity);
                        world.playSound(null, BlockPos.ofFloored(pos), SoundEvents.BLOCK_COBWEB_FALL, SoundCategory.BLOCKS, 1.0F, 1.0F);
                    }

                    return ActionResult.SUCCESS;
                }
            });


    public static final Item GOLDEN_NEEDLE = registerItem("golden_needle",
            new GoldenNeedleItem(ModToolMaterials.GOLDEN, new Item.Settings()
                    .attributeModifiers(GoldenNeedleItem.createAttributeModifiers(ModToolMaterials.GOLDEN, 2, -1.4f))));

    public static final Item GOLDEN_CHAKRAM = registerItem("golden_chakram",
            new GoldenChakramItem(ModToolMaterials.GOLDEN, new Item.Settings()
                    .attributeModifiers(GoldenChakramItem.createAttributeModifiers(ModToolMaterials.GOLDEN, 2, -1.4f))));

    public static final Item MINI_SUN = registerItem("mini_sun",
            new MiniSunItem(new Item.Settings().maxCount(1)));

    public static final Item WOODEN_MACUAHUITL = registerItem("wooden_macuahuitl",
            new SwordItem(ToolMaterials.WOOD, new Item.Settings()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.WOOD, 8, -3.2f))) {
                @Override
                public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
                    tooltip.add(Text.translatable("tooltip.goldenscarabmod.wooden_macuahuitl"));
                    if(Screen.hasShiftDown()) {
                        tooltip.add(Text.translatable("tooltip.goldenscarabmod.wooden_macuahuitl.shift_down"));
                    } else {
                        tooltip.add(Text.translatable("tooltip.goldenscarabmod.shift_info"));
                    }
                    super.appendTooltip(stack, context, tooltip, type);
                }
            });

    public static final Item GOLDEN_MACUAHUITL = registerItem("golden_macuahuitl",
            new SwordItem(ModToolMaterials.GOLDEN, new Item.Settings()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ModToolMaterials.GOLDEN, 8, -3.2f))) {
                final TextColor darkGold = TextColor.fromRgb(0xBC7F04); // Custom gold-like color

                @Override
                public Text getName() {
                    return Text.translatable(this.getTranslationKey()).formatted(Formatting.GOLD);
                }
                @Override
                public Text getName(ItemStack stack) {
                    return Text.translatable(this.getTranslationKey(stack)).formatted(Formatting.GOLD);
                }

                @Override
                public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
                    tooltip.add(Text.translatable("tooltip.goldenscarabmod.golden_macuahuitl"));
                    if(Screen.hasShiftDown()) {
                        tooltip.add(Text.translatable("tooltip.goldenscarabmod.golden_macuahuitl.shift_down").withColor(darkGold.getRgb()));
                    } else {
                        tooltip.add(Text.translatable("tooltip.goldenscarabmod.shift_info"));
                    }
                    super.appendTooltip(stack, context, tooltip, type);
                }
            });


    public static final Item GOLDEN_KNIFE = registerItem("golden_knife",
            new GoldenKnifeItem(ModToolMaterials.GOLDEN, new Item.Settings()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ModToolMaterials.GOLDEN, 4, -1.5f))));


    public static final Item BUG_JAR = registerItem("bug_jar",
            new BugJarItem(new Item.Settings().maxCount(1)));

    public static final Item CURSED_JAR = registerItem("cursed_jar",
            new CursedJarItem(new Item.Settings().maxCount(1)));

    public static final Item DART_SHOOTER = registerItem("dart_shooter",
            new DartShooterItem(new Item.Settings().maxCount(1).maxDamage(16)));
    //.component(DataComponentTypes.DAMAGE, 16) added to get the empty dart shooter

    public static final Item DART = registerItem("dart",
            new DartItem(new Item.Settings().maxCount(16)));

    public static final Item BAMBOO_TRAP = registerItem("bamboo_trap",
            new BambooTrapItem(new Item.Settings().maxCount(8)));


    public static final Item CHITIN = registerItem("chitin", new Item(new Item.Settings()){
        @Override
        public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
            if (entity.getType().isIn(EntityTypeTags.ARTHROPOD) && entity.getHealth() < entity.getMaxHealth()) {
                entity.heal(2F);
                entity.playSound(SoundEvents.ENTITY_IRON_GOLEM_REPAIR, 0.7F, 1.5F);
                stack.decrementUnlessCreative(1, user);
                return ActionResult.SUCCESS;
            }
            return super.useOnEntity(stack, user, entity, hand);
        }
    });

    public static final Item TRAPPED_SKELETON_SKULL = registerItem("trapped_skeleton_skull",
            new VerticallyAttachableBlockItem(ModBlocks.TRAPPED_SKELETON_SKULL, ModBlocks.TRAPPED_SKELETON_WALL_SKULL,
                    new Item.Settings(), Direction.DOWN));
    public static final Item TRAPPED_ZOMBIE_HEAD = registerItem("trapped_zombie_head",
            new VerticallyAttachableBlockItem(ModBlocks.TRAPPED_ZOMBIE_HEAD, ModBlocks.TRAPPED_ZOMBIE_WALL_HEAD,
                    new Item.Settings(), Direction.DOWN));

    private static Item registerItem(String name, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(GoldenScarabMod.MOD_ID, name), item);
    }

    public static void registerModItems() {
        GoldenScarabMod.LOGGER.info("Registering Mod Items for " + GoldenScarabMod.MOD_ID);

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> {
            entries.add(PINK_GARNET);
            entries.add(RAW_PINK_GARNET);
        });
    }
}