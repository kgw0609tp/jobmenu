package com.jobmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 능력 구현에 쓰는 공용 도구 모음. */
public final class U {
    private U() {}

    /** 능력이 직접 주는 피해 중에는 true. 능력 피해가 다시 능력을 일으키는 것을 막는다. */
    public static boolean internal = false;

    /** 서버 날짜에 따른 피해 배율. 각성 직업은 1.0 ~ 3.0배, 일반 직업은 1.0 ~ 2.0배 (100일 주기). */
    public static float mult(ServerPlayer p) {
        long day = p.serverLevel().getDayTime() / 24000L;
        long cyc = day % 100L;
        if (cyc == 0 && day >= 1) cyc = 100;
        float f = Math.min(100L, cyc) / (ScoreUtil.get(p, "job_id") >= 11 ? 50f : 100f);
        return 1f + f;
    }

    public static boolean isEnemy(LivingEntity e) {
        if (e instanceof Player || !e.isAlive()) return false;
        if (e instanceof TamableAnimal t && t.isTame()) return false;
        if (e instanceof Enemy) return true;
        if (e.getTeam() != null && "zombie_horde".equals(e.getTeam().getName())) return true;
        return e instanceof Mob m && m.getTarget() instanceof Player;
    }

    public static List<LivingEntity> enemies(ServerLevel lv, Vec3 c, double r) {
        AABB box = new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : lv.getEntitiesOfClass(LivingEntity.class, box, U::isEnemy)) {
            if (e.position().add(0, e.getBbHeight() / 2, 0).distanceToSqr(c) <= r * r) out.add(e);
        }
        return out;
    }

    /** 반경 안의 살아있는 플레이어(관전 제외). */
    public static List<ServerPlayer> alliesAt(MinecraftServer sv, ServerLevel lv, Vec3 c, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
            if (!o.isAlive() || o.isSpectator() || o.level() != lv) continue;
            if (o.position().add(0, 0.9, 0).distanceToSqr(c) <= r * r) out.add(o);
        }
        return out;
    }

    // ---------- 피해 ----------
    public static void dmg(ServerPlayer p, LivingEntity t, float amt) {
        boolean old = internal;
        internal = true;
        try {
            t.hurt(p.level().damageSources().indirectMagic(p, p), amt);
            t.invulnerableTime = 0;
            Fx.hit(p, t);
        } finally {
            internal = old;
        }
    }

    /** 저항 효과를 계산에 넣어 방어 효과를 무시한 것처럼 보이게 하는 피해. */
    public static void trueDmg(ServerPlayer p, LivingEntity t, float amt) {
        MobEffectInstance r = t.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (r != null) {
            float red = Math.min(0.99f, 0.2f * (r.getAmplifier() + 1));
            amt = amt / (1f - red);
        }
        dmg(p, t, amt);
    }

    // ---------- 연출 ----------
    public static void part(ServerLevel lv, ParticleOptions o, double x, double y, double z, int n, double dx, double dy, double dz, double sp) {
        lv.sendParticles(o, x, y, z, n, dx, dy, dz, sp);
    }

    public static void snd(ServerLevel lv, double x, double y, double z, SoundEvent s, float vol, float pitch) {
        lv.playSound(null, x, y, z, s, SoundSource.PLAYERS, vol, pitch);
    }

    public static void ring(ServerLevel lv, ParticleOptions o, Vec3 c, double r, int pts, double y) {
        for (int i = 0; i < pts; i++) {
            double a = 2 * Math.PI * i / pts;
            part(lv, o, c.x + Math.cos(a) * r, y, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    public static void line(ServerLevel lv, ParticleOptions o, Vec3 a, Vec3 b, double step) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        if (len < 0.01) return;
        Vec3 n = d.scale(1.0 / len);
        for (double t = 0; t <= len; t += step) {
            Vec3 q = a.add(n.scale(t));
            part(lv, o, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    public static void eff(LivingEntity e, MobEffect m, int ticks, int amp) {
        e.addEffect(new MobEffectInstance(m, ticks, amp, false, true, true));
    }

    /** 파티클 없는 효과. */
    public static void effQ(LivingEntity e, MobEffect m, int ticks, int amp) {
        e.addEffect(new MobEffectInstance(m, ticks, amp, false, false, true));
    }

    public static void bar(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    // ---------- 조준 ----------
    /** 시선 방향에서 가장 가까운 적 하나 (벽에 가려지면 제외). */
    public static LivingEntity rayEntity(ServerPlayer p, double range, double inflate) {
        Vec3 s = p.getEyePosition();
        Vec3 d = p.getLookAngle();
        Vec3 e = s.add(d.scale(range));
        HitResult br = p.level().clip(new ClipContext(s, e, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double maxDist = br.getType() == HitResult.Type.MISS ? range : br.getLocation().distanceTo(s);
        LivingEntity best = null;
        double bd = maxDist + 0.001;
        AABB box = p.getBoundingBox().expandTowards(d.scale(range)).inflate(2);
        for (LivingEntity le : p.level().getEntitiesOfClass(LivingEntity.class, box, U::isEnemy)) {
            AABB bb = le.getBoundingBox().inflate(inflate);
            Optional<Vec3> hit = bb.clip(s, e);
            if (hit.isPresent()) {
                double dd = hit.get().distanceTo(s);
                if (dd < bd) {
                    bd = dd;
                    best = le;
                }
            }
        }
        return best;
    }

    /** 시선이 닿는 지점. 아무것도 없으면 시선 방향 끝(최대 range)을 바닥으로 내려 보정한다. */
    public static Vec3 aimPoint(ServerPlayer p, double range) {
        Vec3 s = p.getEyePosition();
        Vec3 e = s.add(p.getLookAngle().scale(range));
        HitResult br = p.level().clip(new ClipContext(s, e, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (br.getType() != HitResult.Type.MISS) return br.getLocation();
        Vec3 down = e.add(0, -30, 0);
        HitResult dr = p.level().clip(new ClipContext(e, down, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return dr.getType() != HitResult.Type.MISS ? dr.getLocation() : e;
    }

    public static double distToSeg(Vec3 a, Vec3 b, Vec3 pt) {
        Vec3 ab = b.subtract(a);
        double l2 = ab.lengthSqr();
        double t = l2 == 0 ? 0 : Math.max(0, Math.min(1, pt.subtract(a).dot(ab) / l2));
        return a.add(ab.scale(t)).distanceTo(pt);
    }

    /** 선분 a-b 주변(폭 width)의 적 모두. 벽은 무시한다. */
    public static List<LivingEntity> enemiesOnLine(ServerLevel lv, Vec3 a, Vec3 b, double width) {
        AABB box = new AABB(a, b).inflate(width + 2);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity le : lv.getEntitiesOfClass(LivingEntity.class, box, U::isEnemy)) {
            Vec3 c = le.position().add(0, le.getBbHeight() / 2, 0);
            if (distToSeg(a, b, c) <= width + le.getBbWidth() / 2) out.add(le);
        }
        return out;
    }
}
