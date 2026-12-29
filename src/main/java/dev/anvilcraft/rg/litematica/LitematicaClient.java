package dev.anvilcraft.rg.litematica;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anvilcraft.rg.api.RGRule;
import dev.anvilcraft.rg.api.client.gui.RGConfigScreen;
import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.api.client.keybind.ChordKeybind;
import dev.anvilcraft.rg.api.client.keybind.KeyContext;
import dev.anvilcraft.rg.api.client.keybind.RGKeybindManager;
import dev.anvilcraft.rg.api.client.keybind.TriggerMode;
import dev.anvilcraft.rg.client.RollingGateClient;
import dev.anvilcraft.rg.litematica.analysis.MaterialListManager;
import dev.anvilcraft.rg.litematica.gui.AreaSelectionScreen;
import dev.anvilcraft.rg.litematica.gui.LitematicaMainScreen;
import dev.anvilcraft.rg.litematica.gui.MaterialListScreen;
import dev.anvilcraft.rg.litematica.gui.PlacementManagerScreen;
import dev.anvilcraft.rg.litematica.gui.SchematicVerifierScreen;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.render.LitematicaProjectionManager;
import dev.anvilcraft.rg.litematica.render.LitematicaWorldOverlay;
import dev.anvilcraft.rg.litematica.selection.AreaSelectionManager;
import dev.anvilcraft.rg.litematica.selection.LayerMode;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaClientManager;
import dev.anvilcraft.rg.litematica.tool.EasyPlaceHandler;
import dev.anvilcraft.rg.litematica.tool.ToolController;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.NotNull;

@Mod(value = LitematicaRG.MODID, dist = Dist.CLIENT)
public class LitematicaClient {
    public LitematicaClient(@NotNull IEventBus modEventBus, @NotNull ModContainer modContainer) {
        RGConfigScreen.registerForMod(modContainer, LitematicaRG.MODID);
        AreaSelectionManager.getInstance().load();

        registerKeybinds();
        LitematicaProjectionManager.getInstance().init();
        LitematicaWorldOverlay.register();
        ToolController.getInstance().init();
        EasyPlaceHandler.getInstance().init();

        modEventBus.addListener(this::onRegisterHudLayers);
        NeoForge.EVENT_BUS.addListener(this::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(this::onLoggingOut);
    }

    private void onRegisterHudLayers(@NotNull RegisterHudLayersEvent event) {
        event.registerAboveAll(MaterialListManager.HUD_LAYER_ID, MaterialListManager.getInstance());
    }

    private void onLoggingIn(@NotNull ClientPlayerNetworkEvent.LoggingIn event) {
        PlacementManager.getInstance().ensureLoaded();
    }

    private void onLoggingOut(@NotNull ClientPlayerNetworkEvent.LoggingOut event) {
        SyncmaticaClientManager.getInstance().clear();
    }

    @SuppressWarnings("unchecked")
    public static boolean toggleBooleanRule(@NotNull String ruleKey, @NotNull String fallbackLabel) {
        RGRule<?> rule = RollingGateClient.CLIENT_RULE_MANAGER.getRule(ruleKey);
        if (rule != null && rule.type() == Boolean.class) {
            boolean next = !Boolean.TRUE.equals(rule.getValue());
            RollingGateClient.CLIENT_RULE_MANAGER.setRuleValue((RGRule<Boolean>) rule, next);
            RGClientNotifier.notifyRule(rule, next);
            return next;
        }
        RGClientNotifier.notifyToggle(fallbackLabel, false);
        return false;
    }

    private static void registerKeybinds() {
        RGKeybindManager mgr = RGKeybindManager.getInstance();

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":open_main_menu")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.open_main_menu", "Open Main Menu"))
            .defaultKeys(InputConstants.KEY_M)
            .context(KeyContext.INGAME)
            .triggerMode(TriggerMode.PRESS)
            .onTrigger(() -> Minecraft.getInstance().gui.setScreen(new LitematicaMainScreen(null)))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":open_config")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.open_config", "Open Config"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_C)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> Minecraft.getInstance().gui.setScreen(RGConfigScreen.openNamespace(null, LitematicaRG.MODID)))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":open_material_list")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.open_material_list", "Open Material List"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_L)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> Minecraft.getInstance().gui.setScreen(new MaterialListScreen(null)))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":open_verifier")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.open_verifier", "Open Schematic Verifier"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_V)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> Minecraft.getInstance().gui.setScreen(new SchematicVerifierScreen(null)))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":open_placements")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.open_placements", "Open Placement Manager"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_P)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> Minecraft.getInstance().gui.setScreen(new PlacementManagerScreen(null)))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":open_area_selections")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.open_area_selections", "Open Area Selections"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_U)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> Minecraft.getInstance().gui.setScreen(new AreaSelectionScreen(null)))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":toggle_rendering")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.toggle_rendering", "Toggle Schematic Rendering"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_R)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> toggleBooleanRule("enable_rendering", "Schematic Rendering"))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":toggle_easy_place")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.toggle_easy_place", "Toggle Easy Place"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_Y)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> toggleBooleanRule("easy_place_mode", "Easy Place"))
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":open_tool_wheel")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.open_tool_wheel", "Open Tool Mode Wheel"))
            .defaultKeys(InputConstants.KEY_M, InputConstants.KEY_K)
            .context(KeyContext.INGAME)
            .ordered(true)
            .onTrigger(() -> ToolController.getInstance().openToolWheel())
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":layer_next")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.layer_next", "Layer Up"))
            .defaultKeys(InputConstants.KEY_PAGEUP)
            .context(KeyContext.INGAME)
            .onTrigger(() -> {
                LayerMode.moveLayer(1);
                LitematicaProjectionManager.getInstance().invalidateAll();
                RGClientNotifier.actionBar("Layer: " + LitematicaClientRules.layerSingle);
            })
            .build());

        mgr.register(ChordKeybind.builder(LitematicaRG.MODID + ":layer_prev")
            .namespace(LitematicaRG.MODID)
            .displayName(Component.translatableWithFallback("litematica_rg.keybind.layer_prev", "Layer Down"))
            .defaultKeys(InputConstants.KEY_PAGEDOWN)
            .context(KeyContext.INGAME)
            .onTrigger(() -> {
                LayerMode.moveLayer(-1);
                LitematicaProjectionManager.getInstance().invalidateAll();
                RGClientNotifier.actionBar("Layer: " + LitematicaClientRules.layerSingle);
            })
            .build());
    }
}
