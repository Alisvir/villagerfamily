package com.xairis.foxtaming.client;

import com.xairis.foxtaming.FoxSkins;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.FoxRenderer;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Fox;

/** Обычная (дикая) лиса, но со случайным окрасом. Всё остальное — как в ванилле. */
public class WildFoxRenderer extends FoxRenderer {
    public WildFoxRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public FoxRenderState createRenderState() {
        return new TamedFoxRenderState();
    }

    @Override
    public void extractRenderState(Fox fox, FoxRenderState state, float partialTick) {
        super.extractRenderState(fox, state, partialTick);
        if (state instanceof TamedFoxRenderState s) {
            s.texture = FoxTextures.get(FoxSkins.forFox(fox), state.isSleeping);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(FoxRenderState state) {
        if (state instanceof TamedFoxRenderState s && s.texture != null) return s.texture;
        return super.getTextureLocation(state);
    }
}
