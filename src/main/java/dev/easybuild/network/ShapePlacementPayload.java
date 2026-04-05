package dev.easybuild.network;

import dev.easybuild.EasyBuildMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ShapePlacementPayload(
        int modeId,
        BlockPos anchor,
        BlockPos target,
        BlockPos clickedBlock,
        int directionId,
        int handId)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ShapePlacementPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(EasyBuildMod.MOD_ID, "shape_place"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShapePlacementPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            ShapePlacementPayload::modeId,
            BlockPos.STREAM_CODEC,
            ShapePlacementPayload::anchor,
            BlockPos.STREAM_CODEC,
            ShapePlacementPayload::target,
            BlockPos.STREAM_CODEC,
            ShapePlacementPayload::clickedBlock,
            ByteBufCodecs.VAR_INT,
            ShapePlacementPayload::directionId,
            ByteBufCodecs.VAR_INT,
            ShapePlacementPayload::handId,
            ShapePlacementPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
