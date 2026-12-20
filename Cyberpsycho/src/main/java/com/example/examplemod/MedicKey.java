package com.example.examplemod;

import net.minecraft.block.Blocks;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class MedicKey {

    public static final Item ITEM = new Item(new Item.Properties().tab(ItemGroup.TAB_MISC).stacksTo(1));

    @Mod.EventBusSubscriber(modid = "examplemod", bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent
        public static void onRegister(RegistryEvent.Register<Item> e) {
            e.getRegistry().register(ITEM.setRegistryName(new ResourceLocation("examplemod", "medic_key")));
        }
    }

    @Mod.EventBusSubscriber(modid = "examplemod")
    public static class Door {
        @SubscribeEvent
        public static void onClick(PlayerInteractEvent.RightClickBlock e) {
            World w = e.getWorld();
            if (w.isClientSide) return;
            if (e.getHand() != Hand.MAIN_HAND) return;
            if (!(e.getPlayer() instanceof ServerPlayerEntity)) return;
            BlockPos pos = e.getPos();
            if (w.getBlockState(pos).getBlock() != Blocks.OBSIDIAN) return;
            if (pos.getY() < Clinic.Y0 + 1 || pos.getY() > Clinic.Y0 + 3) return;
            ServerPlayerEntity p = (ServerPlayerEntity) e.getPlayer();

            if (e.getItemStack().getItem() != ITEM) {
                long now = w.getGameTime();
                if (now >= p.getPersistentData().getLong("cp_door_msg")) {
                    p.getPersistentData().putLong("cp_door_msg", now + 40);
                    p.sendMessage(new StringTextComponent(
                            "\u00a7c[Замок] \u00a7fДоступ запрещён. Требуется карточка доступа."), p.getUUID());
                }
                return;
            }

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = Clinic.Y0 + 1; dy <= Clinic.Y0 + 3; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        BlockPos b = new BlockPos(pos.getX() + dx, dy, pos.getZ() + dz);
                        if (w.getBlockState(b).getBlock() == Blocks.OBSIDIAN) {
                            w.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                }
            }
            w.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.0F, 0.8F);
            p.sendMessage(new StringTextComponent(
                    "\u00a7a[Замок] \u00a7fДоступ разрешён."), p.getUUID());
            p.sendMessage(new StringTextComponent(
                    "\u00a7c[СИГНАЛИЗАЦИЯ] \u00a7fДверь открыта без санкции! Охрана оповещена!"), p.getUUID());

            for (MedicEntity m : w.getEntitiesOfClass(MedicEntity.class, new AxisAlignedBB(pos).inflate(40.0D))) {
                if (m.mode == 2) m.alert(p.getUUID());
            }
            e.setCanceled(true);
        }
    }
}
