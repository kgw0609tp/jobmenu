package com.jobmenu;

import java.util.Random;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** 직업별 고유 시전 연출. 스킬은 가볍게, 궁극기는 크게, 각성 직업은 금빛 기둥을 더한다. */
public final class Fx {
    private Fx() {}

    private static final Random R = new Random();
    // 직업 순서: 군인 저격수 의사 탱커 농부 암살자 검사 광부 공병
    static final String[] PRIMARY = {"red", "cyan", "green", "blue", "gold", "purple", "pink", "orange", "white"};
    static final String[] SECOND = {"orange", "white", "white", "cyan", "green", "pink", "white", "gold", "orange"};
    static final String[] THEME = {"fire", "arcane", "holy", "guard", "nature", "dark", "slash", "earth", "fire"};

    // ------------------------------------------------------------ 헬퍼
    /** 무작위 퍼짐(가우시안) 파티클 한 묶음. */
    static void p(ServerLevel lv, String shape, String color, double x, double y, double z, int n, double dx, double dy, double dz, double sp) {
        lv.sendParticles(FxReg.get(shape, color), x, y, z, n, dx, dy, dz, sp);
    }

    /** 속도를 직접 지정하는 파티클 한 개. */
    static void v(ServerLevel lv, String shape, String color, double x, double y, double z, double vx, double vy, double vz) {
        lv.sendParticles(FxReg.get(shape, color), x, y, z, 0, vx, vy, vz, 1.0);
    }

    static void ring(ServerLevel lv, String shape, String color, Vec3 c, double r, int pts, double y, double outward, double up) {
        for (int i = 0; i < pts; i++) {
            double a = 2 * Math.PI * i / pts;
            double cx = Math.cos(a), cz = Math.sin(a);
            v(lv, shape, color, c.x + cx * r, y, c.z + cz * r, cx * outward, up, cz * outward);
        }
    }

    private static Vec3 randDir() {
        double u = R.nextDouble() * 2 * Math.PI;
        double cz = R.nextDouble() * 2 - 1;
        double s = Math.sqrt(1 - cz * cz);
        return new Vec3(s * Math.cos(u), cz, s * Math.sin(u));
    }

    // ------------------------------------------------------------ 입구
    public static void cast(ServerPlayer p, int jobId, boolean ult) {
        cast(p, jobId, ult ? 2 : 0);
    }

    /** slot: 0 = C 스킬, 1 = V 스킬, 2 = X 궁극기. */
    public static void cast(ServerPlayer p, int jobId, int slot) {
        final boolean ult = slot == 2;
        int idx = Jobs.idx(jobId);
        if (idx < 0) return;
        final boolean awk = Jobs.awakened(jobId);
        final ServerLevel lv = p.serverLevel();
        final Vec3 c = p.position();
        final double scale = (ult ? 2.2 : 1.0) * (awk ? 1.25 : 1.0);
        final int life = ult ? 34 : 18;

        U.snd(lv, c.x, c.y, c.z, FxReg.sound(THEME[idx]), ult ? 1.2f : 1.0f, awk ? 0.85f : 1.0f);
        if (ult) U.snd(lv, c.x, c.y, c.z, FxReg.sound("ult_cast"), 1.0f, 1.0f);
        if (awk && !ult) U.snd(lv, c.x, c.y, c.z, FxReg.sound("holy"), 0.45f, 1.5f);

        final int fi = idx;
        final int fslot = slot;
        Zone.add(p, c, 0, life, z -> frame(z, fi, awk, ult, scale, life, fslot));
        AbilityFx.play(p, jobId, slot);
    }

    private static int hitBudget = 24;

    /** 틱마다 호출해서 피격 연출 상한을 되돌린다. */
    static void resetHitBudget() {
        hitBudget = 24;
    }

    /** 능력으로 맞은 대상에 튀는 불꽃. 틱당 상한이 있어 여러 번 맞아도 렉이 걸리지 않는다. */
    static void hit(ServerPlayer p, LivingEntity t) {
        if (hitBudget <= 0 || !(t.level() instanceof ServerLevel)) return;
        int idx = Jobs.idx(ScoreUtil.get(p, "job_id"));
        if (idx < 0) return;
        hitBudget -= 3;
        ServerLevel lv = (ServerLevel) t.level();
        double y = t.getY() + t.getBbHeight() * 0.6;
        p(lv, "spark", PRIMARY[idx], t.getX(), y, t.getZ(), 3, 0.25, 0.25, 0.25, 0.18);
        p(lv, "spark", SECOND[idx], t.getX(), y, t.getZ(), 1, 0.2, 0.2, 0.2, 0.12);
    }

    /** 게이지가 가득 찼을 때. */
    public static void ready(ServerPlayer p) {
        ServerLevel lv = p.serverLevel();
        Vec3 c = p.position();
        U.snd(lv, c.x, c.y, c.z, FxReg.sound("ready"), 0.9f, 1.0f);
        p(lv, "star", "gold", c.x, c.y + 1.0, c.z, 14, 0.5, 0.7, 0.5, 0.08);
    }

    /** 각성했을 때. */
    public static void awaken(ServerPlayer p, int jobId) {
        int idx = Jobs.idx(jobId);
        if (idx < 0) return;
        ServerLevel lv = p.serverLevel();
        Vec3 c = p.position();
        U.snd(lv, c.x, c.y, c.z, FxReg.sound("awaken"), 1.3f, 1.0f);
        final int fi = idx;
        Zone.add(p, c, 0, 60, z -> {
            ServerPlayer o = z.owner();
            if (o == null) return;
            int t = z.age;
            Vec3 pc = o.position();
            String c1 = PRIMARY[fi];
            if (t == 0) {
                ring(lv, "rune", "gold", z.pos, 2.0, 8, z.pos.y + 0.05, 0, 0);
                ring(lv, "rune", c1, z.pos, 3.4, 12, z.pos.y + 0.05, 0, 0);
            }
            if (t % 2 == 0) {
                p(lv, "star", "gold", pc.x, pc.y + 6.0, pc.z, 12, 0.25, 6.0, 0.25, 0.01);
                p(lv, "wisp", "white", pc.x, pc.y + 1.0, pc.z, 4, 0.5, 0.9, 0.5, 0.01);
            }
            double ang = t * 0.35;
            for (int s = 0; s < 4; s++) {
                double a = ang + s * Math.PI / 2;
                double rr = 1.8 - t * 0.02;
                v(lv, "orb", s % 2 == 0 ? "gold" : c1, pc.x + Math.cos(a) * rr, pc.y + 0.2 + t * 0.07, pc.z + Math.sin(a) * rr, 0, 0.03, 0);
            }
            if (t == 20) {
                U.part(lv, ParticleTypes.FLASH, pc.x, pc.y + 1.2, pc.z, 1, 0, 0, 0, 0);
                for (int i = 0; i < 40; i++) {
                    Vec3 d = randDir();
                    v(lv, "star", i % 2 == 0 ? "gold" : "white", pc.x, pc.y + 1.2, pc.z, d.x * 0.4, d.y * 0.4, d.z * 0.4);
                }
            }
        });
    }

    // ------------------------------------------------------------ 한 틱 연출
    private static void frame(Zone z, int idx, boolean awk, boolean ult, double scale, int life, int slot) {
        ServerPlayer o = z.owner();
        if (o == null) return;
        ServerLevel lv = z.level;
        final Vec3 c = z.pos;
        final Vec3 pc = o.position();
        final int t = z.age;
        final float f = t / (float) life;
        final String c1 = PRIMARY[idx];
        final String c2 = SECOND[idx];

        Vec3 look = o.getLookAngle();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0e-4) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = right.cross(look).normalize();

        // ---- 공통: 시작 순간 ----
        if (t == 0) {
            ring(lv, "rune", c1, c, 1.6 * scale, ult ? 10 : 6, c.y + 0.05, 0, 0);
            int n = ult ? 30 : 14;
            for (int i = 0; i < n; i++) {
                Vec3 d = randDir();
                v(lv, "star", i % 2 == 0 ? c1 : c2, c.x, c.y + 1.0, c.z, d.x * 0.3 * scale, d.y * 0.2 * scale + 0.05, d.z * 0.3 * scale);
            }
            if (ult) U.part(lv, ParticleTypes.FLASH, c.x, c.y + 1.2, c.z, 1, 0, 0, 0, 0);
        }

        // ---- 공통: 나선 (두 가닥) ----
        double ang = f * Math.PI * 4;
        double rad = (1.0 + 0.2 * scale) * (1 - 0.35 * f);
        double hMax = 2.4 * Math.min(scale, 1.8);
        for (int s = 0; s < 2; s++) {
            double a = ang + s * Math.PI;
            v(lv, "orb", s == 0 ? c1 : c2, pc.x + Math.cos(a) * rad, pc.y + 0.1 + f * hMax, pc.z + Math.sin(a) * rad, 0, 0.02, 0);
        }

        // ---- 각성/궁극기: 빛 기둥 ----
        if ((awk || ult) && t % 3 == 0) {
            double h = ult ? 14 : 8;
            p(lv, "star", awk ? "gold" : c2, c.x, c.y + h / 2, c.z, ult ? 10 : 6, 0.25, h / 2, 0.25, 0.01);
        }

        // ---- 궁극기: 충격파 ----
        if (ult) {
            if (t == 18) {
                U.snd(lv, c.x, c.y, c.z, FxReg.sound("ult_impact"), 1.3f, 1.0f);
                U.part(lv, ParticleTypes.FLASH, c.x, c.y + 1.2, c.z, 1, 0, 0, 0, 0);
            }
            if (t >= 18 && t % 3 == 0) {
                double r = 1.0 + (t - 18) * 0.5;
                int pts = (int) Math.min(56, Math.max(16, r * 5));
                ring(lv, "orb", c1, c, r, pts, c.y + 0.15, 0.0, 0.03);
            }
        }

        // ---- 직업별 고유 연출 ----
        switch (slot == 0 && !awk ? idx : -1) {
            case 0: { // 군인: 사방으로 뻗는 탄도
                if (t == 0 || t == 3 || (ult && t % 4 == 0 && t < 24)) {
                    int dirs = ult ? 16 : 8;
                    for (int i = 0; i < dirs; i++) {
                        double a = Math.PI * 2 * i / dirs + t * 0.2;
                        double dx = Math.cos(a), dz = Math.sin(a);
                        for (int k = 0; k < 5; k++) {
                            double sp = (0.32 + k * 0.05) * Math.min(scale, 2.0);
                            v(lv, "orb", k % 2 == 0 ? c1 : c2, pc.x + dx * 0.8, pc.y + 0.2 + k * 0.03, pc.z + dz * 0.8, dx * sp, 0.01, dz * sp);
                        }
                    }
                }
                break;
            }
            case 1: { // 저격수: 조준선이 좁혀든다
                double rr = (1.8 * Math.min(scale, 2.4)) * (1 - f) + 0.25;
                Vec3 ctr = o.getEyePosition().add(look.scale(3.0));
                int pts = 18;
                for (int i = 0; i < pts; i++) {
                    double a = 2 * Math.PI * i / pts;
                    Vec3 q = ctr.add(right.scale(Math.cos(a) * rr)).add(up.scale(Math.sin(a) * rr));
                    v(lv, "star", c1, q.x, q.y, q.z, 0, 0, 0);
                }
                if (f > 0.35) {
                    for (int s = -3; s <= 3; s++) {
                        if (s == 0) continue;
                        double d = s * 0.25 * Math.min(scale, 2.0);
                        Vec3 q1 = ctr.add(right.scale(d));
                        Vec3 q2 = ctr.add(up.scale(d));
                        v(lv, "orb", c2, q1.x, q1.y, q1.z, 0, 0, 0);
                        v(lv, "orb", c2, q2.x, q2.y, q2.z, 0, 0, 0);
                    }
                }
                break;
            }
            case 2: { // 의사: 머리 위에 십자가, 올라가는 치유 빛
                if (t % 2 == 0 && t < life - 2) {
                    double sc = Math.min(scale, 1.6);
                    Vec3 ctr = pc.add(0, 2.7 * sc, 0);
                    for (int i = -3; i <= 3; i++) {
                        Vec3 q1 = ctr.add(up.scale(i * 0.22 * sc));
                        Vec3 q2 = ctr.add(right.scale(i * 0.22 * sc));
                        v(lv, "star", c2, q1.x, q1.y, q1.z, 0, 0, 0);
                        if (i != 0) v(lv, "star", c1, q2.x, q2.y, q2.z, 0, 0, 0);
                    }
                }
                p(lv, "wisp", c1, pc.x, pc.y + 0.4, pc.z, 2, 0.7, 0.2, 0.7, 0.03);
                if (t % 4 == 0) U.part(lv, ParticleTypes.HEART, pc.x, pc.y + 1.6, pc.z, 2, 0.5, 0.4, 0.5, 0.02);
                break;
            }
            case 3: { // 탱커: 방어막 돔이 펼쳐진다
                if (f < 0.75) {
                    int n = ult ? 22 : 12;
                    double r = 2.3 * Math.min(scale, 2.6);
                    for (int i = 0; i < n; i++) {
                        double u = R.nextDouble() * 2 * Math.PI;
                        double cosT = R.nextDouble();
                        double sinT = Math.sqrt(1 - cosT * cosT);
                        v(lv, "orb", i % 3 == 0 ? c2 : c1, pc.x + r * sinT * Math.cos(u), pc.y + 0.1 + r * cosT, pc.z + r * sinT * Math.sin(u), 0, 0, 0);
                    }
                }
                if (t == 0) ring(lv, "star", c2, pc, 2.4 * Math.min(scale, 2.6), 20, pc.y + 0.1, 0.0, 0.04);
                break;
            }
            case 4: { // 농부: 떨어지는 잎사귀와 번지는 황금빛
                int leaves = ult ? 6 : 3;
                for (int i = 0; i < leaves; i++) {
                    double a = R.nextDouble() * 2 * Math.PI;
                    double rr = R.nextDouble() * 2.6 * Math.min(scale, 2.4);
                    v(lv, "wisp", i % 2 == 0 ? c1 : "green", pc.x + Math.cos(a) * rr, pc.y + 3.2, pc.z + Math.sin(a) * rr, 0, -0.07, 0);
                }
                if (t % 3 == 0) ring(lv, "orb", c1, c, 1.0 + f * 2.8 * Math.min(scale, 2.0), 18, c.y + 0.1, 0.0, 0.06);
                break;
            }
            case 5: { // 암살자: 어둠이 모여들었다가 터진다
                int burstAt = (int) (life * 0.6);
                if (t < burstAt) {
                    int n = ult ? 10 : 6;
                    double r0 = (3.2 * Math.min(scale, 2.4)) * (1 - f / 0.6);
                    for (int i = 0; i < n; i++) {
                        Vec3 d = randDir();
                        v(lv, "wisp", c1, pc.x + d.x * r0, pc.y + 1.0 + d.y * r0, pc.z + d.z * r0, -d.x * 0.12, -d.y * 0.12, -d.z * 0.12);
                    }
                } else if (t == burstAt) {
                    int n = ult ? 40 : 20;
                    for (int i = 0; i < n; i++) {
                        Vec3 d = randDir();
                        v(lv, i % 2 == 0 ? "star" : "orb", c2, pc.x, pc.y + 1.0, pc.z, d.x * 0.35, d.y * 0.35, d.z * 0.35);
                    }
                }
                break;
            }
            case 6: { // 검사: 교차하는 검기
                if (t < 7 || (ult && t % 6 < 4 && t < 30)) {
                    double sweep = (t % 7) / 6.0;
                    double tilt = ((t / 7) % 2 == 0) ? 0.6 : -0.6;
                    Vec3 ctr = o.getEyePosition().add(look.scale(1.6));
                    double r0 = 1.9 * Math.min(scale, 2.2);
                    double a0 = -1.2;
                    double a1 = a0 + 2.4 * sweep;
                    for (double a = a0; a <= a1; a += 0.16) {
                        double x = Math.sin(a) * r0;
                        double y = Math.cos(a) * r0 - r0 * 0.7;
                        double xr = x * Math.cos(tilt) - y * Math.sin(tilt);
                        double yr = x * Math.sin(tilt) + y * Math.cos(tilt);
                        Vec3 q = ctr.add(right.scale(xr)).add(up.scale(yr));
                        v(lv, "orb", a > a1 - 0.4 ? "white" : c1, q.x, q.y, q.z, 0, 0, 0);
                    }
                }
                break;
            }
            case 7: { // 광부: 땅이 갈라지며 파편이 튄다
                if (t == 0 || (ult && t == 4)) {
                    int dirs = 8;
                    for (int i = 0; i < dirs; i++) {
                        double a = Math.PI * 2 * i / dirs;
                        double dx = Math.cos(a), dz = Math.sin(a);
                        for (int k = 1; k <= 8; k++) {
                            v(lv, "orb", k % 2 == 0 ? c1 : c2, c.x + dx * k * 0.5 * Math.min(scale, 2.0), c.y + 0.1, c.z + dz * k * 0.5 * Math.min(scale, 2.0), 0, 0.08, 0);
                        }
                    }
                }
                if (t < 6) p(lv, "orb", c2, c.x, c.y + 0.2, c.z, 8, 0.8 * Math.min(scale, 2.0), 0.1, 0.8 * Math.min(scale, 2.0), 0.25);
                break;
            }
            default:
                break;
        }
    }
}
