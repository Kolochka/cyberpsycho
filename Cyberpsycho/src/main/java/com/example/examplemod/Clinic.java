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
