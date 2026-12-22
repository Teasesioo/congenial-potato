package com.autocart.core;

/**
 * Состояния конечного автомата AutoCart.
 */
public enum CartState {
    OFF("Выключен", 0xFF888888),
    IDLE("Ожидание цели", 0xFFAAAAAA),
    MISSING_ITEMS("Не хватает предметов", 0xFFFF5555),
    SELECT_BOW("Выбор лука", 0xFFFFFF55),
    AIM_AND_DRAW("Прицеливание и натяжение", 0xFFFFAA00),
    FIND_RAIL_SPOT("Поиск места под рельсы", 0xFF55FFFF),
    PLACE_RAIL("Установка рельс", 0xFF55FF55),
    PLACE_CART("Установка TNT-вагонетки", 0xFFFF55FF),
    COOLDOWN("Перезарядка", 0xFFAAAAFF);

    private final String displayName;
    private final int color;

    CartState(String displayName, int color) {
        this.displayName = displayName;
        this.color = color;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getColor() {
        return color;
    }
}
