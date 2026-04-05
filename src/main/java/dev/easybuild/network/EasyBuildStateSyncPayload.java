package dev.easybuild.network;

import dev.easybuild.EasyBuildMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client → server mirror of {@link dev.easybuild.client.ShapeBuildState} (mode, first corner, {@linkplain
 * dev.easybuild.client.ShapeBuildState.BuildChainKind chain} ordinal) so the server can suppress vanilla dig/use while a
 * quick-build session is in progress.
 */
public record EasyBuildStateSyncPayload(
        int modeId, boolean hasStart, BlockPos anchorPos, int anchorSourceOrdinal)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<EasyBuildStateSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(EasyBuildMod.MOD_ID, "state_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EasyBuildStateSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    EasyBuildStateSyncPayload::modeId,
                    ByteBufCodecs.BOOL,
                    EasyBuildStateSyncPayload::hasStart,
                    BlockPos.STREAM_CODEC,
                    EasyBuildStateSyncPayload::anchorPos,
                    ByteBufCodecs.VAR_INT,
                    EasyBuildStateSyncPayload::anchorSourceOrdinal,
                    EasyBuildStateSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
