package de.sandwelt.client;

import de.sandwelt.SandWelt;
import de.sandwelt.entity.Sandworm;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class SandwormModel extends HierarchicalModel<Sandworm> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(SandWelt.ID, "sandworm"), "main");
    private static final int SEGMENTS = 12;
    private final ModelPart root;

    public SandwormModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-20, -20, -8, 40, 40, 16),
                PartPose.offset(0, 4, -20));

        // Zaehne rund um das Maul
        for (int i = 0; i < 12; i++) {
            float angle = i * Mth.TWO_PI / 12;
            head.addOrReplaceChild("tooth" + i,
                    CubeListBuilder.create().texOffs(0, 112).addBox(-2, -3, -6, 4, 6, 4),
                    PartPose.offsetAndRotation(Mth.cos(angle) * 15, Mth.sin(angle) * 15, -4, 0, 0, angle));
        }

        for (int i = 0; i < SEGMENTS; i++) {
            root.addOrReplaceChild("segment" + i,
                    CubeListBuilder.create().texOffs(0, 56)
                            .addBox(-16, -16, -8, 32, 32, 16, new CubeDeformation(2f - i * 0.55f)),
                    PartPose.offset(0, 8 - (2f - i * 0.55f), -4 + i * 15));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Sandworm entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float headYaw, float headPitch) {
        for (int i = 0; i < SEGMENTS; i++) {
            root.getChild("segment" + i).x = Mth.sin(ageInTicks * 0.15f - i * 0.9f) * (2f + i * 0.7f);
        }
    }
}
