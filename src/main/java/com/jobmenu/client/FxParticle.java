package com.jobmenu.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** 직업 연출용 빛 입자. kind: 0 구슬, 1 별, 2 룬, 3 연기. */
public class FxParticle extends TextureSheetParticle {
    private final int kind;
    private final float baseSize;

    FxParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, int kind) {
        super(level, x, y, z, vx, vy, vz);
        this.kind = kind;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.hasPhysics = false;
        this.gravity = 0.0f;
        this.friction = 0.94f;
        float size;
        switch (kind) {
            case 0:
                this.lifetime = 16 + this.random.nextInt(10);
                size = 0.16f + this.random.nextFloat() * 0.08f;
                break;
            case 1:
                this.lifetime = 18 + this.random.nextInt(8);
                size = 0.3f + this.random.nextFloat() * 0.12f;
                this.roll = this.random.nextFloat() * 6.28f;
                this.oRoll = this.roll;
                break;
            case 2:
                this.lifetime = 30 + this.random.nextInt(10);
                size = 0.85f + this.random.nextFloat() * 0.2f;
                this.friction = 1.0f;
                break;
            default:
                this.lifetime = 20 + this.random.nextInt(10);
                size = 0.26f + this.random.nextFloat() * 0.1f;
                break;
        }
        this.baseSize = size;
        this.quadSize = size;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float f = (float) this.age / (float) this.lifetime;
        this.alpha = f < 0.6f ? 1.0f : Math.max(0.0f, 1.0f - (f - 0.6f) / 0.4f);
        if (this.kind == 2) {
            this.oRoll = this.roll;
            this.roll += 0.08f;
        } else if (this.kind == 1) {
            this.oRoll = this.roll;
            this.roll += 0.03f;
        }
    }

    @Override
    public float getQuadSize(float partialTicks) {
        float f = ((float) this.age + partialTicks) / (float) this.lifetime;
        f = Math.max(0.0f, Math.min(1.0f, f));
        switch (this.kind) {
            case 0:
                return this.baseSize * (1.0f - f * 0.6f);
            case 1:
                return this.baseSize * (0.5f + 0.5f * (float) Math.sin(f * Math.PI));
            case 2:
                return this.baseSize * Math.min(1.0f, f * 6.0f + 0.2f);
            default:
                return this.baseSize * (0.6f + f * 0.9f);
        }
    }

    @Override
    public int getLightColor(float partialTick) {
        return 15728880;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final int kind;

        public Provider(SpriteSet sprites, int kind) {
            this.sprites = sprites;
            this.kind = kind;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new FxParticle(level, x, y, z, vx, vy, vz, this.sprites, this.kind);
        }
    }
}
