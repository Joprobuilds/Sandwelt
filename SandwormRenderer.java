package de.sandwelt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.sandwelt.SandWelt;
import de.sandwelt.entity.Sandworm;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SandwormRenderer extends MobRenderer<Sandworm, SandwormModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(SandWelt.ID, "textures/entity/sandworm.png");

    public SandwormRenderer(EntityRendererProvider.Context context) {
        super(context, new SandwormModel(context.bakeLayer(SandwormModel.LAYER)), 2.5f);
    }

    @Override
    protected void scale(Sandworm entity, PoseStack pose, float partialTick) {
        pose.scale(1.5f, 1.5f, 1.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(Sandworm entity) {
        return TEXTURE;
    }
}
