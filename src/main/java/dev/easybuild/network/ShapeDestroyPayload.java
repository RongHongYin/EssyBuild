package dev.easybuild.network;

import dev.easybuild.EasyBuildMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ShapeDestroyPayload(int modeId, BlockPos anchor, BlockPos target) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ShapeDestroyPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(EasyBuildMod.MOD_ID, "shape_destroy"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShapeDestroyPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            ShapeDestroyPayload::modeId,
            BlockPos.STREAM_CODEC,
            ShapeDestroyPayload::anchor,
            BlockPos.STREAM_CODEC,
            ShapeDestroyPayload::target,
            ShapeDestroyPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
