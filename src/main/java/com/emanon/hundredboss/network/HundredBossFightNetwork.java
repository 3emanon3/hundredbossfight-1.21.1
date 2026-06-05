package com.emanon.hundredboss.network;

import com.emanon.hundredboss.client.JuneFirstJinxClientEffects;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class HundredBossFightNetwork {
    private HundredBossFightNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        if (FMLEnvironment.dist == Dist.CLIENT) {
            registrar.playToClient(JuneFirstJinxWhiteScreenPayload.TYPE, JuneFirstJinxWhiteScreenPayload.STREAM_CODEC, (payload, context) -> {
                context.enqueueWork(() -> JuneFirstJinxClientEffects.showWhiteScreen(payload.ticks()));
            });
        } else {
            registrar.playToClient(JuneFirstJinxWhiteScreenPayload.TYPE, JuneFirstJinxWhiteScreenPayload.STREAM_CODEC, (payload, context) -> {
            });
        }
    }
}
