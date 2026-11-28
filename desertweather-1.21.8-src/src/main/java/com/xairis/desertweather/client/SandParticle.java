package com.xairis.desertweather.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Песчинка: летит по ветру, не падает, постепенно тает. */
public class SandParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    protected SandParticle(ClientLevel level, double x, double y, double z,
                           double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.friction = 1.0F;
        this.gravity = 0.0F;
        this.hasPhysics = true;
        this.lifetime = 30 + this.random.nextInt(30);
        float shade = 0.8F + this.random.nextFloat() * 0.2F;
        this.setColor(0.86F * shade, 0.72F * shade, 0.50F * shade);
        this.alpha = 0.45F + this.random.nextFloat() * 0.3F;
        this.quadSize *= 0.6F + this.random.nextFloat() * 0.8F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.onGround) this.remove();
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new SandParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
