package dev.anvilcraft.rg.litematica;

import dev.anvilcraft.rg.api.RGEnvironment;
import dev.anvilcraft.rg.api.Rule;
import dev.anvilcraft.rg.api.client.RGClientRules;

@RGClientRules(LitematicaRG.MODID)
public class LitematicaClientRules {
    @Rule(env = RGEnvironment.CLIENT, categories = {"rendering"})
    public static boolean enableRendering = true;

    @Rule(env = RGEnvironment.CLIENT, categories = {"rendering"})
    public static boolean renderBlocksAsTranslucent = true;

    @Rule(env = RGEnvironment.CLIENT, categories = {"rendering"}, min = "0.05", max = "1.0")
    public static double ghostBlockAlpha = 0.65;

    @Rule(env = RGEnvironment.CLIENT, categories = {"rendering"})
    public static boolean renderSchematicOverlay = true;

    @Rule(
        env = RGEnvironment.CLIENT,
        categories = {"rendering"},
        onlyAllowed = true,
        allowed = {"ALL", "SINGLE_LAYER", "LAYER_RANGE", "ALL_BELOW", "ALL_ABOVE"}
    )
    public static String layerMode = "ALL";

    @Rule(
        env = RGEnvironment.CLIENT,
        categories = {"rendering"},
        onlyAllowed = true,
        allowed = {"Y", "X", "Z"}
    )
    public static String layerAxis = "Y";

    @Rule(env = RGEnvironment.CLIENT, categories = {"rendering"}, min = "-64", max = "320")
    public static int layerSingle = 64;

    @Rule(env = RGEnvironment.CLIENT, categories = {"rendering"}, min = "-64", max = "320")
    public static int layerRangeMin = 0;

    @Rule(env = RGEnvironment.CLIENT, categories = {"rendering"}, min = "-64", max = "320")
    public static int layerRangeMax = 128;

    @Rule(env = RGEnvironment.CLIENT, categories = {"generic"})
    public static boolean easyPlaceMode = false;

    @Rule(env = RGEnvironment.CLIENT, categories = {"generic"})
    public static boolean easyPlaceReplaceableOnly = true;

    @Rule(env = RGEnvironment.CLIENT, categories = {"generic"})
    public static boolean pickBlockEnabled = true;

    @Rule(env = RGEnvironment.CLIENT, categories = {"generic"})
    public static String toolItemId = "minecraft:stick";

    @Rule(env = RGEnvironment.CLIENT, categories = {"hud"})
    public static boolean showMaterialListHud = false;

    @Rule(env = RGEnvironment.CLIENT, categories = {"hud"}, min = "3", max = "24")
    public static int materialListHudMaxLines = 12;

    @Rule(env = RGEnvironment.CLIENT, categories = {"colors"})
    public static String areaSelectionColor = "#FF38BDF8";

    @Rule(env = RGEnvironment.CLIENT, categories = {"colors"})
    public static String placementBoxColor = "#FF4ADE80";

    @Rule(env = RGEnvironment.CLIENT, categories = {"colors"})
    public static String verifierErrorColor = "#FFEF4444";
}
