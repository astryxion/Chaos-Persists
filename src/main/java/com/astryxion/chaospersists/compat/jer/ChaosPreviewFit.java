package com.astryxion.chaospersists.compat.jer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;

/**
 * The 1.20.1 JER preview scale comes from the hitbox, so models such as the King fill the screen.
 * The model is walked here without drawing it, so the recipe pose and the rest of the page stay visible.
 */
final class ChaosPreviewFit {
    /** Same preview box the 1.21.1 JER renderer fits into. */
    private static final float FIT_WIDTH = 49.0f;
    private static final float FIT_HEIGHT = 65.0f;
    private static final float MAX_SCALE = 50.0f;
    private static final Map<Class<?>, Float> SCALES = new HashMap<>();

    private ChaosPreviewFit() {}

    static float scaleFor(LivingEntity entity) {
        Float cached = SCALES.get(entity.getClass());
        if (cached != null) {
            return cached;
        }
        float scale = measure(entity);
        SCALES.put(entity.getClass(), scale);
        return scale;
    }

    private static float measure(LivingEntity entity) {
        try {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            EntityRenderer<? super LivingEntity> renderer = dispatcher.getRenderer(entity);
            if (!(renderer instanceof LivingEntityRenderer<?, ?> livingRenderer)) {
                return fallback(entity);
            }
            EntityModel<?> model = livingRenderer.getModel();
            model.young = entity.isBaby();
            BoundsBuffer bounds = new BoundsBuffer();
            model.renderToBuffer(new PoseStack(), bounds, 15728880, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
            float renderScale = rendererScale(renderer);
            float width = (bounds.maxX - bounds.minX) * renderScale;
            float height = (bounds.maxY - bounds.minY) * renderScale;
            if (!Float.isFinite(width) || !Float.isFinite(height) || width < 0.05f || height < 0.05f) {
                return fallback(entity);
            }
            return Math.min(MAX_SCALE, Math.min(FIT_WIDTH / width, FIT_HEIGHT / height));
        } catch (Throwable failure) {
            return fallback(entity);
        }
    }

    /** Our mob renderers store the extra model scale in a {@code scale} field. */
    private static float rendererScale(EntityRenderer<?> renderer) {
        Class<?> type = renderer.getClass();
        while (type != null && type.getName().startsWith("com.astryxion.chaospersists.")) {
            try {
                Field field = type.getDeclaredField("scale");
                if (field.getType() == float.class) {
                    field.setAccessible(true);
                    float value = field.getFloat(renderer);
                    if (Float.isFinite(value) && value > 0.01f) {
                        return value;
                    }
                }
            } catch (NoSuchFieldException ignored) {
                // A parent renderer in this package may own the field.
            } catch (IllegalAccessException ignored) {
                return 1.0f;
            }
            type = type.getSuperclass();
        }
        return 1.0f;
    }

    private static float fallback(LivingEntity entity) {
        float span = Math.max(entity.getBbWidth(), entity.getBbHeight());
        return Math.min(MAX_SCALE, 28.0f / Math.max(span, 0.5f));
    }

    /** Records model vertices so the preview scale can use the real model instead of the hitbox. */
    private static final class BoundsBuffer implements MultiBufferSource, VertexConsumer {
        private float minX = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY;
        private float minY = Float.POSITIVE_INFINITY;
        private float maxY = Float.NEGATIVE_INFINITY;

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return this;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            include((float) x, (float) y);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {}

        @Override
        public void unsetDefaultColor() {}

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {}

        private void include(float x, float y) {
            if (!Float.isFinite(x) || !Float.isFinite(y)) {
                return;
            }
            this.minX = Math.min(this.minX, x);
            this.maxX = Math.max(this.maxX, x);
            this.minY = Math.min(this.minY, y);
            this.maxY = Math.max(this.maxY, y);
        }
    }
}
