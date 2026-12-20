package com.zombieapoc;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.item.Item;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.entry.LeafEntry;
import net.minecraft.loot.function.SetCountLootFunction;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraft.util.Identifier;

import java.util.Set;

public class ModLoot {
    private static final Set<Identifier> CHESTS = Set.of(
            Identifier.ofVanilla("chests/simple_dungeon"),
            Identifier.ofVanilla("chests/abandoned_mineshaft"),
            Identifier.ofVanilla("chests/desert_pyramid"),
            Identifier.ofVanilla("chests/jungle_temple"),
            Identifier.ofVanilla("chests/stronghold_corridor"),
            Identifier.ofVanilla("chests/shipwreck_supply"),
            Identifier.ofVanilla("chests/spawn_bonus_chest"),
            Identifier.ofVanilla("chests/village/village_weaponsmith"),
            Identifier.ofVanilla("chests/village/village_plains_house"),
            Identifier.ofVanilla("chests/village/village_savanna_house"),
            Identifier.ofVanilla("chests/village/village_desert_house"),
            Identifier.ofVanilla("chests/village/village_snowy_house"),
            Identifier.ofVanilla("chests/village/village_taiga_house"));

    private static final Identifier ZOMBIE = Identifier.ofVanilla("entities/zombie");

    private static LeafEntry.Builder<?> item(Item item, int weight, float min, float max) {
        return ItemEntry.builder(item).weight(weight)
                .apply(SetCountLootFunction.builder(UniformLootNumberProvider.create(min, max)));
    }

    public static void register() {
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            if (!source.isBuiltin()) return;
            Identifier id = key.getValue();

            if (CHESTS.contains(id)) {
                LootPool.Builder pool = LootPool.builder()
                        .rolls(UniformLootNumberProvider.create(0.0f, 3.0f))
                        .with(item(ModItems.BULLET, 14, 4, 14))
                        .with(item(ModItems.SHELL, 10, 3, 8))
                        .with(item(ModItems.MEDKIT, 6, 1, 1))
                        .with(item(ModItems.ANTIDOTE, 5, 1, 2))
                        .with(item(ModItems.BAT, 4, 1, 1))
                        .with(item(ModItems.PISTOL, 3, 1, 1))
                        .with(item(ModItems.SHOTGUN, 2, 1, 1));
                tableBuilder.pool(pool);
            } else if (ZOMBIE.equals(id)) {
                LootPool.Builder pool = LootPool.builder()
                        .rolls(ConstantLootNumberProvider.create(1))
                        .conditionally(RandomChanceLootCondition.builder(0.2f))
                        .with(item(ModItems.BULLET, 5, 1, 3))
                        .with(item(ModItems.SHELL, 3, 1, 2))
                        .with(item(ModItems.ANTIDOTE, 1, 1, 1));
                tableBuilder.pool(pool);
            }
        });
    }
}
