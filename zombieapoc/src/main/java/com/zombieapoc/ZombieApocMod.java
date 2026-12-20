package com.zombieapoc;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public class ZombieApocMod implements ModInitializer {
    public static final String MOD_ID = "zombieapoc";

    @Override
    public void onInitialize() {
        ModEntities.register();
        ModNetworking.register();
        ModEffects.register();
        ModItems.register();
        ModLoot.register();
        WaveManager.register();

        // Укус зомби может заразить игрока
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity player && source.getAttacker() instanceof ZombieEntity) {
                if (player.getRandom().nextFloat() < 0.35f && !player.hasStatusEffect(ModEffects.INFECTION)) {
                    player.addStatusEffect(new StatusEffectInstance(ModEffects.INFECTION, 20 * 40, 0));
                    player.sendMessage(Text.literal("§cВас укусили! Вы заражены. Нужен антидот."), true);
                }
            }
            return true;
        });
    }
}
