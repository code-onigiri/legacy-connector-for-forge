package dev.modding.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge;
import dev.modding.legacyconnector.v1_7_10.bridge.TileEntityBridge;

/** Client-only registrations for 1.7.10 content (screens, tile entity renderers, special item renderers). */
public final class Client1710 {
    private Client1710() {}

    // Forge asks for extensions in Item's constructor, before the render dispatchers exist.
    public static final IClientItemExtensions ITEM_EXTENSIONS = new IClientItemExtensions() {
        private LegacyItemRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new LegacyItemRenderer();
            return renderer;
        }
    };

    public static void register(IEventBus modBus) {
        modBus.addListener(ClientGui::onClientSetup);
        LegacyFontLines.register(modBus);
        modBus.addListener(LegacyDepthMaskShader::register);
        modBus.addListener(LegacySkyFogShader::register);
        dev.modding.legacyconnector.core.glsl.FixedFunctionPrograms.install(modBus);
        // an older mod's GLSL reads its own glFog parameters as gl_Fog (the frame's fog where it set none)
        dev.modding.legacyconnector.core.glsl.LegacyGlFog.source(false, () -> {
            LegacyFog.WorldFog own = LegacyFog.worldFog();
            return own == null ? null : new dev.modding.legacyconnector.core.glsl.LegacyGlFog.Params(own.start(), own.end(), own.density());
        });
        modBus.addListener((net.minecraftforge.client.event.RegisterKeyMappingsEvent e) -> {
            for (var key : legacyconnector.v1_7_10.net.minecraft.client.settings.KeyBinding.mcc$registered()) {
                try {
                    e.register(key.mcc$modern());
                } catch (RuntimeException ex) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Keys").warn("Could not register key binding {}", key.getKeyDescription(), ex);
                }
            }
            legacyconnector.v1_7_10.net.minecraft.client.settings.KeyBinding.mcc$mappingsCollected();
        });
        modBus.addListener(Client1710::onRegisterRenderers);
        modBus.addListener((net.minecraftforge.client.event.sound.SoundEngineLoadEvent e) -> {
            // 1.7.10 fired SoundSetupEvent and SoundLoadEvent each time its sound system (re)started
            LegacySoundSources.engineReloaded(e.getEngine());
            boolean loaded = LegacySoundSources.engineLoaded();
            var manager = legacyconnector.v1_7_10.net.minecraft.client.audio.SoundManager.INSTANCE;
            manager.mcc$engineLoaded(loaded);
            if (!loaded) return;
            var bus = legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS;
            try {
                bus.post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.sound.SoundSetupEvent(manager));
                bus.post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.sound.SoundLoadEvent(manager));
            } catch (RuntimeException | LinkageError ex) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/SoundSystem").error("A legacy sound load handler failed", ex);
            }
        });
        LegacyParticles.register();
        LegacyMusic.register();
        ClientSelfTest.register();
        RemoteControl.register();
        if (dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.any()) { // development aid: the hook mixins inject with require = 0, so a miss is silent
            int[] ticks = {0};
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
                if (++ticks[0] != 200) return; // the renderers exist by now
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Coremods").info("1.12.2 coremod mixins on the client: {}",
                        dev.modding.legacyconnector.v1_12_2.bridge.CoremodMixinCheck1122.report(true));
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Coremods").info("1.7.10 coremod mixins on the client: {}",
                        dev.modding.legacyconnector.v1_7_10.bridge.CoremodMixinCheck1710.report(true));
            });
        }
        ScreenEvents1710.register();
        RenderEvents1710.register();
        FirstPersonPose.register();
        LegacyKeyConflicts.register();
        LegacyArmorLayer.registerOverlayHiding();
        HudEvents1710.register();
        ClientCommands1710.register();
        modBus.addListener((net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent e) ->
                e.register(dev.modding.legacyconnector.v1_7_10.dimension.LegacyDimensions.EFFECTS, new LegacyDimensionEffects()));
        modBus.addListener((net.minecraftforge.client.event.TextureStitchEvent.Post e) -> {
            if (!e.getAtlas().location().equals(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)) return;
            AtlasUV.invalidate();
            TextureAlpha.clear(); // the block atlas is stitched again on every resource reload
            DisplayLists.clearBaked(); // baked display lists hold atlas coordinates
            dev.modding.legacyconnector.v1_7_10.Assets1710.postStitched();
        });
        modBus.addListener(Client1710::onRegisterItemColors);
        modBus.addListener(Client1710::onRegisterBlockColors);
        modBus.addListener(Client1710::onModifyBaking);
        SharedItemModels.register(modBus);
        modBus.addListener(Client1710::onAddLayers);
    }

    /** Legacy armor is drawn by its own layer on players and humanoid mobs. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        // nothing to add when no 1.7.10-family mod is installed: the renderers stay exactly as vanilla and other mods built them
        if (!dev.modding.legacyconnector.core.LegacyMods.hasFamily("1.7.10")) return;
        for (var skin : event.getSkins()) {
            var renderer = event.getSkin(skin);
            if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer player) {
                player.addLayer(new LegacyArmorLayer(player));
                player.addLayer(new LegacyPlayerSpecialsLayer(player));
            }
        }
        for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            var renderer = event.getRenderer((net.minecraft.world.entity.EntityType) type);
            if (renderer instanceof net.minecraft.client.renderer.entity.HumanoidMobRenderer humanoid) {
                humanoid.addLayer(new LegacyArmorLayer(humanoid));
            } else if (renderer instanceof net.minecraft.client.renderer.entity.ArmorStandRenderer stand) {
                // armor stands show legacy armor too (1.7.10 had none, but players put legacy suits and armor on them)
                stand.addLayer(new LegacyArmorLayer(stand));
            }
        }
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (TileEntityBridge.type() != null) event.registerBlockEntityRenderer(TileEntityBridge.type(), ctx -> new LegacyBlockEntityRenderer());
        for (var type : dev.modding.legacyconnector.v1_7_10.entity.LegacyHosts.allTypes()) {
            @SuppressWarnings("unchecked")
            var t = (net.minecraft.world.entity.EntityType<net.minecraft.world.entity.Entity>) type;
            event.registerEntityRenderer(t, LegacyEntityRenderer::new);
        }
    }

    /** Blocks drawn by a legacy ISimpleBlockRenderingHandler get a model that runs it (see IsbrhBlockModel). */
    private static void onModifyBaking(net.minecraftforge.client.event.ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        int replaced = 0;
        for (Block block : dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.modBlocks()) {
            if (block.mcc$modern == null) continue;
            int renderId;
            try {
                renderId = block.getRenderType();
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            // a mod's handler, or 1.7.10's own renderer of a vanilla render type that no static model can show (panes)
            var builtIn = legacyconnector.v1_7_10.cpw.mods.fml.client.registry.RenderingRegistry.mcc$blockHandler(renderId) == null
                    ? VanillaBlockRenderers.forBlock(block, renderId) : null;
            if (builtIn == null && legacyconnector.v1_7_10.cpw.mods.fml.client.registry.RenderingRegistry.mcc$blockHandler(renderId) == null) continue;
            var states = familyStates(block.mcc$modern);
            if (block.mcc$modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter a && a.deepVariant() != null) {
                states.addAll(familyStates(a.deepVariant().block())); // the deepslate ore variant is drawn by the same handler
            }
            for (var state : states) {
                var location = net.minecraft.client.renderer.block.BlockModelShaper.stateToModelLocation(state);
                var original = models.get(location);
                if (original == null || original instanceof IsbrhBlockModel) continue;
                var model = IsbrhBlockModel.create(original, block, renderId, builtIn);
                boolean deep = state.getBlock() instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter a && a.isDeepVariant();
                models.put(location, deep ? model.onDeepslate() : model);
                replaced++;
            }
        }
        if (replaced > 0) org.slf4j.LoggerFactory.getLogger("LegacyConnector/ISBRH").info("{} block states are drawn by legacy block renderers", replaced);
    }

    /** Blocks that colour themselves (leaves, grass, anything overriding colorMultiplier/getRenderColor) tint index 0 of their model. */
    private static void onRegisterBlockColors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Block event) {
        for (legacyconnector.v1_7_10.net.minecraft.block.Block block : dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.modBlocks()) {
            if (block.mcc$modern == null || !dev.modding.legacyconnector.v1_7_10.Assets1710.tinted(block)) continue;
            event.register((state, level, pos, tint) -> {
                try {
                    if (level != null && pos != null) {
                        return 0xFF000000 | block.colorMultiplier(dev.modding.legacyconnector.v1_7_10.bridge.BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ());
                    }
                    return 0xFF000000 | block.getRenderColor(dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.legacyMeta(state));
                } catch (RuntimeException | LinkageError e) {
                    // a tint getter that cannot answer block queries (Distant Horizons' LOD colours throw from getBlockState): the block's
                    // own colour for this state, not white, which would leave the grey leaf texture untinted
                    try {
                        return 0xFF000000 | block.getRenderColor(dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.legacyMeta(state));
                    } catch (RuntimeException | LinkageError e2) {
                        return 0xFFFFFFFF;
                    }
                }
            }, familyBlocks(block.mcc$modern));
        }
    }

    /** A legacy block's modern block and its flattened subtype blocks (see BlockFlattening1710). */
    private static net.minecraft.world.level.block.Block[] familyBlocks(net.minecraft.world.level.block.Block modern) {
        if (!(modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter a)) return new net.minecraft.world.level.block.Block[] {modern};
        return a.familyBlocks().toArray(net.minecraft.world.level.block.Block[]::new);
    }

    /** Every state of a legacy block, flattened subtype blocks included. */
    private static java.util.List<net.minecraft.world.level.block.state.BlockState> familyStates(net.minecraft.world.level.block.Block modern) {
        java.util.List<net.minecraft.world.level.block.state.BlockState> out = new java.util.ArrayList<>();
        for (var b : familyBlocks(modern)) out.addAll(b.getStateDefinition().getPossibleStates());
        return out;
    }

    /** Legacy items tinted per render pass (spawn eggs, dyed items): layer N of the item model is pass N. */
    private static final java.util.Set<String> TINT_FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static void onRegisterItemColors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
        for (Item item : ItemBridge.modItems()) {
            try {
                boolean tintedBlock = item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock ib && ib.mcc$block() != null
                        && dev.modding.legacyconnector.v1_7_10.Assets1710.tinted(ib.mcc$block());
                boolean colouredArmour = item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemArmor armour && armour.mcc$coloured();
                if (!tintedBlock && !colouredArmour && !dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.overrides(item, "getColorFromItemStack",
                        legacyconnector.v1_7_10.net.minecraft.item.ItemStack.class, int.class)) continue;
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            event.register((stack, tint) -> {
                try {
                    return 0xFF000000 | item.getColorFromItemStack(legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack), tint);
                } catch (RuntimeException | LinkageError e) {
                    // a failing colour answers white: say so once per item class, or a whole mod's items silently lose their tint
                    if (TINT_FAILED.add(item.getClass().getName())) {
                        org.slf4j.LoggerFactory.getLogger("LegacyConnector/Client").warn("Item colour of {} failed (items drawn white): {}", item.getClass().getName(), e.toString(), e);
                    }
                    return 0xFFFFFFFF;
                }
            }, item.mcc$variants.values().toArray(new net.minecraft.world.item.Item[0]));
        }
    }

    public static boolean isChestStyle(Block block) {
        try {
            return block.getRenderType() == 22;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
