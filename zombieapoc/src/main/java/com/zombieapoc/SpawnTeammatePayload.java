package com.zombieapoc;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Пакет клиент -> сервер: позвать союзника (variant 0..2) или убрать всех (-1). */
public record SpawnTeammatePayload(int variant) implements CustomPayload {
    public static final CustomPayload.Id<SpawnTeammatePayload> ID =
            new CustomPayload.Id<>(Identifier.of(ZombieApocMod.MOD_ID, "spawn_teammate"));

    public static final PacketCodec<RegistryByteBuf, SpawnTeammatePayload> CODEC =
            PacketCodec.tuple(PacketCodecs.INTEGER, SpawnTeammatePayload::variant, SpawnTeammatePayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
