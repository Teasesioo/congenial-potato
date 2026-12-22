package com.autocart.inventory;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.registry.tag.ItemTags;

import java.util.ArrayList;
import java.util.List;

/**
 * Проверка наличия необходимых предметов и безопасное переключение слотов хотбара.
 */
public final class InventoryManager {
    private static final int HOTBAR_SIZE = 9;

    public record InventoryCheckResult(
            boolean ready,
            int bowSlot,
            int railSlot,
            int tntCartSlot,
            boolean hasArrows,
            List<String> missingItems
    ) {
    }

    /**
     * Проверяет наличие лука, стрел, рельс и TNT-вагонетки.
     */
    public InventoryCheckResult checkRequiredItems(ClientPlayerEntity player) {
        PlayerInventory inv = player.getInventory();
        int bowSlot = findBowSlot(inv);
        int railSlot = findRailSlot(inv);
        int cartSlot = findTntMinecartSlot(inv);
        boolean hasArrows = player.getAbilities().creativeMode || hasAnyArrow(inv);

        List<String> missing = new ArrayList<>();
        if (bowSlot == -1) {
            missing.add("лук");
        }
        if (!hasArrows) {
            missing.add("стрелы");
        }
        if (railSlot == -1) {
            missing.add("рельсы");
        }
        if (cartSlot == -1) {
            missing.add("TNT-вагонетка");
        }

        return new InventoryCheckResult(missing.isEmpty(), bowSlot, railSlot, cartSlot, hasArrows, missing);
    }

    public int findBowSlot(PlayerInventory inv) {
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof BowItem) {
                return i;
            }
        }
        return -1;
    }

    public int findRailSlot(PlayerInventory inv) {
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem
                    && blockItem.getBlock() instanceof AbstractRailBlock) {
                return i;
            }
        }
        return -1;
    }

    public int findTntMinecartSlot(PlayerInventory inv) {
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.isOf(Items.TNT_MINECART)) {
                return i;
            }
        }
        return -1;
    }

    public boolean hasAnyArrow(PlayerInventory inv) {
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.isIn(ItemTags.ARROWS)) {
                return true;
            }
        }
        return false;
    }

    public int getSelectedSlot(ClientPlayerEntity player) {
        return player.getInventory().getSelectedSlot();
    }

    public boolean selectSlot(ClientPlayerEntity player, int slot) {
        if (slot < 0 || slot >= HOTBAR_SIZE) {
            return false;
        }
        PlayerInventory inv = player.getInventory();
        if (inv.getSelectedSlot() != slot) {
            inv.setSelectedSlot(slot);
        }
        return true;
    }
}
