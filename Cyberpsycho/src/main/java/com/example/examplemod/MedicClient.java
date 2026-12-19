package com.example.examplemod;

import net.minecraft.client.renderer.entity.BipedRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "examplemod", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class MedicClient {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        RenderingRegistry.registerEntityRenderingHandler(MedicTeam.MEDIC, MedicRenderer::new);
    }

    public static class MedicRenderer extends BipedRenderer<MedicEntity, PlayerModel<MedicEntity>> {
        private static final ResourceLocation TEX =
                new ResourceLocation("examplemod", "textures/entity/medic.png");

        public MedicRenderer(EntityRendererManager manager) {
            super(manager, new PlayerModel<>(0.0F, false), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(MedicEntity entity) {
            return TEX;
        }
    }
}
