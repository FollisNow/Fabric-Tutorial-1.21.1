package net.follis.goldenscarabmod.entity.client;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.custom.AntEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class AntModel<T extends AntEntity> extends SinglePartEntityModel<T> {
    public static final EntityModelLayer ANT = new EntityModelLayer(Identifier.of(GoldenScarabMod.MOD_ID, "ant"), "main");

    private final ModelPart[] allParts;
    private final Map<String, ModelPart> partsByName = new HashMap<>();
    /** Beyond this: no wings, antennae or mandibles and no keyframe animation. */
    private static final double LOD1_SQ = 16.0 * 16.0;
    /** Beyond this: body only (no legs either). */
    private static final double LOD2_SQ = 28.0 * 28.0;

    /** 0 = full detail, 1 = reduced, 2 = body only. */
    public static int lod(Entity entity) {
        if (entity.getWorld().getEntityById(entity.getId()) != entity) {
            return 0; // not a real world entity: GUI / item display
        }

        double d = MinecraftClient.getInstance().gameRenderer.getCamera().getPos()
                .squaredDistanceTo(entity.getPos());
        return d > LOD2_SQ ? 2 : d > LOD1_SQ ? 1 : 0;
    }


    private final ModelPart ant;
    private final ModelPart front_section;
    private final ModelPart mandibles;
    private final ModelPart right_mandible;
    private final ModelPart left_mandible;
    private final ModelPart left_antenna;
    private final ModelPart right_antenna;
    private final ModelPart back_section;
    private final ModelPart right_features;
    private final ModelPart right_up;
    private final ModelPart right_mid;
    private final ModelPart right_down;
    private final ModelPart right_up_features;
    private final ModelPart right_up_up;
    private final ModelPart right_up_mid;
    private final ModelPart right_up_down;
    private final ModelPart left_features;
    private final ModelPart left_mid;
    private final ModelPart left_up;
    private final ModelPart left_down;
    private final ModelPart left_up_features;
    private final ModelPart left_up_down;
    private final ModelPart left_up_up;
    private final ModelPart left_up_mid;
    private final ModelPart left_legs;
    private final ModelPart left_leg_front;
    private final ModelPart left_leg_mid;
    private final ModelPart left_leg_back;
    private final ModelPart right_legs;
    private final ModelPart right_leg_back;
    private final ModelPart right_leg_front;
    private final ModelPart right_leg_mid;
    public AntModel(ModelPart root) {
        this.ant = root.getChild("ant");
        this.front_section = this.ant.getChild("front_section");
        this.mandibles = this.front_section.getChild("mandibles");
        this.right_mandible = this.mandibles.getChild("right_mandible");
        this.left_mandible = this.mandibles.getChild("left_mandible");
        this.left_antenna = this.front_section.getChild("left_antenna");
        this.right_antenna = this.front_section.getChild("right_antenna");
        this.back_section = this.ant.getChild("back_section");
        this.right_features = this.back_section.getChild("right_features");
        this.right_up = this.right_features.getChild("right_up");
        this.right_mid = this.right_features.getChild("right_mid");
        this.right_down = this.right_features.getChild("right_down");
        this.right_up_features = this.back_section.getChild("right_up_features");
        this.right_up_up = this.right_up_features.getChild("right_up_up");
        this.right_up_mid = this.right_up_features.getChild("right_up_mid");
        this.right_up_down = this.right_up_features.getChild("right_up_down");
        this.left_features = this.back_section.getChild("left_features");
        this.left_mid = this.left_features.getChild("left_mid");
        this.left_up = this.left_features.getChild("left_up");
        this.left_down = this.left_features.getChild("left_down");
        this.left_up_features = this.back_section.getChild("left_up_features");
        this.left_up_down = this.left_up_features.getChild("left_up_down");
        this.left_up_up = this.left_up_features.getChild("left_up_up");
        this.left_up_mid = this.left_up_features.getChild("left_up_mid");
        this.left_legs = this.ant.getChild("left_legs");
        this.left_leg_front = this.left_legs.getChild("left_leg_front");
        this.left_leg_mid = this.left_legs.getChild("left_leg_mid");
        this.left_leg_back = this.left_legs.getChild("left_leg_back");
        this.right_legs = this.ant.getChild("right_legs");
        this.right_leg_back = this.right_legs.getChild("right_leg_back");
        this.right_leg_front = this.right_legs.getChild("right_leg_front");
        this.right_leg_mid = this.right_legs.getChild("right_leg_mid");
        // Cached once. The vanilla lookups rebuild streams over the whole part tree on every call (for every bone of
        // every animation of every ant, every frame): that was ~25% of the render thread in the profile.
        this.allParts = root.traverse().toArray(ModelPart[]::new);
        String[] names = {"ant", "front_section", "mandibles", "right_mandible", "left_mandible", "left_antenna",
                "right_antenna", "back_section", "right_features", "right_up", "right_mid", "right_down",
                "right_up_features", "right_up_up", "right_up_mid", "right_up_down", "left_features", "left_mid",
                "left_up", "left_down", "left_up_features", "left_up_down", "left_up_up", "left_up_mid", "left_legs",
                "left_leg_front", "left_leg_mid", "left_leg_back", "right_legs", "right_leg_back", "right_leg_front",
                "right_leg_mid"};
        for (String name : names) {
            for (ModelPart part : this.allParts) {
                if (part.hasChild(name)) {
                    this.partsByName.put(name, part.getChild(name));
                    break;
                }
            }
        }
    }
    public static TexturedModelData getTexturedModelData() {
        ModelData modelData = new ModelData();
        ModelPartData modelPartData = modelData.getRoot();
        ModelPartData ant = modelPartData.addChild("ant", ModelPartBuilder.create().uv(0, 22).cuboid(-2.0F, -1.5F, -3.0F, 4.0F, 3.0F, 6.0F, new Dilation(0.0F)), ModelTransform.pivot(0.0F, 21.0F, 0.0F));

        ModelPartData front_section = ant.addChild("front_section", ModelPartBuilder.create().uv(0, 13).cuboid(-3.0F, -1.5F, -5.0F, 6.0F, 3.0F, 5.0F, new Dilation(0.0F)), ModelTransform.pivot(0.0F, 0.75F, -3.0F));

        ModelPartData mandibles = front_section.addChild("mandibles", ModelPartBuilder.create(), ModelTransform.pivot(2.0F, 1.5F, -4.0F));

        ModelPartData right_mandible = mandibles.addChild("right_mandible", ModelPartBuilder.create().uv(23, 13).cuboid(-0.5F, -0.5F, -3.0F, 1.0F, 1.0F, 3.0F, new Dilation(0.0F))
                .uv(9, 36).cuboid(0.5F, 0.0F, -3.0F, 1.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(14, 36).cuboid(0.5F, 0.0F, -1.25F, 1.0F, 0.0F, 1.0F, new Dilation(0.0F)), ModelTransform.pivot(-4.0F, -1.0F, -1.0F));

        ModelPartData left_mandible = mandibles.addChild("left_mandible", ModelPartBuilder.create().uv(0, 32).cuboid(-0.5F, -0.5F, -3.0F, 1.0F, 1.0F, 3.0F, new Dilation(0.0F))
                .uv(0, 37).cuboid(-1.5F, 0.0F, -3.0F, 1.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(5, 38).cuboid(-1.5F, 0.0F, -1.25F, 1.0F, 0.0F, 1.0F, new Dilation(0.0F)), ModelTransform.pivot(0.0F, -1.0F, -1.0F));

        ModelPartData left_antenna = front_section.addChild("left_antenna", ModelPartBuilder.create().uv(21, 22).cuboid(0.0F, -4.0F, -6.5F, 0.0F, 4.0F, 8.0F, new Dilation(0.001F)), ModelTransform.of(2.25F, -1.5F, -1.5F, 0.0F, -0.0873F, 0.0F));

        ModelPartData right_antenna = front_section.addChild("right_antenna", ModelPartBuilder.create().uv(27, 0).cuboid(0.0F, -4.0F, -6.5F, 0.0F, 4.0F, 8.0F, new Dilation(0.001F)), ModelTransform.of(-2.25F, -1.5F, -1.5F, 0.0F, 0.0873F, 0.0F));

        ModelPartData back_section = ant.addChild("back_section", ModelPartBuilder.create().uv(0, 0).cuboid(-2.5F, -2.125F, 0.5F, 5.0F, 4.0F, 8.0F, new Dilation(0.0F))
                .uv(23, 18).cuboid(-1.5F, -0.875F, -0.5F, 3.0F, 2.0F, 1.0F, new Dilation(0.0F)), ModelTransform.pivot(0.0F, 0.125F, 3.5F));

        ModelPartData right_features = back_section.addChild("right_features", ModelPartBuilder.create(), ModelTransform.pivot(-2.5F, 0.125F, 4.5F));

        ModelPartData right_up = right_features.addChild("right_up", ModelPartBuilder.create().uv(-9, 55).cuboid(-3.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)), ModelTransform.of(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, -0.3054F));

        ModelPartData right_mid = right_features.addChild("right_mid", ModelPartBuilder.create().uv(-2, 55).cuboid(-3.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)), ModelTransform.of(0.0F, 0.0F, -0.5F, 0.0F, 0.0F, -0.48F));

        ModelPartData right_down = right_features.addChild("right_down", ModelPartBuilder.create().uv(5, 55).cuboid(-3.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)), ModelTransform.of(0.0F, 1.25F, 0.0F, 0.0F, 0.0F, -1.2217F));

        ModelPartData right_up_features = back_section.addChild("right_up_features", ModelPartBuilder.create(), ModelTransform.of(-1.25F, -2.175F, 4.5F, 0.0F, 0.0F, 1.5708F));

        ModelPartData right_up_up = right_up_features.addChild("right_up_up", ModelPartBuilder.create().uv(12, 43).cuboid(-3.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)), ModelTransform.of(0.0F, -1.0F, -0.5F, 0.0F, 0.0F, -0.3054F));

        ModelPartData right_up_mid = right_up_features.addChild("right_up_mid", ModelPartBuilder.create().uv(19, 43).cuboid(-3.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)), ModelTransform.of(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.48F));

        ModelPartData right_up_down = right_up_features.addChild("right_up_down", ModelPartBuilder.create().uv(26, 43).cuboid(-3.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)), ModelTransform.of(0.0F, 1.25F, -0.3F, 0.0F, 0.0F, -1.2217F));

        ModelPartData left_features = back_section.addChild("left_features", ModelPartBuilder.create(), ModelTransform.pivot(2.5F, 0.125F, 4.5F));

        ModelPartData left_mid = left_features.addChild("left_mid", ModelPartBuilder.create().uv(-2, 43).mirrored().cuboid(0.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)).mirrored(false), ModelTransform.of(0.0F, 0.0F, -0.5F, 0.0F, 0.0F, 0.48F));

        ModelPartData left_up = left_features.addChild("left_up", ModelPartBuilder.create().uv(-9, 43).mirrored().cuboid(0.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)).mirrored(false), ModelTransform.of(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.3054F));

        ModelPartData left_down = left_features.addChild("left_down", ModelPartBuilder.create().uv(5, 43).mirrored().cuboid(0.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)).mirrored(false), ModelTransform.of(0.0F, 1.25F, 0.0F, 0.0F, 0.0F, 1.2217F));

        ModelPartData left_up_features = back_section.addChild("left_up_features", ModelPartBuilder.create(), ModelTransform.of(1.25F, -2.175F, 4.5F, 0.0F, 0.0F, -1.5708F));

        ModelPartData left_up_down = left_up_features.addChild("left_up_down", ModelPartBuilder.create().uv(26, 55).mirrored().cuboid(0.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)).mirrored(false), ModelTransform.of(0.0F, 1.25F, -0.3F, 0.0F, 0.0F, 1.2217F));

        ModelPartData left_up_up = left_up_features.addChild("left_up_up", ModelPartBuilder.create().uv(12, 55).mirrored().cuboid(0.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)).mirrored(false), ModelTransform.of(0.0F, -1.0F, -0.5F, 0.0F, 0.0F, 0.3054F));

        ModelPartData left_up_mid = left_up_features.addChild("left_up_mid", ModelPartBuilder.create().uv(19, 55).mirrored().cuboid(0.0F, 0.0F, -3.5F, 3.0F, 0.0F, 9.0F, new Dilation(0.001F)).mirrored(false), ModelTransform.of(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.48F));

        ModelPartData left_legs = ant.addChild("left_legs", ModelPartBuilder.create(), ModelTransform.of(-0.25F, 0.0F, 0.0F, 0.0F, 0.0F, -0.3054F));

        ModelPartData left_leg_front = left_legs.addChild("left_leg_front", ModelPartBuilder.create().uv(9, 32).cuboid(-1.0F, 0.0F, -0.5F, 4.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(20, 35).cuboid(3.0F, 0.0F, -0.5F, 0.0F, 6.0F, 1.0F, new Dilation(0.0F)), ModelTransform.of(2.0F, 1.0F, -1.75F, -0.3873F, 0.0665F, -0.3621F));

        ModelPartData left_leg_mid = left_legs.addChild("left_leg_mid", ModelPartBuilder.create().uv(32, 13).cuboid(-1.0F, 0.0F, -0.5F, 4.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(23, 35).cuboid(3.0F, 0.0F, -0.5F, 0.0F, 6.0F, 1.0F, new Dilation(0.0F)), ModelTransform.of(2.0F, 1.0F, 0.25F, 0.1745F, 0.0F, -0.3927F));

        ModelPartData left_leg_back = left_legs.addChild("left_leg_back", ModelPartBuilder.create().uv(32, 15).cuboid(-1.0F, 0.0F, -0.5F, 4.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(26, 35).cuboid(3.0F, 0.0F, -0.5F, 0.0F, 6.0F, 1.0F, new Dilation(0.0F)), ModelTransform.of(2.0F, 1.0F, 2.25F, 0.3405F, -0.5704F, -0.5807F));

        ModelPartData right_legs = ant.addChild("right_legs", ModelPartBuilder.create(), ModelTransform.of(0.25F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3054F));

        ModelPartData right_leg_back = right_legs.addChild("right_leg_back", ModelPartBuilder.create().uv(32, 17).cuboid(-3.0F, 0.0F, -0.5F, 4.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(35, 35).cuboid(-3.0F, 0.0F, -0.5F, 0.0F, 6.0F, 1.0F, new Dilation(0.0F)), ModelTransform.of(-2.0F, 1.0F, 2.25F, 0.3405F, 0.5704F, 0.5807F));

        ModelPartData right_leg_front = right_legs.addChild("right_leg_front", ModelPartBuilder.create().uv(32, 19).cuboid(-3.0F, 0.0F, -0.5F, 4.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(29, 35).cuboid(-3.0F, 0.0F, -0.5F, 0.0F, 6.0F, 1.0F, new Dilation(0.0F)), ModelTransform.of(-2.0F, 1.0F, -1.75F, -0.3873F, -0.0665F, 0.3621F));

        ModelPartData right_leg_mid = right_legs.addChild("right_leg_mid", ModelPartBuilder.create().uv(9, 34).cuboid(-3.0F, 0.0F, -0.5F, 4.0F, 0.0F, 1.0F, new Dilation(0.0F))
                .uv(32, 35).cuboid(-3.0F, 0.0F, -0.5F, 0.0F, 6.0F, 1.0F, new Dilation(0.0F)), ModelTransform.of(-2.0F, 1.0F, 0.25F, 0.1745F, 0.0F, 0.3927F));
        return TexturedModelData.of(modelData, 64, 64);
    }
    @Override
    public void setAngles(AntEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        for (ModelPart part : this.allParts) {
            part.resetTransform();
        }

        int lod = lod(entity);
        boolean detail = lod == 0;
        this.right_features.visible = detail; // the 12 wing planes
        this.right_up_features.visible = detail;
        this.left_features.visible = detail;
        this.left_up_features.visible = detail;
        this.mandibles.visible = detail;
        this.left_antenna.visible = detail;
        this.right_antenna.visible = detail;
        this.left_legs.visible = lod < 2;
        this.right_legs.visible = lod < 2;
        if (lod == 2) {
            return;
        }

        // ageInTicks = age + tickDelta, so we can recover tickDelta here
        float tickDelta = ageInTicks - entity.age;
        if (entity.isOnSurface()) {
            limbSwing = entity.getWallLimbPos(tickDelta);
            limbSwingAmount = entity.getWallLimbSpeed(tickDelta);
        }

        if (detail) {
            this.updateAnimation(entity.idleAnimationState, AntAnimations.IDLE_ANIMATION, ageInTicks, 1f);
            this.updateAnimation(entity.attackAnimationState, AntAnimations.ATTACK_ANIMATION, ageInTicks, 1f);
        }
        AntWalkAnimation.apply(this.left_leg_front, this.left_leg_mid, this.left_leg_back,
                this.right_leg_front, this.right_leg_mid, this.right_leg_back, limbSwing, limbSwingAmount);
    }
    @Override
    public void render(MatrixStack matrices, VertexConsumer vertexConsumer, int light, int overlay, int color) {
        ant.render(matrices, vertexConsumer, light, overlay, color);
    }

    @Override
    public ModelPart getPart() {
        return ant;
    }
    @Override
    public Optional<ModelPart> getChild(String name) {
        return name.equals("root") ? Optional.of(this.getPart()) : Optional.ofNullable(this.partsByName.get(name));
    }
}
