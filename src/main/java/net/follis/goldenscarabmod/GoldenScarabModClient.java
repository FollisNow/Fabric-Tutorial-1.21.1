package net.follis.goldenscarabmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.follis.goldenscarabmod.block.ModBlocks;
import net.follis.goldenscarabmod.block.entity.ModBlockEntities;
import net.follis.goldenscarabmod.block.entity.renderer.*;
import net.follis.goldenscarabmod.client.FireWaveClient;
import net.follis.goldenscarabmod.client.FlashOverlay;
import net.follis.goldenscarabmod.client.MesmerizeClientState;
import net.follis.goldenscarabmod.component.ModDataComponentTypes;
import net.follis.goldenscarabmod.entity.ModEntities;
import net.follis.goldenscarabmod.entity.client.*;
import net.follis.goldenscarabmod.entity.servant.ServantParticleEmitter;
import net.follis.goldenscarabmod.entity.servant.ServantShapeLoader;
import net.follis.goldenscarabmod.item.ModItems;
import net.follis.goldenscarabmod.item.custom.BugEggItem;
import net.follis.goldenscarabmod.item.custom.CaddisflyCocoonItem;
import net.follis.goldenscarabmod.item.render.*;
import net.follis.goldenscarabmod.liquid.LiquidRegistry;
import net.follis.goldenscarabmod.network.MesmerizePayload;
import net.follis.goldenscarabmod.particle.*;
import net.follis.goldenscarabmod.screen.ModScreenHandlers;
import net.follis.goldenscarabmod.screen.custom.DecreeScreen;
import net.follis.goldenscarabmod.screen.custom.GoldenHotelScreen;
import net.follis.goldenscarabmod.screen.custom.GoldPressScreen;
import net.follis.goldenscarabmod.screen.custom.GrowthChamberScreen;
import net.follis.goldenscarabmod.screen.custom.GoldenPedestalScreen;
import net.follis.goldenscarabmod.util.BugRegistry;
import net.follis.goldenscarabmod.util.ModModelPredicates;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.resource.ResourceType;

public class GoldenScarabModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.PINK_GARNET_DOOR, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.PINK_GARNET_TRAPDOOR, RenderLayer.getCutout());

        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GOLD_CHAIN, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GOLD_LANTERN, RenderLayer.getCutout());

        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CAULIFLOWER_CROP, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GOLDEN_CARAT_CROP, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.HONEY_BERRY_BUSH, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CRYSTAL_MUSHROOM, RenderLayer.getCutout());

        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GOLDEN_SAPLING, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_GOLDEN_SAPLING, RenderLayer.getCutout());

        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.YELLOW_MARIGOLD, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_YELLOW_MARIGOLD, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.AURORA_FIRE_MARIGOLD, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_AURORA_FIRE_MARIGOLD, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BLUE_MARIGOLD, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_BLUE_MARIGOLD, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FOLLY_DIANTHUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_FOLLY_DIANTHUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.PINK_DIANTHUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_PINK_DIANTHUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GOLD_ROSE_BUSH, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.PINK_GLADIOLUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_PINK_GLADIOLUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.HOOKERS_LIPS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_HOOKERS_LIPS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.MAUVE_CROCUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_MAUVE_CROCUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.PURPLE_HYACINTH, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_PURPLE_HYACINTH, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FOLLY_CROCUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FOLLY_GLADIOLUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FOLLY_HYACINTH, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.RED_PALULU, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FOLLY_PALULU, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.RED_AMARANTHUS, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FOLLY_AMARANTHUS, RenderLayer.getCutout());

        ModModelPredicates.registerModelPredicates();

        EntityModelLayerRegistry.registerModelLayer(MantisModel.MANTIS, MantisModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.MANTIS, MantisRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(BeetleModel.BEETLE, BeetleModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.BEETLE, BeetleRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(SpiderlingModel.SPIDERLING, SpiderlingModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.SPIDERLING, SpiderlingRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(MothModel.MOTH, MothModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.MOTH, MothRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(LarvaeModel.LARVAE, LarvaeModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.LARVAE, LarvaeRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(LocustModel.LOCUST, LocustModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.LOCUST, LocustRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(ScorpionModel.SCORPION, ScorpionModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.SCORPION, ScorpionRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(AmethystBeeModel.AMETHYST_BEE, AmethystBeeModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.AMETHYST_BEE, AmethystBeeRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldenSilverfishModel.GOLDEN_SILVERFISH, GoldenSilverfishModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLDEN_SILVERFISH, GoldenSilverfishRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(BookskitoModel.BOOKSKITO, BookskitoModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.BOOKSKITO, BookskitoRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(AntModel.ANT, AntModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.ANT, AntRenderer::new);

        //GOLD
        EntityModelLayerRegistry.registerModelLayer(GoldCarverModel.GOLD_CARVER, GoldCarverModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLD_CARVER, GoldCarverRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldPannerModel.GOLD_PANNER, GoldPannerModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLD_PANNER, GoldPannerRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldChannelerModel.GOLD_CHANNELER, GoldChannelerModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLD_CHANNELER, GoldChannelerRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldBreederModel.GOLD_BREEDER, GoldBreederModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLD_BREEDER, GoldBreederRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldStalkerModel.GOLD_STALKER, GoldStalkerModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLD_STALKER, GoldStalkerRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldStatueModel.GOLD_STATUE, GoldStatueModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLD_STATUE, GoldStatueRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldenServantModel.GOLDEN_SERVANT, GoldenServantModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(GoldenServantModel.GOLDEN_SERVANT_FEATURES, GoldenServantModel::getFeaturesModelData);
        ServantParticleEmitter.register();
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new ServantShapeLoader());
        EntityRendererRegistry.register(ModEntities.GOLDEN_SERVANT, GoldenServantRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(KingInYellowModel.KING_IN_YELLOW, KingInYellowModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.KING_IN_YELLOW, KingInYellowRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(DominionModel.DOMINION, DominionModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.DOMINION, DominionRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(TomahawkProjectileModel.TOMAHAWK, TomahawkProjectileModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.TOMAHAWK, TomahawkProjectileRenderer::new);

        EntityRendererRegistry.register(ModEntities.DART, DartEntityRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(BambooTrapModel.BAMBOO_TRAP, BambooTrapModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.BAMBOO_TRAP, BambooTrapRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldenNeedleProjectileModel.GOLDEN_NEEDLE, GoldenNeedleProjectileModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GOLDEN_NEEDLE, GoldenNeedleProjectileRenderer::new);

        EntityRendererRegistry.register(ModEntities.GOLDEN_CHAKRAM, GoldenChakramProjectileRenderer::new);

        EntityModelLayerRegistry.registerModelLayer(GoldenSwordModel.GOLDEN_SWORD, GoldenSwordModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.FLYING_SWORD, FlyingSwordRenderer::new);
        EntityRendererRegistry.register(ModEntities.GROUND_SWORD, GroundSwordRenderer::new);
        EntityRendererRegistry.register(ModEntities.GOLDEN_SWARM, GoldenSwarmRenderer::new);

        EntityRendererRegistry.register(ModEntities.WALL_SHADOW, ShadowRenderer::new);
        EntityRendererRegistry.register(ModEntities.FLOOR_SHADOW, ShadowRenderer::new);

        EntityRendererRegistry.register(ModEntities.SHAPE, ShapeRenderer::new);
        ShapeRenderer.initWorldRenderer();
        BlockRenderLayerMap.INSTANCE.putBlock(LiquidRegistry.INK, RenderLayer.getCutout());

        EntityModelLayerRegistry.registerModelLayer(MiniSunProjectileModel.MINI_SUN, MiniSunProjectileModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.MINI_SUN, MiniSunProjectileRenderer::new);

        EntityRendererRegistry.register(ModEntities.CHAIR, ChairRenderer::new);

        ParticleFactoryRegistry.getInstance().register(ModParticles.PINK_GARNET_PARTICLE, PinkGarnetParticle.Factory::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.GOLDEN_LEAVES_PARTICLE, GoldenLeavesParticle.Factory::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.GOLDEN_CHAIN_PARTICLE, GoldenChainParticle.Factory::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.FLY_PARTICLE, FlyParticle.Factory::new);

        BlockEntityRendererFactories.register(ModBlockEntities.GOLDEN_PEDESTAL_BE, GoldenPedestalBlockEntityRenderer::new);
        HandledScreens.register(ModScreenHandlers.GOLDEN_PEDESTAL_SCREEN_HANDLER, GoldenPedestalScreen::new);

        BlockEntityRendererFactories.register(ModBlockEntities.GOLDEN_HOTEL_BE, GoldenHotelBlockEntityRenderer::new);
        HandledScreens.register(ModScreenHandlers.GOLDEN_HOTEL_SCREEN_HANDLER, GoldenHotelScreen::new);

        BlockEntityRendererFactories.register(ModBlockEntities.GOLD_PRESS_BE, GoldPressBlockEntityRenderer::new);
        HandledScreens.register(ModScreenHandlers.GOLD_PRESS_SCREEN_HANDLER, GoldPressScreen::new);

        BlockEntityRendererFactories.register(ModBlockEntities.SPECIMEN_JAR_BE,
                context -> new SpecimenJarBlockEntityRenderer());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.SPECIMEN_JAR, RenderLayer.getTranslucent());
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.SPECIMEN_JAR, new SpecimenJarItemRenderer());

        ModelLoadingPlugin.register(context -> context.addModels(BugEggBlockEntityRenderer.MODEL_IDS));
        BlockEntityRendererFactories.register(ModBlockEntities.BUG_EGG_BE,
                context -> new BugEggBlockEntityRenderer());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BUG_EGG, RenderLayer.getCutout());
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> {
            EntityType<?> type = BugEggItem.getType(stack);
            SpawnEggItem egg = type == null ? null : SpawnEggItem.forEntity(type);
            return egg == null ? -1 : 0xFF000000 | egg.getColor(tintIndex);
        }, ModItems.BUG_EGG);

        BlockEntityRendererFactories.register(ModBlockEntities.TRAPPED_SKULL_BE, TrappedSkullBlockEntityRenderer::new);

        HandledScreens.register(ModScreenHandlers.GROWTH_CHAMBER_SCREEN_HANDLER, GrowthChamberScreen::new);

        HandledScreens.register(ModScreenHandlers.DECREE_SCREEN_HANDLER, DecreeScreen::new);

        BlockEntityRendererFactories.register(ModBlockEntities.ANT_COLONY_BE, AntColonyBlockEntityRenderer::new);


        FlashOverlay.register();
        FireWaveClient.register();
        ClientPlayNetworking.registerGlobalReceiver(MesmerizePayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                MesmerizeClientState.active = payload.active();
                MesmerizeClientState.targetEntityId = payload.targetEntityId();
                MesmerizeClientState.degreesPerSecond = payload.degreesPerSecond();
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            GenericBugFigurineRenderer.clearCache();
            MesmerizeClientState.active = false;
            MesmerizeClientState.targetEntityId = -1;
            MesmerizeClientState.lastFrameTimeNanos = -1;
        });
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> {
            CaddisflyCocoonItem.CocoonData data = stack.get(ModDataComponentTypes.COCOON);
            if (tintIndex <= 0) {
                return -1; // layer0, base texture, never tinted
            }
            if (data == null || tintIndex > data.segments().size()) {
                return 0xFFB921 | 0xFF000000; // unfilled material slot — gold to match the base item
            }
            return data.segments().get(tintIndex - 1).getColor() | 0xFF000000;
        }, ModItems.CADDISFLY_COCOON);

        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> {
            CaddisflyCocoonItem.CocoonData data = stack.get(ModDataComponentTypes.COCOON);
            if (tintIndex <= 0) {
                return -1; // layer0, base texture, never tinted
            }
            if (data == null || tintIndex > data.segments().size()) {
                return 0xFFB921 | 0xFF000000; // unfilled material slot — gold to match the base item
            }
            return data.segments().get(tintIndex - 1).getColor() | 0xFF000000;
        }, ModItems.CADDISFLY_FLUTE);

        GenericBugFigurineRenderer figurineRenderer = new GenericBugFigurineRenderer();
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.GENERIC_ARTHROPOD_FIGURINE, figurineRenderer);
        for (Item item : BugRegistry.items()) {
            BuiltinItemRendererRegistry.INSTANCE.register(item, figurineRenderer);
        }
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                GenericBugFigurineRenderer.clearCache());
    }
}