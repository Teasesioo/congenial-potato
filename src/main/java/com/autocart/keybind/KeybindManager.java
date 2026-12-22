package com.autocart.keybind;

import com.autocart.AutoCartMod;
import com.autocart.config.AutoCartConfig;
import com.autocart.core.AutoCartController;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Регистрация и обработка горячих клавиш с актуальным API Minecraft 1.21.11 (KeyBinding.Category).
 */
public final class KeybindManager {
    private static final double[] RANGE_PRESETS = {8.0, 12.0, 16.0, 20.0};

    private static KeyBinding.Category category;
    private static KeyBinding toggleKey;
    private static KeyBinding cycleRangeKey;
    private static KeyBinding reloadConfigKey;

    private KeybindManager() {
    }

    public static void register(AutoCartController controller, AutoCartConfig config) {
        category = KeyBinding.Category.create(AutoCartMod.id("general"));

        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autocart.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                category
        ));

        cycleRangeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autocart.cycle_range",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                category
        ));

        reloadConfigKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autocart.reload_config",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                category
        ));
    }

    public static void handleInput(MinecraftClient client, AutoCartController controller, AutoCartConfig config) {
        while (toggleKey.wasPressed()) {
            controller.toggle(client);
        }

        while (cycleRangeKey.wasPressed()) {
            double nextRange = getNextRange(config.maxTargetRange);
            config.maxTargetRange = nextRange;
            config.save();
            if (client.player != null) {
                client.player.sendMessage(
                        Text.translatable("text.autocart.range_changed", String.format("%.1f", nextRange)),
                        true
                );
            }
        }

        while (reloadConfigKey.wasPressed()) {
            config.reloadFromDisk();
            if (client.player != null) {
                client.player.sendMessage(Text.translatable("text.autocart.config_reloaded"), true);
            }
        }
    }

    private static double getNextRange(double current) {
        for (double preset : RANGE_PRESETS) {
            if (preset > current + 0.1) {
                return preset;
            }
        }
        return RANGE_PRESETS[0];
    }
}
