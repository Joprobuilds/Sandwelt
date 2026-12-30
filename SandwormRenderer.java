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
        float size = entity.getWormSize();
        this.shadowRadius = Math.min(8f, 2.5f * size);
        pose.scale(1.5f * size, 1.5f * size, 1.5f * size);
        // Beim Auftauchen von unten aus dem Sand heben
        float progress = entity.getEmergeProgress(partialTick);
        pose.translate(0f, 1.25f + progress * 1.6f, 0f); // halb im Sand versunken
    }

    @Override
    public ResourceLocation getTextureLocation(Sandworm entity) {
        return TEXTURE;
    }
}
