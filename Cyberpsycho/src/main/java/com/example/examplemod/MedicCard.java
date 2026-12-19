package com.example.examplemod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class MedicCard {

    public static final Item ITEM = new CardItem();

    public static class CardItem extends Item {
        public CardItem() {
            super(new Item.Properties().tab(ItemGroup.TAB_MISC).stacksTo(1));
        }

        @Override
        public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (world.isClientSide || !(player instanceof ServerPlayerEntity)) {
                return ActionResult.success(stack);
            }
            ServerPlayerEntity p = (ServerPlayerEntity) player;

            if (ExampleMod.getHumanity(p) <= 0) {
                MedicTeam.say(p, "Канал связи заблокирован. Корпорация знает, кто вы.");
                return ActionResult.fail(stack);
            }
            if (MedicTeam.active(p.getUUID())) {
                MedicTeam.say(p, "Бригада уже в пути.");
                return ActionResult.fail(stack);
            }
            int have = MedicTeam.countEmeralds(p);
            if (have < MedicTeam.PRICE[0]) {
                MedicTeam.say(p, "Недостаточно средств. Минимальный тариф: " + MedicTeam.PRICE[0] + " изумруда.");
                return ActionResult.fail(stack);
            }

            int tier = 0;
            if (!p.isShiftKeyDown()) {
                for (int i = MedicTeam.PRICE.length - 1; i >= 0; i--) {
                    if (have >= MedicTeam.PRICE[i]) {
                        tier = i;
                        break;
                    }
                }
            }

            MedicTeam.takeEmeralds(p, MedicTeam.PRICE[tier]);
            p.getPersistentData().putLong("cp_med_prepaid", p.level.getGameTime() + 3000);
            MedicTeam.say(p, "Тариф «" + MedicTeam.TIER_NAME[tier] + "». Списано: "
                    + MedicTeam.PRICE[tier] + " изумр.");
            MedicTeam.call(p, 0, MedicTeam.WAIT[tier], MedicTeam.CREW[tier]);
            p.getCooldowns().addCooldown(this, 1200);
            return ActionResult.success(stack);
        }
    }

    @Mod.EventBusSubscriber(modid = "examplemod", bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent
        public static void onRegister(RegistryEvent.Register<Item> e) {
            e.getRegistry().register(ITEM.setRegistryName(new ResourceLocation("examplemod", "medic_card")));
        }
    }
}
