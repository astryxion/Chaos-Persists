package com.astryxion.chaospersists.compat.petting;

import com.astryxion.chaospersists.core.ChaosPersists;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Re-applies pet follow after a reload. Tame itself installs the path immediately. */
@Mod.EventBusSubscriber(modid = ChaosPersists.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PetFollowTicker {

    private PetFollowTicker() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        if ((mob.tickCount & 15) != 0 || !isChaosMob(mob) || !PettingCompat.isTamed(mob)) {
            return;
        }
        PetFollowNavigation.nudge(mob);
    }

    private static boolean isChaosMob(Mob mob) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        return id != null && ChaosPersists.MODID.equals(id.getNamespace());
    }
}
