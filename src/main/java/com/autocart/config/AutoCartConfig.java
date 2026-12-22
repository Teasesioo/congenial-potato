package com.autocart.config;

import com.autocart.AutoCartMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Конфигурация мода AutoCart, сохраняемая в config/autocart.json.
 */
public class AutoCartConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("autocart.json");

    /** Максимальная дистанция поиска цели (в блоках). */
    public double maxTargetRange = 12.0;

    /** Максимальная дистанция установки рельс и вагонетки (в блоках). */
    public double maxPlaceRange = 4.5;

    /** Наводиться ли на игроков. */
    public boolean targetPlayers = true;

    /** Наводиться ли на враждебных мобов. */
    public boolean targetHostileMobs = true;

    /** Минимальное время натяжения лука (в тиках; 20 = полное натяжение). */
    public int bowChargeTicks = 12;

    /** Задержка между установкой рельс и установкой TNT-вагонетки (в тиках). */
    public int placeDelayTicks = 2;

    /** Кулдаун после завершения полного цикла (в тиках). */
    public int cycleCooldownTicks = 15;

    /** Плавное наведение камеры (градусов за тик). */
    public float maxRotationSpeed = 35.0f;

    /** Автоматически возвращать предыдущий слот после цикла. */
    public boolean restorePreviousSlot = true;

    /** Показывать HUD-панель статуса. */
    public boolean showHud = true;

    /** Позиция HUD по X (отступ от левого края). */
    public int hudX = 10;

    /** Позиция HUD по Y (отступ от верхнего края). */
    public int hudY = 10;

    /** Требовать прямой видимости цели. */
    public boolean requireLineOfSight = true;

    public static AutoCartConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                AutoCartConfig loaded = GSON.fromJson(reader, AutoCartConfig.class);
                if (loaded != null) {
                    loaded.validate();
                    return loaded;
                }
            } catch (Exception e) {
                AutoCartMod.LOGGER.error("Не удалось прочитать конфиг AutoCart, используются значения по умолчанию.", e);
            }
        }

        AutoCartConfig defaults = new AutoCartConfig();
        defaults.save();
        return defaults;
    }

    public void reloadFromDisk() {
        AutoCartConfig fresh = load();
        this.maxTargetRange = fresh.maxTargetRange;
        this.maxPlaceRange = fresh.maxPlaceRange;
        this.targetPlayers = fresh.targetPlayers;
        this.targetHostileMobs = fresh.targetHostileMobs;
        this.bowChargeTicks = fresh.bowChargeTicks;
        this.placeDelayTicks = fresh.placeDelayTicks;
        this.cycleCooldownTicks = fresh.cycleCooldownTicks;
        this.maxRotationSpeed = fresh.maxRotationSpeed;
        this.restorePreviousSlot = fresh.restorePreviousSlot;
        this.showHud = fresh.showHud;
        this.hudX = fresh.hudX;
        this.hudY = fresh.hudY;
        this.requireLineOfSight = fresh.requireLineOfSight;
    }

    public void save() {
        validate();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            AutoCartMod.LOGGER.error("Не удалось сохранить конфиг AutoCart.", e);
        }
    }

    public void validate() {
        maxTargetRange = Math.max(3.0, Math.min(32.0, maxTargetRange));
        maxPlaceRange = Math.max(2.5, Math.min(6.0, maxPlaceRange));
        bowChargeTicks = Math.max(4, Math.min(25, bowChargeTicks));
        placeDelayTicks = Math.max(1, Math.min(20, placeDelayTicks));
        cycleCooldownTicks = Math.max(5, Math.min(100, cycleCooldownTicks));
        maxRotationSpeed = Math.max(5.0f, Math.min(180.0f, maxRotationSpeed));
        hudX = Math.max(0, hudX);
        hudY = Math.max(0, hudY);
    }
}
