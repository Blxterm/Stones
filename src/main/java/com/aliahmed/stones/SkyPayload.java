package com.aliahmed.stones;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SkyPayload(boolean on) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SkyPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(StonesMod.MOD_ID, "sky"));
    public static final StreamCodec<FriendlyByteBuf, SkyPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, SkyPayload::on, SkyPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
