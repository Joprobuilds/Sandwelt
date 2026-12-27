package de.sandwelt.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import de.sandwelt.SandWelt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Zeichnet nachts zusaetzlich zum normalen Mond einen zweiten, kleineren. */
@Mod.EventBusSubscriber(modid = SandWelt.ID, value = Dist.CLIENT)
public class SecondMoon {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(SandWelt.ID, "textures/environment/moon2.png");

    private static final ResourceLocation SUN =
            new ResourceLocation(SandWelt.ID, "textures/environment/sun.png");

    private static void sun(PoseStack stack, ClientLevel level, float partial) {
        float alpha = 1f - Math.min(1f, level.getStarBrightness(partial) * 2f);
        if (alpha <= 0f) return;
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(-90f));
        stack.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partial) * 360f));
        Matrix4f matrix = stack.last().pose();

        FogRenderer.setupNoFog();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        RenderSystem.setShaderTexture(0, SUN);

        float size = 22f;
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, -size, 100f, -size).uv(0f, 0f).endVertex();
        buffer.vertex(matrix, size, 100f, -size).uv(1f, 0f).endVertex();
        buffer.vertex(matrix, size, 100f, size).uv(1f, 1f).endVertex();
        buffer.vertex(matrix, -size, 100f, size).uv(0f, 1f).endVertex();
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        stack.popPose();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != SandWelt.DESERT_PLANET) return;

        float partial = event.getPartialTick();
        sun(event.getPoseStack(), level, partial);
        float alpha = Math.min(1f, level.getStarBrightness(partial) * 2f);
        if (alpha <= 0f) return;

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90f));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partial) * 360f));
        pose.mulPose(Axis.ZP.rotationDegrees(28f));
        Matrix4f matrix = pose.last().pose();

        FogRenderer.setupNoFog();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        RenderSystem.setShaderTexture(0, TEXTURE);

        float size = 9f;
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, -size, -100f, size).uv(0f, 0f).endVertex();
        buffer.vertex(matrix, size, -100f, size).uv(1f, 0f).endVertex();
        buffer.vertex(matrix, size, -100f, -size).uv(1f, 1f).endVertex();
        buffer.vertex(matrix, -size, -100f, -size).uv(0f, 1f).endVertex();
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        pose.popPose();
    }
}
