
Анатолий Цветков <5141samyra@gmail.com>
01:09 (0 минут назад)
кому: мне

package com.example.examplemod;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Random;

public class Cyberpsychosis {

    // ---------- Сервер: эффекты психоза ----------
    @Mod.EventBusSubscriber(modid = "examplemod")
    public static class Server {
        @SubscribeEvent
        public static void onTick(TickEvent.PlayerTickEvent e) {
            if (e.phase != TickEvent.Phase.END || e.player.level.isClientSide) return;
            if (!(e.player instanceof ServerPlayerEntity)) return;
            if (e.player.tickCount % 20 != 0) return;
            ServerPlayerEntity p = (ServerPlayerEntity) e.player;
            if (ExampleMod.getHumanity(p) <= 0) {
                p.addEffect(new EffectInstance(Effects.DAMAGE_BOOST, 60, 1, false, false));
                p.addEffect(new EffectInstance(Effects.MOVEMENT_SPEED, 60, 1, false, false));
                p.addEffect(new EffectInstance(Effects.DAMAGE_RESISTANCE, 60, 0, false, false));
            }
        }
    }

    // ---------- Клиент: галлюцинации ----------
    @Mod.EventBusSubscriber(modid = "examplemod", value = Dist.CLIENT)
    public static class Client {
        static final Random R = new Random();
        static int flash = 0;

        static final String[] FAKE_CHAT = {
                "Ты убил: Житель",
                "<Steve> я вижу тебя",
                "Ты убил: Железный голем",
                "<???> оглянись",
                "Ты уверен, что ты ещё человек?",
                "Игрок Alex покинул игру"
        };

        static final SoundEvent[] SOUNDS = {
                SoundEvents.CREEPER_PRIMED,
                SoundEvents.ZOMBIE_AMBIENT,
                SoundEvents.ENDERMAN_SCREAM,
                SoundEvents.VILLAGER_NO,
                SoundEvents.WITHER_AMBIENT
        };

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.isPaused()) return;
            int h = ExampleMod.ClientData.humanity;
            if (flash > 0) flash--;
            if (h >= 70) return;

            int flashChance = h <= 0 ? 40 : (h < 25 ? 120 : (h < 50 ? 300 : 700));
            if (R.nextInt(flashChance) == 0) flash = 3 + R.nextInt(4);

            if (h > 0 && h < 50 && R.nextInt(h < 25 ? 500 : 1200) == 0) {
                mc.gui.getChat().addMessage(new StringTextComponent(FAKE_CHAT[R.nextInt(FAKE_CHAT.length)]));
            }

            if (R.nextInt(h < 25 ? 400 : 900) == 0) {
                SoundEvent s = SOUNDS[R.nextInt(SOUNDS.length)];
                mc.getSoundManager().play(SimpleSound.forUI(s, 0.6F + R.nextFloat() * 0.5F));
            }
        }

        @SubscribeEvent
        public static void onRender(RenderGameOverlayEvent.Post e) {
            if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
            int h = ExampleMod.ClientData.humanity;
            if (h >= 70) return;

            Minecraft mc = Minecraft.getInstance();
            int w = mc.getWindow().getGuiScaledWidth();
            int ht = mc.getWindow().getGuiScaledHeight();
            MatrixStack ms = e.getMatrixStack();

            float danger = (70 - h) / 70f;
            int maxA = (int) (150 * danger);
            for (int i = 0; i < 10; i++) {
                int a = maxA * (10 - i) / 10;
                int c = (a << 24) | 0xFF0020;
                AbstractGui.fill(ms, 0, i * 4, w, i * 4 + 4, c);
                AbstractGui.fill(ms, 0, ht - i * 4 - 4, w, ht - i * 4, c);
                AbstractGui.fill(ms, i * 4, 0, i * 4 + 4, ht, c);
                AbstractGui.fill(ms, w - i * 4 - 4, 0, w - i * 4, ht, c);
            }

            if (h <= 0) AbstractGui.fill(ms, 0, 0, w, ht, 0x33FF0000);

            if (flash > 0) {
                for (int i = 0; i < 6; i++) {
                    int y = R.nextInt(ht);
                    int hh = 2 + R.nextInt(8);
                    int x = R.nextInt(w / 2);
                    int col = R.nextBoolean() ? 0x5500FFFF : 0x55FF0040;
                    AbstractGui.fill(ms, x, y, x + w / 2, y + hh, col);
                }
            }
        }
    }
}
