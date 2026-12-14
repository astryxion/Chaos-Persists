package com.astryxion.chaospersists.client.render;

import com.astryxion.chaospersists.client.model.LegacySkinModel;
import com.astryxion.chaospersists.entity.Thug;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class RenderThug extends HumanoidMobRenderer<Thug, LegacySkinModel<Thug>> {
    public RenderThug(EntityRendererProvider.Context context) {
        super(context, new LegacySkinModel<>(LegacySkinModel.createBodyLayer().bakeRoot()), 0.5f);
    }

    @Override
    protected void scale(Thug entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.9375f, 0.9375f, 0.9375f);
    }

    @Override
    public ResourceLocation getTextureLocation(Thug entity) {
        return entity.getTexture();
    }
}
