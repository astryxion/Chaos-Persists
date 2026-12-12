package com.astryxion.chaospersists.compat.jer;

import com.astryxion.chaospersists.core.ChaosPersists;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jeresources.api.IJERAPI;
import jeresources.api.IJERPlugin;
import jeresources.api.IMobRegistry;
import jeresources.api.JERPlugin;
import jeresources.api.drop.LootDrop;
import jeresources.compatibility.api.JERAPI;
import jeresources.entry.MobEntry;
import jeresources.jei.JEIConfig;
import jeresources.registry.MobRegistry;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Tells Just Enough Resources what Chaos Persists mobs drop.
 *
 * <p>JER never calls {@code dropCustomDeathLoot}, and these mobs do not use loot-table JSON.
 * This plugin registers the same items with JER's Java drop list. The class is only loaded when
 * JER is installed, so the game still starts without it.
 */
@JERPlugin
public class ChaosJerPlugin implements IJERPlugin {
    private static final Logger LOGGER = LogManager.getLogger("chaospersists");
    /** Set when JER itself calls {@link #receive}. The JEI hook then leaves recipe publishing to JER. */
    private static volatile boolean handedToJer;

    @Override
    public void receive(IJERAPI api) {
        handedToJer = true;
        List<MobDrops> mobs = collect(api.getLevel());
        IMobRegistry registry = api.getMobRegistry();
        for (MobDrops mob : mobs) {
            registry.register(mob.entity, mob.drops);
        }
        LOGGER.info("Registered death drops for {} Chaos Persists mobs with Just Enough Resources", mobs.size());
    }

    /**
     * The JER builds in the test instances scan for the wrong annotation type, so {@link #receive}
     * never runs. JEI does load our plugin, and this adds the mob pages directly.
     */
    public static void contributeRecipes(IRecipeRegistration registration) {
        if (handedToJer) {
            return;
        }
        List<MobDrops> mobs = collect(JERAPI.getInstance().getLevel());
        Map<EntityType<?>, List<MobEntry>> existing = new HashMap<>();
        for (MobEntry entry : MobRegistry.getInstance().getMobs()) {
            try {
                LivingEntity entity = entry.getEntity();
                if (entity == null) {
                    continue;
                }
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
                if (id == null || !ChaosPersists.MODID.equals(id.getNamespace())) {
                    continue;
                }
                existing.computeIfAbsent(entity.getType(), key -> new ArrayList<>()).add(entry);
            } catch (Throwable ignored) {
                // A vanilla page that cannot be created is not one of ours.
            }
        }
        List<MobEntry> added = new ArrayList<>();
        int replaced = 0;
        for (MobDrops mob : mobs) {
            List<MobEntry> pages = existing.get(mob.entity.getType());
            if (pages != null && !pages.isEmpty()) {
                // JER already made a page from the empty loot table. Filling that page keeps
                // the drops on the first page instead of adding a second one.
                List<LootDrop> drops = List.of(mob.drops);
                for (MobEntry entry : pages) {
                    entry.setDrops(drops);
                    replaced++;
                }
            } else {
                LivingEntity entity = mob.entity;
                added.add(MobEntry.create(() -> entity, mob.drops));
            }
        }
        if (!added.isEmpty()) {
            registration.addRecipes(JEIConfig.MOB_TYPE, added);
        }
        LOGGER.info(
                "Put Chaos Persists drops on {} existing JER pages and added {}",
                replaced,
                added.size());
    }

    private static List<MobDrops> collect(Level level) {
        List<MobDrops> mobs = new ArrayList<>();
        if (level == null) {
            return mobs;
        }
        Map<String, List<LootDrop>> byClass = readDrops();
        if (byClass.isEmpty()) {
            LOGGER.warn("Chaos Persists JER drop list was empty");
            return mobs;
        }
        List<String> skipped = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id == null || !ChaosPersists.MODID.equals(id.getNamespace())) {
                continue;
            }
            try {
                Entity created = type.create(level);
                if (!(created instanceof LivingEntity living)) {
                    continue;
                }
                List<LootDrop> drops = byClass.get(living.getClass().getSimpleName());
                if (drops == null || drops.isEmpty()) {
                    continue;
                }
                mobs.add(new MobDrops(living, drops.toArray(new LootDrop[0])));
            } catch (Throwable failure) {
                skipped.add(id.toString());
            }
        }
        if (!skipped.isEmpty()) {
            LOGGER.warn("JER skipped {} Chaos Persists mobs that could not be created: {}", skipped.size(), skipped);
        }
        return mobs;
    }

    private record MobDrops(LivingEntity entity, LootDrop[] drops) {}

    private static Map<String, List<LootDrop>> readDrops() {
        Map<String, List<LootDrop>> byClass = new HashMap<>();
        InputStream in = ChaosJerPlugin.class.getResourceAsStream("/assets/chaospersists/jer/drops.tsv");
        if (in == null) {
            return byClass;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\t");
                if (parts.length != 5) {
                    continue;
                }
                ResourceLocation itemId = parseId(parts[4]);
                if (itemId == null || !BuiltInRegistries.ITEM.containsKey(itemId)) {
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.get(itemId);
                if (item == null || item == Items.AIR) {
                    continue;
                }
                int min = parseCount(parts[1]);
                int max = Math.max(min, parseCount(parts[2]));
                float chance = Float.parseFloat(parts[3]);
                if (chance <= 0.0f) {
                    continue;
                }
                byClass.computeIfAbsent(parts[0], key -> new ArrayList<>())
                        .add(new LootDrop(item, min, max, Math.min(1.0f, chance)));
            }
        } catch (Exception failure) {
            LOGGER.warn("Could not read Chaos Persists JER drop list", failure);
        }
        return byClass;
    }

    private static int parseCount(String text) {
        try {
            return Math.max(1, Integer.parseInt(text.trim()));
        } catch (NumberFormatException failure) {
            return 1;
        }
    }

    private static ResourceLocation parseId(String id) {
        int colon = id.indexOf(':');
        if (colon <= 0 || colon >= id.length() - 1) {
            return null;
        }
        return ResourceLocation.fromNamespaceAndPath(id.substring(0, colon), id.substring(colon + 1));
    }
}
