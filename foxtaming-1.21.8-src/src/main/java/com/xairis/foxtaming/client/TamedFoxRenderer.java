package com.xairis.foxtaming.client;

import com.xairis.foxtaming.TamedFox;
import net.minecraft.client.model.FoxModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.AgeableMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Fox;

/** Рисуем ручную лису обычной моделью и текстурами лисы. */
public class TamedFoxRenderer extends AgeableMobRenderer<TamedFox, FoxRenderState, FoxModel> {
    private static final ResourceLocation RED = ResourceLocation.withDefaultNamespace("textures/entity/fox/fox.png");
    private static final ResourceLocation SNOW = ResourceLocation.withDefaultNamespace("textures/entity/fox/snow_fox.png");

    public TamedFoxRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new FoxModel(ctx.bakeLayer(ModelLayers.FOX)), new FoxModel(ctx.bakeLayer(ModelLayers.FOX_BABY)), 0.4F);
    }

    @Override
    public FoxRenderState createRenderState() {
        return new FoxRenderState();
    }

    @Override
    public void extractRenderState(TamedFox fox, FoxRenderState state, float partialTick) {
        super.extractRenderState(fox, state, partialTick);
        state.isSitting = fox.isInSittingPose();
        state.isSleeping = false;
        state.isCrouching = false;
        state.isPouncing = false;
        state.isFaceplanted = false;
        state.crouchAmount = 0.0F;
        state.headRollAngle = 0.0F;
        state.variant = fox.isSnow() ? Fox.Variant.SNOW : Fox.Variant.RED;
    }

    @Override
    public ResourceLocation getTextureLocation(FoxRenderState state) {
        return state.variant == Fox.Variant.SNOW ? SNOW : RED;
    }
}
