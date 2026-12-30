package de.sandwelt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import de.sandwelt.CommonEvents;
import de.sandwelt.SandWelt;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import de.sandwelt.entity.DesertNomad;
import de.sandwelt.entity.DesertSoldier;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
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

    private static final ModelLayerLocation BABY = layer("baby_worm");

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
        event.registerLayerDefinition(BABY, ClientSetup::babyWorm);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SandWelt.SOLDIER.get(), SoldierRenderer::new);
        event.registerEntityRenderer(SandWelt.NOMAD.get(), NomadRenderer::new);
        event.registerEntityRenderer(EntityType.VILLAGER, TownsfolkRenderer::new);
        event.registerEntityRenderer(SandWelt.SANDWORM.get(), SandwormRenderer::new);
        event.registerEntityRenderer(SandWelt.ROCKET.get(), ctx -> new ThrownItemRenderer<>(ctx, 2f, true));
        event.registerEntityRenderer(SandWelt.ORNITHOPTER.get(), OrnithopterRenderer::new);
        event.registerEntityRenderer(SandWelt.WARLORD.get(), WarlordRenderer::new);
        event.registerEntityRenderer(SandWelt.BABY_WORM.get(), BabyWormRenderer::new);
        event.registerBlockEntityRenderer(SandWelt.BANNER_ENTITY.get(), BannerDrawing::new);
    }

    private static ResourceLocation skin(String name) {
        return new ResourceLocation(SandWelt.ID, "textures/entity/" + name + ".png");
    }

    /** Zwei Varianten: offenes Gesicht mit Kamm oder geschlossener Kampfhelm. */
    private static class SoldierRenderer extends HumanoidMobRenderer<DesertSoldier, HumanoidModel<DesertSoldier>> {
        SoldierRenderer(EntityRendererProvider.Context context) {
            super(context, new SoldierModel(context.bakeLayer(SOLDIER)), 0.5f);
        }

        private static boolean closed(DesertSoldier soldier) {
            return (soldier.getUUID().getLeastSignificantBits() & 1L) == 1L;
        }

        @Override
        public ResourceLocation getTextureLocation(DesertSoldier soldier) {
            return skin(closed(soldier) ? "desert_soldier_1" : "desert_soldier");
        }
    }

    private static class SoldierModel extends HumanoidModel<DesertSoldier> {
        SoldierModel(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(DesertSoldier soldier, float a, float b, float c, float d, float e) {
            super.setupAnim(soldier, a, b, c, d, e);
            boolean closed = SoldierRenderer.closed(soldier);
            head.getChild("crest").visible = false;
            head.getChild("filter").visible = closed;
            body.getChild("collar").visible = closed;
        }
    }

    private static class NomadRenderer extends HumanoidMobRenderer<DesertNomad, HumanoidModel<DesertNomad>> {
        NomadRenderer(EntityRendererProvider.Context context) {
            super(context, new NomadModel(context.bakeLayer(NOMAD)), 0.5f);
        }

        @Override
        public ResourceLocation getTextureLocation(DesertNomad nomad) {
            return skin("nomad_" + nomad.look());
        }
    }

    private static class NomadModel extends HumanoidModel<DesertNomad> {
        NomadModel(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(DesertNomad nomad, float a, float b, float c, float d, float e) {
            super.setupAnim(nomad, a, b, c, d, e);
            int look = nomad.look();
            head.getChild("scarf").visible = look < 3;
            body.getChild("cape").visible = look < 3;
            head.getChild("hair").visible = look >= 3 && look < 6;
            head.getChild("beard").visible = look >= 6 && look < 9;
        }
    }

    /** In der Wuestenwelt tragen Dorfbewohner Gewand und Turban, sonst sehen sie aus wie immer. */
    private static class TownsfolkRenderer extends VillagerRenderer {
        private final MobRenderer<Villager, VillagerModel<Villager>> desert;

        TownsfolkRenderer(EntityRendererProvider.Context context) {
            super(context);
            desert = new MobRenderer<Villager, VillagerModel<Villager>>(
                    context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5f) {
                @Override
                public ResourceLocation getTextureLocation(Villager villager) {
                    return skin("townsfolk_" + (villager.getUUID().getLeastSignificantBits() & 1L));
                }
            };
        }

        @Override
        public void render(Villager villager, float yaw, float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int light) {
            if (villager.level().dimension() == SandWelt.DESERT_PLANET) {
                desert.render(villager, yaw, partialTick, pose, buffers, light);
            } else {
                super.render(villager, yaw, partialTick, pose, buffers, light);
            }
        }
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
            head.addOrReplaceChild("filter",
                    CubeListBuilder.create().texOffs(0, 32).addBox(-2, -2.8f, -5.5f, 4, 3, 2), PartPose.ZERO);
            body.addOrReplaceChild("collar",
                    CubeListBuilder.create().texOffs(24, 44).addBox(-4.5f, -1.6f, -3, 9, 3, 6), PartPose.ZERO);
            body.addOrReplaceChild("pack",
                    CubeListBuilder.create().texOffs(0, 52).addBox(-3, 1, 2, 6, 8, 3), PartPose.ZERO);
        } else {
            head.addOrReplaceChild("scarf",
                    CubeListBuilder.create().texOffs(24, 44).addBox(-4.5f, -3, -4.6f, 9, 3, 9), PartPose.ZERO);
            head.addOrReplaceChild("hair",
                    CubeListBuilder.create().texOffs(24, 32).addBox(-4.5f, -6, 3.2f, 9, 10, 2), PartPose.ZERO);
            head.addOrReplaceChild("beard",
                    CubeListBuilder.create().texOffs(46, 32).addBox(-3, -2.2f, -5, 6, 5, 2), PartPose.ZERO);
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

    private static LayerDefinition babyWorm() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int i = 0; i < 5; i++) {
            float w = 8 - i;
            root.addOrReplaceChild("s" + i, CubeListBuilder.create().texOffs(i == 0 ? 8 : 0, i == 0 ? 112 : 60)
                    .addBox(-w / 2, -w, -3.5f, w, w, 7), PartPose.offset(0, 24, -12 + i * 6.5f));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static class BabyWormModel extends HierarchicalModel<CommonEvents.BabyWorm> {
        private final ModelPart root;

        BabyWormModel(ModelPart root) {
            this.root = root;
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(CommonEvents.BabyWorm worm, float limbSwing, float amount, float age, float yaw, float pitch) {
            for (int i = 1; i < 5; i++) {
                root.getChild("s" + i).y = 24 + Math.max(0f, Mth.sin(i * 0.9f - limbSwing * 1.5f)) * 2f * amount;
            }
        }
    }

    private static class BabyWormRenderer extends MobRenderer<CommonEvents.BabyWorm, BabyWormModel> {
        BabyWormRenderer(EntityRendererProvider.Context context) {
            super(context, new BabyWormModel(context.bakeLayer(BABY)), 0.3f);
        }

        @Override
        public ResourceLocation getTextureLocation(CommonEvents.BabyWorm worm) {
            return skin("sandworm");
        }
    }

    /** Zeichnet das Stammes-Banner doppelt so gross wie ein Minecraft-Banner, mit eigenem Muster. */
    private static class BannerDrawing implements BlockEntityRenderer<CommonEvents.BannerEntity> {
        private final ModelPart flag, pole, bar;

        BannerDrawing(BlockEntityRendererProvider.Context context) {
            ModelPart banner = context.bakeLayer(ModelLayers.BANNER);
            flag = banner.getChild("flag");
            pole = banner.getChild("pole");
            bar = banner.getChild("bar");
        }

        @Override
        public void render(CommonEvents.BannerEntity entity, float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int light, int overlay) {
            ItemStack design = entity.design();
            DyeColor color = DyeColor.ORANGE;
            net.minecraft.nbt.ListTag patterns = null;
            if (design.getItem() instanceof BannerItem item) {
                color = item.getColor();
                patterns = BannerBlockEntity.getItemPatterns(design);
            }
            pose.pushPose();
            pose.translate(0.5, 1.5, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(
                    -entity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
            pose.scale(2f, -2f, -2f);
            VertexConsumer wood = ModelBakery.BANNER_BASE.buffer(buffers, RenderType::entitySolid);
            pole.render(pose, wood, light, overlay);
            bar.render(pose, wood, light, overlay);
            long time = entity.getLevel() == null ? 0 : entity.getLevel().getGameTime();
            flag.xRot = (-0.0125f + 0.01f * Mth.cos((time % 100 + partialTick) / 100f * Mth.TWO_PI)) * Mth.PI;
            flag.y = -32f;
            BannerRenderer.renderPatterns(pose, buffers, light, overlay, flag, ModelBakery.BANNER_BASE, true,
                    BannerBlockEntity.createPatterns(color, patterns));
            pose.popPose();
        }

        @Override
        public boolean shouldRenderOffScreen(CommonEvents.BannerEntity entity) {
            return true;
        }
    }
}
