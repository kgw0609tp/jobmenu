package com.jobmenu;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 능력별 고유 연출 (C 스킬, V 스킬, X 궁극기 x 일반/각성 = 직업당 6개, 모두 48개).
 * Fx.cast 가 공통 연출(소리, 룬 고리, 나선, 빛기둥)을 깔고, 여기서 능력마다 다른 모양을 얹는다.
 * 파티클 수는 시전마다 상한(BUDGET)이 있어서 넘치면 더 보내지 않는다.
 */
final class AbilityFx {
    private AbilityFx() {}

    private static final int[] LIFE = {22, 26, 44};
    private static final int[] BUDGET = {170, 300, 640};
    private static final String[] GEM = {"cyan", "pink", "gold", "green"};

    static final class Ctx {
        Vfx f;
        ServerPlayer o;
        ServerLevel lv;
        int idx, slot, k, t;
        boolean awk;
        String c1, c2, ac;
        Vec3 pc, mid, eye, look, right, up, fwd;
        Vec3 tgt;
    }

    /** slot: 0 = C, 1 = V, 2 = X. */
    static void play(ServerPlayer p, int jobId, int slot) {
        final int idx = Jobs.idx(jobId);
        if (idx < 0) return;
        final Ctx x = new Ctx();
        x.awk = Jobs.awakened(jobId);
        x.idx = idx;
        x.slot = slot;
        x.k = (x.awk ? 3 : 0) + slot;
        x.lv = p.serverLevel();
        x.f = new Vfx(x.lv, (int) (BUDGET[slot] * (x.awk ? 1.25 : 1.0)));
        x.c1 = Fx.PRIMARY[idx];
        x.c2 = Fx.SECOND[idx];
        x.ac = x.awk ? "gold" : x.c2;
        Zone.add(p, p.position(), 0, LIFE[slot], z -> {
            ServerPlayer o = z.owner();
            if (o == null) return;
            refresh(x, o);
            x.t = z.age;
            if (x.t == 0) {
                screen(x);
                sounds(x);
            }
            recipe(x);
        });
    }

    /** 새 효과음: 직업과 칸에 따라 한두 개를 더 얹는다. */
    private static void sounds(Ctx x) {
        if (x.k == 0) return;
        String s;
        switch (x.idx) {
            case 0: case 3: case 7: case 8: s = x.slot == 2 || x.k == 5 ? "boom" : "whoosh"; break;
            case 1: s = "zap"; break;
            case 2: case 4: s = "crystal"; break;
            default: s = "whoosh"; break;
        }
        float pitch = x.awk ? 0.9f : 1.0f;
        U.snd(x.lv, x.pc.x, x.pc.y, x.pc.z, FxReg.sound(s), x.slot == 2 ? 1.2f : 0.8f, pitch);
        if (x.idx == 1 && x.slot == 2) U.snd(x.lv, x.pc.x, x.pc.y, x.pc.z, FxReg.sound("boom"), 0.9f, 1.2f);
    }

    private static void refresh(Ctx x, ServerPlayer o) {
        x.o = o;
        x.pc = o.position();
        x.mid = x.pc.add(0, 1.0, 0);
        x.eye = o.getEyePosition();
        x.look = o.getLookAngle();
        Vec3 r = x.look.cross(new Vec3(0, 1, 0));
        if (r.lengthSqr() < 1.0e-4) r = new Vec3(1, 0, 0);
        x.right = r.normalize();
        x.up = x.right.cross(x.look).normalize();
        Vec3 flat = new Vec3(x.look.x, 0, x.look.z);
        x.fwd = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
    }

    // =====================================================================
    //  화면 연출 (시작 순간)
    // =====================================================================
    private static void screen(Ctx x) {
        ServerPlayer o = x.o;
        switch (x.idx * 10 + x.k) {
            case 21: case 23: case 24: // 의사: 치유는 흔들리지 않는다
            case 41: case 43: case 44: // 농부
                return;
            case 12: ScreenFx.fov(o, -8f, 10); return;
            case 15: ScreenFx.fov(o, -8f, 20); return;
            case 22: ScreenFx.flash(o, 0x55FF99, 0.2f, 10); return;
            case 25:
                ScreenFx.flash(o, 0xFFFFFF, 0.6f, 16);
                ScreenFx.fov(o, 8f, 14);
                return;
            case 31: ScreenFx.fov(o, 8f, 8); return;
            case 32:
                ScreenFx.shakeNear(o, x.pc, 20, 0.8f, 20);
                ScreenFx.flash(o, 0x5588FF, 0.25f, 8);
                return;
            case 34: ScreenFx.shakeNear(o, x.pc, 14, 1.0f, 14); return;
            case 35:
                ScreenFx.shakeNear(o, x.pc, 20, 0.6f, 14);
                ScreenFx.flash(o, 0xFFD45A, 0.25f, 10);
                return;
            case 45: ScreenFx.shakeNear(o, x.pc, 24, 0.9f, 16); return;
            case 55:
                ScreenFx.flash(o, 0xAA33FF, 0.45f, 12);
                ScreenFx.shake(o, 0.7f, 14);
                return;
            case 5:
                ScreenFx.shakeNear(o, x.pc, 28, 1.0f, 30);
                ScreenFx.flash(o, 0xFFAA00, 0.35f, 12);
                return;
            case 61: ScreenFx.fov(o, 6f, 6); return;
            case 62:
                ScreenFx.fov(o, 10f, 9);
                ScreenFx.shake(o, 0.3f, 10);
                return;
            case 65:
                ScreenFx.shake(o, 0.6f, 14);
                ScreenFx.flash(o, 0xFF77CC, 0.3f, 8);
                return;
            case 71: ScreenFx.shake(o, 0.25f, 16); return;
            case 72: ScreenFx.shake(o, 0.2f, 4); return;
            case 75:
                ScreenFx.shakeNear(o, x.pc, 30, 1.1f, 40);
                ScreenFx.flash(o, 0xFF8833, 0.5f, 14);
                return;
            default:
                break;
        }
        switch (x.k) {
            case 1: ScreenFx.shake(o, 0.12f, 6); break;
            case 2: ScreenFx.shakeNear(o, x.pc, 18, 0.45f, 14); break;
            case 3: ScreenFx.shake(o, 0.10f, 5); break;
            case 4: ScreenFx.shake(o, 0.18f, 8); break;
            case 5:
                ScreenFx.shakeNear(o, x.pc, 28, 0.9f, 26);
                ScreenFx.flash(o, 0xFFD45A, 0.3f, 10);
                break;
            default:
                break;
        }
    }

    // =====================================================================
    //  연출 본체
    // =====================================================================
    private static void recipe(Ctx x) {
        if (x.k == 0) {
            accent(x);
            return;
        }
        switch (x.idx) {
            case 0: soldier(x); break;
            case 1: sniper(x); break;
            case 2: doctor(x); break;
            case 3: tank(x); break;
            case 4: farmer(x); break;
            case 5: assassin(x); break;
            case 6: swordsman(x); break;
            case 7: miner(x); break;
            case 8: engineer(x); break;
            default: break;
        }
    }

    /** 일반 C 스킬: 기존 직업 연출 위에 얹는 가벼운 한 방. */
    private static void accent(Ctx x) {
        if (x.t != 0) return;
        x.f.pulse(x.c1, x.mid, 2.2);
        x.f.flare(x.c2, x.mid, 1.3);
        x.f.burst("spark", x.c2, x.mid, 10, 0.25);
    }

    // ---------------------------------------------------------------- 군인 / 아레스
    private static void soldier(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 수류탄: 던지는 순간의 연기와 포물선
                if (t == 0) {
                    x.f.pulse("red", x.mid, 1.4);
                    x.f.burst("spark", "orange", x.eye.add(x.look.scale(0.8)), 10, 0.25);
                }
                if (t < 12) {
                    Vec3 q = x.eye.add(x.look.scale(0.5 + 1.1 * t)).add(0, 0.2 * t - 0.02 * t * (t - 1), 0);
                    x.f.v("glow", "orange", q.x, q.y, q.z, 0.3, 0, 0);
                    x.f.p("wisp", "white", q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0.01);
                }
                break;
            }
            case 2: { // 지원 폭격: 하늘로 쏘는 붉은 신호탄과 표적 경고
                Vec3 tg = U.aimPoint(x.o, 40);
                if (t == 0) {
                    x.f.pulse("red", x.mid, 2.5);
                    x.f.flare("red", x.eye.add(x.look.scale(1.0)), 1.2);
                    x.f.pulse("red", tg.add(0, 0.3, 0), 7);
                }
                if (t % 4 == 0 && t < 36) x.f.p("star", "red", tg.x, tg.y + 10, tg.z, 6, 0.2, 10, 0.2, 0.01);
                if (t == 8 || t == 18 || t == 28) x.f.pulse("orange", tg.add(0, 0.3, 0), 7);
                if (t % 6 == 0 && t > 0 && t < 36) x.f.ring("orb", "red", tg, 7, 24, tg.y + 0.2, 0, 0.02);
                if (t == 20) ScreenFx.shakeNear(x.o, tg, 30, 0.4f, 80);
                break;
            }
            case 3: { // 전쟁의 광기
                if (t == 0) {
                    x.f.pulse("red", x.mid, 3.5);
                    x.f.burst("spark", "red", x.mid, 24, 0.35);
                    x.f.flare("orange", x.mid, 2.0);
                }
                x.f.vortex("shard", "orange", x.pc, 1.1, 2.4, 3, t * 0.5);
                break;
            }
            case 4: { // 집속탄: 갈라질 파편의 예고
                if (t == 0) {
                    x.f.pulse("gold", x.mid, 1.6);
                    x.f.burst("spark", "gold", x.eye.add(x.look.scale(0.8)), 12, 0.3);
                }
                if (t < 12) {
                    Vec3 q = x.eye.add(x.look.scale(0.5 + 1.1 * t)).add(0, 0.2 * t - 0.02 * t * (t - 1), 0);
                    x.f.v("glow", "gold", q.x, q.y, q.z, 0.35, 0, 0);
                    x.f.p("spark", "orange", q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0.05);
                }
                if (t == 12) {
                    Vec3 q = x.eye.add(x.look.scale(0.5 + 1.1 * 12)).add(0, 0.2 * 12 - 0.02 * 12 * 11, 0);
                    for (int i = 0; i < 6; i++) {
                        x.f.flare("orange", q.add(Vfx.rnd() * 2.5, Vfx.rnd() * 0.5, Vfx.rnd() * 2.5), 0.9);
                    }
                }
                break;
            }
            case 5: { // 아레스의 강림: 하늘에서 내리치는 번개와 퍼지는 충격파
                if (t == 0) {
                    x.f.column("star", "gold", x.pc, 18, 16, 0.3);
                    x.f.flare("gold", x.mid, 3.0);
                }
                if (t == 0 || t == 8 || t == 16) x.f.pulse(t == 8 ? "red" : "gold", x.mid, 14);
                if (t % 4 == 2 && t < 34) {
                    Vec3 g = x.pc.add(Vfx.rnd() * 9, 0, Vfx.rnd() * 9);
                    x.f.bolt(t % 8 == 2 ? "gold" : "orange", g.add(0, 22, 0), g);
                }
                if (t % 8 == 0 && t < 32) x.f.ring("orb", "red", x.pc, 14, 36, x.pc.y + 0.2, 0, 0.03);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 저격수 / 아폴론
    private static void sniper(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 표적 지정: 레이저 조준선
                if (t == 0) {
                    LivingEntity e = U.rayEntity(x.o, 80, 0.4);
                    x.tgt = e != null ? e.position().add(0, e.getBbHeight() * 0.6, 0) : x.eye.add(x.look.scale(30));
                    x.f.pulse("cyan", x.mid, 1.2);
                }
                if (t < 10 && x.tgt != null) x.f.line("spark", "cyan", x.eye.add(x.look.scale(1.0)).add(0, -0.2, 0), x.tgt, 1.6);
                if (t == 4 && x.tgt != null) {
                    x.f.pulse("cyan", x.tgt, 1.6);
                    x.f.flare("white", x.tgt, 0.9);
                }
                if (t == 8 && x.tgt != null) x.f.burst("spark", "red", x.tgt, 10, 0.2);
                break;
            }
            case 2: { // 헤드샷: 빛이 눈으로 모였다가 한 줄로 발사
                if (t == 0) {
                    LivingEntity e = U.rayEntity(x.o, 80, 0.4);
                    x.tgt = e != null ? e.position().add(0, e.getBbHeight() * 0.9, 0) : U.aimPoint(x.o, 80);
                }
                if (t < 8) {
                    double r = 2.2 * (1 - t / 8.0);
                    for (int i = 0; i < 3; i++) {
                        Vec3 d = Vfx.randDir().scale(r);
                        x.f.v("spark", "cyan", x.eye.x + d.x, x.eye.y + d.y, x.eye.z + d.z, -d.x * 0.15, -d.y * 0.15, -d.z * 0.15);
                    }
                }
                if (t == 8 && x.tgt != null) {
                    x.f.line("spark", "white", x.eye.add(x.look.scale(0.8)), x.tgt, 0.9);
                    x.f.pulse("white", x.eye.add(x.look.scale(0.7)), 1.1);
                    x.f.pulse("cyan", x.tgt, 2.2);
                    x.f.flare("white", x.tgt, 1.6);
                    ScreenFx.flash(x.o, 0xFFFFFF, 0.4f, 5);
                    ScreenFx.shake(x.o, 0.4f, 6);
                }
                break;
            }
            case 3: { // 태양의 눈: 머리 위로 도는 별과 퍼지는 빛
                if (t == 0) {
                    x.f.pulse("gold", x.mid, 3.0);
                    x.f.burst("star", "gold", x.mid, 16, 0.3);
                }
                if (t % 6 == 0) x.f.pulse("gold", x.eye, 1.0 + (t % 12) / 12.0);
                for (int s = 0; s < 4; s++) {
                    double a = t * 0.4 + s * Math.PI / 2;
                    x.f.v("star", s % 2 == 0 ? "gold" : "white", x.pc.x + Math.cos(a) * 0.9, x.pc.y + 2.3, x.pc.z + Math.sin(a) * 0.9, 0, 0, 0);
                }
                break;
            }
            case 4: { // 다중 표적: 앞쪽에 세 개의 조준 표시
                if (t == 0 || t == 4) {
                    for (int s = -1; s <= 1; s++) {
                        Vec3 q = x.eye.add(x.look.scale(6)).add(x.right.scale(s * 2.2));
                        x.f.pulse("gold", q, 0.9);
                        if (t == 0) x.f.burst("spark", "white", q, 6, 0.15);
                    }
                }
                if (t == 2) x.f.flare("gold", x.mid, 2.0);
                break;
            }
            case 5: { // 심판의 광선: 빛이 모이고, 19틱에 발사
                if (t == 0) x.f.column("star", "gold", x.pc, 18, 14, 0.25);
                if (t < 18) {
                    double r = 3.0 * (1 - t / 18.0);
                    Vec3 c = x.eye.add(x.look.scale(2.0));
                    for (int i = 0; i < 4; i++) {
                        Vec3 d = Vfx.randDir().scale(r);
                        x.f.v("glow", "gold", c.x + d.x, c.y + d.y, c.z + d.z, 0.5, 0, 0);
                    }
                }
                if (t == 18) {
                    x.f.pulse("white", x.eye.add(x.look.scale(1.5)), 2.8);
                    x.f.flare("gold", x.eye.add(x.look.scale(1.5)), 2.2);
                    ScreenFx.flash(x.o, 0xFFE070, 0.6f, 10);
                    ScreenFx.shake(x.o, 1.0f, 14);
                }
                if (t == 19) x.f.line("spark", "gold", x.eye.add(x.look.scale(1.5)), x.eye.add(x.look.scale(60)), 1.2);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 의사 / 아스클레피오스
    private static void doctor(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 보호막 주사
                if (t == 0) {
                    x.f.pulse("cyan", x.mid, 2.0);
                    x.f.burst("spark", "white", x.mid, 12, 0.25);
                }
                if (t < 14) {
                    for (int i = 0; i < 2; i++) {
                        Vec3 d = Vfx.randDir().scale(1.3);
                        x.f.v("spark", "cyan", x.mid.x + d.x, x.mid.y + d.y, x.mid.z + d.z, 0, 0.02, 0);
                    }
                }
                break;
            }
            case 2: { // 아드레날린: 번져 나가는 초록 맥박
                if (t == 0 || t == 10 || t == 20 || t == 30) x.f.pulse("green", x.mid, 6 + t * 0.15);
                if (t % 3 == 0 && t < 36) x.f.p("spark", "green", x.pc.x, x.pc.y + 0.3, x.pc.z, 6, 4, 0.2, 4, 0.15);
                if (t % 6 == 0 && t < 36) x.f.vanilla(ParticleTypes.HEART, x.pc.x, x.pc.y + 1.6, x.pc.z, 2, 2.0, 0.4, 2.0, 0.02);
                if (t == 0) x.f.flare("green", x.mid, 2.5);
                break;
            }
            case 3: { // 생명의 손길: 연꽃처럼 피는 나선
                if (t == 0) {
                    x.f.pulse("green", x.mid, 3.0);
                    x.f.flare("white", x.mid, 1.8);
                }
                x.f.vortex("wisp", "green", x.pc, 1.4, 2.4, 2, t * 0.5);
                if (t % 5 == 0) x.f.vanilla(ParticleTypes.HEART, x.pc.x, x.pc.y + 1.6, x.pc.z, 1, 0.5, 0.3, 0.5, 0.02);
                break;
            }
            case 4: { // 전체 보호막: 반경 12칸으로 퍼지는 흰 파문
                if (t == 0) {
                    x.f.pulse("white", x.mid, 12);
                    x.f.ring("spark", "white", x.pc, 12, 36, x.pc.y + 0.2, 0, 0.03);
                    x.f.flare("white", x.mid, 2.5);
                }
                if (t == 6) x.f.pulse("cyan", x.mid, 9);
                break;
            }
            case 5: { // 기적의 소생: 황금 기둥, 별 폭발, 내려오는 빛
                if (t == 0) {
                    x.f.column("star", "gold", x.pc, 16, 20, 0.3);
                    x.f.flare("gold", x.mid, 3.5);
                }
                if (t == 0 || t == 8 || t == 16) x.f.pulse("gold", x.mid, 20);
                if (t == 10) {
                    x.f.burst("star", "white", x.mid, 30, 0.45);
                    x.f.vanilla(ParticleTypes.TOTEM_OF_UNDYING, x.pc.x, x.pc.y + 1.0, x.pc.z, 30, 0.5, 0.8, 0.5, 0.3);
                }
                if (t % 2 == 0 && t < 36) x.f.rain("wisp", "gold", x.pc, 6, 8, 3, 0.12);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 탱커 / 아틀라스
    private static void tank(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 방패 돌진: 뒤로 흩날리는 속도선, 도착할 때 충격
                if (t == 0) x.f.pulse("blue", x.mid, 1.5);
                if (t < 8) {
                    for (int i = 0; i < 3; i++) {
                        x.f.v("spark", "white", x.pc.x + Vfx.rnd() * 0.5, x.pc.y + 0.9 + Vfx.rnd() * 0.5, x.pc.z + Vfx.rnd() * 0.5, -x.fwd.x * 0.5, 0, -x.fwd.z * 0.5);
                    }
                    x.f.p("glow", "cyan", x.pc.x, x.pc.y + 0.9, x.pc.z, 1, 0.2, 0.4, 0.2, 0);
                }
                if (t == 8) {
                    x.f.pulse("white", x.mid.add(x.fwd.scale(1.5)), 2.5);
                    x.f.burst("shard", "cyan", x.mid.add(x.fwd.scale(1.0)), 12, 0.3);
                    ScreenFx.shake(x.o, 0.5f, 8);
                }
                break;
            }
            case 2: { // 도발의 함성: 퍼지는 푸른 파동
                if (t == 0) {
                    x.f.burst("shard", "blue", x.mid, 24, 0.5);
                    x.f.flare("cyan", x.mid, 3.0);
                }
                if (t == 0 || t == 6 || t == 12) x.f.pulse("blue", x.mid, 5 + t * 0.7);
                if (t == 6) x.f.ring("orb", "cyan", x.pc, 12, 40, x.pc.y + 0.2, 0, 0.02);
                if (t == 12) x.f.vanilla(ParticleTypes.ANGRY_VILLAGER, x.pc.x, x.pc.y + 2.2, x.pc.z, 6, 1.0, 0.3, 1.0, 0);
                break;
            }
            case 3: { // 티탄의 갑주: 몸 주위를 도는 갑옷 조각
                if (t == 0) {
                    x.f.pulse("gold", x.mid, 3.0);
                    x.f.flare("gold", x.mid, 2.0);
                }
                for (int s = 0; s < 6; s++) {
                    double a = t * 0.3 + s * Math.PI / 3;
                    x.f.v("shard", s % 2 == 0 ? "gold" : "blue", x.pc.x + Math.cos(a) * 1.4, x.pc.y + 0.9 + Math.sin(t * 0.2 + s) * 0.3, x.pc.z + Math.sin(a) * 1.4, 0, 0, 0);
                }
                break;
            }
            case 4: { // 대지 강타: 땅이 갈라지고 충격파가 번진다
                if (t == 0) {
                    x.f.pulse("gold", x.pc.add(0, 0.4, 0), 6);
                    x.f.radial("shard", "gold", x.pc, 6, 14, 0.6);
                    x.f.burst("spark", "orange", x.pc.add(0, 0.2, 0), 24, 0.4);
                    x.f.vanilla(ParticleTypes.EXPLOSION, x.pc.x, x.pc.y + 0.3, x.pc.z, 3, 1.0, 0.1, 1.0, 0);
                }
                if (t == 2) x.f.ring("orb", "gold", x.pc, 3, 20, x.pc.y + 0.2, 0, 0.04);
                if (t == 4) x.f.ring("orb", "gold", x.pc, 5, 26, x.pc.y + 0.2, 0, 0.04);
                if (t == 6) x.f.ring("orb", "orange", x.pc, 6, 30, x.pc.y + 0.2, 0, 0.04);
                break;
            }
            case 5: { // 천공의 결계: 반경 10칸 돔이 펼쳐진다
                if (t == 0) {
                    x.f.sphere("orb", "gold", x.pc, 10, 50);
                    x.f.column("star", "gold", x.pc, 14, 14, 0.3);
                    x.f.flare("gold", x.mid, 3.0);
                }
                if (t == 0 || t == 10) x.f.pulse("gold", x.mid, 10);
                if (t % 8 == 0 && t < 32) x.f.ring("spark", "blue", x.pc, 10, 40, x.pc.y + 0.3 + (t / 8) * 0.8, 0, 0.02);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 농부 / 데메테르
    private static void farmer(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 열매 심기: 땅에서 싹이 올라온다
                Vec3 at = U.aimPoint(x.o, 6);
                if (t == 0) {
                    x.f.pulse("green", at.add(0, 0.3, 0), 2.5);
                    x.f.burst("spark", "green", at.add(0, 0.2, 0), 14, 0.2);
                }
                if (t < 14) {
                    x.f.p("star", "gold", at.x, at.y + 0.2 + t * 0.08, at.z, 2, 0.3, 0.1, 0.3, 0.01);
                    x.f.vanilla(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 0.3, at.z, 1, 0.4, 0.2, 0.4, 0);
                }
                break;
            }
            case 2: { // 가시덤불 덫: 땅을 기는 덩굴과 가시
                Vec3 at = U.aimPoint(x.o, 8);
                if (t == 0) {
                    x.f.pulse("green", at.add(0, 0.3, 0), 5);
                    x.f.radial("shard", "green", at, 5, 12, 0.5);
                    x.f.p("wisp", "green", at.x, at.y + 0.5, at.z, 20, 2.5, 0.6, 2.5, 0.02);
                }
                if (t == 6) x.f.ring("orb", "green", at, 5, 30, at.y + 0.2, 0, 0.03);
                break;
            }
            case 3: { // 풍요의 대지: 황금빛 이삭 나선
                if (t == 0) {
                    x.f.pulse("gold", x.mid, 3.0);
                    x.f.flare("gold", x.mid, 1.8);
                }
                x.f.vortex("wisp", "gold", x.pc, 1.3, 2.4, 2, t * 0.5);
                x.f.p("spark", "gold", x.pc.x, x.pc.y + 0.2, x.pc.z, 2, 1.0, 0.1, 1.0, 0.01);
                break;
            }
            case 4: { // 풍요의 열매: 꽃잎이 흩날리고 초록 파문이 번진다
                if (t == 0) {
                    x.f.pulse("green", x.mid, 12);
                    x.f.ring("spark", "green", x.pc, 12, 36, x.pc.y + 0.2, 0, 0.03);
                }
                if (t % 2 == 0 && t < 22) x.f.rain("wisp", "pink", x.pc, 4, 5, 3, 0.1);
                break;
            }
            case 5: { // 대지의 분노: 땅이 터지며 뿌리가 솟는다
                if (t == 0) {
                    x.f.pulse("green", x.mid, 12);
                    x.f.radial("shard", "green", x.pc, 12, 16, 0.8);
                    x.f.burst("spark", "gold", x.pc.add(0, 0.3, 0), 40, 0.5);
                }
                if (t == 5) x.f.ring("orb", "green", x.pc, 12, 48, x.pc.y + 0.2, 0, 0.04);
                if (t % 4 == 0 && t < 28) x.f.rain("shard", "gold", x.pc, 8, 6, 3, 0.15);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 암살자 / 타나토스
    private static void assassin(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 연막탄
                if (t == 0) {
                    x.f.burst("wisp", "purple", x.mid, 20, 0.35);
                    x.f.vanilla(ParticleTypes.LARGE_SMOKE, x.pc.x, x.pc.y + 1.0, x.pc.z, 30, 1.5, 0.8, 1.5, 0.05);
                    x.f.pulse("purple", x.mid, 5);
                    x.f.flare("pink", x.mid, 2.5);
                }
                if (t < 10) x.f.p("wisp", "purple", x.pc.x, x.pc.y + 1.0, x.pc.z, 3, 2.0, 0.8, 2.0, 0.02);
                break;
            }
            case 2: { // 급소 찌르기: 교차하는 베기와 순간이동 잔상
                Vec3 c = x.mid.add(x.look.scale(1.0));
                if (t == 0) {
                    x.f.slash("pink", c, 0.6, 3.0);
                    x.f.pulse("purple", x.mid, 3);
                    x.f.vanilla(ParticleTypes.PORTAL, x.pc.x, x.pc.y + 1.0, x.pc.z, 30, 0.4, 0.8, 0.4, 0.6);
                }
                if (t == 2) x.f.slash("white", c, -0.6, 3.0);
                if (t == 4) {
                    x.f.slash("purple", c, 0.0, 4.0);
                    x.f.burst("spark", "red", c, 20, 0.4);
                }
                if (t < 10) x.f.vortex("wisp", "purple", x.pc, 1.5, 2.0, 2, t * 0.8);
                break;
            }
            case 3: { // 죽음의 그림자
                if (t == 0) {
                    x.f.pulse("purple", x.mid, 3.0);
                    x.f.flare("purple", x.mid, 1.8);
                }
                x.f.p("wisp", "purple", x.pc.x, x.pc.y + 0.2, x.pc.z, 3, 0.5, 1.2, 0.5, 0.03);
                if (t % 4 == 0) x.f.vanilla(ParticleTypes.SOUL, x.pc.x, x.pc.y + 1.0, x.pc.z, 2, 0.4, 0.6, 0.4, 0.03);
                break;
            }
            case 4: { // 표식: 대상 위에 보라 표식
                if (t == 0) {
                    LivingEntity e = U.rayEntity(x.o, 24, 0.8);
                    x.tgt = e != null ? e.position().add(0, e.getBbHeight() + 0.5, 0) : x.eye.add(x.look.scale(8));
                    x.f.pulse("purple", x.tgt, 1.5);
                    x.f.flare("pink", x.tgt, 1.0);
                    x.f.line("spark", "purple", x.eye.add(x.look.scale(1.0)).add(0, -0.2, 0), x.tgt, 1.0);
                }
                if (t % 4 == 0 && t < 24 && x.tgt != null) x.f.p("spark", "purple", x.tgt.x, x.tgt.y, x.tgt.z, 3, 0.3, 0.3, 0.3, 0.05);
                break;
            }
            case 5: { // 사신의 선고: 어둠이 모였다가 거대한 낫이 휘둘린다
                if (t == 0) x.f.pulse("purple", x.mid, 16);
                if (t < 14) {
                    double r = 5.0 * (1 - t / 14.0);
                    for (int i = 0; i < 4; i++) {
                        Vec3 d = Vfx.randDir().scale(r);
                        x.f.v("wisp", "purple", x.mid.x + d.x, x.mid.y + d.y, x.mid.z + d.z, -d.x * 0.12, -d.y * 0.12, -d.z * 0.12);
                    }
                }
                if (t == 14) {
                    Vec3 c = x.mid.add(x.look.scale(1.5));
                    x.f.slash("purple", c, 0.0, 7.0);
                    x.f.slash("white", c, 0.0, 5.5);
                    x.f.burst("spark", "white", x.mid, 30, 0.5);
                    x.f.vanilla(ParticleTypes.SOUL, x.pc.x, x.pc.y + 1.0, x.pc.z, 40, 1.5, 0.8, 1.5, 0.15);
                    x.f.ring("wisp", "purple", x.pc, 16, 50, x.pc.y + 0.2, 0, 0.04);
                }
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 검사 / 티르
    private static void swordsman(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 회피 베기: 한 줄 베기와 잔상
                if (t == 0) {
                    x.f.slash("pink", x.mid.add(x.fwd.scale(1.2)), 0.0, 3.0);
                    x.f.pulse("white", x.mid, 1.5);
                }
                if (t < 6) {
                    x.f.p("spark", "white", x.pc.x, x.pc.y + 0.9, x.pc.z, 2, 0.2, 0.5, 0.2, 0.02);
                    x.f.v("glow", "pink", x.pc.x, x.pc.y + 0.9, x.pc.z, 0.5, 0, 0);
                }
                break;
            }
            case 2: { // 발도술: 큰 일섬과 속도선
                if (t == 0) {
                    x.f.slash("white", x.mid.add(x.fwd.scale(1.5)), 0.0, 6.0);
                    x.f.slash("pink", x.mid.add(x.fwd.scale(1.5)), 0.15, 5.0);
                    x.f.pulse("pink", x.mid, 3.0);
                }
                if (t == 1) x.f.line("spark", "pink", x.pc.add(0, 0.9, 0), x.pc.add(0, 0.9, 0).add(x.fwd.scale(12)), 1.0);
                if (t < 6) x.f.p("spark", "white", x.pc.x, x.pc.y + 0.9, x.pc.z, 3, 0.3, 0.5, 0.3, 0.02);
                if (t == 7) {
                    x.f.pulse("white", x.mid, 2.5);
                    x.f.burst("spark", "white", x.mid, 14, 0.3);
                }
                break;
            }
            case 3: { // 전신의 검기: 몸을 도는 검과 베기
                if (t == 0) x.f.pulse("pink", x.mid, 3.0);
                for (int s = 0; s < 3; s++) {
                    double a = t * 0.5 + s * 2.09;
                    x.f.v("shard", "white", x.pc.x + Math.cos(a) * 1.2, x.pc.y + 1.2 + Math.sin(a * 2) * 0.2, x.pc.z + Math.sin(a) * 1.2, 0, 0, 0);
                }
                if (t % 6 == 0) x.f.slash("pink", x.mid.add(x.look.scale(1.2)), Vfx.rnd() * 0.8, 2.2);
                break;
            }
            case 4: { // 검기 3연: 세 줄기가 차례로 날아간다
                if (t == 0 || t == 2 || t == 4) {
                    int i = t / 2 - 1;
                    Vec3 dir = x.look.yRot((float) Math.toRadians(i * 15));
                    x.f.slash("white", x.eye.add(dir.scale(2.0)), i * 0.26, 3.2);
                    x.f.line("spark", "pink", x.eye, x.eye.add(dir.scale(16)), 1.0);
                }
                break;
            }
            case 5: { // 무한의 결투장: 기둥이 솟고 검기가 난무한다
                if (t == 0) {
                    x.f.pulse("pink", x.mid, 8);
                    x.f.ring("orb", "pink", x.pc, 8, 40, x.pc.y + 0.2, 0, 0.02);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * 2 * i / 8;
                        x.f.column("shard", "pink", x.pc.add(Math.cos(a) * 8, 0, Math.sin(a) * 8), 6, 6, 0.1);
                    }
                    x.f.flare("pink", x.mid, 3.0);
                }
                if (t % 4 == 0 && t < 32) x.f.ring("spark", "white", x.pc, 8, 24, x.pc.y + 0.3 + (t % 16) * 0.2, 0, 0.02);
                if (t % 6 == 0 && t < 36) x.f.slash("white", x.pc.add(Vfx.rnd() * 6, 1.2 + Vfx.rnd() * 0.6, Vfx.rnd() * 6), Vfx.rnd() * 1.2, 2.5);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 광부 / 헤파이스토스
    private static void miner(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 광물비: 하늘이 울리고 먼지가 인다
                if (t == 0) {
                    x.f.pulse("orange", x.mid, 3.0);
                    x.f.p("orb", "orange", x.pc.x, x.pc.y + 0.2, x.pc.z, 14, 2.0, 0.1, 2.0, 0.15);
                }
                if (t % 4 == 0 && t < 24) x.f.p("glow", "orange", x.pc.x, x.pc.y + 9, x.pc.z, 3, 4, 1, 4, 0);
                break;
            }
            case 2: { // 다이너마이트: 도화선 불꽃
                if (t == 0) x.f.pulse("orange", x.mid, 1.5);
                if (t < 12) {
                    Vec3 h = x.eye.add(x.look.scale(0.9)).add(x.right.scale(0.3)).add(0, -0.3, 0);
                    for (int i = 0; i < 2; i++) x.f.v("spark", "orange", h.x, h.y, h.z, Vfx.rnd() * 0.05, 0.05 + Math.abs(Vfx.rnd()) * 0.05, Vfx.rnd() * 0.05);
                }
                break;
            }
            case 3: { // 신화의 대장간: 모루에서 튀는 불똥
                if (t == 0) {
                    x.f.pulse("gold", x.mid, 3.0);
                    Vec3 c = x.mid.add(x.look.scale(0.8));
                    x.f.burst("spark", "gold", c, 24, 0.35);
                    x.f.flare("orange", c, 1.5);
                }
                if (t % 3 == 0 && t < 18) x.f.p("spark", "orange", x.pc.x + x.look.x, x.pc.y + 1.0, x.pc.z + x.look.z, 4, 0.3, 0.3, 0.3, 0.2);
                break;
            }
            case 4: { // 보석비: 하늘에서 내려오는 보석빛
                if (t == 0) x.f.pulse("gold", x.mid, 4.0);
                if (t % 2 == 0 && t < 26) x.f.p("glow", GEM[(t / 2) % 4], x.pc.x, x.pc.y + 9, x.pc.z, 3, 4, 1, 4, 0);
                if (t % 4 == 0 && t < 26) x.f.p("spark", GEM[(t / 4) % 4], x.pc.x, x.pc.y + 0.3, x.pc.z, 4, 3, 0.2, 3, 0.1);
                break;
            }
            case 5: { // 화산 폭발: 불기둥과 솟구치는 용암 조각
                if (t == 0) {
                    x.f.pulse("orange", x.pc.add(0, 0.3, 0), 7);
                    x.f.pulse("red", x.mid, 5);
                    x.f.flare("orange", x.mid, 3.5);
                }
                if (t < 24 && t % 2 == 0) {
                    for (int i = 0; i < 4; i++) {
                        x.f.v("shard", "orange", x.pc.x + Vfx.rnd() * 2, x.pc.y + 0.5, x.pc.z + Vfx.rnd() * 2, Vfx.rnd() * 0.15, 0.5 + Math.abs(Vfx.rnd()) * 0.4, Vfx.rnd() * 0.15);
                    }
                }
                if (t % 5 == 0 && t < 30) x.f.ring("orb", "red", x.pc, 7, 28, x.pc.y + 0.2, 0, 0.03);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 공병 / 프로메테우스
    private static void engineer(Ctx x) {
        final int t = x.t;
        switch (x.k) {
            case 1: { // 드론 폭격: 표적 조준 고리
                Vec3 tg = U.aimPoint(x.o, 40);
                if (t == 0) {
                    x.f.pulse("white", x.mid, 1.8);
                    x.f.line("spark", "cyan", x.eye.add(x.look.scale(1.0)).add(0, -0.2, 0), tg, 2.0);
                    x.f.flare("cyan", tg.add(0, 0.3, 0), 1.2);
                }
                if (t < 20 && t % 4 == 0) x.f.ring("orb", "red", tg, 4.0 * (1 - t / 24.0), 20, tg.y + 0.2, 0, 0.01);
                if (t == 20) x.f.pulse("orange", tg.add(0, 0.3, 0), 4.5);
                break;
            }
            case 2: { // 자동 포탑: 설치되는 장소에서 불꽃과 고리
                Vec3 b = x.pc.add(x.fwd.scale(2.5));
                if (t == 0) {
                    x.f.pulse("orange", b.add(0, 0.3, 0), 3.0);
                    x.f.burst("spark", "white", b.add(0, 0.6, 0), 18, 0.3);
                    x.f.flare("orange", b.add(0, 1.0, 0), 1.6);
                    x.f.column("shard", "white", b, 1.5, 8, 0.2);
                }
                if (t % 8 == 0 && t < 40) x.f.ring("spark", "cyan", b, 1.2, 14, b.y + 0.1, 0, 0.02);
                break;
            }
            case 3: { // 연쇄 지뢰밭: 앞쪽 넓은 땅에 붉은 점들과 연결선
                Vec3 c = x.pc.add(x.fwd.scale(7.0));
                if (t == 0) {
                    x.f.pulse("gold", c.add(0, 0.3, 0), 7);
                    x.f.ring("orb", "red", c, 6, 36, c.y + 0.15, 0, 0.01);
                    x.f.burst("spark", "gold", x.mid, 14, 0.3);
                }
                if (t == 4 || t == 10) x.f.ring("spark", "orange", c, 3 + t * 0.4, 20, c.y + 0.15, 0, 0.02);
                if (t % 6 == 0 && t < 24) x.f.bolt("orange", c.add(Vfx.rnd() * 4, 3, Vfx.rnd() * 4), c.add(Vfx.rnd() * 5, 0, Vfx.rnd() * 5));
                break;
            }
            case 4: { // 드론 편대: 세 개의 빛이 몸 주위에서 날아오른다
                if (t == 0) {
                    x.f.pulse("gold", x.mid, 3.5);
                    x.f.flare("white", x.mid, 2.0);
                }
                for (int s = 0; s < 3; s++) {
                    double a = t * 0.3 + s * Math.PI * 2 / 3;
                    double h = Math.min(2.6, 0.3 + t * 0.12);
                    x.f.v("glow", s % 2 == 0 ? "gold" : "cyan", x.pc.x + Math.cos(a) * 2.6, x.pc.y + h, x.pc.z + Math.sin(a) * 2.6, 0.5, 0, 0);
                }
                break;
            }
            case 5: { // 궤도 폭격: 조준 영역을 좁혀 가는 붉은 고리와 하늘의 빛
                Vec3 tg = U.aimPoint(x.o, 40);
                if (t == 0) {
                    x.f.pulse("red", tg.add(0, 0.3, 0), 18);
                    x.f.column("star", "white", tg, 24, 16, 0.4);
                    x.f.flare("white", x.mid, 2.5);
                }
                if (t < 40 && t % 4 == 0) {
                    double rr = 18 * (1.0 - t / 80.0);
                    x.f.ring("orb", "red", tg, rr, 44, tg.y + 0.2, 0, 0.01);
                }
                if (t == 40) {
                    x.f.pulse("orange", tg.add(0, 0.3, 0), 18);
                    x.f.burst("spark", "orange", tg.add(0, 1.0, 0), 30, 0.5);
                    ScreenFx.shakeNear(x.o, tg, 30, 0.7f, 60);
                }
                break;
            }
            default:
                break;
        }
    }
}
