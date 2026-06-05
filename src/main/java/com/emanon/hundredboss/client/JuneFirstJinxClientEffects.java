package com.emanon.hundredboss.client;

import com.emanon.hundredboss.HundredBossFight;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = HundredBossFight.MODID, value = Dist.CLIENT)
public final class JuneFirstJinxClientEffects {
    private static int whiteScreenTicks;
    private static int fovLockTicks;

    private JuneFirstJinxClientEffects() {
    }

    public static void showWhiteScreen(int ticks) {
        whiteScreenTicks = Math.max(whiteScreenTicks, ticks);
        fovLockTicks = Math.max(fovLockTicks, ticks + 10);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (whiteScreenTicks > 0) {
            whiteScreenTicks--;
        }
        if (fovLockTicks > 0) {
            fovLockTicks--;
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Pre event) {
        if (whiteScreenTicks <= 0) {
            return;
        }

        event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), 0xFFFFFFFF);
    }

    @SubscribeEvent
    public static void onComputeFovModifier(ComputeFovModifierEvent event) {
        if (fovLockTicks > 0) {
            event.setNewFovModifier(1.0F);
        }
    }
}
