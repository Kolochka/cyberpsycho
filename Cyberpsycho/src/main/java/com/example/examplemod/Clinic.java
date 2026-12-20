package com.example.examplemod;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.state.properties.BedPart;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.server.ServerWorld;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class Clinic {

    static final Random R = new Random();
    static final int Y0 = 38;

    static void put(ServerWorld w, int ox, int oz, int x, int y, int z, BlockState s) {
        w.setBlock(new BlockPos(ox + x, Y0 + y, oz + z), s, 2);
    }

    static void carve(ServerWorld w, int ox, int oz, int x1, int y1, int z1, int x2, int y2, int z2) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++)
                    put(w, ox, oz, x, y, z, air);
    }

    static void bed(ServerWorld w, int ox, int oz, int x, int z) {
        BlockState foot = Blocks.WHITE_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.SOUTH)
                .setValue(BedBlock.PART, BedPart.FOOT);
        BlockState head = foot.setValue(BedBlock.PART, BedPart.HEAD);
        put(w, ox, oz, x, 1, z, foot);
        put(w, ox, oz, x, 1, z + 1, head);
    }

    static void chest(ServerWorld w, int ox, int oz, int x, int z, Direction dir, ItemStack... items) {
        BlockPos pos = new BlockPos(ox + x, Y0 + 1, oz + z);
        w.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, dir), 2);
        TileEntity te = w.getBlockEntity(pos);
        if (te instanceof ChestTileEntity) {
            ChestTileEntity c = (ChestTileEntity) te;
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < 27; i++) slots.add(i);
            Collections.shuffle(slots, R);
            for (int i = 0; i < items.length && i < 27; i++) {
                if (!items[i].isEmpty()) c.setItem(slots.get(i), items[i]);
            }
        }
    }

    static ItemStack emeralds(int min, int max) {
        return new ItemStack(Items.EMERALD, min + R.nextInt(max - min + 1));
    }

    static ItemStack implant() {
        return R.nextBoolean() ? new ItemStack(HelperImplant.ITEM)
                : new ItemStack(ExampleMod.SANDEVISTAN.get());
    }

    static ItemStack maybeImplant(double chance) {
        return R.nextDouble() < chance ? implant() : ItemStack.EMPTY;
    }

    static ItemStack maybeKey(double chance) {
        return R.nextDouble() < chance ? new ItemStack(MedicKey.ITEM) : ItemStack.EMPTY;
    }

    static void spawnGuards(ServerWorld w, int ox, int oz) {
        // три охранника и начальник (последний). Хочешь меньше или больше, меняй список.
        int[][] pts = {{6, 10}, {12, 4}, {4, 16}, {11, 16}};
        for (int i = 0; i < pts.length; i++) {
            MedicEntity g = MedicTeam.MEDIC.create(w);
            if (g == null) continue;
            g.moveTo(ox + pts[i][0] + 0.5D, Y0 + 1.0D, oz + pts[i][1] + 0.5D, R.nextFloat() * 360.0F, 0.0F);
            g.initGuard(ox, oz, i == pts.length - 1);
            w.addFreshEntity(g);
        }
    }

    static void build(ServerWorld w, int ox, int oz, ItemStack confiscated) {
        BlockState wall = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState floor = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState lamp = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState stripe = Blocks.GREEN_CONCRETE.defaultBlockState();
        BlockState red = Blocks.RED_CONCRETE.defaultBlockState();

        // 1. Сплошная коробка 21 x 5 x 21
        for (int x = 0; x <= 20; x++)
            for (int z = 0; z <= 20; z++)
                for (int y = 0; y <= 4; y++)
                    put(w, ox, oz, x, y, z, y == 0 ? floor : wall);

        // 2. Помещения
        carve(w, ox, oz, 1, 1, 9, 19, 3, 11);   // коридор
        carve(w, ox, oz, 1, 1, 1, 7, 3, 7);     // палата 1
        carve(w, ox, oz, 9, 1, 1, 15, 3, 7);    // палата 2
        carve(w, ox, oz, 17, 1, 1, 19, 3, 7);   // ординаторская (за дверью)
        carve(w, ox, oz, 1, 1, 13, 7, 3, 19);   // склад
        carve(w, ox, oz, 9, 1, 13, 15, 3, 19);  // операционная
        carve(w, ox, oz, 17, 1, 13, 19, 3, 19); // кладовая (за дверью)

        // 3. Проёмы
        int[] doors = {4, 12, 18};
        for (int dx : doors) {
            carve(w, ox, oz, dx, 1, 8, dx, 2, 8);
            carve(w, ox, oz, dx, 1, 12, dx, 2, 12);
        }

        // 4. Свет
        int[][] lamps = {{3, 10}, {7, 10}, {11, 10}, {15, 10},
                {4, 4}, {12, 4}, {18, 4}, {4, 16}, {12, 16}, {18, 16}};
        for (int[] l : lamps) put(w, ox, oz, l[0], 4, l[1], lamp);

        // 5. Зелёная полоса и красные кресты
        for (int x = 1; x <= 19; x++) {
            if (x == 4 || x == 12 || x == 18) continue;
            put(w, ox, oz, x, 2, 8, stripe);
            put(w, ox, oz, x, 2, 12, stripe);
        }
        for (int z : new int[]{8, 12}) {
            put(w, ox, oz, 8, 2, z, red);
            put(w, ox, oz, 7, 2, z, red);
            put(w, ox, oz, 9, 2, z, red);
            put(w, ox, oz, 8, 1, z, red);
            put(w, ox, oz, 8, 3, z, red);
        }

        // 6. Мебель
        bed(w, ox, oz, 2, 1);
        bed(w, ox, oz, 6, 1);
        bed(w, ox, oz, 10, 1);
        bed(w, ox, oz, 14, 1);
        put(w, ox, oz, 12, 1, 16, Blocks.IRON_BLOCK.defaultBlockState());
        put(w, ox, oz, 12, 2, 16, Blocks.WHITE_CARPET.defaultBlockState());

        // 7. Охранная дверь поперёк коридора (открывается карточкой)
        BlockState door = Blocks.OBSIDIAN.defaultBlockState();
        for (int z = 9; z <= 11; z++)
            for (int y = 1; y <= 3; y++)
                put(w, ox, oz, 16, y, z, door);

        // 8. Сундуки
        chest(w, ox, oz, 4, 1, Direction.SOUTH,
                new ItemStack(Items.BREAD, 4), new ItemStack(Items.COOKED_BEEF, 3));
        chest(w, ox, oz, 12, 1, Direction.SOUTH,
                new ItemStack(Items.GOLDEN_APPLE, 1 + R.nextInt(2)), emeralds(2, 5), maybeImplant(0.4));
        chest(w, ox, oz, 18, 1, Direction.SOUTH,
                emeralds(5, 10), new ItemStack(Items.IRON_INGOT, 3 + R.nextInt(5)), implant());
        chest(w, ox, oz, 18, 19, Direction.NORTH,
                emeralds(4, 8), new ItemStack(Items.GOLDEN_CARROT, 4), implant());
        chest(w, ox, oz, 3, 19, Direction.NORTH, confiscated, emeralds(3, 6));
        chest(w, ox, oz, 5, 19, Direction.NORTH,
                new ItemStack(Items.ENDER_PEARL, 1 + R.nextInt(2)), emeralds(2, 4), maybeImplant(0.3));
        chest(w, ox, oz, 12, 19, Direction.NORTH,
                maybeKey(0.5), new ItemStack(Items.GOLDEN_APPLE, 2), maybeImplant(0.5));

        // 9. Шахта выхода: лестница в конце коридора до поверхности
        int wx = ox + 19;
        int wz = oz + 10;
        int h = w.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, wx, wz);
        int top = Math.max(h - 1, Y0 + 5);
        BlockState bricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        for (int y = Y0 + 1; y <= top; y++) {
            w.setBlock(new BlockPos(wx, y, wz + 1), bricks, 2);
                    if (y >= Y0 + 4) {
                w.setBlock(new BlockPos(wx - 1, y, wz), bricks, 2);
                w.setBlock(new BlockPos(wx + 1, y, wz), bricks, 2);
                w.setBlock(new BlockPos(wx, y, wz - 1), bricks, 2);
            }
            w.setBlock(new BlockPos(wx, y, wz), ladder, 2);
        }

        // 10. Охрана
        spawnGuards(w, ox, oz);
    }

    public static void send(ServerPlayerEntity p) {
        CompoundNBT d = p.getPersistentData();
        ItemStack conf = ItemStack.EMPTY;
        if (d.contains("cp_conf")) {
            conf = ItemStack.of(d.getCompound("cp_conf"));
            d.remove("cp_conf");
        }
        ServerWorld ow = p.server.getLevel(World.OVERWORLD);
        if (ow == null) return;

        double ang = R.nextDouble() * Math.PI * 2;
        double dist = 300 + R.nextInt(300);
        int ox = (int) Math.floor(p.getX() + Math.cos(ang) * dist);
        int oz = (int) Math.floor(p.getZ() + Math.sin(ang) * dist);

        build(ow, ox, oz, conf);

        p.fallDistance = 0.0F;
        p.teleportTo(ow, ox + 4.5, Y0 + 1.0, oz + 4.5, 0.0F, 0.0F);
        p.addEffect(new EffectInstance(Effects.BLINDNESS, 80, 0, false, false));
        p.addEffect(new EffectInstance(Effects.CONFUSION, 160, 0, false, false));

        p.sendMessage(new StringTextComponent(
                "\u00a77Вы очнулись в незнакомой палате. Голова гудит. Нужно выбраться отсюда."), p.getUUID());
        p.sendMessage(new StringTextComponent(
                "\u00a77Выход: лестница в конце коридора, на востоке, но дорогу перегораживает запертая дверь. Ключ-карта у начальника охраны. Крадитесь: охрана хуже замечает тех, кто идёт тихо."),
                p.getUUID());
    }
}
