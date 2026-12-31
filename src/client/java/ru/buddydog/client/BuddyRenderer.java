package ru.buddydog.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import ru.buddydog.BuddyEntity;
import ru.buddydog.BuddyMod;
import ru.buddydog.Mood;

public class BuddyRenderer extends MobRenderer<BuddyEntity, BuddyModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(BuddyMod.ID, "textures/entity/buddy.png");

    public BuddyRenderer(EntityRendererProvider.Context context) {
        super(context, new BuddyModel(context.bakeLayer(BuddyModel.LAYER)), 0.35F);
    }

    @Override
    public ResourceLocation getTextureLocation(BuddyEntity buddy) { return TEXTURE; }

    /** Дрожит от страха всем телом. */
    @Override
    protected boolean isShaking(BuddyEntity buddy) {
        return buddy.getMood() == Mood.SCARED || super.isShaking(buddy);
    }

    @Override
    public void render(BuddyEntity buddy, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light) {
        super.render(buddy, yaw, partialTick, pose, buffer, light);
        Component speech = buddy.getSpeech();
        if (!speech.getString().isEmpty()) {
            pose.pushPose();
            pose.translate(0, 0.3, 0);
            renderNameTag(buddy, speech, pose, buffer, light);
            pose.popPose();
        }
    }
}
