package com.zombieapoc;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.*;

public class WaveManager {
    private static final Map<UUID, Integer> quota = new HashMap<>();
    private static final Map<UUID, Integer> kills = new HashMap<>();
    private static final List<ZombieEntity> bombers = new ArrayList<>();
    private static final List<ZombieEntity> spitters = new ArrayList<>();
    private static boolean waveActive = false;
    private static long lastWaveDay = -1;
    private static int currentWave = 0;

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(WaveManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            quota.clear();
            kills.clear();
            bombers.clear();
            spitters.clear();
            waveActive = false;
            lastWaveDay = -1;
        });
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, entity, killed, damageSource) -> {
            if (waveActive && entity instanceof ServerPlayerEntity p && killed instanceof ZombieEntity) {
                kills.merge(p.getUuid(), 1, Integer::sum);
            }
        });
    }

    private static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) return;
        long time = world.getTimeOfDay();
        long day = time / 24000L;
        long tod = time % 24000L;

        if (!waveActive && tod >= 13000 && tod < 23000 && day != lastWaveDay) {
            startWave(world, day);
        }
        if (waveActive) {
            if (tod >= 23000 || tod < 12500) {
                endWave(world);
            } else if (world.getTime() % 40 == 0) {
                spawnTick(world);
            }
        }
        if (world.getTime() % 5 == 0) {
            tickBombers(world);
            tickSpitters(world);
        }
    }

    private static void startWave(ServerWorld world, long day) {
        lastWaveDay = day;
        waveActive = true;
        currentWave = (int) day + 1;
        quota.clear();
        kills.clear();
        int count = Math.min(6 + currentWave * 3, 60);
        for (ServerPlayerEntity p : world.getPlayers()) {
            quota.put(p.getUuid(), count);
            p.sendMessage(Text.literal("§4☠ Волна " + currentWave + " началась! Зомби: " + count), false);
        }
    }

    private static void endWave(ServerWorld world) {
        waveActive = false;
        for (ServerPlayerEntity p : world.getPlayers()) {
            int k = kills.getOrDefault(p.getUuid(), 0);
            if (k <= 0) continue;
            p.getInventory().offerOrDrop(new ItemStack(ModItems.BULLET, Math.min(4 + k, 32)));
            p.getInventory().offerOrDrop(new ItemStack(ModItems.SHELL, Math.min(2 + k / 3, 16)));
            if (k >= 5) p.getInventory().offerOrDrop(new ItemStack(ModItems.ANTIDOTE, 1));
            if (k >= 8) p.getInventory().offerOrDrop(new ItemStack(ModItems.MEDKIT, 1));
            p.sendMessage(Text.literal("§aРассвет. Волна пережита! Убито зомби: " + k + ". Награда получена."), false);
        }
        quota.clear();
        kills.clear();
    }

    private static void spawnTick(ServerWorld world) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            Integer left = quota.get(p.getUuid());
            if (left == null || left <= 0) continue;
            int near = world.getEntitiesByClass(ZombieEntity.class, p.getBoundingBox().expand(40), z -> true).size();
            if (near >= 25) continue;
            int spawned = 0;
            for (int i = 0; i < Math.min(left, 3); i++) {
                if (trySpawn(world, p)) spawned++;
            }
            quota.put(p.getUuid(), left - spawned);
        }
    }

    private static boolean trySpawn(ServerWorld world, ServerPlayerEntity player) {
        Random r = world.getRandom();
        double ang = r.nextDouble() * Math.PI * 2;
        double dist = 18 + r.nextInt(10);
        int x = (int) (player.getX() + Math.cos(ang) * dist);
        int zc = (int) (player.getZ() + Math.sin(ang) * dist);
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, zc);
        if (Math.abs(y - player.getY()) > 20) return false;
        BlockPos pos = new BlockPos(x, y, zc);
        if (!world.getBlockState(pos.down()).isSolidBlock(world, pos.down())) return false;

        ZombieEntity z = EntityType.ZOMBIE.create(world, SpawnReason.EVENT);
        if (z == null) return false;
        z.refreshPositionAndAngles(x + 0.5, y, zc + 0.5, r.nextFloat() * 360f, 0f);
        z.initialize(world, world.getLocalDifficulty(pos), SpawnReason.EVENT, null);
        z.setBaby(false);
        z.setPersistent();
        z.setTarget(player);
        setAttr(z, EntityAttributes.FOLLOW_RANGE, 48);

        int roll = r.nextInt(100);
        if (currentWave >= 2 && roll < 22) {                 // Бегун
            setAttr(z, EntityAttributes.MOVEMENT_SPEED, 0.36);
            setAttr(z, EntityAttributes.MAX_HEALTH, 14);
            name(z, "§eБегун");
        } else if (currentWave >= 3 && roll >= 22 && roll < 34) {   // Танк
            setAttr(z, EntityAttributes.MAX_HEALTH, 60);
            setAttr(z, EntityAttributes.MOVEMENT_SPEED, 0.19);
            setAttr(z, EntityAttributes.ATTACK_DAMAGE, 6);
            setAttr(z, EntityAttributes.KNOCKBACK_RESISTANCE, 0.8);
            name(z, "§6Танк");
        } else if (currentWave >= 3 && roll >= 34 && roll < 44) {   // Заражённый (взрывается)
            setAttr(z, EntityAttributes.MOVEMENT_SPEED, 0.30);
            name(z, "§cЗаражённый");
            bombers.add(z);
        } else if (currentWave >= 4 && roll >= 44 && roll < 54) {   // Плеватель
            name(z, "§2Плеватель");
            spitters.add(z);
        }
        EntityAttributeInstance hp = z.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(hp.getBaseValue() + Math.min(currentWave, 20));
        z.setHealth(z.getMaxHealth());
        return world.spawnEntity(z);
    }

    private static void setAttr(ZombieEntity z, RegistryEntry<EntityAttribute> attr, double value) {
        EntityAttributeInstance inst = z.getAttributeInstance(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    private static void name(ZombieEntity z, String name) {
        z.setCustomName(Text.literal(name));
        z.setCustomNameVisible(true);
    }

    private static void tickBombers(ServerWorld world) {
        Iterator<ZombieEntity> it = bombers.iterator();
        while (it.hasNext()) {
            ZombieEntity z = it.next();
            if (z.isRemoved() || !z.isAlive()) {
                it.remove();
                continue;
            }
            PlayerEntity p = world.getClosestPlayer(z, 2.8);
            if (p != null && !p.isSpectator()) {
                world.createExplosion(z, z.getX(), z.getY(), z.getZ(), 2.2f, World.ExplosionSourceType.NONE);
                z.discard();
                it.remove();
            }
        }
    }

    private static void tickSpitters(ServerWorld world) {
        Iterator<ZombieEntity> it = spitters.iterator();
        while (it.hasNext()) {
            ZombieEntity z = it.next();
            if (z.isRemoved() || !z.isAlive()) {
                it.remove();
                continue;
            }
            if ((world.getTime() + z.getId()) % 50 >= 5) continue;
            PlayerEntity p = world.getClosestPlayer(z, 12.0);
            if (p == null || p.isSpectator() || p.isCreative() || !z.canSee(p) || z.distanceTo(p) < 3) continue;

            Vec3d from = z.getEyePos();
            Vec3d to = p.getEyePos();
            for (int i = 1; i <= 8; i++) {
                Vec3d pt = from.lerp(to, i / 8.0);
                world.spawnParticles(ParticleTypes.ITEM_SLIME, pt.x, pt.y, pt.z, 2, 0.05, 0.05, 0.05, 0.0);
            }
            world.playSound(null, z.getX(), z.getY(), z.getZ(),
                    SoundEvents.ENTITY_LLAMA_SPIT, SoundCategory.HOSTILE, 1.0f, 0.8f);
            p.damage(world, world.getDamageSources().magic(), 3.0f);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 60, 0));
        }
    }
}
