package com.autocart;

import com.autocart.config.AutoCartConfig;
import com.autocart.core.AutoCartController;
import com.autocart.hud.StatusHudRenderer;
import com.autocart.keybind.KeybindManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Точка входа клиентского мода AutoCart для Minecraft 1.21.11 (Fabric).
 */
public final class AutoCartMod implements ClientModInitializer {
    public static final String MOD_ID = "autocart";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static AutoCartConfig config;
    private static AutoCartController controller;

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    public static AutoCartConfig getConfig() {
        return config;
    }

    public static AutoCartController getController() {
        return controller;
    }

    @Override
    public void onInitializeClient() {
        config = AutoCartConfig.load();
        controller = new AutoCartController(config);

        KeybindManager.register(controller, config);
        StatusHudRenderer.register(controller, config);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KeybindManager.handleInput(client, controller, config);
            controller.tick(client);
        });

        LOGGER.info("AutoCart успешно инициализирован (Minecraft 1.21.11, Fabric).");
    }
}
