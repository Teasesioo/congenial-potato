package com.autocart.world;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Расчёт углов поворота (yaw / pitch) и плавное наведение камеры на цель или точку блока.
 */
public final class AimHelper {

    public record Rotation(float yaw, float pitch) {
    }

    /**
     * Вычисляет углы поворота для стрельбы из лука с простой компенсацией гравитации.
     */
    public Rotation calculateBowRotation(ClientPlayerEntity player, LivingEntity target, int chargeTicks) {
        Vec3d eyePos = player.getEyePos();
        Vec3d targetPos = target.getBoundingBox().getCenter();

        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);

        float pull = Math.min(1.0f, chargeTicks / 20.0f);
        double velocity = (pull * pull + pull * 2.0) / 3.0 * 3.0;
        if (velocity < 0.1) {
            velocity = 0.1;
        }

        // Компенсация падения стрелы на дистанции
        double flightTime = horizontalDist / velocity;
        double compensatedDy = dy + 0.05 * flightTime * flightTime * 10.0;

        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(compensatedDy, horizontalDist));

        return new Rotation(yaw, MathHelper.clamp(pitch, -90.0f, 90.0f));
    }

    /**
     * Вычисляет углы поворота для взгляда на указанную точку в мире.
     */
    public Rotation calculateLookRotation(ClientPlayerEntity player, Vec3d targetPos) {
        Vec3d eyePos = player.getEyePos();
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontalDist));

        return new Rotation(yaw, MathHelper.clamp(pitch, -90.0f, 90.0f));
    }

    /**
     * Плавно поворачивает голову игрока к целевым углам.
     *
     * @return true, если отклонение уже минимально (прицел наведён).
     */
    public boolean rotateSmoothly(ClientPlayerEntity player, Rotation target, float maxStepDegrees) {
        float currentYaw = player.getYaw();
        float currentPitch = player.getPitch();

        float yawDiff = MathHelper.wrapDegrees(target.yaw() - currentYaw);
        float pitchDiff = target.pitch() - currentPitch;

        float nextYaw = currentYaw + MathHelper.clamp(yawDiff, -maxStepDegrees, maxStepDegrees);
        float nextPitch = MathHelper.clamp(
                currentPitch + MathHelper.clamp(pitchDiff, -maxStepDegrees, maxStepDegrees),
                -90.0f,
                90.0f
        );

        player.setYaw(nextYaw);
        player.setPitch(nextPitch);

        float remainingYaw = Math.abs(MathHelper.wrapDegrees(target.yaw() - nextYaw));
        float remainingPitch = Math.abs(target.pitch() - nextPitch);
        return remainingYaw <= 2.5f && remainingPitch <= 2.5f;
    }
}
