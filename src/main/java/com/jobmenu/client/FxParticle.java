package com.jobmenu.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * 직업 연출용 빛 입자.
 * kind: 0 구슬, 1 별, 2 룬, 3 연기, 4 확장 고리, 5 빛 구, 6 번개, 7 베기 호, 8 반짝임, 9 조각.
 * 4~7 은 움직이지 않고, 서버가 보낸 속도 값을 설정값으로 쓴다.
 *  - ring: vx = 최종 반지름(칸)
 *  - glow: vx = 반지름(칸)
 *  - slash: vx = 회전 각도(라디안), vy = 크기(칸, 0이면 기본값)
 */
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
            case 4: // 확장 고리
                this.lifetime = 12;
                size = (float) Math.max(0.4, vx) * 1.2f;
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                break;
            case 5: // 빛 구
                this.lifetime = 12;
                size = (float) Math.max(0.3, vx);
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                break;
            case 6: // 번개
                this.lifetime = 6 + this.random.nextInt(3);
                size = 0.8f + this.random.nextFloat() * 0.5f;
                this.roll = (this.random.nextFloat() - 0.5f) * 1.2f;
                this.oRoll = this.roll;
                this.xd = vx;
                this.yd = vy;
                this.zd = vz;
                break;
            case 7: // 베기 호
                this.lifetime = 9;
                size = vy > 0.01 ? (float) vy : 1.8f;
                this.roll = (float) vx;
                this.oRoll = this.roll;
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                break;
            case 8: // 반짝임
                this.lifetime = 10 + this.random.nextInt(8);
                size = 0.14f + this.random.nextFloat() * 0.1f;
                this.friction = 0.9f;
                this.gravity = 0.02f;
                break;
            case 9: // 조각
                this.lifetime = 22 + this.random.nextInt(10);
                size = 0.2f + this.random.nextFloat() * 0.12f;
                this.friction = 0.96f;
                this.gravity = 0.5f;
                this.roll = this.random.nextFloat() * 6.28f;
                this.oRoll = this.roll;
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
        switch (this.kind) {
            case 4:
                this.alpha = Math.max(0.0f, 1.0f - f * f);
                break;
            case 5:
                this.alpha = f < 0.25f ? f / 0.25f : Math.max(0.0f, 1.0f - (f - 0.25f) / 0.75f);
                break;
            case 6:
                this.alpha = this.random.nextFloat() < 0.35f ? 0.45f : 1.0f;
                if (f > 0.7f) this.alpha *= Math.max(0.0f, (1.0f - f) / 0.3f);
                break;
            case 7:
                this.alpha = f < 0.4f ? 1.0f : Math.max(0.0f, 1.0f - (f - 0.4f) / 0.6f);
                break;
            default:
                this.alpha = f < 0.6f ? 1.0f : Math.max(0.0f, 1.0f - (f - 0.6f) / 0.4f);
                break;
        }
        if (this.kind == 2) {
            this.oRoll = this.roll;
            this.roll += 0.08f;
        } else if (this.kind == 1) {
            this.oRoll = this.roll;
            this.roll += 0.03f;
        } else if (this.kind == 9) {
            this.oRoll = this.roll;
            this.roll += 0.2f;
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
            case 4: {
                float e = 1.0f - (1.0f - f) * (1.0f - f);
                return this.baseSize * (0.15f + 0.85f * e);
            }
            case 5:
                return this.baseSize * (0.5f + 0.5f * (float) Math.sin(f * Math.PI));
            case 6:
                return this.baseSize;
            case 7:
                return this.baseSize * (0.75f + 0.35f * f);
            case 8:
                return this.baseSize * (1.0f - f * 0.8f);
            case 9:
                return this.baseSize * (1.0f - f * 0.4f);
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
