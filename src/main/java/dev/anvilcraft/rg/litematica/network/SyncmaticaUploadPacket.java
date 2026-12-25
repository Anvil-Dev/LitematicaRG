package dev.anvilcraft.rg.litematica.network;

import dev.anvilcraft.lib.v2.network.packet.IServerboundPacket;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaEntry;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaServerManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record SyncmaticaUploadPacket(SyncmaticaEntry entry, byte[] fileBytes) implements IServerboundPacket {
    public static final Type<SyncmaticaUploadPacket> TYPE = new Type<>(LitematicaRG.id("syncmatica_upload"));
    public static final StreamCodec<ByteBuf, SyncmaticaUploadPacket> STREAM_CODEC = StreamCodec.composite(
        SyncmaticaCodecs.ENTRY_CODEC,
        SyncmaticaUploadPacket::entry,
        ByteBufCodecs.BYTE_ARRAY,
        SyncmaticaUploadPacket::fileBytes,
        SyncmaticaUploadPacket::new
    );

    @Override
    public void handleOnServer(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            SyncmaticaServerManager.getInstance().handleUpload(serverPlayer, this.entry, this.fileBytes);
        }
    }

    @Override
    public Type<SyncmaticaUploadPacket> type() {
        return TYPE;
    }
}
