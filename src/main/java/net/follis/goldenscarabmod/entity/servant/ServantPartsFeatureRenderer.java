package net.follis.goldenscarabmod.entity.servant;

import net.follis.goldenscarabmod.entity.client.GoldenServantModel;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.*;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Optional;

public class ServantPartsFeatureRenderer
        extends FeatureRenderer<GoldenServantEntity, GoldenServantModel<GoldenServantEntity>> {

    private static final GoldenServantModel.Anchor[] ANCHORS = GoldenServantModel.Anchor.values();
    private static final int WHITE = 0xFFFFFFFF;

    /** Same body geometry as the main model, sampling the features half of body.png. */
    private final GoldenServantModel<GoldenServantEntity> bodyFeatures;

    public ServantPartsFeatureRenderer(
            FeatureRendererContext<GoldenServantEntity, GoldenServantModel<GoldenServantEntity>> context,
            GoldenServantModel<GoldenServantEntity> bodyFeatures) {
        super(context);
        this.bodyFeatures = bodyFeatures;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, GoldenServantEntity entity,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                       float headYaw, float headPitch) {
        if (entity.isInvisible()) return;
        GoldenServantModel<GoldenServantEntity> model = getContextModel();
        int overlay = LivingEntityRenderer.getOverlay(entity, 0.0F);
        int materialTint = 0xFF000000 | entity.getMaterialTint();

        // 1) Body features: same pose, untinted. Identical geometry, so no z-fighting.
        bodyFeatures.setAngles(entity, limbAngle, limbDistance, animationProgress, headYaw, headPitch);
        bodyFeatures.render(matrices, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(GoldenServantModel.TEXTURE)),
                light, overlay, WHITE);

        // 2) Parts. Each anchor's real transform now (rest tilt + animation), and where it sits with
        //    every rotation removed. Shapes are modeled at that rotation-free position, so a shape
        //    is moved there-to-now, which carries the anchor's rest tilt along.
        Matrix4f[] anim = new Matrix4f[ANCHORS.length];
        Matrix4f[] flat = new Matrix4f[ANCHORS.length];
        for (int i = 0; i < ANCHORS.length; i++) anim[i] = chainMatrix(model.chain(ANCHORS[i]));
        model.getPart().traverse().forEach(p -> {   // safe: the body is already drawn
            p.resetTransform();
            p.pitch = 0;
            p.yaw = 0;
            p.roll = 0;
        });
        for (int i = 0; i < ANCHORS.length; i++) flat[i] = chainMatrix(model.chain(ANCHORS[i]));

        draw(entity, ServantSlot.HEAD, anim, flat, GoldenServantModel.Anchor.HEAD, false, matrices, vcp, light, overlay, materialTint, limbAngle, limbDistance, animationProgress);
        draw(entity, ServantSlot.ARMS, anim, flat, GoldenServantModel.Anchor.RIGHT_HAND, false, matrices, vcp, light, overlay, materialTint, limbAngle, limbDistance, animationProgress);
        draw(entity, ServantSlot.ARMS, anim, flat, GoldenServantModel.Anchor.LEFT_HAND, true, matrices, vcp, light, overlay, materialTint, limbAngle, limbDistance, animationProgress);
        draw(entity, ServantSlot.LEGS, anim, flat, GoldenServantModel.Anchor.LEGS, false, matrices, vcp, light, overlay, materialTint, limbAngle, limbDistance, animationProgress);
        draw(entity, ServantSlot.LEGS, anim, flat, GoldenServantModel.Anchor.LEGS, true, matrices, vcp, light, overlay, materialTint, limbAngle, limbDistance, animationProgress);
        draw(entity, ServantSlot.ADDON, anim, flat, GoldenServantModel.Anchor.ADDON, false, matrices, vcp, light, overlay, materialTint, limbAngle, limbDistance, animationProgress);
    }

    private void draw(GoldenServantEntity entity, ServantSlot slot, Matrix4f[] anim, Matrix4f[] flat,
                      GoldenServantModel.Anchor anchor, boolean mirror, MatrixStack matrices,
                      VertexConsumerProvider vcp, int light, int overlay, int materialTint,
                      float limbAngle, float limbDistance, float age) {
        Optional<ServantPart> part = entity.getPart(slot);
        if (part.isEmpty() || part.get().shape().isEmpty()) return;
        ServantShape shape = ServantShapes.get(part.get().shape().get());
        if (shape == null || shape.slot() != slot) return;
        if (mirror && !shape.mirrored()) return;   // the mirror pass only draws mirrored shapes

        // The mirrored copy walks in opposite phase, so both sides don't swing together.
        float la = mirror ? limbAngle + MathHelper.PI : limbAngle;
        pose(shape.root(), shape.animator(), la, limbDistance, age);
        pose(shape.featuresRoot(), shape.animator(), la, limbDistance, age);

        // Shape (modeled at the rotation-free anchor position) -> anchor-local -> real, animated anchor.
        int i = anchor.ordinal();
        Matrix4f m = new Matrix4f(anim[i]).translate(-flat[i].m30(), -flat[i].m31(), -flat[i].m32());

        matrices.push();
        MatrixStack.Entry entry = matrices.peek();
        entry.getPositionMatrix().mul(m);
        entry.getNormalMatrix().mul(new Matrix3f(m));
        if (mirror) matrices.scale(-1.0F, 1.0F, 1.0F);

        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(shape.texture()));
        shape.root().render(matrices, vc, light, overlay, materialTint);     // base half: tinted by material
        shape.featuresRoot().render(matrices, vc, light, overlay, WHITE);    // features half: untinted
        matrices.pop();
    }

    private static void pose(ModelPart root, ServantAnimator animator, float la, float ld, float age) {
        root.traverse().forEach(ModelPart::resetTransform);
        animator.animate(root, la, ld, age);
    }

    private static Matrix4f chainMatrix(List<ModelPart> chain) {
        MatrixStack stack = new MatrixStack();
        for (ModelPart p : chain) p.rotate(stack);
        return new Matrix4f(stack.peek().getPositionMatrix());
    }
}