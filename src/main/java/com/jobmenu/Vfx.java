package com.jobmenu;

import java.util.Random;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * 능력 연출용 파티클 도구. 한 번 시전에 쓸 수 있는 파티클 수(budget)를 정해 두고,
 * 다 쓰면 더 보내지 않아서 서버와 클라이언트가 렉에 걸리지 않게 한다.
 */
final class Vfx {
    private static final Random R = new Random();

    final ServerLevel lv;
    int budget;

    Vfx(ServerLevel lv, int budget) {
        this.lv = lv;
        this.budget = budget;
    }

    private boolean ok(int n) {
        if (budget < n) return false;
        budget -= n;
        return true;
    }

    static double rnd() {
        return R.nextDouble() * 2 - 1;
    }

    static Vec3 randDir() {
        double u = R.nextDouble() * 2 * Math.PI;
        double cz = R.nextDouble() * 2 - 1;
        double s = Math.sqrt(1 - cz * cz);
        return new Vec3(s * Math.cos(u), cz, s * Math.sin(u));
    }

    // ---------------------------------------------------------------- 기본
    /** 가우시안으로 퍼지는 파티클 n개. */
    void p(String shape, String color, double x, double y, double z, int n, double dx, double dy, double dz, double sp) {
        if (!ok(n)) return;
        lv.sendParticles(FxReg.get(shape, color), x, y, z, n, dx, dy, dz, sp);
    }

    /** 속도를 직접 정하는 파티클 1개. ring/glow/slash 는 속도 칸에 설정값이 들어간다 (FxParticle 설명 참고). */
    void v(String shape, String color, double x, double y, double z, double vx, double vy, double vz) {
        if (!ok(1)) return;
        lv.sendParticles(FxReg.get(shape, color), x, y, z, 0, vx, vy, vz, 1.0);
    }

    void vanilla(ParticleOptions o, double x, double y, double z, int n, double dx, double dy, double dz, double sp) {
        if (!ok(n)) return;
        lv.sendParticles(o, x, y, z, n, dx, dy, dz, sp);
    }

    // ---------------------------------------------------------------- 한 개짜리 큰 효과
    /** 사방으로 퍼지는 충격파 고리 하나 (화면을 향함). radius 는 최종 반지름(칸). */
    void pulse(String color, Vec3 c, double radius) {
        v("ring", color, c.x, c.y, c.z, radius, 0, 0);
    }

    /** 번쩍이는 빛 구. */
    void flare(String color, Vec3 c, double radius) {
        v("glow", color, c.x, c.y, c.z, radius, 0, 0);
    }

    /** 베기 호. roll 은 기울기(라디안), size 는 크기(칸). */
    void slash(String color, Vec3 c, double roll, double size) {
        v("slash", color, c.x, c.y, c.z, roll, size, 0);
    }

    // ---------------------------------------------------------------- 모양 만들기
    /** 구 모양으로 터지는 파티클. */
    void burst(String shape, String color, Vec3 c, int n, double speed) {
        if (!ok(n)) return;
        for (int i = 0; i < n; i++) {
            Vec3 d = randDir();
            lv.sendParticles(FxReg.get(shape, color), c.x, c.y, c.z, 0, d.x * speed, d.y * speed, d.z * speed, 1.0);
        }
    }

    /** 바닥에 깔린 고리 (수평). outward 는 바깥으로 퍼지는 속도, up 은 위로 뜨는 속도. */
    void ring(String shape, String color, Vec3 c, double r, int pts, double y, double outward, double up) {
        if (!ok(pts)) return;
        for (int i = 0; i < pts; i++) {
            double a = 2 * Math.PI * i / pts;
            double cx = Math.cos(a), cz = Math.sin(a);
            lv.sendParticles(FxReg.get(shape, color), c.x + cx * r, y, c.z + cz * r, 0, cx * outward, up, cz * outward, 1.0);
        }
    }

    /** 구 껍질 위의 무작위 점들. */
    void sphere(String shape, String color, Vec3 c, double r, int n) {
        if (!ok(n)) return;
        for (int i = 0; i < n; i++) {
            Vec3 d = randDir();
            lv.sendParticles(FxReg.get(shape, color), c.x + d.x * r, c.y + d.y * r, c.z + d.z * r, 0, 0, 0.01, 0, 1.0);
        }
    }

    /** 빛 기둥. */
    void column(String shape, String color, Vec3 base, double h, int n, double spread) {
        if (!ok(n)) return;
        lv.sendParticles(FxReg.get(shape, color), base.x, base.y + h / 2, base.z, n, spread, h / 2, spread, 0.01);
    }

    /** 두 점을 잇는 점선. 최대 80개까지만. */
    void line(String shape, String color, Vec3 a, Vec3 b, double step) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        if (len < 0.05) return;
        int n = (int) Math.min(80, Math.ceil(len / step));
        if (!ok(n)) return;
        Vec3 u = d.scale(1.0 / len);
        double st = len / n;
        for (int i = 0; i <= n; i++) {
            Vec3 q = a.add(u.scale(st * i));
            lv.sendParticles(FxReg.get(shape, color), q.x, q.y, q.z, 0, 0, 0, 0, 1.0);
        }
    }

    /** 번개: 위에서 아래로 꺾이며 내려오는 점들과 끝의 번쩍임. */
    void bolt(String color, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        int segs = (int) Math.max(4, Math.min(14, len / 1.5));
        if (!ok(segs + 2)) return;
        Vec3 prev = from;
        for (int i = 1; i <= segs; i++) {
            double f = i / (double) segs;
            Vec3 q = from.add(d.scale(f));
            if (i < segs) q = q.add(rnd() * 0.9, rnd() * 0.3, rnd() * 0.9);
            lv.sendParticles(FxReg.get("bolt", color), (prev.x + q.x) / 2, (prev.y + q.y) / 2, (prev.z + q.z) / 2, 0, 0, 0, 0, 1.0);
            prev = q;
        }
        lv.sendParticles(FxReg.get("glow", "white"), to.x, to.y + 0.2, to.z, 0, 1.4, 0, 0, 1.0);
        lv.sendParticles(FxReg.get("spark", color), to.x, to.y + 0.3, to.z, 6, 0.3, 0.2, 0.3, 0.25);
    }

    /** 나선. 한 번 부를 때 점 n개를, 각도 phase 를 시작으로 위로 올라가며 찍는다. */
    void vortex(String shape, String color, Vec3 c, double r, double h, int n, double phase) {
        if (!ok(n)) return;
        for (int i = 0; i < n; i++) {
            double a = phase + i * (2 * Math.PI / n);
            double y = (phase * 0.35 + i * h / n) % h;
            lv.sendParticles(FxReg.get(shape, color), c.x + Math.cos(a) * r, c.y + y, c.z + Math.sin(a) * r, 0, 0, 0.02, 0, 1.0);
        }
    }

    /** 위에서 떨어지는 입자. */
    void rain(String shape, String color, Vec3 c, double r, double h, int n, double fall) {
        if (!ok(n)) return;
        for (int i = 0; i < n; i++) {
            double a = R.nextDouble() * 2 * Math.PI;
            double rr = Math.sqrt(R.nextDouble()) * r;
            lv.sendParticles(FxReg.get(shape, color), c.x + Math.cos(a) * rr, c.y + h, c.z + Math.sin(a) * rr, 0, 0, -fall, 0, 1.0);
        }
    }

    /** 중심에서 사방으로 뻗는 땅 위의 줄 (갈라지는 땅, 가시 덩굴 등). */
    void radial(String shape, String color, Vec3 c, double len, int dirs, double step) {
        int per = (int) Math.max(1, len / step);
        if (!ok(dirs * per)) return;
        for (int i = 0; i < dirs; i++) {
            double a = 2 * Math.PI * i / dirs + 0.2;
            double dx = Math.cos(a), dz = Math.sin(a);
            for (int k = 1; k <= per; k++) {
                lv.sendParticles(FxReg.get(shape, color), c.x + dx * k * step, c.y + 0.15, c.z + dz * k * step, 0, 0, 0.06, 0, 1.0);
            }
        }
    }

    /** 방향으로 흩뿌리는 원뿔 모양. */
    void fan(String shape, String color, Vec3 origin, Vec3 dir, double spread, int n, double speed) {
        if (!ok(n)) return;
        for (int i = 0; i < n; i++) {
            Vec3 d = dir.add(rnd() * spread, rnd() * spread, rnd() * spread).normalize();
            lv.sendParticles(FxReg.get(shape, color), origin.x, origin.y, origin.z, 0, d.x * speed, d.y * speed, d.z * speed, 1.0);
        }
    }
}
