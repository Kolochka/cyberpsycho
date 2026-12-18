package com.example.examplemod;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.command.Commands;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Supplier;

@Mod("examplemod")
public class ExampleMod {

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("examplemod", "main"), () -> "1", "1"::equals, "1"::equals);

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "examplemod");
    public static final RegistryObject<Item> SANDEVISTAN = ITEMS.register("sandevistan", SandevistanItem::new);

    public ExampleMod() {
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        CHANNEL.registerMessage(0, SyncPacket.class, SyncPacket::encode, SyncPacket::decode, SyncPacket::handle);
    }

    public static int getHumanity(ServerPlayerEntity p) {
        CompoundNBT d = p.getPersistentData();
        return d.contains("cp_humanity") ? d.getInt("cp_humanity") : 100;
    }

    public static void setHumanity(ServerPlayerEntity p, int v) {
        v = Math.max(0, Math.min(100, v));
        p.getPersistentData().putInt("cp_humanity", v);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new SyncPacket(v));
    }

    public static class SyncPacket {
        public final int value;

        public SyncPacket(int value) {
            this.value = value;
        }

        public static void encode(SyncPacket m, PacketBuffer b) {
            b.writeInt(m.value);
        }

        public static SyncPacket decode(PacketBuffer b) {
            return new SyncPacket(b.readInt());
        }

        public static void handle(SyncPacket m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> ClientData.humanity = m.value);
            ctx.get().setPacketHandled(true);
        }
    }

    public static class ClientData {
        public static int humanity = 100;
    }

    @Mod.EventBusSubscriber(modid = "examplemod")
    public static class ServerEvents {
        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
            if (e.getPlayer() instanceof ServerPlayerEntity) {
                ServerPlayerEntity p = (ServerPlayerEntity) e.getPlayer();
                setHumanity(p, getHumanity(p));
            }
        }

        @SubscribeEvent
        public static void onCommands(RegisterCommandsEvent e) {
            e.getDispatcher().register(Commands.literal("humanity")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.argument("value", IntegerArgumentType.integer(0, 100))
                            .executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrException();
                                setHumanity(p, IntegerArgumentType.getInteger(ctx, "value"));
                                return 1;
                            })));
        }
    }

    @Mod.EventBusSubscriber(modid = "examplemod", value = Dist.CLIENT)
    public static class ClientEvents {
        @SubscribeEvent
        public static void onRender(RenderGameOverlayEvent.Post e) {
            if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
            MatrixStack ms = e.getMatrixStack();
            int h = ClientData.humanity;
            int x = 10, y = 22, w = 100;
            AbstractGui.fill(ms, x - 1, y - 1, x + w + 1, y + 7, 0xAA000000);
            int color = h > 25 ? 0xFF00E5FF : 0xFFFF2040;
            AbstractGui.fill(ms, x, y, x + h, y + 6, color);
            Minecraft.getInstance().font.drawShadow(ms, "Человечность: " + h, x, y - 11, 0xFFFFFF);
        }
    }
}
