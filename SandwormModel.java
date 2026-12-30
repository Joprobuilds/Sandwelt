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
import net.minecraft.world.phys.Vec3;

public class SandwormModel extends HierarchicalModel<Sandworm> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(SandWelt.ID, "sandworm"), "main");
    private static final int SEGMENTS = 20;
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

        // Zwei Zahnkraenze, nach innen gerichtet und in den Schlund gebogen
        for (int ring = 0; ring < 2; ring++) {
            int count = ring == 0 ? 18 : 12;
            float radius = ring == 0 ? 17 : 11;
            for (int i = 0; i < count; i++) {
                float angle = i * Mth.TWO_PI / count + ring * 0.2f;
                PartDefinition tooth = head.addOrReplaceChild("tooth" + ring + "_" + i,
                        CubeListBuilder.create().texOffs(0, 112).addBox(-6, -1.5f, -1.5f, 6, 3, 3),
                        PartPose.offsetAndRotation(Mth.cos(angle) * radius, Mth.sin(angle) * radius, -9 + ring * 0.5f, 0, 0, angle));
                tooth.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 112).addBox(-5, -1, -1, 5, 2, 2),
                        PartPose.offsetAndRotation(-5.5f, 0, 0, 0, 0.75f, 0));
            }
        }

        for (int i = 0; i < SEGMENTS; i++) {
            root.addOrReplaceChild("segment" + i,
                    CubeListBuilder.create().texOffs(0, 56)
                            .addBox(-16, -16, -8, 32, 32, 16, new CubeDeformation(2f - i * 0.36f)),
                    PartPose.offset(0, 8 - (2f - i * 0.36f), -4 + i * 14));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    /** Die Glieder folgen wie Waggons dem Weg des Kopfes und tauchen dabei durch den Sand. */
    @Override
    public void setupAnim(Sandworm entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float headYaw, float headPitch) {
        float partial = ageInTicks - entity.tickCount;
        float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        double cos = Mth.cos(yaw * Mth.DEG_TO_RAD), sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
        double unit = 1.5 * entity.getWormSize() / 16.0; // Bloecke je Modellpixel
        Vec3 head = entity.getPosition(partial);
        float lastX = 0, lastZ = -20;
        for (int i = 0; i < SEGMENTS; i++) {
            ModelPart part = root.getChild("segment" + i);
            double back = (-4 + i * 14) * unit;
            float x = 0, z = -4 + i * 14, y = 8 - (2f - i * 0.36f);
            if (back > 0) {
                Vec3 offset = entity.pointBehind(head, yaw, back).subtract(head);
                x = (float) ((offset.x * cos + offset.z * sin) / unit);
                z = (float) ((offset.x * sin - offset.z * cos) / unit);
                y -= (float) (offset.y / unit);
            }
            part.x = x;
            part.z = z;
            part.y = y + Math.max(0f, Mth.sin(i * 0.55f - ageInTicks * 0.12f)) * 11f * Math.min(1f, i / 3f);
            float dx = lastX - x, dz = lastZ - z;
            part.yRot = dx * dx + dz * dz > 0.01f ? (float) Mth.atan2(-dx, -dz) : 0f;
            lastX = x;
            lastZ = z;
        }
    }
}
