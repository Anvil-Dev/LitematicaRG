package dev.anvilcraft.rg.litematica.network;

import dev.anvilcraft.lib.v2.network.packet.IClientboundPacket;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaClientManager;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaEntry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

public record SyncmaticaDownloadPacket(SyncmaticaEntry entry, byte[] fileBytes) implements IClientboundPacket {
    public static final Type<SyncmaticaDownloadPacket> TYPE = new Type<>(LitematicaRG.id("syncmatica_download"));
    public static final StreamCodec<ByteBuf, SyncmaticaDownloadPacket> STREAM_CODEC = StreamCodec.composite(
        SyncmaticaCodecs.ENTRY_CODEC,
        SyncmaticaDownloadPacket::entry,
        ByteBufCodecs.BYTE_ARRAY,
        SyncmaticaDownloadPacket::fileBytes,
        SyncmaticaDownloadPacket::new
    );

    @Override
    public void handleOnClient(Player player) {
        SyncmaticaClientManager.getInstance().handleDownloaded(this.entry, this.fileBytes);
    }

    @Override
    public Type<SyncmaticaDownloadPacket> type() {
        return TYPE;
    }
}
