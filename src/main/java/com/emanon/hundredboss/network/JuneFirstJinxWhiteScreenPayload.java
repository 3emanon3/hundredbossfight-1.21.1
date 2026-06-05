package com.emanon.hundredboss.network;

import com.emanon.hundredboss.HundredBossFight;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record JuneFirstJinxWhiteScreenPayload(int ticks) implements CustomPacketPayload {
    public static final Type<JuneFirstJinxWhiteScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HundredBossFight.MODID, "junefirstjinx_white_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JuneFirstJinxWhiteScreenPayload> STREAM_CODEC = CustomPacketPayload.codec(
            JuneFirstJinxWhiteScreenPayload::write,
            JuneFirstJinxWhiteScreenPayload::new);

    private JuneFirstJinxWhiteScreenPayload(RegistryFriendlyByteBuf buffer) {
        this(buffer.readVarInt());
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.ticks);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
