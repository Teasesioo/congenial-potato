package com.autocart.target;

import com.autocart.config.AutoCartConfig;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Поиск ближайшей подходящей цели в пределах настраиваемой дистанции.
 */
public final class TargetFinder {

    public Optional<LivingEntity> findBestTarget(
            ClientPlayerEntity player,
            ClientWorld world,
            AutoCartConfig config
    ) {
        double range = config.maxTargetRange;
        double rangeSq = range * range;
        Box searchBox = player.getBoundingBox().expand(range);

        List<LivingEntity> candidates = world.getEntitiesByClass(
                LivingEntity.class,
                searchBox,
                entity -> isValidTarget(player, entity, rangeSq, config)
        );

        return candidates.stream()
                .min(Comparator.comparingDouble(player::squaredDistanceTo));
    }

    public boolean isValidTarget(
            ClientPlayerEntity player,
            Entity entity,
            double maxRangeSq,
            AutoCartConfig config
    ) {
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        if (living == player || !living.isAlive() || living.isSpectator() || living.isRemoved()) {
            return false;
        }
        if (living.squaredDistanceTo(player) > maxRangeSq) {
            return false;
        }

        if (living instanceof PlayerEntity targetPlayer) {
            if (!config.targetPlayers || targetPlayer.isCreative()) {
                return false;
            }
        } else if (living instanceof HostileEntity) {
            if (!config.targetHostileMobs) {
                return false;
            }
        } else {
            return false;
        }

        if (config.requireLineOfSight && !player.canSee(living)) {
            return false;
        }

        return true;
    }
}
