package dev.anvilcraft.rg.litematica;

import dev.anvilcraft.rg.api.RGEnvironment;
import dev.anvilcraft.rg.api.Rule;
import dev.anvilcraft.rg.api.server.RGServerRules;

@RGServerRules(value = LitematicaRG.MODID, languages = {"zh_cn", "en_us"})
public class LitematicaServerRules {
    @Rule(env = RGEnvironment.SERVER, categories = {"syncmatica"})
    public static boolean enableSyncmatica = true;

    @Rule(env = RGEnvironment.SERVER, categories = {"syncmatica"}, min = "64", max = "16384")
    public static int syncmaticaMaxFileSizeKb = 2048;

    @Rule(env = RGEnvironment.SERVER, categories = {"paste"})
    public static boolean allowSchematicPaste = true;

    @Rule(env = RGEnvironment.SERVER, categories = {"paste"}, min = "0", max = "4")
    public static int pastePermissionLevel = 2;

    @Rule(env = RGEnvironment.SERVER, categories = {"paste"}, min = "64", max = "32768")
    public static int pasteBlocksPerTick = 4096;
}
