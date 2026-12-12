package com.astryxion.chaospersists.compat.petting;

import com.astryxion.chaospersists.core.ChaosPersists;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Golden wheat tames Chaos Persists hostiles. Petting's built-in treats skip monsters,
 * and when the item does not qualify the click is ignored.
 */
@Mod.EventBusSubscriber(modid = ChaosPersists.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PettingInteractGuard {

    private PettingInteractGuard() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getTarget() instanceof Monster monster) || !isChaosMob(monster)) {
            return;
        }
        Player player = event.getEntity();
        ItemStack stack = player.getItemInHand(event.getHand());
        if (!isGoldenWheat(stack) || PettingCompat.isOwnedBy(monster, player)) {
            return;
        }
        if (!PettingCompat.tryTame(monster, player)) {
            return;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        monster.setTarget(null);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static boolean isChaosMob(LivingEntity mob) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        return id != null && ChaosPersists.MODID.equals(id.getNamespace());
    }

    private static boolean isGoldenWheat(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && "petting".equals(id.getNamespace()) && "golden_wheat".equals(id.getPath());
    }
}
