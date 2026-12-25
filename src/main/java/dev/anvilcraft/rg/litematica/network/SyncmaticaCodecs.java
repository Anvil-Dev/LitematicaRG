package dev.anvilcraft.rg.litematica.network;

import dev.anvilcraft.rg.litematica.sync.SyncmaticaEntry;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

final class SyncmaticaCodecs {
    static final StreamCodec<ByteBuf, SyncmaticaEntry> ENTRY_CODEC = new StreamCodec<>() {
        @Override
        public SyncmaticaEntry decode(ByteBuf buf) {
            var id = UUIDUtil.STREAM_CODEC.decode(buf);
            String name = ByteBufCodecs.STRING_UTF8.decode(buf);
            String owner = ByteBufCodecs.STRING_UTF8.decode(buf);
            String dim = ByteBufCodecs.STRING_UTF8.decode(buf);
            BlockPos origin = BlockPos.STREAM_CODEC.decode(buf);
            Rotation rot = Rotation.values()[Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, Rotation.values().length - 1)];
            Mirror mirror = Mirror.values()[Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, Mirror.values().length - 1)];
            long size = ByteBufCodecs.VAR_LONG.decode(buf);
            return new SyncmaticaEntry(id, name, owner, dim, origin, rot, mirror, size);
        }

        @Override
        public void encode(ByteBuf buf, SyncmaticaEntry value) {
            UUIDUtil.STREAM_CODEC.encode(buf, value.id());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.name());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.owner());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.dimension());
            BlockPos.STREAM_CODEC.encode(buf, value.origin());
            ByteBufCodecs.VAR_INT.encode(buf, value.rotation().ordinal());
            ByteBufCodecs.VAR_INT.encode(buf, value.mirror().ordinal());
            ByteBufCodecs.VAR_LONG.encode(buf, value.fileSizeBytes());
        }
    };

    private SyncmaticaCodecs() {
    }
}
