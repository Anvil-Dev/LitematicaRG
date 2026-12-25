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

public record SyncmaticaRemovePacket(UUID id) implements IServerboundPacket {
    public static final Type<SyncmaticaRemovePacket> TYPE = new Type<>(LitematicaRG.id("syncmatica_remove"));
    public static final StreamCodec<ByteBuf, SyncmaticaRemovePacket> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC,
        SyncmaticaRemovePacket::id,
        SyncmaticaRemovePacket::new
    );

    @Override
    public void handleOnServer(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            SyncmaticaServerManager.getInstance().handleRemove(serverPlayer, this.id);
        }
    }

    @Override
    public Type<SyncmaticaRemovePacket> type() {
        return TYPE;
    }
}
