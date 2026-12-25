package dev.anvilcraft.rg.litematica.network;

import dev.anvilcraft.lib.v2.network.packet.IClientboundPacket;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaClientManager;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaEntry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public record SyncmaticaPlacementSyncPacket(List<SyncmaticaEntry> entries) implements IClientboundPacket {
    public static final Type<SyncmaticaPlacementSyncPacket> TYPE = new Type<>(LitematicaRG.id("syncmatica_placement_sync"));
    public static final StreamCodec<ByteBuf, SyncmaticaPlacementSyncPacket> STREAM_CODEC = StreamCodec.composite(
        SyncmaticaCodecs.ENTRY_CODEC.apply(ByteBufCodecs.list()),
        SyncmaticaPlacementSyncPacket::entries,
        SyncmaticaPlacementSyncPacket::new
    );

    @Override
    public void handleOnClient(Player player) {
        SyncmaticaClientManager.getInstance().updateEntries(this.entries);
    }

    @Override
    public Type<SyncmaticaPlacementSyncPacket> type() {
        return TYPE;
    }
}
