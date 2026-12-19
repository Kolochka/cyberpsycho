package com.example.examplemod;

import net.minecraft.command.Commands;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.attributes.GlobalEntityTypeAttributes;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.IParticleData;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.particles.RedstoneParticleData;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public class MedicTeam {

    static final int RESCUE_TICKS = 800;  // 40 секунд
    static final int PSYCHO_TICKS = 400;  // 20 секунд
    static final int RESCUE_COOLDOWN = 6000;
    static final int PSYCHO_COOLDOWN = 3600;
    static final Random R = new Random();

    // Тарифы жетона: Базовый, Премиум, Платина
    public static final String[] TIER_NAME = {"Базовый", "Премиум", "Платина"};
    public static final int[] PRICE = {3, 14, 40};
    public static final int[] WAIT = {800, 400, 60};   // тики до посадки
    public static final int[] CREW = {2, 3, 4};

    public static final EntityType<MedicEntity> MEDIC =
            EntityType.Builder.<MedicEntity>of(MedicEntity::new, EntityClassification.MONSTER)
                    .sized(0.6F, 1.95F).build("examplemod:medic");

    static final List<Drop> DROPS = new ArrayList<>();

    static class Drop {
        ServerWorld world;
        double x, y, z;
        int ticks, total;
        UUID player;
        int mode, count;
    }

    // ---------- Регистрация ----------
    @Mod.EventBusSubscriber(modid = "examplemod", bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent
        public static void onRegister(RegistryEvent.Register<EntityType<?>> e) {
            e.getRegistry().register(MEDIC.setRegistryName(new ResourceLocation("examplemod", "medic")));
        }

        @SubscribeEvent
        public static void onCommonSetup(FMLCommonSetupEvent e) {
            e.enqueueWork(() -> GlobalEntityTypeAttributes.put(MEDIC, MedicEntity.createAttributes().build()));
        }
    }

    // ---------- Утилиты ----------
    public static void say(ServerPlayerEntity p, String text) {
        p.sendMessage(new StringTextComponent("\u00a7e[Мед-Бригада] \u00a7f" + text), p.getUUID());
    }

    public static int countEmeralds(ServerPlayerEntity p) {
        int have = 0;
        for (int i = 0; i < p.inventory.getContainerSize(); i++) {
            ItemStack s = p.inventory.getItem(i);
            if (s.getItem() == Items.EMERALD) have += s.getCount();
        }
        return have;
    }

    public static void takeEmeralds(ServerPlayerEntity p, int n) {
        int left = n;
        for (int i = 0; i < p.inventory.getContainerSize() && left > 0; i++) {
            ItemStack s = p.inventory.getItem(i);
            if (s.getItem() == Items.EMERALD) {
                int t = Math.min(left, s.getCount());
                s.shrink(t);
                left -= t;
            }
        }
    }

    public static String charge(ServerPlayerEntity p, boolean humanityFallback) {
        if (humanityFallback) {
            CompoundNBT d = p.getPersistentData();
            if (p.level.getGameTime() < d.getLong("cp_med_prepaid")) {
                d.putLong("cp_med_prepaid", 0L);
                return "оплачено вашим тарифом.";
            }
        }
        if (countEmeralds(p) >= 3) {
            takeEmeralds(p, 3);
            return "3 изумруда.";
        }
        if (humanityFallback) {
            ExampleMod.setHumanity(p, ExampleMod.getHumanity(p) - 8);
            return "изумрудов не хватило, списано 8 человечности.";
        }
        return "изумрудов нет, долг записан на ваш счёт.";
    }

    // Изымает один случайный имплант и запоминает его для склада клиники.
    static String confiscate(ServerPlayerEntity p) {
        List<Integer> options = new ArrayList<>();
        if (p.getPersistentData().getBoolean("cp_helper")) options.add(0);
        int sandeSlot = -1;
        for (int i = 0; i < p.inventory.getContainerSize(); i++) {
            if (p.inventory.getItem(i).getItem() == ExampleMod.SANDEVISTAN.get()) {
                sandeSlot = i;
                break;
            }
        }
        if (sandeSlot >= 0) options.add(1);
        if (options.isEmpty()) return null;

        int pick = options.get(R.nextInt(options.size()));
        ItemStack taken;
        String name;
        if (pick == 0) {
            p.getPersistentData().putBoolean("cp_helper", false);
            taken = new ItemStack(HelperImplant.ITEM);
            name = "имплант «Помощник»";
        } else {
            taken = p.inventory.getItem(sandeSlot).copy();
            p.inventory.setItem(sandeSlot, ItemStack.EMPTY);
            name = "Сандевистан";
        }
        p.getPersistentData().put("cp_conf", taken.save(new CompoundNBT()));
        return name;
    }

    static boolean active(UUID id) {
        for (Drop d : DROPS) if (d.player.equals(id)) return true;
        return false;
    }

    static <T extends IParticleData> void part(ServerWorld w, ServerPlayerEntity p, T type,
                                               double x, double y, double z, int n,
                                               double dx, double dy, double dz, double sp) {
        if (p != null && p.level == w) w.sendParticles(p, type, true, x, y, z, n, dx, dy, dz, sp);
        else w.sendParticles(type, x, y, z, n, dx, dy, dz, sp);
    }

    static double[] findSpot(ServerWorld w, ServerPlayerEntity p) {
        boolean sky = w.dimension() == World.OVERWORLD && w.canSeeSky(p.blockPosition());
        if (sky) {
            double ang = R.nextDouble() * Math.PI * 2;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * 14);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * 14);
            return new double[]{x + 0.5, w.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5};
        }
        for (int i = 0; i < 40; i++) {
            double ang = R.nextDouble() * Math.PI * 2;
            double dist = 5 + R.nextInt(8);
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * dist);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * dist);
            for (int dy = 3; dy >= -5; dy--) {
                BlockPos pos = new BlockPos(x, (int) p.getY() + dy, z);
                if (w.isEmptyBlock(pos) && w.isEmptyBlock(pos.above()) && !w.isEmptyBlock(pos.below())) {
                    return new double[]{x + 0.5, pos.getY(), z + 0.5};
                }
            }
        }
        return new double[]{p.getX() + 3, p.getY(), p.getZ()};
    }

    // ---------- Вызов бригады ----------
    public static void call(ServerPlayerEntity p, int mode) {
        call(p, mode, mode == 0 ? RESCUE_TICKS : PSYCHO_TICKS, 2 + R.nextInt(2));
    }

    public static void call(ServerPlayerEntity p, int mode, int ticks, int count) {
        ServerWorld w = (ServerWorld) p.level;
        double[] spot = findSpot(w, p);
        Drop d = new Drop();
        d.world = w;
        d.x = spot[0];
        d.y = spot[1];
        d.z = spot[2];
        d.mode = mode;
        d.player = p.getUUID();
        d.ticks = ticks;
        d.total = ticks;
        d.count = count;
        DROPS.add(d);

        String where = "X " + (int) d.x + ", Y " + (int) d.y + ", Z " + (int) d.z;
        if (mode == 0) {
            say(p, "Вызов принят. Посадка через " + (ticks / 20) + " сек. Место отмечено красным столбом: "
                    + where + ". Продержитесь.");
        } else {
            say(p, "Обнаружен киберпсихоз. Бригада усмирения вылетела. Посадка через " + (ticks / 20)
                    + " сек: " + where + ".");
        }
    }

    static void tickDrop(ServerWorld w, Drop d) {
        ServerPlayerEntity p = w.getServer().getPlayerList().getPlayer(d.player);
        RedstoneParticleData red = new RedstoneParticleData(1.0F, 0.1F, 0.1F, 1.5F);

        if (d.ticks % 2 == 0) {
            for (int i = 0; i < 24; i += 2) {
                part(w, p, red, d.x, d.y + i, d.z, 1, 0.1, 0.0, 0.1, 0.0);
            }
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                part(w, p, red, d.x + Math.cos(a) * 3, d.y + 0.2, d.z + Math.sin(a) * 3, 1, 0, 0, 0, 0);
            }
        }

        if (d.ticks <= 60) {
            double sy = d.y + d.ticks * 0.8;
            part(w, p, ParticleTypes.END_ROD, d.x, sy, d.z, 6, 0.5, 0.3, 0.5, 0.02);
            part(w, p, ParticleTypes.FLAME, d.x, sy - 1, d.z, 4, 0.3, 0.5, 0.3, 0.05);
            part(w, p, ParticleTypes.LARGE_SMOKE, d.x, sy - 2, d.z, 3, 0.3, 0.8, 0.3, 0.02);
        }
        if (d.ticks == Math.min(60, d.total - 1)) {
            w.playSound(null, d.x, d.y, d.z, SoundEvents.FIREWORK_ROCKET_LAUNCH,
                    SoundCategory.HOSTILE, 4.0F, 0.6F);
        }
    }

    static void land(ServerWorld w, Drop d) {
        ServerPlayerEntity p = w.getServer().getPlayerList().getPlayer(d.player);
        part(w, p, ParticleTypes.EXPLOSION_EMITTER, d.x, d.y + 1, d.z, 1, 0, 0, 0, 0);
        part(w, p, ParticleTypes.LARGE_SMOKE, d.x, d.y + 0.5, d.z, 40, 1.5, 0.3, 1.5, 0.05);
        w.playSound(null, d.x, d.y, d.z, SoundEvents.GENERIC_EXPLODE, SoundCategory.HOSTILE, 3.0F, 0.8F);

        for (int i = 0; i < d.count; i++) {
            MedicEntity m = MEDIC.create(w);
            if (m == null) continue;
            m.moveTo(d.x + (R.nextDouble() - 0.5) * 3, d.y, d.z + (R.nextDouble() - 0.5) * 3,
                    R.nextFloat() * 360.0F, 0.0F);
            m.init(d.mode, d.player, i == 0);
            w.addFreshEntity(m);
        }
        if (p != null) {
            say(p, d.mode == 0 ? "Бригада на месте. Держитесь, мы идём к вам."
                    : "ГРАЖДАНИН! НЕ ДВИГАЙТЕСЬ! Вы окружены бригадой усмирения.");
        }
    }

    // ---------- События ----------
    @Mod.EventBusSubscriber(modid = "examplemod")
    public static class Events {

        @SubscribeEvent
        public static void onDamage(LivingDamageEvent e) {
            if (!(e.getEntityLiving() instanceof ServerPlayerEntity)) return;
            ServerPlayerEntity p = (ServerPlayerEntity) e.getEntityLiving();
            float after = p.getHealth() - e.getAmount();
            if (after <= 0 || after > 4.0F) return;
            if (ExampleMod.getHumanity(p) <= 0) return;
            if (active(p.getUUID())) return;
            long now = p.level.getGameTime();
            CompoundNBT d = p.getPersistentData();
            if (now < d.getLong("cp_med_cd")) return;
            d.putLong("cp_med_cd", now + RESCUE_COOLDOWN);
            call(p, 0);
        }

        @SubscribeEvent
        public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
            if (e.phase != TickEvent.Phase.END || e.player.level.isClientSide) return;
            if (!(e.player instanceof ServerPlayerEntity)) return;
            if (e.player.tickCount % 20 != 0) return;
            ServerPlayerEntity p = (ServerPlayerEntity) e.player;
            if (ExampleMod.getHumanity(p) > 0) return;
            if (active(p.getUUID())) return;
            CompoundNBT d = p.getPersistentData();
            if (d.getInt("cp_sedate") > 0) return;
            long now = p.level.getGameTime();
            if (now < d.getLong("cp_med_cd2")) return;
            d.putLong("cp_med_cd2", now + PSYCHO_COOLDOWN);
            call(p, 1);
        }

        // Сценарий усыпления: что происходит, пока игрок без сознания
        @SubscribeEvent
        public static void onSedation(TickEvent.PlayerTickEvent e) {
            if (e.phase != TickEvent.Phase.END || e.player.level.isClientSide) return;
            if (!(e.player instanceof ServerPlayerEntity)) return;
            ServerPlayerEntity p = (ServerPlayerEntity) e.player;
            CompoundNBT d = p.getPersistentData();
            int s = d.getInt("cp_sedate");
            if (s <= 0) return;
            d.putInt("cp_sedate", s - 1);

            if (s == 190) {
                say(p, "Цель обездвижена. Начинаем процедуру усмирения.");
            } else if (s == 150) {
                String item = confiscate(p);
                say(p, item == null ? "Имплантов для изъятия не обнаружено."
                        : "Изъят имплант: " + item + ".");
            } else if (s == 100) {
                say(p, "Страховой взнос: " + charge(p, false));
            } else if (s == 50) {
                ExampleMod.setHumanity(p, 30);
                say(p, "Подавитель введён. Человечность стабилизирована.");
            } else if (s == 40) {
                say(p, "Транспортировка пациента в клинику. Не сопротивляйтесь.");
            } else if (s == 15) {
                Clinic.send(p);
            }
        }

        @SubscribeEvent
        public static void onWorldTick(TickEvent.WorldTickEvent e) {
            if (e.phase != TickEvent.Phase.END || e.world.isClientSide) return;
            ServerWorld w = (ServerWorld) e.world;
            Iterator<Drop> it = DROPS.iterator();
            while (it.hasNext()) {
                Drop d = it.next();
                if (d.world != w) continue;
                d.ticks--;
                tickDrop(w, d);
                if (d.ticks <= 0) {
                    land(w, d);
                    it.remove();
                }
            }
        }

        @SubscribeEvent
        public static void onCommands(RegisterCommandsEvent e) {
            e.getDispatcher().register(Commands.literal("medics")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.literal("rescue").executes(ctx -> {
                        call(ctx.getSource().getPlayerOrException(), 0);
                        return 1;
                    }))
                    .then(Commands.literal("psycho").executes(ctx -> {
                        call(ctx.getSource().getPlayerOrException(), 1);
                        return 1;
                    }))
                    .then(Commands.literal("clinic").executes(ctx -> {
                        Clinic.send(ctx.getSource().getPlayerOrException());
                        return 1;
                    })));
        }
    }
}
