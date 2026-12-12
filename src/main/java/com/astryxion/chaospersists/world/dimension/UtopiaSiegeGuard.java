package com.astryxion.chaospersists.world.dimension;

import com.astryxion.chaospersists.core.ChaosPersists;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 1.20.1 village sieges do not read {@code minecraft:without_zombie_sieges} (that tag arrived in
 * 1.21). Utopia has villages, so the siege still runs. Cancel the siege spawn there.
 */
@Mod.EventBusSubscriber(modid = ChaosPersists.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UtopiaSiegeGuard {

    private UtopiaSiegeGuard() {}

    @SubscribeEvent
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getSpawnType() != MobSpawnType.EVENT || !(event.getEntity() instanceof Zombie)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ResourceLocation dimension = level.dimension().location();
        if (!ChaosPersists.MODID.equals(dimension.getNamespace()) || !"utopia".equals(dimension.getPath())) {
            return;
        }
        if (level.getRaidAt(event.getEntity().blockPosition()) != null) {
            return;
        }
        event.setSpawnCancelled(true);
    }
}
