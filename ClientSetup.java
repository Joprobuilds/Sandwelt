package de.sandwelt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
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

    private static final ModelLayerLocation WARLORD = layer("warlord");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(new ResourceLocation(SandWelt.ID, name), "main");
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SandwormModel.LAYER, SandwormModel::createLayer);
        event.registerLayerDefinition(SOLDIER, () -> person(true));
        event.registerLayerDefinition(NOMAD, () -> person(false));
        event.registerLayerDefinition(ORNITHOPTER, ClientSetup::ornithopter);
        event.registerLayerDefinition(WARLORD, ClientSetup::warlord);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SandWelt.SOLDIER.get(), ctx -> humanoid(ctx, SOLDIER, "desert_soldier"));
        event.registerEntityRenderer(SandWelt.NOMAD.get(), ctx -> humanoid(ctx, NOMAD, "desert_nomad"));
        event.registerEntityRenderer(SandWelt.SANDWORM.get(), SandwormRenderer::new);
        event.registerEntityRenderer(SandWelt.ORNITHOPTER.get(), OrnithopterRenderer::new);
        event.registerEntityRenderer(SandWelt.WARLORD.get(), WarlordRenderer::new);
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
                .texOffs(0, 0).addBox(-6, 10, -8, 12, 10, 20)     // Rumpf
                .texOffs(64, 20).addBox(-5, 16, -16, 10, 4, 8)    // Nase
                .texOffs(0, 32).addBox(-2, 11, 12, 4, 4, 24)      // Heckausleger
                .texOffs(56, 32).addBox(-0.5f, 3, 31, 1, 10, 5)   // Seitenleitwerk
                .texOffs(56, 48).addBox(-6, 12, 30, 12, 1, 4)     // Hoehenleitwerk
                .texOffs(90, 34).addBox(-10, 10, 0, 4, 4, 8)      // Triebwerke
                .texOffs(90, 34).addBox(6, 10, 0, 4, 4, 8)
                .texOffs(60, 62).addBox(-9, 18, -9, 2, 5, 2)     // vier Landebeine
                .texOffs(60, 62).addBox(7, 18, -9, 2, 5, 2)
                .texOffs(60, 62).addBox(-9, 18, 9, 2, 5, 2)
                .texOffs(60, 62).addBox(7, 18, 9, 2, 5, 2)
                .texOffs(0, 62).addBox(-10.5f, 23, -10.5f, 5, 1, 5) // Fussplatten
                .texOffs(0, 62).addBox(5.5f, 23, -10.5f, 5, 1, 5)
                .texOffs(0, 62).addBox(-10.5f, 23, 7.5f, 5, 1, 5)
                .texOffs(0, 62).addBox(5.5f, 23, 7.5f, 5, 1, 5)
                .texOffs(0, 80).addBox(-9, 17, -9, 18, 1, 2)     // Querstreben
                .texOffs(0, 80).addBox(-9, 17, 9, 18, 1, 2), PartPose.ZERO);
        // Schraege Glaskanzel
        root.addOrReplaceChild("canopy", CubeListBuilder.create().texOffs(64, 0).addBox(-5, 0, -12, 10, 7, 12),
                PartPose.offsetAndRotation(0, 10, -6, 0.45f, 0, 0));
        for (int i = 0; i < 4; i++) {
            boolean right = i % 2 == 0;
            float z = i < 2 ? -2 : 8;
            root.addOrReplaceChild("wing" + i, CubeListBuilder.create().texOffs(0, 92)
                            .addBox(right ? -32 : 0, 0, -2, 32, 1, 4),
                    PartPose.offset(right ? -6 : 6, 11, z));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition warlord() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Modell ist 40 Pixel hoch, die Unterkante schwebt ueber dem Boden
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-5, -10, -5, 10, 10, 10),
                PartPose.offset(0, -10, 0));
        root.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-9, -11, -6, 18, 3, 12)    // Kragen und Schultern
                .texOffs(0, 35).addBox(-10, -8, -7, 20, 16, 14), PartPose.ZERO);
        root.addOrReplaceChild("coat", CubeListBuilder.create()
                .texOffs(0, 66).addBox(-11, 8, -8, 22, 10, 16)
                .texOffs(0, 93).addBox(-12, 18, -9, 24, 9, 18), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(78, 0).addBox(-6, -2, -3, 6, 20, 6),
                PartPose.offset(-10, -6, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(78, 0).mirror().addBox(0, -2, -3, 6, 20, 6),
                PartPose.offset(10, -6, 0));
        root.addOrReplaceChild("balloon", CubeListBuilder.create()
                .texOffs(86, 28).addBox(-5, -52, 1, 10, 14, 10)
                .texOffs(86, 54).addBox(-6, -50, 3, 12, 10, 6)
                .texOffs(86, 72).addBox(-3, -50, 0, 6, 10, 12)
                .texOffs(86, 96).addBox(-0.5f, -38, 5.5f, 1, 27, 1), PartPose.ZERO); // Schnur
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static class WarlordModel extends HierarchicalModel<CommonEvents.Warlord> {
        private final ModelPart root;

        WarlordModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(CommonEvents.Warlord entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float headYaw, float headPitch) {
            root.getChild("head").yRot = headYaw * Mth.DEG_TO_RAD;
            root.getChild("head").xRot = headPitch * Mth.DEG_TO_RAD;
            float swing = Mth.sin(attackTime * Mth.PI);
            root.getChild("right_arm").xRot = -swing * 2f;
            root.getChild("left_arm").xRot = -swing * 2f;
            root.getChild("right_arm").zRot = 0.1f;
            root.getChild("left_arm").zRot = -0.1f;
        }
    }

    private static class WarlordRenderer extends MobRenderer<CommonEvents.Warlord, WarlordModel> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation(SandWelt.ID, "textures/entity/warlord.png");

        WarlordRenderer(EntityRendererProvider.Context context) {
            super(context, new WarlordModel(context.bakeLayer(WARLORD)), 1f);
        }

        @Override
        protected void scale(CommonEvents.Warlord entity, PoseStack pose, float partialTick) {
            pose.scale(1.3f, 1.3f, 1.3f);
            // Negative Werte heben an: leichtes Auf und Ab
            pose.translate(0f, -0.9f + Mth.sin((entity.tickCount + partialTick) * 0.08f) * 0.08f, 0f);
        }

        @Override
        public ResourceLocation getTextureLocation(CommonEvents.Warlord entity) {
            return TEXTURE;
        }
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
                // Nur in Betrieb schlagen die Blaetter, geparkt stehen sie still
                boolean active = entity.isVehicle() || !entity.onGround();
                float flap = active ? Mth.sin(ageInTicks * 3.6f + (i < 2 ? 0f : 3.14f)) * 0.28f : 0f;
                root.getChild("wing" + i).zRot = i % 2 == 0 ? flap : -flap;
            }
        }
    }

    private static class OrnithopterRenderer
            extends MobRenderer<CommonEvents.Ornithopter, OrnithopterModel> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation(SandWelt.ID, "textures/entity/ornithopter.png");

        OrnithopterRenderer(EntityRendererProvider.Context context) {
            super(context, new OrnithopterModel(context.bakeLayer(ORNITHOPTER)), 5f);
        }

        @Override
        protected void scale(CommonEvents.Ornithopter entity, PoseStack pose, float partialTick) {
            pose.scale(4f, 4f, 4f);
        }

        @Override
        public void render(CommonEvents.Ornithopter entity, float yaw, float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int light) {
            // Der Pilot sieht in der Ich-Ansicht freie Sicht
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.getCameraType().isFirstPerson() && mc.player != null && mc.player.getVehicle() == entity) return;
            super.render(entity, yaw, partialTick, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(CommonEvents.Ornithopter entity) {
            return TEXTURE;
        }
    }
}
