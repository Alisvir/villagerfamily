package com.xairis.foxtaming.client;

import com.xairis.foxtaming.TamedFox;
import net.minecraft.client.model.FoxModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.AgeableMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Fox;


/** Ручная лиса: модель обычной лисы, текстура — по окрасу. */
public class TamedFoxRenderer extends AgeableMobRenderer<TamedFox, TamedFoxRenderState, FoxModel> {

    public TamedFoxRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new FoxModel(ctx.bakeLayer(ModelLayers.FOX)), new FoxModel(ctx.bakeLayer(ModelLayers.FOX_BABY)), 0.4F);
    }

    @Override
    public TamedFoxRenderState createRenderState() {
        return new TamedFoxRenderState();
    }

    @Override
    public void extractRenderState(TamedFox fox, TamedFoxRenderState state, float partialTick) {
        super.extractRenderState(fox, state, partialTick);
        state.isSitting = fox.isInSittingPose();
        state.isSleeping = false;
        state.isCrouching = false;
        state.isPouncing = false;
        state.isFaceplanted = false;
        state.crouchAmount = 0.0F;
        state.headRollAngle = 0.0F;
        state.variant = fox.isSnow() ? Fox.Variant.SNOW : Fox.Variant.RED;

        state.texture = FoxTextures.get(fox.getSkin(), false);
    }

    @Override
    public ResourceLocation getTextureLocation(TamedFoxRenderState state) {
        return state.texture != null ? state.texture : FoxTextures.get("red", false);
    }
}
