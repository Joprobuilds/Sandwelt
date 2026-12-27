package de.sandwelt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.sandwelt.CommonEvents;
import de.sandwelt.SandWelt;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SandWelt.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    private static final ModelLayerLocation SOLDIER = layer("desert_soldier");
    private static final ModelLayerLocation NOMAD = layer("desert_nomad");
    private static final ModelLayerLocation ORNITHOPTER = layer("ornithopter");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(new ResourceLocation(SandWelt.ID, name), "main");
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SandwormModel.LAYER, SandwormModel::createLayer);
        event.registerLayerDefinition(SOLDIER, () -> person(true));
        event.registerLayerDefinition(NOMAD, () -> person(false));
        event.registerLayerDefinition(ORNITHOPTER, ClientSetup::ornithopter);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SandWelt.SOLDIER.get(), ctx -> humanoid(ctx, SOLDIER, "desert_soldier"));
        event.registerEntityRenderer(SandWelt.NOMAD.get(), ctx -> humanoid(ctx, NOMAD, "desert_nomad"));
        event.registerEntityRenderer(SandWelt.SANDWORM.get(), SandwormRenderer::new);
        event.registerEntityRenderer(SandWelt.ORNITHOPTER.get(), OrnithopterRenderer::new);
    }

    private static <T extends Mob> HumanoidMobRenderer<T, HumanoidModel<T>> humanoid(
            EntityRendererProvider.Context context, ModelLayerLocation layer, String name) {
        ResourceLocation texture = new ResourceLocation(SandWelt.ID, "textures/entity/" + name + ".png");
        return new HumanoidMobRenderer<T, HumanoidModel<T>>(
                context, new HumanoidModel<T>(context.bakeLayer(layer)), 0.5f) {
            @Override
            public ResourceLocation getTextureLocation(T entity) {
                return texture;
            }
        };
    }

    /** Mensch mit zusaetzlichen 3D-Teilen. */
    private static LayerDefinition person(boolean soldier) {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.ZERO);
        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4), PartPose.ZERO);
        PartDefinition rightArm = root.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4), PartPose.offset(-5, 2, 0));
        PartDefinition leftArm = root.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4), PartPose.offset(5, 2, 0));
        if (soldier) {
            head.addOrReplaceChild("crest",
                    CubeListBuilder.create().texOffs(42, 32).addBox(-1, -11, -4.5f, 2, 3, 9), PartPose.ZERO);
            rightArm.addOrReplaceChild("pauldron",
                    CubeListBuilder.create().texOffs(20, 32).addBox(-4, -3.5f, -3, 6, 4, 5), PartPose.ZERO);
            leftArm.addOrReplaceChild("pauldron",
                    CubeListBuilder.create().texOffs(20, 32).mirror().addBox(-2, -3.5f, -3, 6, 4, 5), PartPose.ZERO);
            body.addOrReplaceChild("pack",
                    CubeListBuilder.create().texOffs(0, 52).addBox(-3, 1, 2, 6, 8, 3), PartPose.ZERO);
        } else {
            head.addOrReplaceChild("scarf",
                    CubeListBuilder.create().texOffs(24, 44).addBox(-4.5f, -3, -4.6f, 9, 3, 9), PartPose.ZERO);
            body.addOrReplaceChild("cape",
                    CubeListBuilder.create().texOffs(0, 32).addBox(-4.5f, 0, 0, 9, 19, 1),
                    PartPose.offsetAndRotation(0, 0, 2.2f, 0.12f, 0, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static LayerDefinition ornithopter() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3, -3, -6, 6, 6, 12)      // Rumpf
                .texOffs(36, 0).addBox(-2.5f, -3, -11, 5, 5, 6)  // Kanzel
                .texOffs(0, 20).addBox(-1.5f, -2, 6, 3, 3, 20)   // Schwanz
                .texOffs(60, 0).addBox(-4, 2, -4, 1, 6, 1)       // Beine
                .texOffs(60, 0).addBox(3, 2, -4, 1, 6, 1)
                .texOffs(60, 0).addBox(-4, 2, 4, 1, 6, 1)
                .texOffs(60, 0).addBox(3, 2, 4, 1, 6, 1), PartPose.offset(0, 14, 0));
        for (int i = 0; i < 4; i++) {
            boolean right = i % 2 == 0;
            float z = i < 2 ? -3 : 4;
            root.addOrReplaceChild("wing" + i, CubeListBuilder.create().texOffs(0, 44)
                            .addBox(right ? -30 : 0, 0, -2.5f, 30, 0.5f, 5),
                    PartPose.offsetAndRotation(right ? -3 : 3, 11, z, 0, (i < 2 ? 0.2f : -0.3f) * (right ? 1 : -1), 0));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static class OrnithopterModel extends HierarchicalModel<CommonEvents.Ornithopter> {
        private final ModelPart root;

        OrnithopterModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(CommonEvents.Ornithopter entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float headYaw, float headPitch) {
            for (int i = 0; i < 4; i++) {
                float flap = Mth.sin(ageInTicks * 2.3f + (i < 2 ? 0f : 1.8f)) * 0.45f;
                root.getChild("wing" + i).zRot = i % 2 == 0 ? flap : -flap;
            }
        }
    }

    private static class OrnithopterRenderer
            extends MobRenderer<CommonEvents.Ornithopter, OrnithopterModel> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation(SandWelt.ID, "textures/entity/ornithopter.png");

        OrnithopterRenderer(EntityRendererProvider.Context context) {
            super(context, new OrnithopterModel(context.bakeLayer(ORNITHOPTER)), 1.5f);
        }

        @Override
        protected void scale(CommonEvents.Ornithopter entity, PoseStack pose, float partialTick) {
            pose.scale(1.8f, 1.8f, 1.8f);
        }

        @Override
        public ResourceLocation getTextureLocation(CommonEvents.Ornithopter entity) {
            return TEXTURE;
        }
    }
}
