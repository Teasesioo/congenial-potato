package com.autocart.world;

import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Поиск подходящего места для установки рельс и проверка возможности размещения.
 */
public final class RailPlacementFinder {

    public record PlacementCandidate(BlockPos railPos, BlockPos supportPos, boolean railAlreadyExists) {
        public Vec3d railCenter() {
            return Vec3d.ofCenter(railPos);
        }

        public Vec3d supportTopCenter() {
            return new Vec3d(supportPos.getX() + 0.5, supportPos.getY() + 1.0, supportPos.getZ() + 0.5);
        }
    }

    /**
     * Ищет ближайшую подходящую позицию под рельсы около цели, но в пределах досягаемости игрока.
     */
    public Optional<PlacementCandidate> findBestRailSpot(
            ClientPlayerEntity player,
            ClientWorld world,
            LivingEntity target,
            double maxPlaceRange
    ) {
        BlockPos targetBase = target.getBlockPos();
        Vec3d eyePos = player.getEyePos();
        double maxRangeSq = maxPlaceRange * maxPlaceRange;

        List<PlacementCandidate> candidates = new ArrayList<>();

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos pos = targetBase.add(dx, dy, dz);
                    if (eyePos.squaredDistanceTo(Vec3d.ofCenter(pos)) > maxRangeSq) {
                        continue;
                    }

                    BlockState state = world.getBlockState(pos);
                    BlockPos supportPos = pos.down();
                    BlockState supportState = world.getBlockState(supportPos);

                    if (!hasSolidSupport(world, supportPos, supportState)) {
                        continue;
                    }

                    if (hasTntMinecartAt(world, pos)) {
                        continue;
                    }

                    if (AbstractRailBlock.isRail(state)) {
                        candidates.add(new PlacementCandidate(pos, supportPos, true));
                    } else if (canPlaceRailAt(world, pos, state)) {
                        candidates.add(new PlacementCandidate(pos, supportPos, false));
                    }
                }
            }
        }

        return candidates.stream()
                .min(Comparator
                        .comparing((PlacementCandidate c) -> !c.railAlreadyExists())
                        .thenComparingDouble(c -> c.railCenter().squaredDistanceTo(target.getEntityPos())));
    }

    public boolean canPlaceRailAt(ClientWorld world, BlockPos pos, BlockState state) {
        if (!state.isReplaceable()) {
            return false;
        }
        return world.getBlockState(pos.up()).isAir() || world.getBlockState(pos.up()).isReplaceable();
    }

    public boolean isRailAt(ClientWorld world, BlockPos pos) {
        return AbstractRailBlock.isRail(world.getBlockState(pos));
    }

    public boolean hasSolidSupport(ClientWorld world, BlockPos supportPos, BlockState supportState) {
        return supportState.isSideSolidFullSquare(world, supportPos, Direction.UP);
    }

    public boolean hasTntMinecartAt(ClientWorld world, BlockPos pos) {
        Box box = new Box(pos).expand(0.35);
        return !world.getEntitiesByClass(TntMinecartEntity.class, box, entity -> !entity.isRemoved()).isEmpty();
    }
}
