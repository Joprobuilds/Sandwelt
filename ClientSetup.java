package de.sandwelt.client;

import de.sandwelt.SandWelt;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SandWelt.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SandwormModel.LAYER, SandwormModel::createLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SandWelt.SOLDIER.get(), ctx -> humanoid(ctx, "desert_soldier"));
        event.registerEntityRenderer(SandWelt.NOMAD.get(), ctx -> humanoid(ctx, "desert_nomad"));
        event.registerEntityRenderer(SandWelt.SANDWORM.get(), SandwormRenderer::new);
    }

    private static <T extends Mob> HumanoidMobRenderer<T, HumanoidModel<T>> humanoid(
            EntityRendererProvider.Context context, String name) {
        ResourceLocation texture = new ResourceLocation(SandWelt.ID, "textures/entity/" + name + ".png");
        return new HumanoidMobRenderer<T, HumanoidModel<T>>(
                context, new HumanoidModel<T>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5f) {
            @Override
            public ResourceLocation getTextureLocation(T entity) {
                return texture;
            }
        };
    }
}
