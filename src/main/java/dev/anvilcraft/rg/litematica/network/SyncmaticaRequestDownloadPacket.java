package dev.anvilcraft.rg.litematica.network;

import dev.anvilcraft.lib.v2.network.packet.IServerboundPacket;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaServerManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public record SyncmaticaRequestDownloadPacket(UUID id) implements IServerboundPacket {
    public static final Type<SyncmaticaRequestDownloadPacket> TYPE = new Type<>(LitematicaRG.id("syncmatica_request_download"));
    public static final StreamCodec<ByteBuf, SyncmaticaRequestDownloadPacket> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC,
        SyncmaticaRequestDownloadPacket::id,
        SyncmaticaRequestDownloadPacket::new
    );

    @Override
    public void handleOnServer(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            SyncmaticaServerManager.getInstance().handleDownloadRequest(serverPlayer, this.id);
        }
    }

    @Override
    public Type<SyncmaticaRequestDownloadPacket> type() {
        return TYPE;
    }
}
