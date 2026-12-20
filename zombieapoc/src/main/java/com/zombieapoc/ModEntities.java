package com.zombieapoc;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class ModEntities {
    public static final RegistryKey<EntityType<?>> TEAMMATE_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE,
            Identifier.of(ZombieApocMod.MOD_ID, "teammate"));

    public static final EntityType<TeammateEntity> TEAMMATE = Registry.register(Registries.ENTITY_TYPE,
            TEAMMATE_KEY,
            EntityType.Builder.create(TeammateEntity::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.8f)
                    .build(TEAMMATE_KEY));

    public static void register() {
        FabricDefaultAttributeRegistry.register(TEAMMATE, TeammateEntity.createTeammateAttributes());
    }
}
