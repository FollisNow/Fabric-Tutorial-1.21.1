package net.follis.goldenscarabmod;

import net.fabricmc.api.ModInitializer;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.fabricmc.fabric.api.registry.*;
import net.follis.goldenscarabmod.block.ModBlocks;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.command.GoldenSwarmCommands;
import net.follis.goldenscarabmod.command.ShapeCommands;
import net.follis.goldenscarabmod.command.SwordsTestCommand;
import net.follis.goldenscarabmod.component.ModAttachments;
import net.follis.goldenscarabmod.component.ModDataComponentTypes;
import net.follis.goldenscarabmod.datagen.ModDispenserBehaviourProvider;
import net.follis.goldenscarabmod.component.ModPointOfInterestTypes;
import net.follis.goldenscarabmod.decree.DecreeUtil.DecreeIndex;
import net.follis.goldenscarabmod.effect.ModEffects;
import net.follis.goldenscarabmod.effect.VenomEffects;
import net.follis.goldenscarabmod.effect.VenomEvents;
import net.follis.goldenscarabmod.enchantment.ModEnchantmentEffects;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.colony.AntHarvestRules;
import net.follis.goldenscarabmod.entity.custom.*;
import net.follis.goldenscarabmod.entity.flies.FlySwarmManager;
import net.follis.goldenscarabmod.entity.servant.ServantCommon;
import net.follis.goldenscarabmod.entity.surface.SurfaceCrawl;
import net.follis.goldenscarabmod.entity.surface.SurfaceNavigation;
import net.follis.goldenscarabmod.item.ModItemGroups;
import net.follis.goldenscarabmod.item.ModItems;
import net.follis.goldenscarabmod.item.custom.CaddisflyCocoonItem;
import net.follis.goldenscarabmod.liquid.LiquidRegistry;
import net.follis.goldenscarabmod.network.FireWavePayload;
import net.follis.goldenscarabmod.network.FlashPayload;
import net.follis.goldenscarabmod.network.ItemFrameMesmerizer;
import net.follis.goldenscarabmod.network.MesmerizePayload;
import net.follis.goldenscarabmod.particle.ModParticles;
import net.follis.goldenscarabmod.pattern.*;
import net.follis.goldenscarabmod.potion.ModPotions;
import net.follis.goldenscarabmod.recipe.ModRecipes;
import net.follis.goldenscarabmod.screen.ModScreenHandlers;
import net.follis.goldenscarabmod.sound.ModSounds;
import net.follis.goldenscarabmod.util.GoldBlockValues;
import net.follis.goldenscarabmod.util.HammerUsageEvent;
import net.follis.goldenscarabmod.loot.ModLootTableModifiers;
import net.follis.goldenscarabmod.util.DreamLocustEvent;
import net.follis.goldenscarabmod.villager.ModVillagers;
import net.follis.goldenscarabmod.world.gen.ModStructures;
import net.follis.goldenscarabmod.world.gen.ModWorldGeneration;
import net.follis.goldenscarabmod.world.structure.TempleCommand;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Very important comment
public class GoldenScarabMod implements ModInitializer {
	public static final String MOD_ID = "goldenscarabmod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModItemGroups.registerItemGroups();

		ModItems.registerModItems();
		ModBlocks.registerModBlocks();

		ModDataComponentTypes.registerDataComponentTypes();
		ModSounds.registerSounds();

		ModEffects.registerEffects();
		VenomEffects.register();
		VenomEvents.register();
		ModPotions.registerPotions();

		ModEnchantmentEffects.registerEnchantmentEffects();
		ModWorldGeneration.generateModWorldGen();

		ModEntities.registerModEntities();
		ModVillagers.registerVillagers();
		ModPointOfInterestTypes.registerPointOfInterestTypes();

		ModParticles.registerParticles();
		ModLootTableModifiers.modifyLootTables();

		ModBlockEntities.registerBlockEntities();
		ModScreenHandlers.registerScreenHandlers();

		ModRecipes.registerRecipes();
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> GoldBlockValues.invalidate());
		ModDispenserBehaviourProvider.registerDispenserBehaviour();

		ModStructures.registerStructures();
		TempleCommand.register();
		GoldenSwarmCommands.register();
		SwordsTestCommand.register();
		ShapeCommands.register();

		FlySwarmManager.register();
		ItemFrameMesmerizer.register();
		FireRingPattern.register();
		SwordFlock.register();
		SwordShield.register();
		GoldenSwordsPattern.register();
		SwordStarPattern.register();
		LiquidRegistry.register();

		DecreeIndex.register();

		PayloadTypeRegistry.playS2C().register(MesmerizePayload.ID, MesmerizePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FlashPayload.ID, FlashPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FireWavePayload.ID, FireWavePayload.CODEC);

		FuelRegistry.INSTANCE.add(ModItems.STARLIGHT_ASHES, 600);

		SurfaceNavigation.debug = false;
		SurfaceCrawl.debug = false;

		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, rm, ok) -> {
			GoldBlockValues.invalidate();
			AntHarvestRules.clearCache();
		});
		// EVENTS
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if(entity instanceof SheepEntity sheepEntity) {
				if(player.getMainHandStack().getItem() == Items.END_ROD) {
					player.sendMessage(Text.literal("The Player just hit a sheep with an END ROD! YOU SICK FRICK!"));
					player.getMainHandStack().decrement(1);
					sheepEntity.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 600, 6));
				}
				return ActionResult.PASS;
			}
			return ActionResult.PASS;
		});
		PlayerBlockBreakEvents.BEFORE.register(new HammerUsageEvent());
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
			if (entity instanceof LocustEntity && damageSource.getAttacker() instanceof PlayerEntity player) {
				player.setAttached(ModAttachments.KILLED_LOCUST, true);
			}
		});
		EntitySleepEvents.STOP_SLEEPING.register(new DreamLocustEvent());


		FabricBrewingRecipeRegistryBuilder.BUILD.register(builder -> {
			builder.registerPotionRecipe(Potions.MUNDANE, Items.SLIME_BALL, ModPotions.SLIMEY_POTION);
			builder.registerPotionRecipe(Potions.MUNDANE, Items.AMETHYST_SHARD, ModPotions.ATTRACTION_POTION);
			builder.registerPotionRecipe(Potions.MUNDANE, Items.MANGROVE_ROOTS, ModPotions.REJUVENATION_POTION);
			builder.registerPotionRecipe(Potions.MUNDANE, Items.CRIMSON_FUNGUS, ModPotions.HATRED_POTION);
			builder.registerPotionRecipe(Potions.MUNDANE, Items.WARPED_FUNGUS, ModPotions.LOVE_POTION);
			builder.registerPotionRecipe(Potions.MUNDANE, Items.BROWN_MUSHROOM, ModPotions.SPORULATION_POTION);
			builder.registerPotionRecipe(ModPotions.HATRED_POTION, Items.FERMENTED_SPIDER_EYE, ModPotions.LOVE_POTION);
			builder.registerPotionRecipe(ModPotions.LOVE_POTION, Items.FERMENTED_SPIDER_EYE, ModPotions.HATRED_POTION);
		});


		CompostingChanceRegistry.INSTANCE.add(ModItems.CAULIFLOWER, 0.5f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.CAULIFLOWER_SEEDS, 0.25f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.GOLDEN_CARAT, 0.5f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.HONEY_BERRIES, 0.15f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.LOCUST_GOLD, 1f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.LOCUST_DREAM, 0.8f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.LOCUST_GRASSHOPPER, 0.25f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.LOCUST_RED, 0.25f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.GRILLED_LOCUST, 0.15f);

		CompostingChanceRegistry.INSTANCE.add(ModItems.GOLDEN_GLOW_BERRIES, 1f);
		CompostingChanceRegistry.INSTANCE.add(ModItems.GOLDEN_SWEET_BERRIES, 1f);


		StrippableBlockRegistry.register(ModBlocks.GOLDEN_LOG, ModBlocks.STRIPPED_GOLDEN_LOG);
		StrippableBlockRegistry.register(ModBlocks.GOLDEN_WOOD, ModBlocks.STRIPPED_GOLDEN_WOOD);

		FlammableBlockRegistry.getDefaultInstance().add(ModBlocks.GOLDEN_LOG, 5, 5);
		FlammableBlockRegistry.getDefaultInstance().add(ModBlocks.GOLDEN_WOOD, 5, 5);
		FlammableBlockRegistry.getDefaultInstance().add(ModBlocks.STRIPPED_GOLDEN_LOG, 5, 5);
		FlammableBlockRegistry.getDefaultInstance().add(ModBlocks.STRIPPED_GOLDEN_WOOD, 5, 5);
		FlammableBlockRegistry.getDefaultInstance().add(ModBlocks.GOLDEN_PLANKS, 5, 20);
		FlammableBlockRegistry.getDefaultInstance().add(ModBlocks.GOLDEN_LEAVES, 30, 60);

		FabricDefaultAttributeRegistry.register(ModEntities.MANTIS, MantisEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.BEETLE, BeetleEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.SPIDERLING, SpiderlingEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.SCORPION, ScorpionEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.MOTH, MothEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.LARVAE, LarvaeEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.LOCUST, LocustEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.AMETHYST_BEE, AmethystBeeEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.GOLDEN_SILVERFISH, GoldenSilverfishEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.BOOKSKITO, BookskitoEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.ANT, AntEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.BAMBOO_TRAP, BambooTrapEntity.setAttributes());

		//Golden
		FabricDefaultAttributeRegistry.register(ModEntities.GOLD_CARVER, GoldCarverEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.GOLD_PANNER, GoldPannerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.GOLD_CHANNELER, GoldChannelerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.GOLD_BREEDER, GoldBreederEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.GOLD_STALKER, GoldStalkerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.GOLD_STATUE, GoldStatueEntity.createStatueAttributes());
		ServantCommon.ServantRegistries.register();
		FabricDefaultAttributeRegistry.register(ModEntities.GOLDEN_SERVANT, GoldenServantEntity.createAttributes());

		FabricDefaultAttributeRegistry.register(ModEntities.GOLDEN_SWARM, GoldenSwarmEntity.createGoldenSwarmAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.KING_IN_YELLOW, KingInYellowEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.DOMINION, DominionEntity.createAttributes());

		FabricDefaultAttributeRegistry.register(ModEntities.WALL_SHADOW, WallShadowEntity.createWallShadowAttributes());
		FabricDefaultAttributeRegistry.register(ModEntities.FLOOR_SHADOW, FloorShadowEntity.createFloorShadowAttributes());

		TradeOfferHelper.registerVillagerOffers(VillagerProfession.FARMER, 1, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 3),
					new ItemStack(ModItems.CAULIFLOWER, 8), 7, 2, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.DIAMOND, 9),
					new ItemStack(ModItems.CAULIFLOWER_SEEDS, 2), 3, 4, 0.04f));
		});

		TradeOfferHelper.registerVillagerOffers(VillagerProfession.FARMER, 2, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 12),
					new ItemStack(ModItems.HONEY_BERRIES, 5), 4, 7, 0.04f));
		});

		TradeOfferHelper.registerVillagerOffers(ModVillagers.KAUPENGER, 1, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 10),
					new ItemStack(ModItems.CHISEL, 1), 4, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 16),
					new ItemStack(ModItems.RAW_PINK_GARNET, 1), 4, 7, 0.04f));
		});

		TradeOfferHelper.registerVillagerOffers(ModVillagers.KAUPENGER, 2, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 10),
					new ItemStack(ModItems.CHISEL, 1), 4, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.PINK_GARNET, 16),
					new ItemStack(ModItems.TOMAHAWK, 1), 3, 12, 0.09f));
		});

		TradeOfferHelper.registerWanderingTraderOffers(1, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 10),
					new ItemStack(ModItems.CHISEL, 1), 4, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.PINK_GARNET, 16),
					new ItemStack(ModItems.TOMAHAWK, 1), 3, 12, 0.09f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 4),
					new ItemStack(ModItems.BUG_JAR, 1), 3, 12, 0.09f));
		});


		//COLLECTOR'S TRADES
		TradeOfferHelper.registerVillagerOffers(ModVillagers.COLLECTOR, 1, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 10),
					new ItemStack(ModItems.WOODEN_MACUAHUITL, 1), 4, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.LOCUST_GRASSHOPPER, 3),
					new ItemStack(Items.EMERALD, 1), 16, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.LOCUST_RED, 4),
					new ItemStack(Items.EMERALD, 1), 16, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.LOCUST_DREAM, 1),
					new ItemStack(Items.EMERALD, 2), 16, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 2),
					new ItemStack(ModItems.CHITIN, 3), 4, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.BAMBOO_TRAP, 1),
					new ItemStack(Items.EMERALD, 2), 16, 7, 0.04f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.CADDISFLY_COCOON, 1).withComponents(data -> data.add(ModDataComponentTypes.COCOON, CaddisflyCocoonItem.randomCocoonData())),
					new ItemStack(Items.EMERALD, 30), 4, 12, 0.09f));
		});
		TradeOfferHelper.registerVillagerOffers(ModVillagers.COLLECTOR, 2, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.CADDISFLY_COCOON, 1).withComponents(data -> data.add(ModDataComponentTypes.COCOON, CaddisflyCocoonItem.randomCocoonData())),
					new ItemStack(Items.EMERALD, 30), 4, 12, 0.09f));

			ItemStack cocoon = new ItemStack(ModItems.CADDISFLY_COCOON, 1);
			cocoon.set(ModDataComponentTypes.COCOON, CaddisflyCocoonItem.randomCocoonData());
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 16),
					cocoon, 4, 12, 0.09f));
		});

		TradeOfferHelper.registerVillagerOffers(ModVillagers.COLLECTOR, 3, factories -> {
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(ModItems.CADDISFLY_COCOON, 1).withComponents(data -> data.add(ModDataComponentTypes.COCOON, CaddisflyCocoonItem.randomCocoonData())),
					new ItemStack(Items.EMERALD, 30), 4, 12, 0.09f));

			ItemStack cocoon = new ItemStack(ModItems.CADDISFLY_COCOON, 1);
			cocoon.set(ModDataComponentTypes.COCOON, CaddisflyCocoonItem.randomCocoonData());
			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 16),
					cocoon, 4, 12, 0.09f));

			factories.add((entity, random) -> new TradeOffer(
					new TradedItem(Items.EMERALD, 50),
					new ItemStack(ModItems.BUG_JAR, 1), 4, 17, 0.13f));
		});

	}
	//Les fourmies attrapents les objets par terre et peuvent construire des structures
	// Structures: Gold temples, bosses in them: The king in yellow reference, King Midas, Adventurers with artifacts,
	// A boss that @you to invite you to defeat them, Overgrown carnivore flora,
}