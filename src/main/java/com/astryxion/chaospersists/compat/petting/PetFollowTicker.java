package com.astryxion.chaospersists.compat.petting;

import com.astryxion.chaospersists.core.ChaosPersists;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Re-applies pet follow after a reload. Tame itself installs the path immediately. */
@EventBusSubscriber(modid = ChaosPersists.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class PetFollowTicker {

    private PetFollowTicker() {}

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        if ((mob.tickCount & 15) != 0 || !isChaosMob(mob) || !PettingCompat.isTamed(mob)) {
            return;
        }
        PetFollowNavigation.nudge(mob);
    }

    private static boolean isChaosMob(Mob mob) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return id != null && ChaosPersists.MODID.equals(id.getNamespace());
    }
}
