package com.example.examplemod;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.EquipmentSlotType;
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
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import java.util.UUID;

public class MedicEntity extends CreatureEntity {

    public int mode = 0; // 0 = спасение, 1 = усмирение, 2 = охрана клиники
    public boolean healer = false;
    public boolean lead = false;
    public UUID targetId = null;
    private int leaveTimer = -1;
    private int shockCooldown = 0;

    // охрана
    private int homeX, homeZ;
    private int alert = 0;
    private UUID alertTarget = null;
    private boolean chasing = false;
    private int sayCd = 0, attackCd = 0, patrolCd = 0;

    private static final int[][] WAYPOINTS = {
            {3, 10}, {8, 10}, {14, 10}, {4, 4}, {12, 4}, {4, 16}, {11, 16}
    };

    private static final String[] SHOUTS = {
            "ГРАЖДАНИН! НЕ ДВИГАЙТЕСЬ!",
            "Вы в состоянии киберпсихоза. Сопротивление бесполезно.",
            "Руки на виду! Мы здесь, чтобы помочь.",
            "НЕ ДВИГАЙТЕСЬ, иначе мы применим шокер.",
            "Это для вашей же безопасности."
    };

    // ---------- реплики охраны ----------
    private static final String[] IDLE = {
            "Всё тихо. Как всегда.",
            "Опять кофе закончился...",
            "Пациент из седьмой палаты опять буянит.",
            "Ещё двенадцать часов до конца смены.",
            "Говорят, наверху уже неделю дожди.",
            "Эндер-Корп платит вовремя, и на том спасибо.",
            "Не люблю ночные смены в подвале.",
            "Слышал? Вчера один пациент ушёл через вентиляцию."
    };
    private static final String[] L_IDLE = {
            "Я начальник смены, и пока я здесь, никто не уйдёт.",
            "Карточку доступа я никому не отдам. Она всегда у меня на поясе.",
            "Если ключ потеряется, с меня спросят вдвойне.",
            "Обход! Всем держать посты!",
            "Дверь в конце коридора открывается только моей картой."
    };
    private static final String[] SPOT = {
            "СТОЯТЬ! Пациент вышел из палаты!",
            "Эй! Ты не должен здесь быть!",
            "Тревога! Пациент на свободе!",
            "Вернитесь в палату, это для вашего же блага!",
            "Стоять, киборг!"
    };
    private static final String[] L_SPOT = {
            "Пациент на свободе! Все ко мне!",
            "Ты не уйдёшь. Ключ-карта у меня, а без неё дверь не откроется.",
            "Стоять! Я за тебя отвечаю головой!"
    };
    private static final String[] CHASE = {
            "Не убежишь!",
            "Вернись, пока не стало хуже!",
            "Мы просто хотим помочь!",
            "Корпорация уже выставила счёт за твоё лечение!"
    };
    private static final String[] L_CHASE = {
            "Вернись в палату, пока я добрый!",
            "Ты мне премию не испортишь!"
    };
    private static final String[] HIT = {
            "Получи!",
            "Это за мои нервы!",
            "Дисциплина это здоровье."
    };
    private static final String[] L_HIT = {
            "Дисциплина!",
            "Получи за нарушение режима!"
    };
    private static final String[] LOST = {
            "Куда он делся...",
            "Ушёл. Всем вернуться на посты.",
            "Показалось? Ладно, продолжаем обход."
    };
    private static final String[] L_LOST = {
            "Он где-то здесь. Прочесать крыло!",
            "Потеряли... Ладно, возвращаемся к обходу."
    };
    private static final String[] HURT = {
            "Ай! Он вооружён!",
            "Нападение на персонал! Это нарушение контракта!",
            "Больно же!"
    };
    private static final String[] L_HURT = {
            "Нападение на старшего! Тревога!",
            "Ты пожалеешь об этом, пациент!"
    };
    private static final String[] DEATH = {
            "Передайте жене... что я не вернусь с обеда...",
            "Чёрт... опять больничный не оплатят.",
            "Корпорация... выплатит... компенсацию..."
    };
    private static final String[] L_DEATH = {
            "Ключ... на поясе... да подавись им!",
            "Карта... возьми... только не говори начальству..."
    };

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

    public void init(int mode, UUID target, boolean healer) {
        this.mode = mode;
        this.targetId = target;
        this.healer = healer;
    }

    public void initGuard(int hx, int hz, boolean lead) {
        this.mode = 2;
        this.homeX = hx;
        this.homeZ = hz;
        this.lead = lead;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(lead ? 44.0D : 30.0D);
        this.setHealth(this.getMaxHealth());
        this.setItemSlot(EquipmentSlotType.MAINHAND,
                new ItemStack(lead ? Items.DIAMOND_SWORD : Items.IRON_SWORD));
        this.setDropChance(EquipmentSlotType.MAINHAND, 0.0F);
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) return;

        if (mode == 2) {
            guardTick();
            return;
        }

        if (leaveTimer >= 0) {
            leaveTimer--;
            if (leaveTimer <= 0) leave();
            return;
        }

        ServerPlayerEntity p = targetId == null ? null
                : ((ServerWorld) this.level).getServer().getPlayerList().getPlayer(targetId);
        if (p == null || !p.isAlive() || p.level != this.level || this.tickCount > 1400) {
            startLeaving(20);
            return;
        }

        double dist = this.distanceTo(p);
        if (mode == 0) rescueTick(p, dist);
        else pacifyTick(p, dist);
    }

    // ---------- Охрана клиники ----------
    public void alert(UUID id) {
        this.alert = 400;
        this.alertTarget = id;
        this.chasing = true;
    }

    private void alertAll(UUID id) {
        for (MedicEntity m : this.level.getEntitiesOfClass(MedicEntity.class, this.getBoundingBox().inflate(30.0D))) {
            if (m.mode == 2) m.alert(id);
        }
    }

    private void guardTick() {
        if (sayCd > 0) sayCd--;
        if (attackCd > 0) attackCd--;
        if (patrolCd > 0) patrolCd--;
        if (alert > 0) alert--;

        ServerPlayerEntity seen = findVisiblePlayer();
        ServerPlayerEntity target = seen;
        if (target == null && alert > 0 && alertTarget != null) {
            target = ((ServerWorld) this.level).getServer().getPlayerList().getPlayer(alertTarget);
            if (target != null && (target.level != this.level || this.distanceTo(target) > 40.0F)) target = null;
        }
        if (target != null) {
            if (!chasing) {
                chasing = true;
                speak(SPOT, L_SPOT);
                alertAll(target.getUUID());
            }
            if (seen != null) {
                alert = 400;
                alertTarget = target.getUUID();
            }
            chase(target);
            return;
        }

        if (chasing) {
            chasing = false;
            speak(LOST, L_LOST);
            this.getNavigation().stop();
            patrolCd = 40;
            return;
        }

        if (this.getNavigation().isDone() && patrolCd <= 0) {
            int[] wp = WAYPOINTS[this.random.nextInt(WAYPOINTS.length)];
            this.getNavigation().moveTo(homeX + wp[0] + 0.5D, Clinic.Y0 + 1.0D, homeZ + wp[1] + 0.5D, 0.8D);
            patrolCd = 60 + this.random.nextInt(120);
        }
        if (sayCd <= 0 && this.random.nextInt(250) == 0 && !playersNear(14.0D).isEmpty()) {
            speak(IDLE, L_IDLE);
        }
    }

    private ServerPlayerEntity findVisiblePlayer() {
        ServerPlayerEntity best = null;
        double bd = Double.MAX_VALUE;
        for (ServerPlayerEntity p : this.level.getEntitiesOfClass(ServerPlayerEntity.class,
                this.getBoundingBox().inflate(16.0D))) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double range = p.isShiftKeyDown() ? 5.0D : 14.0D;
            double d = this.distanceTo(p);
            if (d <= range && this.getSensing().canSee(p) && d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    private java.util.List<ServerPlayerEntity> playersNear(double r) {
        return this.level.getEntitiesOfClass(ServerPlayerEntity.class, this.getBoundingBox().inflate(r));
    }

    private void chase(ServerPlayerEntity t) {
        this.getLookControl().setLookAt(t, 30.0F, 30.0F);
        double dist = this.distanceTo(t);
        if (this.tickCount % 5 == 0) this.getNavigation().moveTo(t, lead ? 1.35D : 1.25D);
        if (dist < 2.3D && attackCd <= 0) {
            attackCd = 20;
            this.swing(Hand.MAIN_HAND);
            t.hurt(DamageSource.mobAttack(this), lead ? 5.0F : 4.0F);
            if (this.random.nextInt(4) == 0) speak(HIT, L_HIT);
        } else if (this.tickCount % 120 == 0) {
            speak(CHASE, L_CHASE);
        }
    }

    private void speak(String[] normal, String[] leadLines) {
        if (sayCd > 0) return;
        String[] pool = lead ? leadLines : normal;
        say(pool[this.random.nextInt(pool.length)]);
    }

    private void say(String text) {
        String prefix = lead ? "\u00a76[Начальник охраны] \u00a7f" : "\u00a7c[Охрана] \u00a7f";
        for (ServerPlayerEntity p : playersNear(24.0D)) {
            p.sendMessage(new StringTextComponent(prefix + text), p.getUUID());
        }
        sayCd = 80;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        boolean r = super.hurt(src, amount);
        if (r && mode == 2 && !this.level.isClientSide && src.getEntity() instanceof ServerPlayerEntity) {
            ServerPlayerEntity p = (ServerPlayerEntity) src.getEntity();
            alertAll(p.getUUID());
            if (this.random.nextInt(3) == 0) speak(HURT, L_HURT);
        }
        return r;
    }

    @Override
    public void die(DamageSource src) {
        if (mode == 2 && !this.level.isClientSide) {
            sayCd = 0;
            speak(DEATH, L_DEATH);
        }
        super.die(src);
    }

    // ---------- Спасение ----------
    private void rescueTick(ServerPlayerEntity p, double dist) {
        CompoundNBT d = p.getPersistentData();
        long now = this.level.getGameTime();
        boolean healedAlready = now < d.getLong("cp_med_until");
        MonsterEntity foe = findFoe(p);

        if (!healedAlready && (healer || foe == null)) {
            if (dist > 2.2D) {
                goTo(p, dist);
            } else {
                this.getNavigation().stop();
                heal(p, d, now);
            }
            return;
        }

        if (foe != null) {
            fight(foe);
            return;
        }

        bye(p, "Угрозы устранены. Бригада завершила работу. Берегите себя.");
        startLeaving(60);
    }

    private void heal(ServerPlayerEntity p, CompoundNBT d, long now) {
        d.putLong("cp_med_until", now + 1200);
        p.heal(10.0F);
        p.addEffect(new EffectInstance(Effects.REGENERATION, 200, 1));
        p.addEffect(new EffectInstance(Effects.DAMAGE_RESISTANCE, 100, 1));
        String fee = MedicTeam.charge(p, true);
        MedicTeam.say(p, "Первая помощь оказана. Страховой взнос: " + fee);
        this.swing(Hand.MAIN_HAND);
        ((ServerWorld) this.level).sendParticles(ParticleTypes.HAPPY_VILLAGER,
                p.getX(), p.getY() + 1.0, p.getZ(), 15, 0.4, 0.6, 0.4, 0.0);
    }

    private MonsterEntity findFoe(ServerPlayerEntity p) {
        MonsterEntity best = null;
        double bd = Double.MAX_VALUE;
        for (MonsterEntity m : this.level.getEntitiesOfClass(MonsterEntity.class, p.getBoundingBox().inflate(8.0D))) {
            if (!m.isAlive()) continue;
            double dd = this.distanceToSqr(m);
            if (dd < bd) {
                bd = dd;
                best = m;
            }
        }
        return best;
    }

    private void fight(MonsterEntity foe) {
        this.getLookControl().setLookAt(foe, 30.0F, 30.0F);
        if (this.tickCount % 10 == 0) this.getNavigation().moveTo(foe, 1.3D);
        if (this.distanceTo(foe) < 2.5D && this.tickCount % 15 == 0) {
            this.swing(Hand.MAIN_HAND);
            foe.hurt(DamageSource.mobAttack(this), 4.0F);
        }
    }

    // ---------- Усмирение ----------
    private void pacifyTick(ServerPlayerEntity p, double dist) {
        CompoundNBT d = p.getPersistentData();
        this.getLookControl().setLookAt(p, 30.0F, 30.0F);

        if (d.getInt("cp_sedate") > 0) {
            this.getNavigation().stop();
            return;
        }
        if (ExampleMod.getHumanity(p) > 0) {
            if (dist < 40.0D) bye(p, "Сигнал стабилизирован. Процедура завершена. Бригада уходит.");
            startLeaving(40);
            return;
        }

        if (dist < 24.0D) shout(p, d);
        if (dist > 2.2D) {
            goTo(p, dist);
            return;
        }

        this.getNavigation().stop();
        if (shockCooldown > 0) {
            shockCooldown--;
            return;
        }
        shockCooldown = 30;
        shock(p, d);
    }

    private void shout(ServerPlayerEntity p, CompoundNBT d) {
        long now = this.level.getGameTime();
        if (now < d.getLong("cp_med_msg")) return;
        d.putLong("cp_med_msg", now + 60);
        int i = d.getInt("cp_med_i");
        d.putInt("cp_med_i", i + 1);
        MedicTeam.say(p, SHOUTS[i % SHOUTS.length]);
    }

    private void shock(ServerPlayerEntity p, CompoundNBT d) {
        this.swing(Hand.MAIN_HAND);
        p.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 80, 3));
        p.addEffect(new EffectInstance(Effects.BLINDNESS, 60, 0));
        if (p.getHealth() > 6.0F) p.hurt(DamageSource.mobAttack(this), 2.0F);
        ((ServerWorld) this.level).sendParticles(ParticleTypes.CRIT,
                p.getX(), p.getY() + 1.0, p.getZ(), 12, 0.3, 0.5, 0.3, 0.2);
        this.level.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.LIGHTNING_BOLT_IMPACT, this.getSoundSource(), 0.3F, 1.8F);

        int n = d.getInt("cp_stun") + 1;
        d.putInt("cp_stun", n);
        if (n >= 3) sedate(p, d);
    }

    private void sedate(ServerPlayerEntity p, CompoundNBT d) {
        d.putInt("cp_stun", 0);
        d.putInt("cp_sedate", 200);
        p.addEffect(new EffectInstance(Effects.BLINDNESS, 220, 0, false, false));
        p.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 220, 6, false, false));
        p.addEffect(new EffectInstance(Effects.JUMP, 220, 128, false, false));
        p.addEffect(new EffectInstance(Effects.DIG_SLOWDOWN, 220, 4, false, false));
        p.addEffect(new EffectInstance(Effects.WEAKNESS, 220, 4, false, false));
        p.addEffect(new EffectInstance(Effects.DAMAGE_RESISTANCE, 220, 4, false, false));
        this.level.playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.LIGHTNING_BOLT_IMPACT, this.getSoundSource(), 0.5F, 0.6F);
        MedicTeam.say(p, "Вам введён транквилизатор. Спокойно...");
    }

    // ---------- Общее ----------
    private void goTo(ServerPlayerEntity p, double dist) {
        this.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (this.tickCount % 10 == 0) this.getNavigation().moveTo(p, 1.25D);
        if (dist > 35 && this.tickCount % 100 == 0) {
            this.moveTo(p.getX() + 2, p.getY(), p.getZ() + 2, 0.0F, 0.0F);
            this.getNavigation().stop();
        }
    }

    private void bye(ServerPlayerEntity p, String text) {
        long now = this.level.getGameTime();
        CompoundNBT d = p.getPersistentData();
        if (now < d.getLong("cp_med_bye")) return;
        d.putLong("cp_med_bye", now + 200);
        MedicTeam.say(p, text);
    }

    private void startLeaving(int ticks) {
        if (this.leaveTimer < 0) this.leaveTimer = ticks;
        this.getNavigation().stop();
    }

    private void leave() {
        ServerWorld w = (ServerWorld) this.level;
        w.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 15, 0.3, 0.5, 0.3, 0.02);
        w.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0, getZ(), 20, 0.2, 1.5, 0.2, 0.1);
        w.playSound(null, getX(), getY(), getZ(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH, this.getSoundSource(), 1.0F, 0.8F);
        this.remove();
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource src, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(src, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(Items.EMERALD, 1 + this.random.nextInt(3)));
        if (lead) this.spawnAtLocation(new ItemStack(MedicKey.ITEM));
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
        tag.putBoolean("cp_healer", healer);
        tag.putBoolean("cp_lead", lead);
        tag.putInt("cp_home_x", homeX);
        tag.putInt("cp_home_z", homeZ);
        if (targetId != null) tag.putUUID("cp_target", targetId);
    }

    @Override
    public void readAdditionalSaveData(CompoundNBT tag) {
        super.readAdditionalSaveData(tag);
        mode = tag.getInt("cp_mode");
        healer = tag.getBoolean("cp_healer");
        lead = tag.getBoolean("cp_lead");
        homeX = tag.getInt("cp_home_x");
        homeZ = tag.getInt("cp_home_z");
        if (tag.hasUUID("cp_target")) targetId = tag.getUUID("cp_target");
    }
}
