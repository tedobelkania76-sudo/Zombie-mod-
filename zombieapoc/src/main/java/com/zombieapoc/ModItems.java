package com.zombieapoc;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ToolMaterial;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.function.Function;
import java.util.function.Supplier;

public class ModItems {
    public static final Item SHELL = reg("shotgun_shell", Item::new, new Item.Settings());
    public static final Item BULLET = reg("bullet", Item::new, new Item.Settings());
    public static final Item PISTOL = reg("pistol",
            s -> new GunItem(s, () -> BULLET, 1, 0.01, 6.0f, 12, 60, 1.7f),
            new Item.Settings().maxDamage(300));
    public static final Item SHOTGUN = reg("shotgun",
            s -> new GunItem(s, () -> SHELL, 7, 0.09, 3.5f, 25, 22, 1.1f),
            new Item.Settings().maxDamage(200));
    // sword() задаёт урон/скорость атаки как у меча; maxDamage вызываем после него, чтобы прочность была 250
    public static final Item BAT = reg("bat", BatItem::new,
            new Item.Settings().sword(ToolMaterial.WOOD, 4.0f, -2.8f).maxDamage(250));
    public static final Item ANTIDOTE = reg("antidote", AntidoteItem::new, new Item.Settings().maxCount(8));
    public static final Item MEDKIT = reg("medkit", MedkitItem::new, new Item.Settings().maxCount(4));

    private static Item reg(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(ZombieApocMod.MOD_ID, name));
        return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(PISTOL);
            entries.add(SHOTGUN);
            entries.add(BAT);
            entries.add(BULLET);
            entries.add(SHELL);
            entries.add(ANTIDOTE);
            entries.add(MEDKIT);
        });
    }

    // ---------- Огнестрел ----------
    public static class GunItem extends Item {
        private final Supplier<Item> ammo;
        private final int pellets;
        private final double spread;
        private final float damage;
        private final int cooldown;
        private final double range;
        private final float pitch;

        public GunItem(Settings settings, Supplier<Item> ammo, int pellets, double spread,
                       float damage, int cooldown, double range, float pitch) {
            super(settings);
            this.ammo = ammo;
            this.pellets = pellets;
            this.spread = spread;
            this.damage = damage;
            this.cooldown = cooldown;
            this.range = range;
            this.pitch = pitch;
        }

        private int findAmmo(PlayerEntity player) {
            for (int i = 0; i < player.getInventory().size(); i++) {
                ItemStack s = player.getInventory().getStack(i);
                if (!s.isEmpty() && s.isOf(ammo.get())) return i;
            }
            return -1;
        }

        @Override
        public ActionResult use(World world, PlayerEntity player, Hand hand) {
            ItemStack gun = player.getStackInHand(hand);
            boolean creative = player.getAbilities().creativeMode;
            int slot = creative ? -1 : findAmmo(player);
            if (!creative && slot < 0) {
                if (!world.isClient()) player.sendMessage(Text.literal("§cНет патронов!"), true);
                return ActionResult.FAIL;
            }
            // кулдаун ставим до расхода прочности: если оружие сломается, стак станет пустым
            player.getItemCooldownManager().set(gun, cooldown);
            if (world instanceof ServerWorld serverWorld) {
                shoot(serverWorld, player);
                if (!creative) {
                    player.getInventory().getStack(slot).decrement(1);
                    gun.damage(1, player, hand);
                }
            }
            return ActionResult.SUCCESS;
        }

        private void shoot(ServerWorld world, PlayerEntity player) {
            Vec3d start = player.getEyePos();
            Vec3d look = player.getRotationVec(1.0f);
            Random rnd = player.getRandom();

            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 0.6f, pitch);
            Vec3d muzzle = start.add(look.multiply(0.8));
            world.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 4, 0.05, 0.05, 0.05, 0.01);

            for (int i = 0; i < pellets; i++) {
                Vec3d dir = look.add(
                        (rnd.nextDouble() - 0.5) * 2 * spread,
                        (rnd.nextDouble() - 0.5) * 2 * spread,
                        (rnd.nextDouble() - 0.5) * 2 * spread).normalize();
                Vec3d end = start.add(dir.multiply(range));
                HitResult blockHit = world.raycast(new RaycastContext(start, end,
                        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
                if (blockHit.getType() != HitResult.Type.MISS) end = blockHit.getPos();

                Box box = new Box(start, end).expand(1.0);
                EntityHitResult hit = ProjectileUtil.raycast(player, start, end, box,
                        e -> !e.isSpectator() && e.canHit(), start.squaredDistanceTo(end));
                if (hit != null) {
                    Entity target = hit.getEntity();
                    target.timeUntilRegen = 0;
                    target.damage(world, world.getDamageSources().playerAttack(player), damage);
                    Vec3d p = hit.getPos();
                    world.spawnParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.05);
                }
            }
        }
    }

    // ---------- Бита ----------
    public static class BatItem extends Item {
        public BatItem(Settings settings) {
            super(settings);
        }

        @Override
        public void postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            float yaw = attacker.getYaw() * 0.017453292f;
            target.takeKnockback(0.9, MathHelper.sin(yaw), -MathHelper.cos(yaw));
            super.postHit(stack, target, attacker);
        }
    }

    // ---------- Антидот ----------
    public static class AntidoteItem extends Item {
        public AntidoteItem(Settings settings) {
            super(settings);
        }

        @Override
        public ActionResult use(World world, PlayerEntity player, Hand hand) {
            ItemStack stack = player.getStackInHand(hand);
            player.getItemCooldownManager().set(stack, 20);
            if (!world.isClient()) {
                player.removeStatusEffect(ModEffects.INFECTION);
                player.removeStatusEffect(StatusEffects.POISON);
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ENTITY_GENERIC_DRINK, SoundCategory.PLAYERS, 1.0f, 1.0f);
                player.sendMessage(Text.literal("§aВы вылечились от заражения."), true);
            }
            if (!player.getAbilities().creativeMode) stack.decrement(1);
            return ActionResult.SUCCESS;
        }
    }

    // ---------- Аптечка ----------
    public static class MedkitItem extends Item {
        public MedkitItem(Settings settings) {
            super(settings);
        }

        @Override
        public ActionResult use(World world, PlayerEntity player, Hand hand) {
            ItemStack stack = player.getStackInHand(hand);
            player.getItemCooldownManager().set(stack, 40);
            if (!world.isClient()) {
                player.heal(10.0f);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ITEM_BONE_MEAL_USE, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            if (!player.getAbilities().creativeMode) stack.decrement(1);
            return ActionResult.SUCCESS;
        }
    }
}
