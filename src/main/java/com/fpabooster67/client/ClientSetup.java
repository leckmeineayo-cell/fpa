package com.fpabooster67.client;

import com.fpabooster67.FpaBooster67;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Регистрирует кнопку переключения. Кнопка по умолчанию не назначена, игрок ставит её сам в настройках. */
@Mod.EventBusSubscriber(modid = FpaBooster67.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(OreHighlighter.TOGGLE_KEY);
    }
}
