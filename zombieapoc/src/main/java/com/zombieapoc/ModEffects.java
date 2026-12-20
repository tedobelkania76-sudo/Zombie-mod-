package com.zombieapoc;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

public class ModEffects {
    public static RegistryEntry<StatusEffect> INFECTION;

    public static void register() {
        INFECTION = Registry.registerReference(Registries.STATUS_EFFECT,
                Identifier.of(ZombieApocMod.MOD_ID, "infection"), new InfectionEffect());
    }

    public static class InfectionEffect extends StatusEffect {
        public InfectionEffect() {
            super(StatusEffectCategory.HARMFUL, 0x4F7A28);
            addAttributeModifier(EntityAttributes.MOVEMENT_SPEED,
                    Identifier.of(ZombieApocMod.MOD_ID, "infection_slow"), -0.15,
                    EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override
        public boolean canApplyUpdateEffect(int duration, int amplifier) {
            return duration % 40 == 0;
        }

        @Override
        public boolean applyUpdateEffect(ServerWorld world, LivingEntity entity, int amplifier) {
            if (entity.getHealth() > 2.0f) {
                entity.damage(world, entity.getDamageSources().magic(), 1.0f + amplifier);
            }
            return true;
        }
    }
}
