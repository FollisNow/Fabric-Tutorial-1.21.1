package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.GoldStatueEntity;
import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class GoldStatueModel<T extends GoldStatueEntity> extends SinglePartEntityModel<T> {
    public static final EntityModelLayer GOLD_STATUE =
            new EntityModelLayer(Identifier.of(GoldenScarabMod.MOD_ID, "gold_statue"), "main");

    public ModelPart getHead() { return this.head; }

    private final ModelPart gold_statue;
    private final ModelPart torso;
    private final ModelPart right_leg;
    private final ModelPart left_leg;
    private final ModelPart left_arm;
    private final ModelPart right_arm;
    private final ModelPart head;
    public GoldStatueModel(ModelPart root) {
        this.gold_statue = root.getChild("gold_statue");
        this.torso = this.gold_statue.getChild("torso");
        this.right_leg = this.gold_statue.getChild("right_leg");
        this.left_leg = this.gold_statue.getChild("left_leg");
        this.left_arm = this.gold_statue.getChild("left_arm");
        this.right_arm = this.gold_statue.getChild("right_arm");
        this.head = this.gold_statue.getChild("head");
    }
    public static TexturedModelData getTexturedModelData() {
        ModelData modelData = new ModelData();
        ModelPartData modelPartData = modelData.getRoot();
        ModelPartData gold_statue = modelPartData.addChild("gold_statue", ModelPartBuilder.create(), ModelTransform.pivot(0.0F, 12.0F, 1.0F));

        ModelPartData torso = gold_statue.addChild("torso", ModelPartBuilder.create().uv(29, 17).cuboid(-4.0F, -12.0F, -2.0F, 8.0F, 12.0F, 4.0F, new Dilation(0.0F)), ModelTransform.pivot(0.0F, 0.0F, 0.0F));

        ModelPartData right_leg = gold_statue.addChild("right_leg", ModelPartBuilder.create().uv(0, 36).cuboid(-3.0F, -12.0F, -1.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.0F)), ModelTransform.pivot(-1.0F, 12.0F, -1.0F));

        ModelPartData left_leg = gold_statue.addChild("left_leg", ModelPartBuilder.create().uv(37, 0).cuboid(-3.0F, -12.0F, -1.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.0F)), ModelTransform.pivot(3.0F, 12.0F, -1.0F));

        ModelPartData left_arm = gold_statue.addChild("left_arm", ModelPartBuilder.create().uv(17, 45).cuboid(-3.0F, -12.0F, -1.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.0F)), ModelTransform.pivot(7.0F, 0.0F, -1.0F));

        ModelPartData right_arm = gold_statue.addChild("right_arm", ModelPartBuilder.create().uv(34, 45).cuboid(-3.0F, -12.0F, -1.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.0F)), ModelTransform.pivot(-5.0F, 0.0F, -1.0F));

        ModelPartData head = gold_statue.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-9.0F, -19.0F, 0.0F, 18.0F, 16.0F, 0.0F, new Dilation(0.001F)), ModelTransform.pivot(0.0F, -9.0F, 0.0F));

        ModelPartData cube_r1 = head.addChild("cube_r1", ModelPartBuilder.create().uv(29, 34).cuboid(-4.0F, -3.0257F, -3.6084F, 8.0F, 6.0F, 4.0F, new Dilation(-0.001F)), ModelTransform.of(0.0F, -0.25F, 0.25F, -0.1309F, 0.0F, 0.0F));

        ModelPartData cube_r2 = head.addChild("cube_r2", ModelPartBuilder.create().uv(0, 17).cuboid(-4.0F, -12.0F, -4.0F, 8.0F, 12.0F, 6.0F, new Dilation(0.0F)), ModelTransform.of(0.0F, -3.0F, 1.0F, -0.0436F, 0.0F, 0.0F));
        return TexturedModelData.of(modelData, 64, 64);
    }

    @Override
    public void setAngles(GoldStatueEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.getPart().traverse().forEach(ModelPart::resetTransform);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertexConsumer, int light, int overlay, int color) {
        this.gold_statue.render(matrices, vertexConsumer, light, overlay, color);
    }

    @Override
    public ModelPart getPart() {
        return this.gold_statue;
    }
}