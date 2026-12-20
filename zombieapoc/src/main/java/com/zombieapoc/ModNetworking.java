package com.zombieapoc;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public class ModNetworking {
    public static final int MAX_TEAMMATES = 6;
    private static final String[] NAMES = {"Солдат", "Боец", "Медик"};

    public static void register() {
        PayloadTypeRegistry.playC2S().register(SpawnTeammatePayload.ID, SpawnTeammatePayload.CODEC);
        // обработчик вызывается в основном потоке сервера
        ServerPlayNetworking.registerGlobalReceiver(SpawnTeammatePayload.ID,
                (payload, context) -> handle(context.player(), payload.variant()));
    }

    private static void handle(ServerPlayerEntity player, int variant) {
        ServerWorld world = (ServerWorld) player.getEntityWorld();
        List<? extends TeammateEntity> mine =
                world.getEntitiesByType(ModEntities.TEAMMATE, e -> player.getUuid().equals(e.getOwnerUuid()));

        if (variant == -1) {
            for (TeammateEntity e : mine) e.discard();
            player.sendMessage(Text.literal("§7Все союзники убраны."), true);
            return;
        }
        if (variant < 0 || variant > 2) return;
        if (mine.size() >= MAX_TEAMMATES) {
            player.sendMessage(Text.literal("§cМаксимум союзников: " + MAX_TEAMMATES), true);
            return;
        }

        TeammateEntity e = ModEntities.TEAMMATE.create(world, SpawnReason.COMMAND);
        if (e == null) return;
        Vec3d off = Vec3d.fromPolar(0.0f, player.getYaw()).multiply(2.0);
        double rx = (world.getRandom().nextDouble() - 0.5) * 1.0;
        double rz = (world.getRandom().nextDouble() - 0.5) * 1.0;
        e.refreshPositionAndAngles(player.getX() + off.x + rx, player.getY(), player.getZ() + off.z + rz,
                player.getYaw() + 180.0f, 0.0f);
        e.setOwner(player);
        e.applyVariant(variant);
        e.setPersistent();
        e.setCustomName(Text.literal("§a" + NAMES[variant]));
        e.setCustomNameVisible(true);
        world.spawnEntity(e);
        player.sendMessage(Text.literal("§aСоюзник: " + NAMES[variant] + " (" + (mine.size() + 1) + "/" + MAX_TEAMMATES + ")"), true);
    }
}
