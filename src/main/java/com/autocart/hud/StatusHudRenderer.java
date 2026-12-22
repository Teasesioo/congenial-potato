package com.autocart.hud;

import com.autocart.AutoCartMod;
import com.autocart.config.AutoCartConfig;
import com.autocart.core.AutoCartController;
import com.autocart.core.CartState;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Отображение текущего статуса AutoCart на экране через HudElementRegistry
 * (замена устаревшему HudRenderCallback в Minecraft 1.21.9+).
 */
public final class StatusHudRenderer {

    private StatusHudRenderer() {
    }

    public static void register(AutoCartController controller, AutoCartConfig config) {
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                AutoCartMod.id("status_hud"),
                (drawContext, tickCounter) -> render(drawContext, controller, config)
        );
    }

    private static void render(DrawContext context, AutoCartController controller, AutoCartConfig config) {
        if (!config.showHud) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) {
            return;
        }

        TextRenderer tr = client.textRenderer;
        CartState state = controller.getState();

        String line1 = "AutoCart: " + state.getDisplayName();
        String line2 = "Цель: " + controller.getTargetName()
                + " | Дист: " + String.format("%.1f", config.maxTargetRange) + "м";
        String line3 = controller.getLastDetail();

        int maxWidth = Math.max(tr.getWidth(line1), Math.max(tr.getWidth(line2), tr.getWidth(line3)));
        int x = config.hudX;
        int y = config.hudY;
        int padding = 5;
        int lineHeight = 11;
        int boxWidth = maxWidth + padding * 2;
        int boxHeight = lineHeight * 3 + padding * 2;

        // Полупрозрачный фон с цветной полоской статуса слева
        context.fill(x, y, x + boxWidth, y + boxHeight, 0xAA14141A);
        context.fill(x, y, x + 2, y + boxHeight, state.getColor());

        int textX = x + padding + 2;
        context.drawTextWithShadow(tr, Text.literal(line1), textX, y + padding, state.getColor());
        context.drawTextWithShadow(tr, Text.literal(line2), textX, y + padding + lineHeight, 0xFFE0E0E0);
        context.drawTextWithShadow(tr, Text.literal(line3), textX, y + padding + lineHeight * 2, 0xFFB0B0B0);
    }
}
