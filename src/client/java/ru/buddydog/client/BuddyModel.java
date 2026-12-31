package ru.buddydog.client;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import ru.buddydog.BuddyEntity;
import ru.buddydog.BuddyMod;
import ru.buddydog.Mood;

/** Пёс на двух лапах с настоящими глазами: зрачки, веки, улыбка, моргание. */
public class BuddyModel extends HierarchicalModel<BuddyEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(BuddyMod.ID, "buddy"), "main");

    private final ModelPart root, head, tongue, rightEar, leftEar, rightArm, leftArm, rightLeg, leftLeg, tail;
    private final Eye right, left;

    private record Eye(ModelPart white, ModelPart pupil, ModelPart lid, ModelPart top,
                       ModelPart l, ModelPart r, ModelPart closed) {
        static Eye of(ModelPart head, String s) {
            return new Eye(head.getChild(s + "_white"), head.getChild(s + "_pupil"), head.getChild(s + "_lid"),
                    head.getChild(s + "_happy_top"), head.getChild(s + "_happy_l"),
                    head.getChild(s + "_happy_r"), head.getChild(s + "_closed"));
        }
    }

    public BuddyModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        tongue = head.getChild("tongue");
        rightEar = head.getChild("right_ear");
        leftEar = head.getChild("left_ear");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        tail = root.getChild("tail");
        right = Eye.of(head, "right");
        left = Eye.of(head, "left");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -9.0F, -4.0F, 10.0F, 9.0F, 8.0F), PartPose.offset(0.0F, 9.0F, 0.0F));
        head.addOrReplaceChild("muzzle", CubeListBuilder.create().texOffs(37, 0).addBox(-2.0F, -3.0F, -6.0F, 4.0F, 3.0F, 2.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(50, 0).addBox(-1.0F, -3.0F, -7.0F, 2.0F, 1.0F, 1.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("tongue", CubeListBuilder.create().texOffs(57, 0).addBox(-1.0F, 0.0F, -5.0F, 2.0F, 1.0F, 1.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create().texOffs(64, 0).addBox(-2.0F, 0.0F, -2.0F, 2.0F, 6.0F, 3.0F), PartPose.offset(-5.0F, -8.0F, 0.0F));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create().texOffs(75, 0).addBox(0.0F, 0.0F, -2.0F, 2.0F, 6.0F, 3.0F), PartPose.offset(5.0F, -8.0F, 0.0F));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(86, 0).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 8.0F, 4.0F), PartPose.offset(0.0F, 9.0F, 0.0F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(111, 0).addBox(-1.5F, -1.0F, -1.5F, 3.0F, 8.0F, 3.0F), PartPose.offset(-5.5F, 10.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 18).addBox(-1.5F, -1.0F, -1.5F, 3.0F, 8.0F, 3.0F), PartPose.offset(5.5F, 10.0F, 0.0F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(13, 18).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F), PartPose.offset(-2.0F, 17.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(26, 18).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F), PartPose.offset(2.0F, 17.0F, 0.0F));
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(39, 18).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 6.0F), PartPose.offset(0.0F, 15.0F, 2.0F));
        head.addOrReplaceChild("right_white", CubeListBuilder.create().texOffs(56, 18).addBox(-2.0F, -2.0F, -0.2F, 4.0F, 4.0F, 1.0F), PartPose.offset(-2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("right_pupil", CubeListBuilder.create().texOffs(67, 18).addBox(-1.0F, -1.0F, -0.45F, 2.0F, 2.0F, 1.0F), PartPose.offset(-2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("right_lid", CubeListBuilder.create().texOffs(74, 18).addBox(-2.0F, -0.5F, -0.7F, 4.0F, 2.0F, 1.0F), PartPose.offset(-2.5F, -7.0F, -4.0F));
        head.addOrReplaceChild("right_happy_top", CubeListBuilder.create().texOffs(85, 18).addBox(-1.0F, -1.0F, -0.3F, 2.0F, 1.0F, 1.0F), PartPose.offset(-2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("right_happy_l", CubeListBuilder.create().texOffs(92, 18).addBox(-2.0F, 0.0F, -0.3F, 1.0F, 1.0F, 1.0F), PartPose.offset(-2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("right_happy_r", CubeListBuilder.create().texOffs(97, 18).addBox(1.0F, 0.0F, -0.3F, 1.0F, 1.0F, 1.0F), PartPose.offset(-2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("right_closed", CubeListBuilder.create().texOffs(102, 18).addBox(-2.0F, 0.0F, -0.3F, 4.0F, 1.0F, 1.0F), PartPose.offset(-2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("left_white", CubeListBuilder.create().texOffs(113, 18).addBox(-2.0F, -2.0F, -0.2F, 4.0F, 4.0F, 1.0F), PartPose.offset(2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("left_pupil", CubeListBuilder.create().texOffs(0, 30).addBox(-1.0F, -1.0F, -0.45F, 2.0F, 2.0F, 1.0F), PartPose.offset(2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("left_lid", CubeListBuilder.create().texOffs(7, 30).addBox(-2.0F, -0.5F, -0.7F, 4.0F, 2.0F, 1.0F), PartPose.offset(2.5F, -7.0F, -4.0F));
        head.addOrReplaceChild("left_happy_top", CubeListBuilder.create().texOffs(18, 30).addBox(-1.0F, -1.0F, -0.3F, 2.0F, 1.0F, 1.0F), PartPose.offset(2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("left_happy_l", CubeListBuilder.create().texOffs(25, 30).addBox(-2.0F, 0.0F, -0.3F, 1.0F, 1.0F, 1.0F), PartPose.offset(2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("left_happy_r", CubeListBuilder.create().texOffs(30, 30).addBox(1.0F, 0.0F, -0.3F, 1.0F, 1.0F, 1.0F), PartPose.offset(2.5F, -5.5F, -4.0F));
        head.addOrReplaceChild("left_closed", CubeListBuilder.create().texOffs(35, 30).addBox(-2.0F, 0.0F, -0.3F, 4.0F, 1.0F, 1.0F), PartPose.offset(2.5F, -5.5F, -4.0F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public ModelPart root() { return root; }

    @Override
    public void setupAnim(BuddyEntity buddy, float limbSwing, float limbAmount, float age,
                          float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        Mood mood = buddy.getMood();
        boolean scared = mood == Mood.SCARED;

        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;

        rightLeg.xRot = Mth.cos(limbSwing * 0.66F) * 1.2F * limbAmount;
        leftLeg.xRot = -rightLeg.xRot;
        rightArm.xRot = -rightLeg.xRot * 0.8F;
        leftArm.xRot = rightLeg.xRot * 0.8F;
        rightArm.zRot = 0.08F + Mth.sin(age * 0.07F) * 0.04F;
        leftArm.zRot = -rightArm.zRot;
        if (attackTime > 0) rightArm.xRot -= Mth.sin(attackTime * Mth.PI) * 1.8F;

        if (buddy.isInSittingPose()) {
            rightLeg.xRot = leftLeg.xRot = -1.5F;
            rightLeg.yRot = 0.2F;
            leftLeg.yRot = -0.2F;
            // опускаем всё тело на землю
            for (ModelPart part : new ModelPart[]{head, root.getChild("body"), rightArm, leftArm,
                    rightLeg, leftLeg, tail}) part.y += 5.5F;
        }

        // уши и хвост тоже выдают настроение
        float flap = Mth.sin(limbSwing * 0.66F) * 0.3F * limbAmount;
        rightEar.zRot = 0.12F + flap;
        leftEar.zRot = -0.12F - flap;
        if (scared) {
            rightEar.xRot = leftEar.xRot = 0.7F;
            tail.xRot = -0.9F; // поджат
            rightArm.xRot = leftArm.xRot = -1.1F + Mth.sin(age * 2.5F) * 0.12F;
        } else {
            tail.xRot = 0.6F;
            float speed = mood == Mood.HAPPY ? 0.9F : 0.25F;
            tail.yRot = Mth.sin(age * speed) * (mood == Mood.SAD ? 0.1F : 0.6F);
        }
        tongue.visible = mood == Mood.HAPPY;

        eyes(buddy, mood, age);
    }

    private void eyes(BuddyEntity buddy, Mood mood, float age) {
        float partial = age - buddy.tickCount;
        Vector3f dir = buddy.getLookDirection();
        // куда смотреть относительно поворота головы
        float yaw = (float) (Mth.atan2(-dir.x(), dir.z()) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(dir.y(), Math.sqrt(dir.x() * dir.x() + dir.z() * dir.z()))
                * Mth.RAD_TO_DEG);
        float x = -Mth.clamp(Mth.wrapDegrees(yaw - buddy.getViewYRot(partial)) / 35F, -1F, 1F);
        float y = Mth.clamp((pitch - buddy.getViewXRot(partial)) / 30F, -1F, 1F);

        boolean happy = mood == Mood.HAPPY;
        boolean blink = !happy && mood != Mood.SCARED && (buddy.tickCount + buddy.getId() * 7) % 80 < 3;

        for (Eye eye : new Eye[]{right, left}) {
            eye.white.visible = eye.pupil.visible = !happy && !blink;
            eye.top.visible = eye.l.visible = eye.r.visible = happy;
            eye.closed.visible = blink;
            eye.lid.visible = mood == Mood.SAD && !blink;

            float white = 1F, pupil = 1F, dx = x, dy = y;
            if (mood == Mood.SCARED) {
                white = 1.12F;
                pupil = 0.55F;
                dx += Mth.sin(age * 2.9F) * 0.35F;
                dy += Mth.cos(age * 3.7F) * 0.25F;
            } else if (mood == Mood.SURPRISED) {
                white = 1.12F;
                pupil = 1.35F;
            }
            eye.white.xScale = eye.white.yScale = white;
            eye.pupil.xScale = eye.pupil.yScale = pupil;
            eye.pupil.x += dx;
            eye.pupil.y += dy;
        }
        // грустные брови «домиком»
        right.lid.zRot = -0.25F;
        left.lid.zRot = 0.25F;
    }
}
