package com.autocart.core;

import com.autocart.config.AutoCartConfig;
import com.autocart.inventory.InventoryManager;
import com.autocart.target.TargetFinder;
import com.autocart.world.AimHelper;
import com.autocart.world.RailPlacementFinder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Optional;

/**
 * Конечный автомат, управляющий последовательностью:
 * выбор лука -> выстрел -> поиск места под рельсы -> установка рельс -> установка TNT-вагонетки -> кулдаун.
 */
public final class AutoCartController {
    private final AutoCartConfig config;
    private final InventoryManager inventoryManager = new InventoryManager();
    private final TargetFinder targetFinder = new TargetFinder();
    private final AimHelper aimHelper = new AimHelper();
    private final RailPlacementFinder placementFinder = new RailPlacementFinder();

    private boolean enabled = false;
    private CartState state = CartState.OFF;
    private String lastDetail = "Ожидание запуска";

    private LivingEntity currentTarget;
    private RailPlacementFinder.PlacementCandidate currentPlacement;
    private BlockPos lastPlacedRailPos;

    private int previousSlot = -1;
    private int bowDrawTicks = 0;
    private int actionTimer = 0;
    private int missingItemsCooldown = 0;

    // Флаги защиты от повторного выполнения одного и того же действия в рамках цикла
    private boolean bowShotDone = false;
    private boolean railPlacedDone = false;
    private boolean cartPlacedDone = false;

    public AutoCartController(AutoCartConfig config) {
        this.config = config;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public CartState getState() {
        return state;
    }

    public String getLastDetail() {
        return lastDetail;
    }

    public String getTargetName() {
        return currentTarget != null && currentTarget.isAlive()
                ? currentTarget.getName().getString()
                : "нет";
    }

    public void toggle(MinecraftClient client) {
        if (enabled) {
            disable(client);
            if (client.player != null) {
                client.player.sendMessage(Text.translatable("text.autocart.disabled"), true);
            }
        } else {
            enabled = true;
            resetCycle(client, false);
            state = CartState.IDLE;
            lastDetail = "Поиск цели...";
            if (client.player != null) {
                client.player.sendMessage(
                        Text.translatable("text.autocart.enabled", String.format("%.1f", config.maxTargetRange)),
                        true
                );
            }
        }
    }

    public void disable(MinecraftClient client) {
        enabled = false;
        stopUsingBowIfActive(client);
        restoreSlotIfNeeded(client);
        resetCycle(client, true);
        state = CartState.OFF;
        lastDetail = "Отключён";
    }

    public void tick(MinecraftClient client) {
        if (!enabled) {
            return;
        }
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null || client.interactionManager == null) {
            return;
        }

        // Не мешаем игроку, если открыт инвентарь или другое меню
        if (client.currentScreen != null) {
            stopUsingBowIfActive(client);
            return;
        }

        if (missingItemsCooldown > 0) {
            missingItemsCooldown--;
        }

        if (actionTimer > 0) {
            actionTimer--;
            return;
        }

        InventoryManager.InventoryCheckResult invCheck = inventoryManager.checkRequiredItems(player);
        if (!invCheck.ready()) {
            stopUsingBowIfActive(client);
            state = CartState.MISSING_ITEMS;
            String missingText = String.join(", ", invCheck.missingItems());
            lastDetail = missingText;
            if (missingItemsCooldown == 0) {
                player.sendMessage(Text.translatable("text.autocart.missing_items", missingText), true);
                missingItemsCooldown = 40;
            }
            return;
        }

        switch (state) {
            case IDLE -> handleIdle(player, world);
            case SELECT_BOW -> handleSelectBow(player, invCheck);
            case AIM_AND_DRAW -> handleAimAndDraw(client, player, world);
            case FIND_RAIL_SPOT -> handleFindRailSpot(player, world);
            case PLACE_RAIL -> handlePlaceRail(client, player, world, invCheck);
            case PLACE_CART -> handlePlaceCart(client, player, world, invCheck);
            case COOLDOWN -> handleCooldown(client);
            default -> state = CartState.IDLE;
        }
    }

    private void handleIdle(ClientPlayerEntity player, ClientWorld world) {
        Optional<LivingEntity> targetOpt = targetFinder.findBestTarget(player, world, config);
        if (targetOpt.isEmpty()) {
            currentTarget = null;
            lastDetail = "Нет подходящей цели";
            return;
        }

        currentTarget = targetOpt.get();
        previousSlot = inventoryManager.getSelectedSlot(player);
        bowShotDone = false;
        railPlacedDone = false;
        cartPlacedDone = false;
        currentPlacement = null;
        bowDrawTicks = 0;

        state = CartState.SELECT_BOW;
        lastDetail = "Цель: " + currentTarget.getName().getString();
    }

    private void handleSelectBow(ClientPlayerEntity player, InventoryManager.InventoryCheckResult invCheck) {
        if (!validateCurrentTarget(player)) {
            state = CartState.IDLE;
            return;
        }
        if (inventoryManager.selectSlot(player, invCheck.bowSlot())) {
            bowDrawTicks = 0;
            state = CartState.AIM_AND_DRAW;
            lastDetail = "Натягиваем лук...";
        } else {
            state = CartState.MISSING_ITEMS;
        }
    }

    private void handleAimAndDraw(MinecraftClient client, ClientPlayerEntity player, ClientWorld world) {
        if (bowShotDone) {
            state = CartState.FIND_RAIL_SPOT;
            return;
        }
        if (!validateCurrentTarget(player)) {
            stopUsingBowIfActive(client);
            state = CartState.IDLE;
            return;
        }

        AimHelper.Rotation rot = aimHelper.calculateBowRotation(player, currentTarget, bowDrawTicks);
        boolean aimed = aimHelper.rotateSmoothly(player, rot, config.maxRotationSpeed);

        if (!player.isUsingItem()) {
            ActionResult result = client.interactionManager.interactItem(player, Hand.MAIN_HAND);
            if (!result.isAccepted()) {
                lastDetail = "Ожидание готовности лука";
                return;
            }
        }

        bowDrawTicks++;
        lastDetail = "Заряд лука: " + bowDrawTicks + "/" + config.bowChargeTicks;

        if (aimed && bowDrawTicks >= config.bowChargeTicks) {
            client.interactionManager.stopUsingItem(player);
            bowShotDone = true;
            bowDrawTicks = 0;
            actionTimer = config.placeDelayTicks;
            state = CartState.FIND_RAIL_SPOT;
            lastDetail = "Выстрел выполнен";
        }
    }

    private void handleFindRailSpot(ClientPlayerEntity player, ClientWorld world) {
        if (!validateCurrentTarget(player)) {
            finishCycle(clientSafe(player));
            return;
        }

        Optional<RailPlacementFinder.PlacementCandidate> spot = placementFinder.findBestRailSpot(
                player, world, currentTarget, config.maxPlaceRange
        );

        if (spot.isEmpty()) {
            lastDetail = "Нет места под рельсы в радиусе";
            state = CartState.COOLDOWN;
            actionTimer = config.cycleCooldownTicks;
            return;
        }

        currentPlacement = spot.get();
        if (currentPlacement.railAlreadyExists()) {
            railPlacedDone = true;
            state = CartState.PLACE_CART;
            lastDetail = "Рельсы уже установлены";
        } else {
            state = CartState.PLACE_RAIL;
            lastDetail = "Точка найдена: " + currentPlacement.railPos().toShortString();
        }
    }

    private void handlePlaceRail(
            MinecraftClient client,
            ClientPlayerEntity player,
            ClientWorld world,
            InventoryManager.InventoryCheckResult invCheck
    ) {
        if (railPlacedDone || currentPlacement == null) {
            state = CartState.PLACE_CART;
            return;
        }

        BlockPos railPos = currentPlacement.railPos();
        if (railPos.equals(lastPlacedRailPos) && placementFinder.isRailAt(world, railPos)) {
            railPlacedDone = true;
            state = CartState.PLACE_CART;
            return;
        }

        if (!placementFinder.canPlaceRailAt(world, railPos, world.getBlockState(railPos))) {
            state = CartState.FIND_RAIL_SPOT;
            return;
        }

        AimHelper.Rotation rot = aimHelper.calculateLookRotation(player, currentPlacement.supportTopCenter());
        boolean aimed = aimHelper.rotateSmoothly(player, rot, config.maxRotationSpeed);
        if (!aimed) {
            lastDetail = "Наведение под рельсы...";
            return;
        }

        if (!inventoryManager.selectSlot(player, invCheck.railSlot())) {
            state = CartState.MISSING_ITEMS;
            return;
        }

        BlockHitResult hitResult = new BlockHitResult(
                currentPlacement.supportTopCenter(),
                Direction.UP,
                currentPlacement.supportPos(),
                false
        );

        ActionResult result = client.interactionManager.interactBlock(player, Hand.MAIN_HAND, hitResult);
        if (result.isAccepted()) {
            player.swingHand(Hand.MAIN_HAND);
            railPlacedDone = true;
            lastPlacedRailPos = railPos;
            actionTimer = config.placeDelayTicks;
            state = CartState.PLACE_CART;
            lastDetail = "Рельсы установлены";
        } else {
            lastDetail = "Не удалось поставить рельсы";
            state = CartState.COOLDOWN;
            actionTimer = config.cycleCooldownTicks;
        }
    }

    private void handlePlaceCart(
            MinecraftClient client,
            ClientPlayerEntity player,
            ClientWorld world,
            InventoryManager.InventoryCheckResult invCheck
    ) {
        if (cartPlacedDone || currentPlacement == null) {
            state = CartState.COOLDOWN;
            actionTimer = config.cycleCooldownTicks;
            return;
        }

        BlockPos railPos = currentPlacement.railPos();
        if (!placementFinder.isRailAt(world, railPos)) {
            lastDetail = "Рельсы не обнаружены";
            state = CartState.FIND_RAIL_SPOT;
            return;
        }

        if (placementFinder.hasTntMinecartAt(world, railPos)) {
            cartPlacedDone = true;
            lastDetail = "TNT-вагонетка уже стоит";
            state = CartState.COOLDOWN;
            actionTimer = config.cycleCooldownTicks;
            return;
        }

        AimHelper.Rotation rot = aimHelper.calculateLookRotation(player, currentPlacement.railCenter());
        boolean aimed = aimHelper.rotateSmoothly(player, rot, config.maxRotationSpeed);
        if (!aimed) {
            lastDetail = "Наведение на рельсы...";
            return;
        }

        if (!inventoryManager.selectSlot(player, invCheck.tntCartSlot())) {
            state = CartState.MISSING_ITEMS;
            return;
        }

        BlockHitResult hitResult = new BlockHitResult(
                currentPlacement.railCenter(),
                Direction.UP,
                railPos,
                false
        );

        ActionResult result = client.interactionManager.interactBlock(player, Hand.MAIN_HAND, hitResult);
        if (result.isAccepted()) {
            player.swingHand(Hand.MAIN_HAND);
            cartPlacedDone = true;
            lastDetail = "TNT-вагонетка установлена!";
        } else {
            lastDetail = "Не удалось поставить вагонетку";
        }

        actionTimer = config.cycleCooldownTicks;
        state = CartState.COOLDOWN;
    }

    private void handleCooldown(MinecraftClient client) {
        restoreSlotIfNeeded(client);
        resetCycle(client, false);
        state = CartState.IDLE;
        lastDetail = "Готов к следующему циклу";
    }

    private boolean validateCurrentTarget(ClientPlayerEntity player) {
        double maxRangeSq = config.maxTargetRange * config.maxTargetRange;
        if (currentTarget == null || !targetFinder.isValidTarget(player, currentTarget, maxRangeSq, config)) {
            currentTarget = null;
            return false;
        }
        return true;
    }

    private void stopUsingBowIfActive(MinecraftClient client) {
        if (client != null && client.player != null && client.interactionManager != null && client.player.isUsingItem()) {
            client.interactionManager.stopUsingItem(client.player);
        }
        bowDrawTicks = 0;
    }

    private void restoreSlotIfNeeded(MinecraftClient client) {
        if (config.restorePreviousSlot && client != null && client.player != null && previousSlot != -1) {
            inventoryManager.selectSlot(client.player, previousSlot);
        }
        previousSlot = -1;
    }

    private void finishCycle(MinecraftClient client) {
        restoreSlotIfNeeded(client);
        resetCycle(client, false);
        state = CartState.IDLE;
    }

    private void resetCycle(MinecraftClient client, boolean clearHistory) {
        currentTarget = null;
        currentPlacement = null;
        bowDrawTicks = 0;
        actionTimer = 0;
        bowShotDone = false;
        railPlacedDone = false;
        cartPlacedDone = false;
        if (clearHistory) {
            lastPlacedRailPos = null;
        }
    }

    private MinecraftClient clientSafe(ClientPlayerEntity player) {
        return MinecraftClient.getInstance();
    }
}
