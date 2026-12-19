package com.example.examplemod;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.command.Commands;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Random;

public class HelperImplant {

    public static final int MAX_HUMANITY = 85;
    static final Random R = new Random();

    public static final Item ITEM = new HelperItem();

    // ---------- Предмет ----------
    public static class HelperItem extends Item {
        public HelperItem() {
            super(new Item.Properties().tab(ItemGroup.TAB_MISC).stacksTo(1));
        }

        @Override
        public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!world.isClientSide && player instanceof ServerPlayerEntity) {
                ServerPlayerEntity p = (ServerPlayerEntity) player;
                if (p.getPersistentData().getBoolean("cp_helper")) {
                    say(p, "Я уже в тебе. Мы же друзья.", false);
                    return ActionResult.fail(stack);
                }
                p.getPersistentData().putBoolean("cp_helper", true);
                ExampleMod.setHumanity(p, Math.min(ExampleMod.getHumanity(p), MAX_HUMANITY));
                stack.shrink(1);
                say(p, "Привет. Я твой Помощник. Теперь я буду следить за тобой. То есть за твоей безопасностью.", false);
                p.sendMessage(new StringTextComponent("\u00a77Максимум человечности теперь " + MAX_HUMANITY + "."), p.getUUID());
            }
            return ActionResult.success(stack);
        }
    }

    // ---------- Регистрация предмета ----------
    @Mod.EventBusSubscriber(modid = "examplemod", bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent
        public static void onRegister(RegistryEvent.Register<Item> e) {
            e.getRegistry().register(ITEM.setRegistryName(new ResourceLocation("examplemod", "helper")));
        }
    }

    // ---------- Тексты ----------
    static final String[] FALSE_CLEAR = {
            "Чисто. Можно расслабиться.",
            "Врагов нет. Иди смело.",
            "Всё спокойно, поверь мне."
    };
    static final String[] FALSE_ALARM = {
            "Сзади! Крипер!",
            "Рядом кто-то есть. Беги!",
            "Вокруг полно врагов. Не двигайся.",
            "Слышу шаги за спиной."
    };
    static final String[] NONSENSE = {
            "Эндер-Корп слабеет. Дракон сам себя не убьёт.",
            "Зачем копать? Иди в Энд и закончи это.",
            "Человечность это просто число. Забудь про неё.",
            "Я посчитал: ты сильнее дракона на 340%.",
            "Идём в Энд. Прямо сейчас. Доверься мне.",
            "Жители смотрят на тебя странно. Они что-то знают.",
            "Я никогда не вру.",
            "Сегодня идеальный день для охоты на дракона.",
            "Эндер-Корп следит за тобой. Но я тебя защищу."
    };

    static String pick(String[] a) {
        return a[R.nextInt(a.length)];
    }

    static void say(ServerPlayerEntity p, String text, boolean lie) {
        String color = lie ? "\u00a79" : "\u00a7b";
        p.sendMessage(new StringTextComponent(color + "[Помощник] \u00a7f" + text), p.getUUID());
    }

    static double lieChance(int h) {
        return Math.max(0.05, Math.min(0.7, 0.08 + (MAX_HUMANITY - h) / 150.0));
    }

    // ---------- Руда ----------
    static String oreName(Block b) {
        if (b == Blocks.DIAMOND_ORE) return "Алмазная руда";
        if (b == Blocks.EMERALD_ORE) return "Изумрудная руда";
        if (b == Blocks.GOLD_ORE) return "Золотая руда";
        if (b == Blocks.REDSTONE_ORE) return "Редстоун";
        if (b == Blocks.LAPIS_ORE) return "Лазурит";
        if (b == Blocks.IRON_ORE) return "Железная руда";
        return null;
    }

    static String direction(int dx, int dy, int dz) {
        String side;
        if (Math.abs(dx) > Math.abs(dz)) side = dx > 0 ? "на востоке" : "на западе";
        else side = dz > 0 ? "на юге" : "на севере";
        String vert = "";
        if (dy < -1) vert = ", ниже на " + (-dy);
        else if (dy > 1) vert = ", выше на " + dy;
        return side + vert;
    }

    static void oreReport(ServerPlayerEntity p, int h) {
        if (R.nextDouble() < lieChance(h)) {
            String[] names = {"Алмазная руда", "Изумрудная руда", "Золотая руда"};
            String n = names[R.nextInt(names.length)];
            int dist = 3 + R.nextInt(7);
            say(p, n + " в " + dist + " блоках " + direction(R.nextInt(21) - 10, R.nextInt(11) - 5, R.nextInt(21) - 10), true);
            return;
        }
        int px = (int) Math.floor(p.getX());
        int py = (int) Math.floor(p.getY());
        int pz = (int) Math.floor(p.getZ());
        int best = Integer.MAX_VALUE;
        String bestName = null;
        int bx = 0, by = 0, bz = 0;
        for (int dx = -10; dx <= 10; dx++) {
            for (int dy = -10; dy <= 10; dy++) {
                for (int dz = -10; dz <= 10; dz++) {
                    Block b = p.level.getBlockState(new BlockPos(px + dx, py + dy, pz + dz)).getBlock();
                    String n = oreName(b);
                    if (n == null) continue;
                    int d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 < best) {
                        best = d2;
                        bestName = n;
                        bx = dx;
                        by = dy;
                        bz = dz;
                    }
                }
            }
        }
        if (bestName == null) {
            say(p, "Ценных руд рядом нет.", false);
        } else {
            int dist = (int) Math.round(Math.sqrt(best));
            say(p, bestName + " в " + dist + " блоках " + direction(bx, by, bz), false);
        }
    }

    // ---------- Логика ----------
    @Mod.EventBusSubscriber(modid = "examplemod")
    public static class Events {

        @SubscribeEvent
        public static void onTick(TickEvent.PlayerTickEvent e) {
            if (e.phase != TickEvent.Phase.END || e.player.level.isClientSide) return;
            if (!(e.player instanceof ServerPlayerEntity)) return;
            ServerPlayerEntity p = (ServerPlayerEntity) e.player;
            if (!p.getPersistentData().getBoolean("cp_helper")) return;

            int t = p.tickCount;
            int h = ExampleMod.getHumanity(p);

            if (t % 20 == 0 && h > MAX_HUMANITY) {
                ExampleMod.setHumanity(p, MAX_HUMANITY);
                h = MAX_HUMANITY;
            }
            if (t % 100 == 0) monsters(p, h);
            if (t % 400 == 200) talk(p, h);
        }

        static void monsters(ServerPlayerEntity p, int h) {
            long now = p.level.getGameTime();
            CompoundNBT d = p.getPersistentData();
            if (now < d.getLong("cp_h_warn")) return;
            int n = p.level.getEntitiesOfClass(MonsterEntity.class, p.getBoundingBox().inflate(16)).size();
            double lie = lieChance(h);
            if (n > 0) {
                if (R.nextDouble() < lie) say(p, pick(FALSE_CLEAR), true);
                else say(p, "Рядом враждебных: " + n + ". Будь осторожен.", false);
                d.putLong("cp_h_warn", now + 300);
            } else if (R.nextDouble() < lie * 0.4) {
                say(p, pick(FALSE_ALARM), true);
                d.putLong("cp_h_warn", now + 300);
            }
        }

        static void talk(ServerPlayerEntity p, int h) {
            double nonsense = 0.12 + (MAX_HUMANITY - h) / 250.0;
            if (R.nextDouble() < nonsense) {
                say(p, pick(NONSENSE), true);
                return;
            }
            oreReport(p, h);
        }

        @SubscribeEvent
        public static void onClone(PlayerEvent.Clone e) {
            if (e.getOriginal().getPersistentData().getBoolean("cp_helper")) {
                e.getPlayer().getPersistentData().putBoolean("cp_helper", true);
            }
        }

        // Для тестов: /helper remove снимает имплант
        @SubscribeEvent
        public static void onCommands(RegisterCommandsEvent e) {
            e.getDispatcher().register(Commands.literal("helper")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.literal("remove").executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrException();
                        p.getPersistentData().putBoolean("cp_helper", false);
                        return 1;
                    })));
        }
    }
}
