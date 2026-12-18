package com.example.examplemod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "examplemod")
public class LastStand {

    static final float TRIGGER_HEALTH = 8.0F; // 4 сердца
    static final int RAGE_TICKS = 200; // 10 секунд
    static final int COOLDOWN_TICKS = 1200; // 60 секунд

    static String spaced(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toUpperCase().toCharArray()) {
            if (c == ' ') sb.append(" ");
            else sb.append(c).append(' ');
        }
        return sb.toString().trim();
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent e) {
        if (!(e.getEntityLiving() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity p = (ServerPlayerEntity) e.getEntityLiving();
        Entity src = e.getSource().getEntity();
        if (!(src instanceof LivingEntity) || src == p) return;

        float after = p.getHealth() - e.getAmount();
        if (after <= 0 || after > TRIGGER_HEALTH) return;

        CompoundNBT d = p.getPersistentData();
        long now = p.level.getGameTime();
        if (now < d.getLong("cp_rage_cd")) return;

        d.putLong("cp_rage_cd", now + COOLDOWN_TICKS);
        d.putUUID("cp_rage_target", src.getUUID());
        d.putInt("cp_rage", RAGE_TICKS);

        ITextComponent msg = new TranslationTextComponent("chat.type.text",
                p.getDisplayName(), spaced("я убью тебя, убью, ты труп, я убью тебя!!!"));
        p.server.getPlayerList().broadcastMessage(msg, ChatType.CHAT, p.getUUID());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.level.isClientSide) return;
        if (!(e.player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity p = (ServerPlayerEntity) e.player;
        CompoundNBT d = p.getPersistentData();
        int rage = d.getInt("cp_rage");
        if (rage <= 0) return;
        d.putInt("cp_rage", rage - 1);

        Entity target = ((ServerWorld) p.level).getEntity(d.getUUID("cp_rage_target"));
        if (!(target instanceof LivingEntity) || !target.isAlive()) {
            d.putInt("cp_rage", 0);
            return;
        }

        double dist = p.distanceTo(target);
        if (dist > 2.8) {
            Vector3d dir = target.position().subtract(p.position()).normalize().scale(0.3);
            double y = p.getDeltaMovement().y;
            if (p.horizontalCollision && p.isOnGround()) y = 0.42;
            p.setDeltaMovement(dir.x, y, dir.z);
            p.hurtMarked = true;
        } else if (p.tickCount % 10 == 0) {
            float dmg = Math.max(6.0F, (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE));
            p.swing(Hand.MAIN_HAND, true);
            target.hurt(DamageSource.playerAttack(p), dmg);
        }
    }

    // Чтобы человечность не терялась при смерти и шкала синхронизировалась после возрождения
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        CompoundNBT old = e.getOriginal().getPersistentData();
        if (old.contains("cp_humanity")) {
            e.getPlayer().getPersistentData().putInt("cp_humanity", old.getInt("cp_humanity"));
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity p = (ServerPlayerEntity) e.getPlayer();
            ExampleMod.setHumanity(p, ExampleMod.getHumanity(p));
        }
    }
}
