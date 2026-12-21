package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantColors;
import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public class GoldenServantModel<T extends GoldenServantEntity> extends SinglePartEntityModel<T> {
    public static final EntityModelLayer GOLDEN_SERVANT =
            new EntityModelLayer(Identifier.of(GoldenScarabMod.MOD_ID, "golden_servant"), "main");
    public static final EntityModelLayer GOLDEN_SERVANT_FEATURES =
            new EntityModelLayer(Identifier.of(GoldenScarabMod.MOD_ID, "golden_servant"), "features");
    /** 64x32: base sheet on the left (0..31), features sheet on the right (32..63). */
    public static final Identifier TEXTURE =
            Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/golden_servant/golden_servant.png");
    private static final int SHEET_WIDTH = 32;

    public enum Anchor { HEAD, RIGHT_HAND, LEFT_HAND, LEGS, ADDON }

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head_parts;
    private final ModelPart torso;
    private final ModelPart left_arm;
    private final ModelPart left_arm_joint;
    private final ModelPart left_arm_shoulder;
    private final ModelPart left_arm_tip_parts;
    private final ModelPart right_arm;
    private final ModelPart right_arm_joint;
    private final ModelPart right_arm_shoulder;
    private final ModelPart right_arm_tip_parts;
    private final ModelPart legs_parts;
    private int tint = 0xFFFFFFFF;

    public GoldenServantModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head_parts = body.getChild("head_parts");
        this.torso = body.getChild("torso");
        this.left_arm = body.getChild("left_arm");
        this.left_arm_joint = left_arm.getChild("left_arm_joint");
        this.left_arm_shoulder = left_arm_joint.getChild("left_arm_shoulder");
        this.left_arm_tip_parts = left_arm_shoulder.getChild("left_arm_tip_parts");
        this.right_arm = body.getChild("right_arm");
        this.right_arm_joint = right_arm.getChild("right_arm_joint");
        this.right_arm_shoulder = right_arm_joint.getChild("right_arm_shoulder");
        this.right_arm_tip_parts = right_arm_shoulder.getChild("right_arm_tip_parts");
        this.legs_parts = body.getChild("legs_parts");
    }

    public static TexturedModelData getTexturedModelData() { return build(0); }
    public static TexturedModelData getFeaturesModelData() { return build(SHEET_WIDTH); }

    private static TexturedModelData build(int u) {
        ModelData modelData = new ModelData();
        ModelPartData modelPartData = modelData.getRoot();
        ModelPartData body = modelPartData.addChild("body", ModelPartBuilder.create(), ModelTransform.pivot(0.0F, 24.0F, 0.0F));

        body.addChild("head_parts", ModelPartBuilder.create(), ModelTransform.pivot(0.0F, -14.05F, 0.0F));

        ModelPartData torso = body.addChild("torso", ModelPartBuilder.create()
                        .uv(u, 0).cuboid(-3.0F, -4.8379F, -2.0F, 6.0F, 4.0F, 4.0F, new Dilation(0.0F))
                        .uv(u, 8).cuboid(-2.5F, -0.8379F, -1.5F, 5.0F, 3.0F, 3.0F, new Dilation(0.0F)),
                ModelTransform.pivot(0.0F, -9.2121F, 0.0F));

        ModelPartData lower_joint = torso.addChild("lower_joint", ModelPartBuilder.create()
                        .uv(u + 16, 8).cuboid(-2.5F, -0.2137F, -0.5F, 5.0F, 1.0F, 1.0F, new Dilation(0.002F)),
                ModelTransform.pivot(0.0F, 2.1758F, 0.0F));
        lower_joint.addChild("cube_r1", ModelPartBuilder.create()
                        .uv(u + 16, 10).cuboid(-2.0F, -0.5F, -1.5F, 3.0F, 1.0F, 2.0F, new Dilation(0.001F)),
                ModelTransform.of(1.85F, -0.0137F, 0.5F, 0.0F, 0.0F, 0.2618F));
        lower_joint.addChild("cube_r2", ModelPartBuilder.create()
                        .uv(u + 16, 13).cuboid(-1.0F, -0.5F, -1.5F, 3.0F, 1.0F, 2.0F, new Dilation(0.001F)),
                ModelTransform.of(-1.85F, -0.0137F, 0.5F, 0.0F, 0.0F, -0.2618F));

        ModelPartData left_arm = body.addChild("left_arm", ModelPartBuilder.create(), ModelTransform.pivot(3.0F, -12.3F, 0.0F));
        ModelPartData left_arm_joint = left_arm.addChild("left_arm_joint", ModelPartBuilder.create()
                        .uv(u + 16, 16).cuboid(-0.9F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new Dilation(0.0F)),
                ModelTransform.pivot(0.1F, 0.0F, 0.0F));
        left_arm_joint.addChild("cube_r3", ModelPartBuilder.create()
                        .uv(u + 20, 0).cuboid(-0.5F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new Dilation(-0.001F)),
                ModelTransform.of(-0.4F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
        ModelPartData left_arm_shoulder = left_arm_joint.addChild("left_arm_shoulder", ModelPartBuilder.create()
                        .uv(u, 14).cuboid(-0.099F, -1.0436F, -1.0F, 2.0F, 5.0F, 2.0F, new Dilation(0.0F)),
                ModelTransform.of(0.2F, 0.0F, 0.0F, 0.0F, 0.0F, -0.0436F));
        left_arm_shoulder.addChild("left_arm_tip_parts", ModelPartBuilder.create(), ModelTransform.pivot(0.95F, 3.95F, 0.0F));

        ModelPartData right_arm = body.addChild("right_arm", ModelPartBuilder.create(), ModelTransform.pivot(-3.0F, -12.3F, 0.0F));
        ModelPartData right_arm_joint = right_arm.addChild("right_arm_joint", ModelPartBuilder.create()
                        .uv(u + 20, 4).cuboid(-0.1F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new Dilation(0.0F)),
                ModelTransform.pivot(-0.1F, 0.0F, 0.0F));
        right_arm_joint.addChild("cube_r4", ModelPartBuilder.create()
                        .uv(u + 16, 20).cuboid(-0.5F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new Dilation(-0.001F)),
                ModelTransform.of(0.4F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
        ModelPartData right_arm_shoulder = right_arm_joint.addChild("right_arm_shoulder", ModelPartBuilder.create()
                        .uv(u + 8, 14).cuboid(-1.9009F, -1.0436F, -1.0F, 2.0F, 5.0F, 2.0F, new Dilation(0.0F)),
                ModelTransform.of(-0.2F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0436F));
        right_arm_shoulder.addChild("right_arm_tip_parts", ModelPartBuilder.create(), ModelTransform.pivot(-0.95F, 3.95F, 0.0F));

        body.addChild("legs_parts", ModelPartBuilder.create(), ModelTransform.pivot(0.0F, -6.75F, 0.0F));
        return TexturedModelData.of(modelData, 64, 32);
    }

    public void setTint(int argb) { this.tint = argb; }

    /** Parts from the model root down to the anchor, in order. */
    public List<ModelPart> chain(Anchor anchor) {
        return switch (anchor) {
            case HEAD -> List.of(body, head_parts);
            case RIGHT_HAND -> List.of(body, right_arm, right_arm_joint, right_arm_shoulder, right_arm_tip_parts);
            case LEFT_HAND -> List.of(body, left_arm, left_arm_joint, left_arm_shoulder, left_arm_tip_parts);
            case LEGS -> List.of(body, legs_parts);
            case ADDON -> List.of(body, torso);
        };
    }

    @Override
    public ModelPart getPart() { return root; }

    @Override
    public void setAngles(T entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
        this.getPart().traverse().forEach(ModelPart::resetTransform);
        head_parts.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
        head_parts.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
        float swing = MathHelper.cos(limbAngle * 0.6662F) * 1.4F * limbDistance;
        right_arm.pitch = swing * 0.6F;
        left_arm.pitch = -swing * 0.6F;

        // arm swing while doing an action (breaking, harvesting, hitting...): the right arm chops forward and down
        float swingProgress = entity.getActionSwingProgress(animationProgress - entity.age);   // animationProgress = age + tickDelta
        if (swingProgress > 0.0F) {
            float f = 1.0F - swingProgress;
            f = 1.0F - f * f * f;                                    // quick start, slow end
            right_arm.pitch -= MathHelper.sin(f * MathHelper.PI) * 1.5F;
            right_arm.roll  -= MathHelper.sin(swingProgress * MathHelper.PI) * 0.3F;
            body.yaw = MathHelper.sin(MathHelper.sqrt(swingProgress) * MathHelper.TAU) * 0.12F;
        }
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        super.render(matrices, vertices, light, overlay, ServantColors.multiply(color, tint));
    }
}