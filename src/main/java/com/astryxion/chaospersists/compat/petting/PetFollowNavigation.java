package com.astryxion.chaospersists.compat.petting;

import java.lang.reflect.Field;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Petting adds a follow goal, then these mobs call {@code navigation.moveTo} or {@code stop}
 * from their own hunt code and wipe that path. This replacement only redirects after a Petting
 * tame. Wild pathing goes through unchanged.
 */
public final class PetFollowNavigation {

    private static final double START_DIST_SQR = 4.0 * 4.0;
    private static final double STOP_DIST_SQR = 2.5 * 2.5;
    private static final double DEST_NEAR_OWNER_SQR = 3.0 * 3.0;

    private static Field navigationField;

    private PetFollowNavigation() {}

    public static void install(Mob mob) {
        PathNavigation current = mob.getNavigation();
        if (current instanceof PetPath) {
            return;
        }
        Level level = mob.level();
        PathNavigation next;
        if (current instanceof WaterBoundPathNavigation) {
            next = new PetWaterNavigation(mob, level);
        } else if (current instanceof FlyingPathNavigation) {
            next = new PetFlyingNavigation(mob, level);
        } else if (current instanceof GroundPathNavigation) {
            next = new PetGroundNavigation(mob, level);
        } else {
            return;
        }
        Field field = navigationField();
        if (field == null) {
            return;
        }
        try {
            field.set(mob, next);
        } catch (IllegalAccessException ignored) {
        }
    }

    /** Start a path to the owner when the mob is tamed, following, and not already walking. */
    public static void nudge(Mob mob) {
        if (!(mob.getNavigation() instanceof PetPath)) {
            install(mob);
        }
        if (!(mob.getNavigation() instanceof PetPath pet) || !pet.pathDone()) {
            return;
        }
        if (!shouldWalkToOwner(mob)) {
            return;
        }
        Player owner = PettingCompat.owner(mob);
        if (owner == null) {
            return;
        }
        pet.walkTo(owner.getX(), owner.getY(), owner.getZ(), 1.25);
    }

    private static boolean shouldWalkToOwner(Mob mob) {
        if (!PettingCompat.isTamed(mob) || PettingCompat.isSitting(mob) || PettingCompat.hasCombatTarget(mob)) {
            return false;
        }
        Player owner = PettingCompat.owner(mob);
        return owner != null && mob.distanceToSqr(owner) > STOP_DIST_SQR;
    }

    private enum Action {
        PASS,
        STOP,
        OWNER
    }

    private static Action action(Mob mob, double x, double y, double z) {
        if (!PettingCompat.isTamed(mob)) {
            return Action.PASS;
        }
        if (PettingCompat.isSitting(mob)) {
            return Action.STOP;
        }
        if (PettingCompat.hasCombatTarget(mob) || preyAt(mob, x, y, z)) {
            return Action.PASS;
        }
        Player owner = PettingCompat.owner(mob);
        if (owner == null || owner.distanceToSqr(x, y, z) <= DEST_NEAR_OWNER_SQR) {
            return Action.PASS;
        }
        if (mob.distanceToSqr(owner) >= START_DIST_SQR) {
            return Action.OWNER;
        }
        return Action.PASS;
    }

    /** A path that ends on something other than the owner is a chase, not a wander. */
    private static boolean preyAt(Mob mob, double x, double y, double z) {
        AABB box = new AABB(x, y, z, x, y, z).inflate(2.0);
        for (LivingEntity nearby : mob.level().getEntitiesOfClass(LivingEntity.class, box, entity -> entity != mob && entity.isAlive())) {
            if (nearby instanceof Player player && PettingCompat.isOwnedBy(mob, player)) {
                continue;
            }
            return true;
        }
        return false;
    }

    /**
     * Runs at the end of navigation. If the hunt never produced a path, walk straight at the
     * prey. If nothing needs fighting and the owner is away, walk straight at the owner.
     */
    static void steer(Mob mob, PathNavigation nav) {
        if (!PettingCompat.isTamed(mob) || PettingCompat.isSitting(mob)) {
            return;
        }
        if (PettingCompat.hasCombatTarget(mob)) {
            LivingEntity target = mob.getTarget();
            if (target != null && nav.isDone() && !nav.moveTo(target, 1.2)) {
                mob.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2);
            }
            return;
        }
        Player owner = PettingCompat.owner(mob);
        if (owner == null || mob.distanceToSqr(owner) <= STOP_DIST_SQR || !nav.isDone()) {
            return;
        }
        if (!nav.moveTo(owner, 1.25)) {
            mob.getMoveControl().setWantedPosition(owner.getX(), owner.getY(), owner.getZ(), 1.25);
        }
    }

    static void keepMoving(Mob mob, Runnable reallyStop) {
        if (PettingCompat.isSitting(mob)) {
            reallyStop.run();
            return;
        }
        if (PettingCompat.hasCombatTarget(mob)) {
            return;
        }
        Player owner = PettingCompat.owner(mob);
        if (owner != null && mob.distanceToSqr(owner) > STOP_DIST_SQR) {
            return;
        }
        reallyStop.run();
    }

    @Nullable
    private static Field navigationField() {
        if (navigationField != null) {
            return navigationField;
        }
        for (String name : new String[] {"navigation", "f_21344_"}) {
            try {
                Field field = Mob.class.getDeclaredField(name);
                field.setAccessible(true);
                navigationField = field;
                return field;
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    interface PetPath {
        boolean pathDone();

        void walkTo(double x, double y, double z, double speed);
    }

    private static final class PetGroundNavigation extends GroundPathNavigation implements PetPath {
        private PetGroundNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        public boolean pathDone() {
            return this.isDone();
        }

        @Override
        public void walkTo(double x, double y, double z, double speed) {
            super.moveTo(x, y, z, speed);
        }

        @Override
        public void tick() {
            super.tick();
            steer(this.mob, this);
        }

        @Override
        public boolean moveTo(double x, double y, double z, double speed) {
            return redirected(x, y, z, speed);
        }

        @Override
        public boolean moveTo(Entity entity, double speed) {
            return redirectedEntity(entity, speed);
        }

        @Override
        public void stop() {
            keepMoving(this.mob, super::stop);
        }

        private boolean redirected(double x, double y, double z, double speed) {
            return switch (action(this.mob, x, y, z)) {
                case PASS -> super.moveTo(x, y, z, speed);
                case STOP -> {
                    super.stop();
                    yield false;
                }
                case OWNER -> {
                    Player owner = PettingCompat.owner(this.mob);
                    yield owner == null
                            ? super.moveTo(x, y, z, speed)
                            : super.moveTo(owner.getX(), owner.getY(), owner.getZ(), speed);
                }
            };
        }

        private boolean redirectedEntity(Entity entity, double speed) {
            if (!(entity instanceof Player player && PettingCompat.isOwnedBy(this.mob, player))) {
                return super.moveTo(entity, speed);
            }
            return switch (action(this.mob, entity.getX(), entity.getY(), entity.getZ())) {
                case PASS -> super.moveTo(entity, speed);
                case STOP -> {
                    super.stop();
                    yield false;
                }
                case OWNER -> {
                    Player owner = PettingCompat.owner(this.mob);
                    yield owner == null ? super.moveTo(entity, speed) : super.moveTo(owner, speed);
                }
            };
        }
    }

    private static final class PetWaterNavigation extends WaterBoundPathNavigation implements PetPath {
        private PetWaterNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        public boolean pathDone() {
            return this.isDone();
        }

        @Override
        public void walkTo(double x, double y, double z, double speed) {
            super.moveTo(x, y, z, speed);
        }

        @Override
        public void tick() {
            super.tick();
            steer(this.mob, this);
        }

        @Override
        public boolean moveTo(double x, double y, double z, double speed) {
            return redirected(x, y, z, speed);
        }

        @Override
        public boolean moveTo(Entity entity, double speed) {
            return redirectedEntity(entity, speed);
        }

        @Override
        public void stop() {
            keepMoving(this.mob, super::stop);
        }

        private boolean redirected(double x, double y, double z, double speed) {
            return switch (action(this.mob, x, y, z)) {
                case PASS -> super.moveTo(x, y, z, speed);
                case STOP -> {
                    super.stop();
                    yield false;
                }
                case OWNER -> {
                    Player owner = PettingCompat.owner(this.mob);
                    yield owner == null
                            ? super.moveTo(x, y, z, speed)
                            : super.moveTo(owner.getX(), owner.getY(), owner.getZ(), speed);
                }
            };
        }

        private boolean redirectedEntity(Entity entity, double speed) {
            if (!(entity instanceof Player player && PettingCompat.isOwnedBy(this.mob, player))) {
                return super.moveTo(entity, speed);
            }
            return switch (action(this.mob, entity.getX(), entity.getY(), entity.getZ())) {
                case PASS -> super.moveTo(entity, speed);
                case STOP -> {
                    super.stop();
                    yield false;
                }
                case OWNER -> {
                    Player owner = PettingCompat.owner(this.mob);
                    yield owner == null ? super.moveTo(entity, speed) : super.moveTo(owner, speed);
                }
            };
        }
    }

    private static final class PetFlyingNavigation extends FlyingPathNavigation implements PetPath {
        private PetFlyingNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        public boolean pathDone() {
            return this.isDone();
        }

        @Override
        public void walkTo(double x, double y, double z, double speed) {
            super.moveTo(x, y, z, speed);
        }

        @Override
        public void tick() {
            super.tick();
            steer(this.mob, this);
        }

        @Override
        public boolean moveTo(double x, double y, double z, double speed) {
            return redirected(x, y, z, speed);
        }

        @Override
        public boolean moveTo(Entity entity, double speed) {
            return redirectedEntity(entity, speed);
        }

        @Override
        public void stop() {
            keepMoving(this.mob, super::stop);
        }

        private boolean redirected(double x, double y, double z, double speed) {
            return switch (action(this.mob, x, y, z)) {
                case PASS -> super.moveTo(x, y, z, speed);
                case STOP -> {
                    super.stop();
                    yield false;
                }
                case OWNER -> {
                    Player owner = PettingCompat.owner(this.mob);
                    yield owner == null
                            ? super.moveTo(x, y, z, speed)
                            : super.moveTo(owner.getX(), owner.getY(), owner.getZ(), speed);
                }
            };
        }

        private boolean redirectedEntity(Entity entity, double speed) {
            if (!(entity instanceof Player player && PettingCompat.isOwnedBy(this.mob, player))) {
                return super.moveTo(entity, speed);
            }
            return switch (action(this.mob, entity.getX(), entity.getY(), entity.getZ())) {
                case PASS -> super.moveTo(entity, speed);
                case STOP -> {
                    super.stop();
                    yield false;
                }
                case OWNER -> {
                    Player owner = PettingCompat.owner(this.mob);
                    yield owner == null ? super.moveTo(entity, speed) : super.moveTo(owner, speed);
                }
            };
        }
    }
}
