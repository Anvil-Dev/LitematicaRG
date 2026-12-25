package dev.anvilcraft.rg.litematica;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.lib.v2.network.register.NetworkRegistrar;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaServerManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

@Mod(LitematicaRG.MODID)
public class LitematicaRG {
    public static final String MODID = "litematica_rg";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LitematicaRG(@NotNull IEventBus modEventBus, @SuppressWarnings("unused") @NotNull ModContainer modContainer) {
        modEventBus.addListener(this::onRegisterPayloads);
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
    }

    private void onRegisterPayloads(@NotNull RegisterPayloadHandlersEvent event) {
        NetworkRegistrar.register(event.registrar(MODID).optional(), MODID);
    }

    private void onServerStarting(@NotNull ServerStartingEvent event) {
        SyncmaticaServerManager.getInstance().onServerStarting(event.getServer());
    }

    private void onServerStopped(@NotNull ServerStoppedEvent event) {
        SyncmaticaServerManager.getInstance().onServerStopped();
    }

    private void onPlayerLoggedIn(@NotNull PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            SyncmaticaServerManager.getInstance().syncAllToPlayer(serverPlayer);
        }
    }

    public static @NotNull Identifier id(@NotNull String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
