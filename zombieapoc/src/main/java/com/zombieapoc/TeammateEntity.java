package com.zombieapoc;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.ProjectileAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.UUID;

public class TeammateEntity extends PathAwareEntity implements RangedAttackMob {
    public static final int SOLDIER = 0;
    public static final int BRAWLER = 1;
    public static final int MEDIC = 2;

    private static final TrackedData<Integer> VARIANT =
            DataTracker.registerData(TeammateEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private UUID ownerUuid;
    private boolean variantApplied = false;

    public TeammateEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createTeammateAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 24.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.3)
                .add(EntityAttributes.ATTACK_DAMAGE, 3.0)
                .add(EntityAttributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(VARIANT, 0);
    }

    public int getVariant() {
        return dataTracker.get(VARIANT);
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwner(PlayerEntity player) {
        ownerUuid = player.getUuid();
    }

    public PlayerEntity getOwner() {
        return ownerUuid == null ? null : getEntityWorld().getPlayerByUuid(ownerUuid);
    }

    private void setAttr(RegistryEntry<EntityAttribute> attr, double value) {
        EntityAttributeInstance inst = getAttributeInstance(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    /** Настраивает тип союзника: характеристики, оружие и цели. Вызывается один раз. */
    public void applyVariant(int variant) {
        if (variantApplied) return;
        variantApplied = true;
        dataTracker.set(VARIANT, variant);

        if (variant == SOLDIER) {
            setAttr(EntityAttributes.MAX_HEALTH, 24);
            setAttr(EntityAttributes.MOVEMENT_SPEED, 0.3);
            equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            goalSelector.add(2, new ProjectileAttackGoal(this, 1.0, 20, 18.0f));
            targetSelector.add(1, new RevengeGoal(this));
            targetSelector.add(2, new ActiveTargetGoal<>(this, HostileEntity.class, true));
        } else if (variant == BRAWLER) {
            setAttr(EntityAttributes.MAX_HEALTH, 40);
            setAttr(EntityAttributes.MOVEMENT_SPEED, 0.32);
            setAttr(EntityAttributes.ATTACK_DAMAGE, 7);
            setAttr(EntityAttributes.KNOCKBACK_RESISTANCE, 0.4);
            equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.BAT));
            goalSelector.add(2, new MeleeAttackGoal(this, 1.25, true));
            targetSelector.add(1, new RevengeGoal(this));
            targetSelector.add(2, new ActiveTargetGoal<>(this, HostileEntity.class, true));
        } else {
            setAttr(EntityAttributes.MAX_HEALTH, 22);
            setAttr(EntityAttributes.MOVEMENT_SPEED, 0.3);
            equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.MEDKIT));
        }
        setHealth(getMaxHealth());
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(4, new FollowOwnerGoal(this, 1.2));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(8, new LookAroundGoal(this));
    }

    /** Экипировка союзников (лук, бита, аптечка) не выпадает при смерти. */
    @Override
    protected void dropEquipment(ServerWorld world, DamageSource source, boolean causedByPlayer) {
    }

    @Override
    public void tick() {
        super.tick();
        if (getEntityWorld().isClient()) return;
        ServerWorld world = (ServerWorld) getEntityWorld();

        PlayerEntity owner = getOwner();
        if (owner != null && getTarget() != null && squaredDistanceTo(owner) > 400) {
            setTarget(null);
        }

        // Союзники отвлекают на себя зомби поблизости
        if (age % 40 == 0) {
            for (ZombieEntity z : world.getEntitiesByClass(ZombieEntity.class,
                    getBoundingBox().expand(10), zz -> true)) {
                if (z.getTarget() == null && getRandom().nextFloat() < 0.4f) z.setTarget(this);
            }
        }

        // Медик лечит хозяина (и снимает заражение) и других союзников
        if (getVariant() == MEDIC && age % 60 == 0) {
            if (owner != null && squaredDistanceTo(owner) < 144) {
                boolean did = false;
                if (owner.getHealth() < owner.getMaxHealth()) {
                    owner.heal(4.0f);
                    did = true;
                }
                if (owner.hasStatusEffect(ModEffects.INFECTION)) {
                    owner.removeStatusEffect(ModEffects.INFECTION);
                    did = true;
                }
                if (did) {
                    world.spawnParticles(ParticleTypes.HEART,
                            owner.getX(), owner.getBodyY(0.8), owner.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
                }
            }
            for (TeammateEntity t : world.getEntitiesByClass(TeammateEntity.class,
                    getBoundingBox().expand(8), tt -> tt != this)) {
                if (t.getHealth() < t.getMaxHealth()) t.heal(2.0f);
            }
        }
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (source.getAttacker() instanceof PlayerEntity p && p.getUuid().equals(ownerUuid)) return false;
        return super.damage(world, source, amount);
    }

    @Override
    public void shootAt(LivingEntity target, float pullProgress) {
        PersistentProjectileEntity arrow = ProjectileUtil.createArrowProjectile(
                this, new ItemStack(Items.ARROW), pullProgress, getMainHandStack());
        double dx = target.getX() - getX();
        double dy = target.getBodyY(0.3333) - arrow.getY();
        double dz = target.getZ() - getZ();
        double h = Math.sqrt(dx * dx + dz * dz);
        arrow.setVelocity(dx, dy + h * 0.2, dz, 1.6f, 4.0f);
        playSound(SoundEvents.ENTITY_SKELETON_SHOOT, 1.0f, 1.0f / (getRandom().nextFloat() * 0.4f + 0.8f));
        getEntityWorld().spawnEntity(arrow);
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        if (ownerUuid != null) view.putString("Owner", ownerUuid.toString());
        view.putInt("Variant", getVariant());
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        view.getOptionalString("Owner").ifPresent(s -> {
            try {
                ownerUuid = UUID.fromString(s);
            } catch (IllegalArgumentException ignored) {
            }
        });
        applyVariant(view.getInt("Variant", 0));
    }

    // ---------- Следование за хозяином ----------
    static class FollowOwnerGoal extends Goal {
        private final TeammateEntity mob;
        private final double speed;

        FollowOwnerGoal(TeammateEntity mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Goal.Control.MOVE));
        }

        @Override
        public boolean canStart() {
            PlayerEntity owner = mob.getOwner();
            return owner != null && !owner.isSpectator() && mob.getTarget() == null
                    && mob.squaredDistanceTo(owner) > 36.0;
        }

        @Override
        public boolean shouldContinue() {
            PlayerEntity owner = mob.getOwner();
            return owner != null && mob.getTarget() == null && mob.squaredDistanceTo(owner) > 9.0;
        }

        @Override
        public void tick() {
            PlayerEntity owner = mob.getOwner();
            if (owner == null) return;
            if (mob.squaredDistanceTo(owner) > 576.0) {
                mob.refreshPositionAndAngles(owner.getX() + 1.0, owner.getY(), owner.getZ() + 1.0, mob.getYaw(), 0.0f);
                mob.getNavigation().stop();
            } else if (mob.age % 10 == 0) {
                mob.getNavigation().startMovingTo(owner, speed);
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
        }
    }
}
