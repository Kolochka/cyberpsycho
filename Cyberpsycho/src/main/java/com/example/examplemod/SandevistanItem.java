package com.example.examplemod;

import net.minecraft.entity.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class SandevistanItem extends Item {

    public SandevistanItem() {
        super(new Item.Properties().tab(ItemGroup.TAB_MISC).stacksTo(1));
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!world.isClientSide && player instanceof ServerPlayerEntity) {
            if (ExampleMod.getHumanity((ServerPlayerEntity) player) <= 0) {
                return ActionResult.fail(stack);
            }
            player.getPersistentData().putInt("cp_sande", 100);
            player.getCooldowns().addCooldown(this, 600);
        }
        return ActionResult.success(stack);
    }

    @Mod.EventBusSubscriber(modid = "examplemod")
    public static class Events {
        @SubscribeEvent
        public static void onTick(TickEvent.PlayerTickEvent e) {
            if (e.phase != TickEvent.Phase.END || e.player.level.isClientSide) return;
            if (!(e.player instanceof ServerPlayerEntity)) return;
            ServerPlayerEntity p = (ServerPlayerEntity) e.player;
            int t = p.getPersistentData().getInt("cp_sande");
            if (t <= 0) return;
            p.getPersistentData().putInt("cp_sande", t - 1);

            p.addEffect(new EffectInstance(Effects.MOVEMENT_SPEED, 5, 3, false, false));
            p.addEffect(new EffectInstance(Effects.DIG_SPEED, 5, 2, false, false));
            for (MobEntity m : p.level.getEntitiesOfClass(MobEntity.class, p.getBoundingBox().inflate(12))) {
                m.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 5, 4, false, false));
            }
            if (t % 20 == 0) {
                ExampleMod.setHumanity(p, ExampleMod.getHumanity(p) - 3);
            }
        }
    }
}
