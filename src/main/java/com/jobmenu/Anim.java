package com.jobmenu;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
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

    // =====================================================================
    //  의사 / 탱커 / 농부용 연출
    // =====================================================================

    /** 커지며 나타나고 끝에서 줄어드는 비율 (0~1). */
    private static float grow(int age, int life, int edge) {
        return Math.max(0.05f, (float) Math.min(1.0, Math.min((age + 1.0) / edge, (life - age) / (double) edge)));
    }

    private static Vec3 flat(ServerPlayer p) {
        Vec3 l = p.getLookAngle();
        Vec3 f = new Vec3(l.x, 0, l.z);
        return f.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    /** 모델이 천천히 돌며 떠오른다 (치유 십자가 등). */
    static void rise(ServerPlayer o, ServerLevel lv, Vec3 from, int cmd, float scale, double dy, int life, boolean glow) {
        final Models.M m = Models.spawn(lv, cmd, from, 0.05f, glow);
        Zone z = Zone.add(o, from, 0, life, zn -> {
            double t = (zn.age + 1.0) / life;
            m.at(from.add(0, dy * t, 0));
            m.scale(scale * grow(zn.age, life, 4));
            m.yaw = zn.age * 0.35f;
            m.push();
        });
        z.end = m::remove;
    }

    /** 보호막을 받은 사람 앞에 방패가 잠깐 떠 있다. */
    static void shieldBubble(ServerPlayer a) {
        final Models.M m = Models.spawn(a.serverLevel(), Models.SHIELD_MED, a.position().add(0, 1.2, 0), 0.05f, true);
        Zone z = Zone.add(a, a.position(), 0, 40, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null) {
                zn.age = zn.life;
                return;
            }
            Vec3 f = flat(o);
            m.at(o.position().add(f.scale(0.9)).add(0, 1.15 + Math.sin(zn.age * 0.25) * 0.06, 0)).faceFlat(f);
            m.scale(1.3f * grow(zn.age, 40, 5));
            m.push();
        });
        z.end = m::remove;
    }

    /** 위에서 커다란 주사기가 내리꽂힌다. */
    static void syringe(ServerPlayer p, Vec3 c) {
        final float s = 2.4f;
        final Vec3 top = c.add(0, 14, 0);
        final Vec3 land = c.add(0, 13.0 / 16.0 * s, 0);
        final Models.M m = Models.spawn(p.serverLevel(), Models.SYRINGE, top, s, false);
        m.interp = 1;
        m.push();
        Zone z = Zone.add(p, c, 0, 28, zn -> {
            double t = Math.min(1.0, (zn.age + 1) / 7.0);
            m.at(top.lerp(land, t * t));
            if (zn.age == 7) {
                U.snd(zn.level, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, 1.0f, 1.4f);
                U.part(zn.level, ParticleTypes.HAPPY_VILLAGER, c.x, c.y + 0.5, c.z, 24, 1.2, 0.3, 1.2, 0.05);
                ringBurst(p, zn.level, c, 12, Models.RING_C, 14);
            }
            if (zn.age >= 20) m.scale(s * grow(zn.age - 20, 8, 6));
            m.push();
        });
        z.end = m::remove;
    }

    /** 아스클레피오스의 지팡이가 머리 위로 내려와 떠 있다. */
    static void staff(ServerPlayer p) {
        final int life = 50;
        final Models.M m = Models.spawn(p.serverLevel(), Models.STAFF, p.position().add(0, 14, 0), 0.05f, true);
        Zone z = Zone.add(p, p.position(), 0, life, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null) {
                zn.age = zn.life;
                return;
            }
            double h = zn.age < 8 ? 14 - (14 - 3.6) * (zn.age + 1) / 8.0 : 3.6 + Math.sin(zn.age * 0.2) * 0.15;
            m.at(o.position().add(0, h, 0));
            m.scale(1.9f * grow(zn.age, life, 6));
            m.yaw = zn.age * 0.12f;
            m.push();
        });
        z.end = m::remove;
    }

    /** 바닥에서 퍼져 나가는 고리. */
    static void ringBurst(ServerPlayer o, ServerLevel lv, Vec3 c, double radius, int cmd, int life) {
        final Models.M m = Models.spawn(lv, cmd, c.add(0, 0.25, 0), 0.05f, true);
        Zone z = Zone.add(o, c, 0, life, zn -> {
            double t = (zn.age + 1.0) / life;
            float sc = (float) (radius * (0.15 + 0.85 * t) / 0.469);
            m.scale(sc, 1f, sc);
            m.yaw = zn.age * 0.1f;
            m.push();
        });
        z.end = m::remove;
    }

    /** 방패 돌진: 큰 방패가 플레이어 앞을 이끈다. */
    static Models.M tower(ServerPlayer p) {
        return Models.spawn(p.serverLevel(), Models.TOWER_SHIELD, p.position().add(0, 1.0, 0), 1.7f, false);
    }

    /** 거대한 망치가 내려찍는다. 내려찍는 순간 impact 가 실행된다. */
    static void hammerSlam(ServerPlayer p, Vec3 c, Runnable impact) {
        final float s = 2.6f;
        final double footOff = 9.0 / 16.0 * s;
        final Vec3 up = c.add(0, 12, 0);
        final Vec3 land = c.add(0, footOff, 0);
        final Models.M m = Models.spawn(p.serverLevel(), Models.HAMMER, up, s, false);
        m.interp = 1;
        m.push();
        Zone z = Zone.add(p, c, 0, 15, zn -> {
            if (zn.age < 4) {
                m.at(up.add(0, zn.age * 0.6, 0));
            } else if (zn.age < 7) {
                m.at(up.add(0, 2.4, 0).lerp(land, (zn.age - 3) / 3.0));
            } else if (zn.age == 7) {
                m.at(land);
                impact.run();
            }
            if (zn.age >= 12) m.scale(s * grow(zn.age - 12, 3, 3));
            m.push();
        });
        z.end = m::remove;
    }

    /** 전투 깃발이 땅에 꽂혀 펄럭인다. */
    static void banner(ServerPlayer p, int life) {
        final float s = 1.8f;
        final Vec3 f = flat(p);
        final Vec3 base = p.position().add(f.scale(2.2));
        final Models.M m = Models.spawn(p.serverLevel(), Models.BANNER, base, 0.05f, false);
        Zone z = Zone.add(p, base, 0, life, zn -> {
            float k = grow(zn.age, life, 8);
            m.scale(s, s * k, s);
            m.at(base.add(0, 12.0 / 16.0 * s * k, 0));
            m.yaw = (float) (Math.sin(zn.age * 0.15) * 0.3);
            m.interp = 3;
            if (zn.age < 8 || zn.age >= life - 8 || zn.age % 3 == 0) m.push();
        });
        z.end = m::remove;
    }

    /** 천공의 결계: 기둥 8개가 솟아오르고 위아래로 고리가 돈다. */
    static void pillars(ServerPlayer p, Vec3 c, double radius, int life) {
        ringProps(p, c, radius, life, Models.PILLAR, 1.6f, 12f, Models.RING_C, 3.8);
    }

    /** 무한의 결투장: 큰 검 8자루가 꽂히고 위아래로 고리가 돈다. */
    static void arena(ServerPlayer p, Vec3 c, double radius, int life) {
        ringProps(p, c, radius, life, Models.SWORD_STAND, 1.9f, 14f, Models.RING_P, 2.8);
    }

    /** 원 둘레에 물체 8개를 세우고, 바닥과 위쪽에 고리를 돌린다. bottomPx 는 모델 아래쪽 길이(픽셀). */
    private static void ringProps(ServerPlayer p, Vec3 c, double radius, int life, int propCmd, float s, float bottomPx, int ringCmd, double topY) {
        final int n = 8;
        final ServerLevel lv = p.serverLevel();
        final Models.M[] ps = new Models.M[n];
        final Vec3[] at = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            at[i] = c.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            ps[i] = Models.spawn(lv, propCmd, at[i], 0.05f, false);
            ps[i].yaw = (float) (-a);
        }
        final Models.M lo = Models.spawn(lv, ringCmd, c.add(0, 0.3, 0), 0.05f, true);
        final Models.M hi = Models.spawn(lv, ringCmd, c.add(0, topY, 0), 0.05f, true);
        final float rs = (float) (radius / 0.469);
        final double off = bottomPx / 16.0 * s;
        Zone z = Zone.add(p, c, 0, life, zn -> {
            float k = grow(zn.age, life, 12);
            boolean edge = zn.age < 12 || zn.age >= life - 12;
            if (edge) {
                for (int i = 0; i < n; i++) {
                    ps[i].scale(s, s * k, s);
                    ps[i].at(at[i].add(0, off * k, 0));
                    ps[i].push();
                }
            }
            if (edge || zn.age % 4 == 0) {
                lo.scale(rs * k, 1f, rs * k);
                lo.yaw = zn.age * 0.03f;
                lo.interp = 4;
                lo.push();
                hi.scale(rs * k, 1f, rs * k);
                hi.yaw = -zn.age * 0.03f;
                hi.interp = 4;
                hi.push();
            }
        });
        z.end = () -> {
            Models.removeAll(ps);
            Models.removeAll(lo, hi);
        };
    }

    /** 땅에서 솟아오르는 흙 가시 (대지의 분노). */
    static void spike(ServerPlayer o, Vec3 pos) {
        final float s = 1.7f;
        final Models.M m = Models.spawn(o.serverLevel(), Models.SPIKE, pos, 0.05f, false);
        m.yaw = (float) (Math.random() * 3.0);
        Zone z = Zone.add(o, pos, 0, 26, zn -> {
            float k = grow(zn.age, 26, 5);
            float sy = s * 1.5f * k;
            m.scale(s, sy, s);
            m.at(pos.add(0, 8.0 / 16.0 * sy, 0));
            m.push();
        });
        z.end = m::remove;
    }

    /** 가시덤불 덫: 덩굴 여러 개가 솟아 꿈틀거리고, 피해를 줄 때 튀어 오른다. */
    static void thorns(ServerPlayer p, Vec3 c, double radius, int life) {
        final int n = 12;
        final float s = 2.2f;
        final ServerLevel lv = p.serverLevel();
        final Models.M[] vs = new Models.M[n];
        final Vec3[] at = new Vec3[n];
        for (int i = 0; i < n; i++) {
            boolean outer = i < 8;
            double a = (outer ? i : i - 8 + 0.5) * Math.PI * 2 / (outer ? 8 : 4);
            double rr = outer ? radius * 0.85 : radius * 0.4;
            at[i] = c.add(Math.cos(a) * rr, 0, Math.sin(a) * rr);
            vs[i] = Models.spawn(lv, Models.THORN, at[i], 0.05f, false);
            vs[i].yaw = (float) (Math.random() * 6.0);
        }
        Zone z = Zone.add(p, c, 0, life, zn -> {
            if (zn.age % 2 != 0) return;
            boolean pulse = zn.age % 20 >= 9 && zn.age % 20 <= 13;
            for (int i = 0; i < n; i++) {
                float k = grow(Math.max(0, zn.age - i), life, 8);
                float sy = s * k * (pulse ? 1.35f : 1.0f);
                vs[i].scale(s, sy, s);
                vs[i].at(at[i].add(0, 8.0 / 16.0 * sy, 0));
                vs[i].roll = (float) Math.sin(zn.age * 0.12 + i) * 0.12f;
                vs[i].interp = 2;
                vs[i].push();
            }
        });
        z.end = () -> Models.removeAll(vs);
    }

    /** 열매 덤불이 자라난다. */
    static void bush(ServerPlayer p, Vec3 at, int count) {
        final float s = count > 1 ? 2.0f : 1.6f;
        final Models.M[] bs = new Models.M[count];
        final Vec3[] pos = new Vec3[count];
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            double rr = count > 1 ? 1.8 : 0.0;
            pos[i] = at.add(Math.cos(a) * rr, 0, Math.sin(a) * rr);
            bs[i] = Models.spawn(p.serverLevel(), Models.BUSH, pos[i], 0.05f, false);
            bs[i].yaw = (float) (Math.random() * 6.0);
        }
        Zone z = Zone.add(p, at, 0, 60, zn -> {
            if (zn.age > 10 && zn.age < 50) return;
            float k = grow(zn.age, 60, 9);
            for (int i = 0; i < count; i++) {
                bs[i].scale(s * k);
                bs[i].at(pos[i].add(0, 8.0 / 16.0 * s * k, 0));
                bs[i].push();
            }
        });
        z.end = () -> Models.removeAll(bs);
    }

    // =====================================================================
    //  암살자 / 검사 / 광부용 연출
    // =====================================================================

    /** 연막탄이 발밑에서 튀어 오르다 터진다. */
    static void smokeBomb(ServerPlayer p) {
        final Models.M m = Models.spawn(p.serverLevel(), Models.SMOKE_BOMB, p.position().add(0, 0.4, 0), 1.5f, false);
        m.interp = 1;
        Zone z = Zone.add(p, p.position(), 0, 8, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null) {
                zn.age = zn.life;
                return;
            }
            if (zn.age < 6) {
                m.at(o.position().add(0, 0.4 + Math.sin(zn.age * 0.55) * 0.9, 0));
                m.pitch = zn.age * 0.9f;
                m.push();
            } else if (zn.age == 6) {
                Vec3 q = o.position().add(0, 0.6, 0);
                m.remove();
                U.part(zn.level, ParticleTypes.POOF, q.x, q.y, q.z, 20, 1.2, 0.6, 1.2, 0.05);
                U.snd(zn.level, q.x, q.y, q.z, SoundEvents.FIRECHARGE_USE, 1.0f, 0.6f);
            }
        });
        z.end = m::remove;
    }

    /** 표식이 붙은 적 머리 위에서 낫이 돈다. */
    static void scythe(ServerPlayer o, LivingEntity t, int life) {
        final Models.M m = Models.spawn(o.serverLevel(), Models.SCYTHE, t.position().add(0, t.getBbHeight() + 1.0, 0), 0.05f, true);
        Zone z = Zone.add(o, t.position(), 0, life, zn -> {
            if (!t.isAlive()) {
                zn.age = zn.life;
                return;
            }
            m.at(t.position().add(0, t.getBbHeight() + 1.0 + Math.sin(zn.age * 0.15) * 0.12, 0));
            m.scale(1.1f * grow(zn.age, life, 5));
            m.yaw = zn.age * 0.25f;
            m.roll = 0.5f;
            m.interp = 2;
            if (zn.age % 2 == 0 || zn.age < 6) m.push();
        });
        z.end = m::remove;
    }

    /** 사신의 큰 낫이 한 바퀴 휘둘러진다. */
    static void scytheSweep(ServerPlayer p) {
        final Models.M m = Models.spawn(p.serverLevel(), Models.SCYTHE, p.position().add(0, 1.4, 0), 0.05f, true);
        m.interp = 1;
        Zone z = Zone.add(p, p.position(), 0, 18, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null) {
                zn.age = zn.life;
                return;
            }
            m.at(o.position().add(0, 1.0 + zn.age * 0.04, 0));
            m.scale(4.2f * grow(zn.age, 18, 3));
            m.roll = (float) (Math.PI / 2 + 0.25);
            m.yaw = zn.age * 0.55f;
            m.push();
        });
        z.end = m::remove;
    }

    /** 베기 자국 하나. kind 0 보라, 1 얼음색. dir 가 null 이면 방향은 무작위. */
    static void slashAt(ServerPlayer o, ServerLevel lv, Vec3 at, int kind, float size, Vec3 dir, float roll) {
        final Models.M m = Models.spawn(lv, kind == 0 ? Models.SLASH_P : Models.SLASH_I, at, 0.05f, true);
        if (dir != null) {
            m.faceFlat(dir);
            m.roll = roll;
        } else {
            m.yaw = (float) (Math.random() * 6.28);
            m.roll = (float) ((Math.random() - 0.5) * 2.4);
        }
        m.interp = 1;
        final float base = m.yaw;
        Zone z = Zone.add(o, at, 0, 5, zn -> {
            float t = (zn.age + 1) / 5f;
            float thin = t < 0.4f ? 1f : 1f - (t - 0.4f) / 0.6f * 0.85f;
            m.scale(size * (0.5f + 0.7f * t), size * thin, size * (0.5f + 0.7f * t));
            m.spin = (t - 0.5f) * 1.4f;
            m.yaw = base;
            m.push();
        });
        z.end = m::remove;
    }

    /** 검기: 세로로 선 초승달 모양이 앞으로 날아간다 (피해는 즉시 들어가고 모습만 보여 준다). */
    static void wave(ServerPlayer o, Vec3 from, Vec3 d, double len, int kind) {
        final Models.M m = Models.spawn(o.serverLevel(), kind == 0 ? Models.SLASH_P : Models.SLASH_I, from, 4.5f, true);
        m.face(d);
        m.roll = (float) (Math.PI / 2);
        m.interp = 1;
        m.push();
        final int ticks = 8;
        Zone z = Zone.add(o, from, 0, ticks + 1, zn -> {
            double t = Math.min(1.0, (zn.age + 1) / (double) ticks);
            m.at(from.add(d.scale(len * t)));
            float f = (float) (1.0 - 0.45 * t);
            m.scale(4.5f * f, 4.5f * f, 4.5f);
            m.push();
        });
        z.end = m::remove;
    }

    /** 발도술: 큰 초승달 베기가 돌진 방향으로 먼저 날아간다. */
    static void iaido(ServerPlayer p, Vec3 dir) {
        final Models.M m = Models.spawn(p.serverLevel(), Models.SLASH_I, p.position().add(0, 1.0, 0), 7f, true);
        m.faceFlat(dir);
        m.interp = 1;
        Zone z = Zone.add(p, p.position(), 0, 7, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null) {
                zn.age = zn.life;
                return;
            }
            m.at(o.position().add(0, 1.0, 0).add(dir.scale(1.5 + zn.age * 1.7)));
            m.scale(7f, 7f * grow(zn.age, 7, 2), 7f);
            m.push();
        });
        z.end = m::remove;
    }

    /** 다이너마이트: 날아가며 빙글 돈다. */
    static Models.M dynamite(ServerPlayer p, Vec3 at) {
        final Models.M m = Models.spawn(p.serverLevel(), Models.DYNAMITE, at, 1.6f, false);
        m.interp = 1;
        return m;
    }

    /** 화산 폭발: 땅에서 화산이 솟고, 용암 덩어리가 사방으로 튄다. */
    static void volcano(ServerPlayer p, Vec3 c, int life) {
        final float s = 3.0f;
        final Vec3 f = flat(p);
        final Vec3 base = new Vec3(c.x + f.x * 4.5, c.y, c.z + f.z * 4.5);
        final ServerLevel lv = p.serverLevel();
        final Models.M m = Models.spawn(lv, Models.VOLCANO, base, 0.05f, true);
        final double crater = (8.0 + 4.5) / 16.0 * s;
        Zone z = Zone.add(p, c, 0, life, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null) {
                zn.age = zn.life;
                return;
            }
            float k = grow(zn.age, life, 12);
            if (zn.age < 12 || zn.age >= life - 12 || zn.age % 10 == 0) {
                float pulse = zn.age % 20 < 3 ? 1.06f : 1.0f;
                m.scale(s * pulse, s * k * pulse, s * pulse);
                m.at(base.add(0, 8.0 / 16.0 * s * k, 0));
                m.push();
            }
            if (zn.age >= 12 && zn.age < life - 12 && zn.age % 8 == 0) {
                for (int i = 0; i < 2; i++) {
                    double a = Math.random() * Math.PI * 2;
                    double rr = Math.sqrt(Math.random()) * 7.0;
                    lavaBall(o, base.add(0, crater, 0), new Vec3(c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr));
                }
                U.part(zn.level, ParticleTypes.LAVA, base.x, base.y + crater, base.z, 6, 0.6, 0.2, 0.6, 0.1);
            }
        });
        z.end = m::remove;
    }

    private static void lavaBall(ServerPlayer o, Vec3 from, Vec3 to) {
        final Models.M m = Models.spawn(o.serverLevel(), Models.LAVA_BALL, from, 1.2f, true);
        m.interp = 1;
        final int t = 14;
        Zone z = Zone.add(o, to, 0, t + 1, zn -> {
            double u = Math.min(1.0, (zn.age + 1) / (double) t);
            m.at(from.lerp(to, u).add(0, Math.sin(u * Math.PI) * 6.0, 0));
            m.pitch = zn.age * 0.5f;
            m.yaw = zn.age * 0.4f;
            m.push();
            if (zn.age == t) {
                m.remove();
                U.part(zn.level, ParticleTypes.FLAME, to.x, to.y + 0.3, to.z, 8, 0.3, 0.2, 0.3, 0.05);
                U.part(zn.level, ParticleTypes.LAVA, to.x, to.y + 0.3, to.z, 3, 0.3, 0.2, 0.3, 0);
                zn.age = zn.life;
            }
        });
        z.end = m::remove;
    }
}
