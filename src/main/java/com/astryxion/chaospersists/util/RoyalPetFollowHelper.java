package com.astryxion.chaospersists.util;

import com.astryxion.chaospersists.core.ChaosPersists;
import com.astryxion.chaospersists.entity.Dragon;
import com.astryxion.chaospersists.entity.Leon;
import com.astryxion.chaospersists.entity.Spyro;
import com.astryxion.chaospersists.entity.Stinky;
import com.astryxion.chaospersists.entity.TerribleTerror;
import com.astryxion.chaospersists.entity.ThePrince;
import com.astryxion.chaospersists.entity.ThePrinceAdult;
import com.astryxion.chaospersists.entity.ThePrinceTeen;
import com.astryxion.chaospersists.entity.ThePrincess;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/** Prince/princess follow helpers modeled on Mythic Mounts {@code MountFollowOwnerGoal}. */
public final class RoyalPetFollowHelper {

    /**
     * Following pets snapshotted at owner death so respawn can force-load their chunks after
     * {@code /kill} (or any long-range same-dimension respawn) unloads them.
     */
    private static final Map<UUID, List<RememberedPet>> REMEMBERED_PETS = new ConcurrentHashMap<>();

    private record RememberedPet(UUID petId, ResourceKey<Level> dimension, BlockPos pos) {}

    private RoyalPetFollowHelper() {}

    /**
     * Call while the owner is dying and pets are still in loaded chunks. Respawn later force-loads
     * these positions and warps following pets to the player.
     */
    public static void rememberFollowingPets(ServerPlayer player) {
        if (player == null || player.level().isClientSide || isCrystalDimension(player.level())) {
            return;
        }
        UUID ownerId = player.getUUID();
        List<RememberedPet> remembered = new ArrayList<>();
        for (ServerLevel level : player.server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof TamableAnimal pet)) {
                    continue;
                }
                if (!isFollowingOwner(pet, ownerId)) {
                    continue;
                }
                remembered.add(
                        new RememberedPet(
                                pet.getUUID(), level.dimension(), pet.blockPosition()));
            }
        }
        if (remembered.isEmpty()) {
            REMEMBERED_PETS.remove(ownerId);
        } else {
            REMEMBERED_PETS.put(ownerId, remembered);
        }
    }

    /**
     * After respawn: force-load remembered pet chunks, then bring every loaded following tame.
     * Safe to call when no pets were remembered (still scans loaded entities).
     */
    public static void bringPetsAfterRespawn(ServerPlayer player) {
        if (player == null || player.level().isClientSide || isCrystalDimension(player.level())) {
            if (player != null) {
                REMEMBERED_PETS.remove(player.getUUID());
            }
            return;
        }
        UUID ownerId = player.getUUID();
        List<RememberedPet> remembered = REMEMBERED_PETS.remove(ownerId);
        if (remembered != null) {
            for (RememberedPet entry : remembered) {
                ServerLevel level = player.server.getLevel(entry.dimension());
                if (level == null) {
                    continue;
                }
                ChunkPos chunk = new ChunkPos(entry.pos());
                level.getChunkSource()
                        .addRegionTicket(
                                TicketType.POST_TELEPORT, chunk, 2, entry.petId().hashCode());
                level.getChunk(chunk.x, chunk.z);
                Entity found = level.getEntity(entry.petId());
                if (found instanceof TamableAnimal pet && isFollowingOwner(pet, ownerId)) {
                    if (pet.level() != player.level() && !mayCrossDimensions(pet)) {
                        continue;
                    }
                    teleportFollowingPetToPlayer(pet, player);
                }
            }
        }
        bringFollowingPetsToPlayer(player);
    }

    /** Crystal is a naked-start dimension; tamed followers must not be pulled in. */
    public static boolean isCrystalDimension(Level level) {
        return level != null && level.dimension().equals(ChaosPersists.getCrystalDimensionKey());
    }

    /** Chaos Persists tameables (used for same-world ground catch-up only). */
    public static boolean isChaosPersistsPet(TamableAnimal pet) {
        ResourceLocation key = EntityType.getKey(pet.getType());
        return key != null && ChaosPersists.MODID.equals(key.getNamespace());
    }

    /**
     * Whether this tame may be pulled across dimensions. Crystal is always denied separately.
     * Chaos pets use {@link ChaosPersists#AllowChaosPersistsPetDimensionTravel}; everything else
     * (vanilla + other mods) uses {@link ChaosPersists#AllowOtherModPetDimensionTravel}.
     */
    public static boolean mayCrossDimensions(TamableAnimal pet) {
        if (pet == null) {
            return false;
        }
        if (isChaosPersistsPet(pet)) {
            return ChaosPersists.AllowChaosPersistsPetDimensionTravel != 0;
        }
        return ChaosPersists.AllowOtherModPetDimensionTravel != 0;
    }

    public static boolean isStayingPut(TamableAnimal pet) {
        return pet.isOrderedToSit() || pet.isInSittingPose();
    }

    /**
     * Cached probes for other mods' follow/wander/sit command APIs (e.g. Alex's Mobs
     * {@code IFollower#shouldFollow} / {@code getCommand}: 0 wander, 1 follow, 2 stay).
     */
    private static final ClassValue<FollowModeProbe> FOLLOW_MODE_PROBES =
            new ClassValue<>() {
                @Override
                protected FollowModeProbe computeValue(Class<?> type) {
                    Method shouldFollow = findNoArgMethod(type, "shouldFollow", boolean.class, Boolean.class);
                    Method getCommand = findNoArgMethod(type, "getCommand", int.class, Integer.class);
                    return new FollowModeProbe(shouldFollow, getCommand);
                }
            };

    private static Method findNoArgMethod(Class<?> type, String name, Class<?>... returnTypes) {
        try {
            Method method = type.getMethod(name);
            Class<?> ret = method.getReturnType();
            for (Class<?> allowed : returnTypes) {
                if (ret == allowed) {
                    method.setAccessible(true);
                    return method;
                }
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return null;
    }

    private record FollowModeProbe(Method shouldFollow, Method getCommand) {}

    /**
     * True only when the pet is in an explicit following mode. Sitting and wandering (Alex's Mobs
     * command 0, etc.) must stay in the original dimension. Chaos / vanilla pets without extra
     * modes treat "not sitting" as following.
     */
    public static boolean isInFollowCommandMode(TamableAnimal pet) {
        if (pet == null || isStayingPut(pet)) {
            return false;
        }
        FollowModeProbe probe = FOLLOW_MODE_PROBES.get(pet.getClass());
        if (probe.shouldFollow != null) {
            try {
                Object result = probe.shouldFollow.invoke(pet);
                return result instanceof Boolean following && following;
            } catch (ReflectiveOperationException ignored) {
                return false;
            }
        }
        if (probe.getCommand != null) {
            ResourceLocation key = EntityType.getKey(pet.getType());
            // Alex's Mobs: 0 wandering, 1 following, 2 staying (+ optional extras).
            if (key != null && "alexsmobs".equals(key.getNamespace())) {
                try {
                    Object result = probe.getCommand.invoke(pet);
                    return result instanceof Integer command && command == 1;
                } catch (ReflectiveOperationException ignored) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Sitting / wandering / ridden pets stay behind; following owned tames come along. */
    public static boolean isFollowingOwner(TamableAnimal pet, UUID ownerId) {
        return pet.isAlive()
                && !pet.isRemoved()
                && pet.isTame()
                && ownerId.equals(pet.getOwnerUUID())
                && isInFollowCommandMode(pet)
                && pet.getVehicle() == null
                && pet.getPassengers().isEmpty();
    }

    private static boolean usesAirTeleport(TamableAnimal pet) {
        return isRoyalPet(pet) || isChaosFlyerPet(pet) || pet instanceof Dragon || pet instanceof Leon;
    }

    private static void teleportFollowingPetToPlayer(TamableAnimal pet, ServerPlayer player) {
        if (usesAirTeleport(pet) && MyUtils.isPrinceFlying(pet)) {
            teleportNearOwner(pet, player);
            return;
        }
        teleportToOwnerOnGround(pet, player);
    }

    public static boolean isRoyalPet(TamableAnimal pet) {
        return pet instanceof ThePrince
                || pet instanceof ThePrincess
                || pet instanceof ThePrinceTeen
                || pet instanceof ThePrinceAdult;
    }

    /** Flyers that use activity/chaos flight — must not be force-warped onto ground. */
    public static boolean isChaosFlyerPet(TamableAnimal pet) {
        if (pet instanceof TerribleTerror terror) {
            return terror.isTame() && !isStayingPut(terror);
        }
        if (pet instanceof Stinky stinky) {
            return stinky.getActivity() == 2;
        }
        if (pet instanceof Spyro spyro) {
            return spyro.getActivity() == 2;
        }
        return false;
    }

    /**
     * Move following tames (Chaos, vanilla wolves/cats, other mods' TamableAnimals) to the player
     * after a dimension change. Crystal stays a naked start — this no-ops there.
     */
    public static void bringFollowingPetsToPlayer(ServerPlayer player) {
        if (player.level().isClientSide || isCrystalDimension(player.level())) {
            return;
        }
        UUID ownerId = player.getUUID();
        for (ServerLevel level : player.server.getAllLevels()) {
            List<TamableAnimal> pets = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof TamableAnimal pet)) {
                    continue;
                }
                if (!isFollowingOwner(pet, ownerId)) {
                    continue;
                }
                if (pet.level() != player.level() && !mayCrossDimensions(pet)) {
                    continue;
                }
                if (pet.level() == player.level() && pet.distanceToSqr(player) < 16.0) {
                    continue;
                }
                pets.add(pet);
            }
            for (TamableAnimal pet : pets) {
                teleportFollowingPetToPlayer(pet, player);
            }
        }
    }

    public static void bringRoyalPetsToPlayer(ServerPlayer player) {
        bringFollowingPetsToPlayer(player);
    }

    /**
     * Catch-up for loaded non-staying pets left in another dimension or stranded 48+ blocks away.
     * Walking follow is handled by {@code MyEntityAIFollowOwner}; warping at 12 blocks made them
     * teleport instead of run.
     */
    public static void bringGroundFollowPetsToPlayer(ServerPlayer player) {
        if (player.level().isClientSide || isCrystalDimension(player.level())) {
            return;
        }
        UUID ownerId = player.getUUID();
        for (ServerLevel level : player.server.getAllLevels()) {
            List<TamableAnimal> pets = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof TamableAnimal pet)) {
                    continue;
                }
                if (!isFollowingOwner(pet, ownerId)) {
                    continue;
                }
                boolean otherDimension = pet.level() != player.level();
                if (otherDimension) {
                    if (mayCrossDimensions(pet)) {
                        pets.add(pet);
                    }
                    continue;
                }
                // Same-world 48-block warp stays Chaos ground pets only so vanilla/modded
                // follow AI is not overwritten.
                if (!isChaosPersistsPet(pet)) {
                    continue;
                }
                if (isRoyalPet(pet) || pet instanceof Dragon || pet instanceof Leon || isChaosFlyerPet(pet)) {
                    continue;
                }
                if (MyUtils.usesChaosFlight(pet)) {
                    continue;
                }
                if (pet.distanceToSqr(player) < 48.0 * 48.0) {
                    continue;
                }
                pets.add(pet);
            }
            for (TamableAnimal pet : pets) {
                teleportFollowingPetToPlayer(pet, player);
            }
        }
    }

    /**
     * 20 blocks: outside normal owner-orbit waypoints. Flying royals skip
     * {@code MyEntityAIFollowOwner}, so they must warp themselves when you run.
     */
    private static final double FLYING_CATCHUP_DIST_SQ = 400.0;

    /** Teleport only when the owner is in another dimension (does not affect in-flight movement). */
    public static void syncDimensionOnly(TamableAnimal pet) {
        if (pet.level().isClientSide
                || !pet.isAlive()
                || pet.isRemoved()
                || !pet.isTame()
                || isStayingPut(pet)
                || !isRoyalPet(pet)) {
            return;
        }
        if (!pet.getPassengers().isEmpty()) {
            return;
        }
        LivingEntity owner = pet.getOwner();
        if (owner == null || pet.level() == owner.level() || isCrystalDimension(owner.level())) {
            return;
        }
        if (!mayCrossDimensions(pet)) {
            return;
        }
        teleportNearOwner(pet, owner);
    }

    /**
     * Dimension catch-up plus same-world warp while flying. Follow-owner AI is disabled during
     * chaos flight, which is why prince/princess used to keep the boss fight after you fled.
     */
    public static void syncRoyalFollow(TamableAnimal pet) {
        syncDimensionOnly(pet);
        catchUpFlyingRoyal(pet);
    }

    public static boolean catchUpFlyingRoyal(TamableAnimal pet) {
        if (pet.level().isClientSide
                || !pet.isAlive()
                || pet.isRemoved()
                || !pet.isTame()
                || isStayingPut(pet)
                || !(isRoyalPet(pet)
                        || pet instanceof Stinky
                        || pet instanceof TerribleTerror
                        || pet instanceof Dragon
                        || pet instanceof Leon)
                || !pet.getPassengers().isEmpty()) {
            return false;
        }
        if (!MyUtils.isPrinceFlying(pet)) {
            return false;
        }
        LivingEntity owner = pet.getOwner();
        if (owner == null || pet.level() != owner.level()) {
            return false;
        }
        if (pet instanceof ThePrince && pet.distanceToSqr(owner) < 32.0 * 32.0) {
            return false;
        }
        if ((pet instanceof ThePrinceTeen || pet instanceof ThePrinceAdult)
                && pet.distanceToSqr(owner) < 60.0 * 60.0) {
            return false;
        }
        if ((pet instanceof Dragon || pet instanceof Leon)
                && pet.distanceToSqr(owner) < 80.0 * 80.0) {
            return false;
        }
        if (pet.distanceToSqr(owner) < FLYING_CATCHUP_DIST_SQ) {
            return false;
        }
        return teleportNearOwner(pet, owner);
    }

    /**
     * Same-dimension follow catch-up onto solid ground (OreSpawn 1.7.10 style + surface under a flying owner).
     * Never warps pets to midair.
     */
    public static boolean tryFollowTeleport(TamableAnimal pet, LivingEntity owner) {
        if (owner == null || !pet.isAlive() || pet.isRemoved() || isStayingPut(pet)) {
            return false;
        }
        if (pet.distanceToSqr(owner) < 144.0 && pet.level() == owner.level()) {
            return false;
        }
        return teleportToOwnerOnGround(pet, owner);
    }

    /**
     * OreSpawn 1.7.10 follow teleport: stand on solid ground near the owner's feet. If the owner is
     * flying, use the surface under them so ground pets catch up without fall damage.
     */
    public static boolean teleportToOwnerOnGround(TamableAnimal pet, LivingEntity owner) {
        if (owner == null || !pet.isAlive() || isStayingPut(pet) || pet.isRemoved()) {
            return false;
        }
        if (!pet.getPassengers().isEmpty()) {
            return false;
        }
        if (!(owner.level() instanceof ServerLevel dest) || isCrystalDimension(dest)) {
            return false;
        }

        BlockPos spot = findGroundSpot(dest, owner, pet);
        if (spot == null) {
            return false;
        }

        pet.stopRiding();
        double x = spot.getX() + 0.5;
        double y = spot.getY();
        double z = spot.getZ() + 0.5;
        boolean moved;
        if (pet.level() != dest) {
            moved = pet.teleportTo(dest, x, y, z, Set.of(), owner.getYRot(), pet.getXRot());
        } else {
            pet.moveTo(x, y, z, pet.getYRot(), pet.getXRot());
            moved = true;
        }
        if (moved) {
            pet.fallDistance = 0.0f;
            pet.setDeltaMovement(0.0, 0.0, 0.0);
            MyUtils.clearChaosFlight(pet);
            PathNavigation navigation = pet.getNavigation();
            if (navigation != null) {
                navigation.stop();
            }
        }
        return moved;
    }

    /** Find a standable block near/under the owner (feet first, then heightmap, then downward scan). */
    private static BlockPos findGroundSpot(Level level, LivingEntity owner, TamableAnimal pet) {
        int ownerX = Mth.floor(owner.getX());
        int ownerZ = Mth.floor(owner.getZ());
        int feetY = Mth.floor(owner.getBoundingBox().minY);

        BlockPos atFeet = findOreSpawnRingSpot(level, pet, ownerX, feetY, ownerZ);
        if (atFeet != null) {
            return atFeet;
        }

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ownerX, ownerZ);
        if (surfaceY > level.getMinBuildHeight()) {
            BlockPos atSurface = findOreSpawnRingSpot(level, pet, ownerX, surfaceY, ownerZ);
            if (atSurface != null) {
                return atSurface;
            }
        }

        int startY = Mth.floor(owner.getY());
        int minY = level.getMinBuildHeight() + 1;
        // Cap depth: OreSpawn only checked the owner's feet Y. A 384-deep scan with noCollision
        // per ring cell melts TPS when pets are stranded (esp. flying owner / multi-dim catch-up).
        for (int y = startY; y >= minY && startY - y <= 64; --y) {
            BlockPos spot = findOreSpawnRingSpot(level, pet, ownerX, y, ownerZ);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    /**
     * OreSpawn 1.7.10 {@code MyEntityAIFollowOwner} ring search around (baseX, feetY, baseZ).
     * Outer 5x5 cells only (skips the inner 3x3).
     */
    private static BlockPos findOreSpawnRingSpot(
            Level level, TamableAnimal pet, int baseX, int feetY, int baseZ) {
        for (int dx = 0; dx <= 4; ++dx) {
            for (int dz = 0; dz <= 4; ++dz) {
                if (dx >= 1 && dz >= 1 && dx <= 3 && dz <= 3) {
                    continue;
                }
                BlockPos feet = new BlockPos(baseX - 2 + dx, feetY, baseZ - 2 + dz);
                if (canStandAt(pet, level, feet)) {
                    return feet;
                }
            }
        }
        return null;
    }

    public static boolean teleportNearOwner(TamableAnimal pet, LivingEntity owner) {
        if (!(owner.level() instanceof ServerLevel dest)
                || isCrystalDimension(dest)
                || !pet.isAlive()
                || pet.isRemoved()) {
            return false;
        }
        if (!pet.getPassengers().isEmpty()) {
            return false;
        }
        pet.stopRiding();
        boolean keepFlying = MyUtils.isPrinceFlying(pet);
        double gap = Math.max(3.0, pet.getBbWidth() * 0.6 + 2.0);
        Entity mount = owner.getVehicle();
        if (mount != null) {
            gap += mount.getBbWidth() * 0.5;
        }
        double yawRad = Math.toRadians(owner.getYRot());
        double x = owner.getX() + Math.sin(yawRad) * gap;
        double y = owner.getY();
        double z = owner.getZ() - Math.cos(yawRad) * gap;
        boolean moved;
        if (pet.level() != dest) {
            moved = pet.teleportTo(dest, x, y, z, Set.of(), owner.getYRot(), pet.getXRot());
        } else {
            pet.moveTo(x, y, z, pet.getYRot(), pet.getXRot());
            moved = true;
        }
        if (moved) {
            pet.fallDistance = 0.0f;
            if (!keepFlying) {
                MyUtils.clearChaosFlight(pet);
            }
            PathNavigation navigation = pet.getNavigation();
            if (navigation != null) {
                navigation.stop();
            }
        }
        return moved;
    }

    private static boolean canStandAt(TamableAnimal pet, Level level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (!ground.isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        if (level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)
                || level.getBlockState(pos.above()).isCollisionShapeFullBlock(level, pos.above())) {
            return false;
        }
        BlockPathTypes nodeType = WalkNodeEvaluator.getBlockPathTypeStatic(level, pos.mutable());
        if (nodeType == BlockPathTypes.DAMAGE_FIRE || nodeType == BlockPathTypes.LAVA) {
            return false;
        }
        return level.noCollision(
                pet,
                pet.getBoundingBox()
                        .move(
                                pos.getX() + 0.5 - pet.getX(),
                                pos.getY() - pet.getY(),
                                pos.getZ() + 0.5 - pet.getZ()));
    }
}
