package com.example.examplemod;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import java.util.UUID;

public class MedicEntity extends CreatureEntity {

    public int mode = 0; // 0 = спасение, 1 = усмирение
    public UUID targetId = null;
    private int leaveTimer = -1;
    private int shockCooldown = 0;

    public MedicEntity(EntityType<? extends MedicEntity> type, World world) {
        super(type, world);
        this.setPersistenceRequired();
    }

    public static AttributeModifierMap.MutableAttribute createAttributes() {
        return MobEntity.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new SwimGoal(this));
    }

    public void init(int mode, UUID target) {
        this.mode = mode;
        this.targetId = target;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) return;

        if (leaveTimer >= 0) {
            leaveTimer--;
            if (leaveTimer <= 0) leave();
            return;
        }

        ServerPlayerEntity p = targetId == null ? null
                : ((ServerWorld) this.level).getServer().getPlayerList().getPlayer(targetId);
        if (p == null || !p.isAlive() || p.level != this.level || this.tickCount > 1200) {
            startLeaving(20);
            return;
        }

        double dist = this.distanceTo(p);
        this.getLookControl().setLookAt(p, 30.0F, 30.0F);

        if (dist > 2.2D) {
            if (this.tickCount % 10 == 0) this.getNavigation().moveTo(p, 1.25D);
            if (dist > 35 && this.tickCount % 100 == 0) {
                this.moveTo(p.getX() + 2, p.getY(), p.getZ() + 2, 0.0F, 0.0F);
                this.getNavigation().stop();
            }
            return;
        }

        this.getNavigation().stop();
        if (mode == 0) rescue(p);
        else pacify(p);
    }

    private void rescue(ServerPlayerEntity p) {
        long now = this.level.getGameTime();
        CompoundNBT d = p.getPersistentData();
        if (now >= d.getLong("cp_med_until")) {
            d.putLong("cp_med_until", now + 200);
            p.heal(10.0F);
            p.addEffect(new EffectInstance(Effects.REGENERATION, 200, 1));
            p.addEffect(new EffectInstance(Effects.DAMAGE_RESISTANCE, 100, 1));
            String fee = MedicTeam.charge(p);
            MedicTeam.say(p, "Первая помощь оказана. Страховой взнос: " + fee);
            ((ServerWorld) this.level).sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    p.getX(), p.getY() + 1.0, p.getZ(), 15, 0.4, 0.6, 0.4, 0.0);
        }
        this.swing(Hand.MAIN_HAND);
        startLeaving(60);
    }

    private void pacify(ServerPlayerEntity p) {
        if (ExampleMod.getHumanity(p) > 0) {
            MedicTeam.say(p, "Сигнал стабилизирован. Бригада уходит.");
            startLeaving(40);
            return;
        }
        if (shockCooldown > 0) {
            shockCooldown--;
            return;
        }
        shockCooldown = 30;
        this.swing(Hand.MAIN_HAND);
        p.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 80, 3));
        p.addEffect(new EffectInstance(Effects.BLINDNESS, 60, 0));
        if (p.getHealth() > 6.0F) p.hurt(DamageSource.mobAttack(this), 2.0F);
        ((ServerWorld) this.level).sendParticles(ParticleTypes.CRIT,
                p.getX(), p.getY() + 1.0, p.getZ(), 12, 0.3, 0.5, 0.3, 0.2);
        this.level.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.LIGHTNING_BOLT_IMPACT, this.getSoundSource(), 0.3F, 1.8F);
    }

    private void startLeaving(int ticks) {
        this.leaveTimer = ticks;
        this.getNavigation().stop();
    }

    private void leave() {
        ((ServerWorld) this.level).sendParticles(ParticleTypes.POOF,
                getX(), getY() + 1.0, getZ(), 15, 0.3, 0.5, 0.3, 0.02);
        this.remove();
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource src, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(src, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(Items.EMERALD, 1 + this.random.nextInt(3)));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundNBT tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("cp_mode", mode);
        if (targetId != null) tag.putUUID("cp_target", targetId);
    }

    @Override
    public void readAdditionalSaveData(CompoundNBT tag) {
        super.readAdditionalSaveData(tag);
        mode = tag.getInt("cp_mode");
        if (tag.hasUUID("cp_target")) targetId = tag.getUUID("cp_target");
    }
}
