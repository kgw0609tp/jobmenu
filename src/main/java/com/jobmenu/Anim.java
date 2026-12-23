package com.jobmenu;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** 직업별 3D 모델 연출 모음 (포탄 낙하, 전투기 비행, 총알 등). */
final class Anim {
    private Anim() {}

    /** 하늘에서 포탄(또는 불타는 창)이 떨어지고, 땅에 닿는 순간 폭발한다. */
    static void shellFall(ServerPlayer o, ServerLevel lv, Vec3 pos, double radius, float dmg, boolean spear) {
        final Vec3 top = pos.add(0, 24, 0);
        final Models.M m = Models.spawn(lv, spear ? Models.SPEAR : Models.SHELL, top, spear ? 1.8f : 1.6f, spear);
        m.face(new Vec3(0, -1, 0));
        m.interp = 1;
        m.push();
        final int t = 7;
        U.snd(lv, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.35f, 0.5f);
        Zone zz = Zone.add(o, pos, 0, t + 1, z -> {
            ServerPlayer ow = z.owner();
            if (ow == null) {
                z.age = z.life;
                return;
            }
            if (z.age < t) {
                Vec3 q = top.lerp(pos.add(0, 1.0, 0), (z.age + 1) / (double) t);
                m.at(q);
                m.push();
                U.part(z.level, spear ? ParticleTypes.FLAME : ParticleTypes.SMOKE, q.x, q.y + 1.0, q.z, 2, 0.1, 0.4, 0.1, 0.01);
            } else if (z.age == t) {
                m.remove();
                Abilities.shell(ow, z.level, pos, radius, dmg);
                z.age = z.life;
            }
        });
        zz.end = m::remove;
    }

    /** 지원 폭격 때 하늘을 가로지르는 전투기. */
    static void jetPass(ServerPlayer p, Vec3 target, int ticks) {
        final ServerLevel lv = p.serverLevel();
        Vec3 lk = p.getLookAngle();
        Vec3 side = new Vec3(-lk.z, 0, lk.x);
        if (side.lengthSqr() < 1.0e-4) side = new Vec3(1, 0, 0);
        final Vec3 dirJ = side.normalize();
        final Vec3 mid = target.add(0, 30, 0);
        final double half = 70;
        final Models.M jet = Models.spawn(lv, Models.JET, mid.subtract(dirJ.scale(half)), 3.0f, false);
        jet.faceFlat(dirJ);
        jet.interp = 1;
        jet.push();
        Zone zj = Zone.add(p, target, 0, ticks, z -> {
            double t = (z.age + 1.0) / ticks;
            Vec3 q = mid.add(dirJ.scale(-half + 2 * half * t));
            jet.at(q);
            jet.roll = (float) Math.sin(z.age * 0.1) * 0.15f;
            jet.push();
            if (z.age % 3 == 0) U.part(z.level, ParticleTypes.LARGE_SMOKE, q.x - dirJ.x * 3, q.y, q.z - dirJ.z * 3, 1, 0.2, 0.1, 0.2, 0.01);
            if (z.age % 20 == 0) U.snd(z.level, q.x, q.y, q.z, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, 1.2f, 0.7f);
        });
        zj.end = jet::remove;
    }

    /** 헤드샷 탄환이 날아가는 모습 (피해는 이미 들어갔고 모습만 보여 준다). */
    static void bullet(ServerPlayer p, Vec3 a, Vec3 b, float scale) {
        final Models.M m = Models.spawn(p.serverLevel(), Models.BULLET, a, scale, true);
        m.face(b.subtract(a));
        m.interp = 1;
        m.push();
        Zone z = Zone.add(p, a, 0, 4, zn -> {
            double t = Math.min(1.0, (zn.age + 1) / 3.0);
            m.at(a.lerp(b, t));
            m.push();
        });
        z.end = m::remove;
    }
}
