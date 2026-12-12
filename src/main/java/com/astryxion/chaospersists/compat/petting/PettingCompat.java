package com.astryxion.chaospersists.compat.petting;

import java.lang.reflect.Method;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * Optional hook for the Petting mod (golden wheat tames any mob). Chaos Persists hostiles pick
 * targets in their own AI, so a tamed T. rex still swung at its owner. The mod is not a compile
 * dependency; owner data is read by reflection (Forge capability on 1.20, attachment on 1.21).
 */
public final class PettingCompat {

    private static boolean resolved;
    private static Method capabilityGetter;
    private static Object capability;
    private static Method hasData;
    private static Method getData;
    private static Method getOrder;
    private static Object attachmentType;

    private PettingCompat() {}

    public static boolean isOwnedBy(@Nullable Entity mob, @Nullable Player player) {
        if (mob == null || player == null) {
            return false;
        }
        UUID owner = ownerUuid(mob);
        return owner != null && owner.equals(player.getUUID());
    }

    /** @return true when Petting accepted this mob as owned by the player */
    public static boolean tryTame(net.minecraft.world.entity.LivingEntity mob, Player player) {
        try {
            Class<?> helper = Class.forName("net.yigitguven.petting.util.PetHelper");
            helper.getMethod("setTamed", net.minecraft.world.entity.LivingEntity.class, Player.class)
                    .invoke(null, mob, player);
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
        if (mob instanceof Mob pet) {
            pet.setTarget(null);
            pet.setLastHurtByMob(null);
            if (isOwnedBy(pet, player)) {
                PetFollowNavigation.install(pet);
                PetFollowNavigation.nudge(pet);
            }
        }
        return isOwnedBy(mob, player);
    }

    public static boolean isTamed(@Nullable Entity mob) {
        return ownerUuid(mob) != null;
    }

    /** Owner currently in the same level. Offline and cross-dimension owners are ignored. */
    @Nullable
    public static Player owner(@Nullable Entity mob) {
        UUID id = ownerUuid(mob);
        if (id == null || mob == null || !(mob.level() instanceof ServerLevel server)) {
            return null;
        }
        Player player = server.getServer().getPlayerList().getPlayer(id);
        if (player == null || player.level() != mob.level()) {
            return null;
        }
        return player;
    }

    public static boolean isSitting(@Nullable Entity mob) {
        if (!(mob instanceof LivingEntity living) || !isTamed(living)) {
            return false;
        }
        Method order = orderMethod();
        if (order == null) {
            return false;
        }
        try {
            Object value = order.invoke(null, living);
            return value instanceof Enum<?> petOrder && "SIT".equals(petOrder.name());
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    public static boolean hasCombatTarget(Mob mob) {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        return !(target instanceof Player player && isOwnedBy(mob, player));
    }

    @Nullable
    private static UUID ownerUuid(Entity mob) {
        resolve();
        Object data = petData(mob);
        if (data == null) {
            return null;
        }
        try {
            if (!Boolean.TRUE.equals(data.getClass().getMethod("isTamed").invoke(data))) {
                return null;
            }
            Object uuid = data.getClass().getMethod("getOwnerUUID").invoke(data);
            return uuid instanceof UUID owner ? owner : null;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Nullable
    private static Object petData(Entity mob) {
        try {
            if (hasData != null && attachmentType != null && Boolean.TRUE.equals(hasData.invoke(mob, attachmentType))) {
                return getData.invoke(mob, attachmentType);
            }
        } catch (ReflectiveOperationException ignored) {
        }
        try {
            if (capabilityGetter != null && capability != null) {
                Object lazy = capabilityGetter.invoke(mob, capability);
                if (lazy != null) {
                    return lazy.getClass().getMethod("orElse", Object.class).invoke(lazy, new Object[] {null});
                }
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return null;
    }

    private static void resolve() {
        if (resolved) {
            return;
        }
        resolved = true;
        try {
            Class<?> attachments = Class.forName("net.yigitguven.petting.init.PettingModAttachments");
            Object supplier = attachments.getField("PET_DATA").get(null);
            attachmentType = supplier.getClass().getMethod("get").invoke(supplier);
            Class<?> entityClass = Entity.class;
            for (Method method : entityClass.getMethods()) {
                if (method.getParameterCount() != 1) {
                    continue;
                }
                if (hasData == null && method.getName().equals("hasData")) {
                    hasData = method;
                } else if (getData == null && method.getName().equals("getData")) {
                    getData = method;
                }
            }
        } catch (ReflectiveOperationException ignored) {
        }
        try {
            Class<?> provider = Class.forName("net.yigitguven.petting.capability.PetDataProvider");
            capability = provider.getField("PET_DATA_CAPABILITY").get(null);
            for (Method method : Entity.class.getMethods()) {
                if (method.getName().equals("getCapability") && method.getParameterCount() == 1) {
                    capabilityGetter = method;
                    break;
                }
            }
        } catch (ReflectiveOperationException ignored) {
        }
    }

    @Nullable
    private static Method orderMethod() {
        if (getOrder != null) {
            return getOrder;
        }
        try {
            getOrder = Class.forName("net.yigitguven.petting.util.PetHelper")
                    .getMethod("getOrder", LivingEntity.class);
            return getOrder;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }
}
