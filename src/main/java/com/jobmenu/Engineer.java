package com.jobmenu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 공병(9) / 프로메테우스(19).
 *  C 지뢰 설치 / 연쇄 지뢰밭, V 드론 폭격 / 드론 편대, X 자동 포탑 / 궤도 폭격.
 * 설치물(지뢰, 포탑, 드론)은 플레이어당 하나씩만 유지된다. 다시 쓰면 이전 것은 사라진다.
 * 모든 피해는 U.enemies (플레이어와 아군 제외)에만 들어간다.
 */
final class Engineer {
    private Engineer() {}

    private static final Random RNG = Abilities.RNG;

    // 플레이어마다 유지 중인 설치물. 다시 쓰거나 서버가 멈추면 정리한다.
    private static final Map<UUID, Zone> MINES = new HashMap<>();
    private static final Map<UUID, Zone> TURRET = new HashMap<>();
    private static final Map<UUID, Zone> DRONES = new HashMap<>();

    /** 직업이 바뀌거나 접속이 끊길 때 설치물을 모두 치운다. */
    static void release(UUID id) {
        kill(MINES, id);
        kill(TURRET, id);
        kill(DRONES, id);
    }

    static void clear() {
        MINES.clear();
        TURRET.clear();
        DRONES.clear();
    }

    private static void kill(Map<UUID, Zone> map, UUID id) {
        Zone old = map.remove(id);
        if (old != null) old.age = old.life;
    }

    /** 각성 공병은 설치물이 50% 더 오래 간다. */
    private static float dur(boolean awk) {
        return awk ? 1.5f : 1.0f;
    }

    /** 땅 위의 높이를 찾는다 (공중이면 아래로, 최대 8칸). */
    private static Vec3 ground(ServerLevel lv, double x, double y, double z) {
        BlockPos bp = BlockPos.containing(x, y + 1.0, z);
        for (int i = 0; i < 10; i++) {
            if (!lv.getBlockState(bp.below()).isAir()) break;
            bp = bp.below();
        }
        return new Vec3(x, bp.getY(), z);
    }

    private static Vec3 flatLook(ServerPlayer p) {
        Vec3 l = p.getLookAngle();
        Vec3 f = new Vec3(l.x, 0, l.z);
        return f.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    /** 폭발 한 번: 연출 + 반경 안 적에게 피해. soundOn 이 false 면 소리는 생략(연속 폭격용). */
    static void blast(ServerPlayer o, ServerLevel lv, Vec3 pos, double radius, float dmg, boolean soundOn) {
        U.part(lv, ParticleTypes.EXPLOSION, pos.x, pos.y + 0.4, pos.z, 1, 0.2, 0.1, 0.2, 0);
        U.part(lv, ParticleTypes.FLAME, pos.x, pos.y + 0.4, pos.z, 8, 0.5, 0.3, 0.5, 0.08);
        U.part(lv, ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 0.4, pos.z, 4, 0.5, 0.3, 0.5, 0.03);
        if (soundOn) U.snd(lv, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, 0.9f, 1.1f);
        for (LivingEntity e : U.enemies(lv, pos.add(0, 0.5, 0), radius)) U.dmg(o, e, dmg);
    }

    // =====================================================================
    //  C: 지뢰 설치 (일반) / 연쇄 지뢰밭 (각성)
    // =====================================================================
    private static final class Mine {
        Vec3 pos;
        int fuse = -1; // -1 = 대기, 0 이상 = 폭발까지 남은 틱
        boolean done;
    }

    static void mines(ServerPlayer p, PState st, boolean awk) {
        final ServerLevel lv = p.serverLevel();
        final UUID id = p.getUUID();
        kill(MINES, id);
        final float mult = U.mult(p);
        final float dmg = (awk ? 30f : 25f) * mult;
        final double radius = awk ? 3.0 : 2.5;
        final int life = (int) ((awk ? 1800 : 1200) * dur(awk));
        final boolean chain = awk;
        final List<Mine> list = new ArrayList<>();

        Vec3 f = flatLook(p);
        Vec3 r = new Vec3(-f.z, 0, f.x);
        if (!awk) {
            Vec3 base = p.position().add(f.scale(4.0));
            for (int i = -1; i <= 1; i++) {
                Vec3 q = base.add(r.scale(2.0 * i));
                Mine m = new Mine();
                m.pos = ground(lv, q.x, p.getY(), q.z);
                list.add(m);
            }
        } else {
            Vec3 center = p.position().add(f.scale(7.0));
            for (int i = 0; i < 12; i++) {
                double a = RNG.nextDouble() * Math.PI * 2;
                double rr = Math.sqrt(RNG.nextDouble()) * 6.0;
                Mine m = new Mine();
                m.pos = ground(lv, center.x + Math.cos(a) * rr, p.getY(), center.z + Math.sin(a) * rr);
                list.add(m);
            }
        }
        Abilities.act(st, life);
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.PISTON_CONTRACT, 1.0f, 0.8f);

        Zone z = Zone.add(p, p.position(), 0, life, zone -> {
            ServerPlayer o = zone.owner();
            if (o == null || !o.isAlive()) {
                zone.age = zone.life;
                return;
            }
            boolean any = false;
            for (Mine m : list) {
                if (m.done) continue;
                any = true;
                if (zone.age % 10 == 0) {
                    U.part(zone.level, Abilities.dust((zone.age / 10) % 2 == 0 ? 0xFF3333 : 0x661111, 0.9f), m.pos.x, m.pos.y + 0.12, m.pos.z, 1, 0.02, 0, 0.02, 0);
                }
                if (m.fuse < 0 && zone.age >= 20 && zone.age % 2 == 0) {
                    if (!U.enemies(zone.level, m.pos.add(0, 0.4, 0), 1.4).isEmpty()) m.fuse = 0;
                }
                if (m.fuse >= 0) {
                    if (m.fuse > 0) {
                        m.fuse--;
                        continue;
                    }
                    m.done = true;
                    blast(o, zone.level, m.pos, radius, dmg, true);
                    if (chain) {
                        for (Mine n : list) {
                            if (n.done || n.fuse >= 0) continue;
                            if (n.pos.distanceToSqr(m.pos) <= 4.0 * 4.0) n.fuse = 5;
                        }
                    }
                }
            }
            if (!any) zone.age = zone.life;
        });
        MINES.put(id, z);
    }

    // =====================================================================
    //  V: 드론 폭격 (일반)
    // =====================================================================
    static boolean droneStrike(ServerPlayer p) {
        final ServerLevel lv = p.serverLevel();
        final Vec3 target = U.aimPoint(p, 40);
        final Vec3 start = p.position().add(0, 3.0, 0);
        final Vec3 hover = target.add(0, 12, 0);
        final float dmg = 14f * U.mult(p);
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 1.4f);
        U.line(lv, ParticleTypes.END_ROD, p.getEyePosition(), target, 1.5);
        Zone.add(p, target, 4, 80, z -> {
            ServerPlayer o = z.owner();
            if (o == null || !o.isAlive()) {
                z.age = z.life;
                return;
            }
            // 드론 위치: 0~20틱 날아감, 20~44틱 폭탄 투하, 그 뒤 위로 사라짐
            Vec3 d;
            if (z.age < 20) d = start.lerp(hover, z.age / 20.0);
            else if (z.age < 56) d = hover;
            else d = hover.add(0, (z.age - 56) * 1.2, 0);
            U.part(z.level, ParticleTypes.END_ROD, d.x, d.y, d.z, 2, 0.15, 0.05, 0.15, 0);
            U.part(z.level, Abilities.dust(0xFF4444, 1.0f), d.x, d.y - 0.15, d.z, 1, 0.1, 0, 0.1, 0);
            if (z.age % 6 == 0) U.part(z.level, ParticleTypes.SMOKE, d.x, d.y, d.z, 2, 0.2, 0.1, 0.2, 0.01);
            if (z.age % 8 == 0) U.snd(z.level, d.x, d.y, d.z, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.5f, 1.6f);
            // 폭탄 6발 (20, 26, 32, 38, 44, 50)
            if (z.age >= 20 && z.age <= 50 && (z.age - 20) % 6 == 0) {
                final Vec3 hit = target.add((RNG.nextDouble() - 0.5) * 7, 0, (RNG.nextDouble() - 0.5) * 7);
                final Vec3 from = d;
                Zone.add(o, hit, 3, 10, bz -> {
                    ServerPlayer bo = bz.owner();
                    if (bo == null) {
                        bz.age = bz.life;
                        return;
                    }
                    Vec3 q = from.lerp(hit, Math.min(1.0, bz.age / 9.0));
                    U.part(bz.level, ParticleTypes.SMOKE, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
                    U.part(bz.level, Abilities.dust(0x333333, 1.2f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
                    if (bz.age == 9) {
                        blast(bo, bz.level, hit, 3.0, dmg, true);
                        bz.age = bz.life;
                    }
                });
            }
        });
        return true;
    }

    // =====================================================================
    //  V: 드론 편대 (각성)
    // =====================================================================
    static boolean droneSquad(ServerPlayer p) {
        final ServerLevel lv = p.serverLevel();
        final UUID id = p.getUUID();
        kill(DRONES, id);
        final float dmg = 5f * U.mult(p);
        final int life = (int) (400 * dur(true));
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
        Zone z = Zone.add(p, p.position(), 16, life, zone -> {
            ServerPlayer o = zone.owner();
            if (o == null || !o.isAlive()) {
                zone.age = zone.life;
                return;
            }
            Vec3[] pos = new Vec3[3];
            for (int i = 0; i < 3; i++) {
                double a = zone.age * 0.12 + i * Math.PI * 2 / 3;
                pos[i] = o.position().add(Math.cos(a) * 2.6, 2.6 + Math.sin(zone.age * 0.2 + i) * 0.25, Math.sin(a) * 2.6);
                U.part(zone.level, ParticleTypes.END_ROD, pos[i].x, pos[i].y, pos[i].z, 1, 0.05, 0.02, 0.05, 0);
                if (zone.age % 4 == 0) U.part(zone.level, Abilities.dust(0xFFD45A, 0.9f), pos[i].x, pos[i].y - 0.1, pos[i].z, 1, 0.05, 0, 0.05, 0);
            }
            if (zone.age % 10 == 5) {
                List<LivingEntity> near = U.enemies(zone.level, o.position(), 16);
                if (near.isEmpty()) return;
                for (int i = 0; i < 3; i++) {
                    LivingEntity best = null;
                    double bd = Double.MAX_VALUE;
                    for (LivingEntity e : near) {
                        double d = e.distanceToSqr(pos[i].x, pos[i].y, pos[i].z);
                        if (d < bd) {
                            bd = d;
                            best = e;
                        }
                    }
                    if (best == null) continue;
                    Vec3 tp = best.position().add(0, best.getBbHeight() * 0.6, 0);
                    U.line(zone.level, ParticleTypes.CRIT, pos[i], tp, 1.0);
                    U.part(zone.level, ParticleTypes.FLASH, pos[i].x, pos[i].y, pos[i].z, 1, 0, 0, 0, 0);
                    U.dmg(o, best, dmg);
                }
                U.snd(zone.level, o.getX(), o.getY() + 2, o.getZ(), SoundEvents.CROSSBOW_SHOOT, 0.4f, 1.8f);
            }
        });
        DRONES.put(id, z);
        return true;
    }

    // =====================================================================
    //  X: 자동 포탑 (일반)
    // =====================================================================
    static void turret(ServerPlayer p, PState st) {
        final ServerLevel lv = p.serverLevel();
        final UUID id = p.getUUID();
        kill(TURRET, id);
        final float dmg = 6f * U.mult(p);
        final int life = (int) (400 * dur(false));
        Vec3 f = flatLook(p);
        final Vec3 base = ground(lv, p.getX() + f.x * 2.5, p.getY(), p.getZ() + f.z * 2.5);
        Abilities.ultAct(st, life);
        U.snd(lv, base.x, base.y, base.z, SoundEvents.ANVIL_PLACE, 0.8f, 1.2f);
        U.part(lv, ParticleTypes.CRIT, base.x, base.y + 0.5, base.z, 14, 0.4, 0.4, 0.4, 0.2);
        Zone z = Zone.add(p, base, 20, life, zone -> {
            ServerPlayer o = zone.owner();
            if (o == null || !o.isAlive()) {
                zone.age = zone.life;
                return;
            }
            Vec3 muzzle = base.add(0, 1.3, 0);
            if (zone.age % 3 == 0) {
                U.part(zone.level, Abilities.dust(0x9AA0A8, 1.5f), base.x, base.y + 0.3, base.z, 1, 0.15, 0.1, 0.15, 0);
                U.part(zone.level, Abilities.dust(0x9AA0A8, 1.5f), base.x, base.y + 0.8, base.z, 1, 0.1, 0.1, 0.1, 0);
                U.part(zone.level, Abilities.dust(0x55CCFF, 1.1f), muzzle.x, muzzle.y, muzzle.z, 1, 0.05, 0.05, 0.05, 0);
            }
            if (zone.age % 10 == 0) {
                LivingEntity best = null;
                double bd = Double.MAX_VALUE;
                for (LivingEntity e : U.enemies(zone.level, muzzle, 20)) {
                    double d = e.distanceToSqr(muzzle.x, muzzle.y, muzzle.z);
                    if (d < bd) {
                        bd = d;
                        best = e;
                    }
                }
                if (best != null) {
                    Vec3 tp = best.position().add(0, best.getBbHeight() * 0.6, 0);
                    U.line(zone.level, ParticleTypes.CRIT, muzzle, tp, 1.0);
                    U.part(zone.level, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.05, 0.05, 0.05, 0.02);
                    U.snd(zone.level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.CROSSBOW_SHOOT, 0.5f, 1.5f);
                    U.dmg(o, best, dmg);
                }
            }
        });
        TURRET.put(id, z);
    }

    // =====================================================================
    //  X: 궤도 폭격 (각성)
    // =====================================================================
    static void orbital(ServerPlayer p, PState st) {
        final ServerLevel lv = p.serverLevel();
        final Vec3 target = U.aimPoint(p, 40);
        final float dmg = 25f * U.mult(p);
        final double R = 18.0;
        Abilities.ultAct(st, 200);
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, 1.2f, 0.8f);
        Zone.add(p, target, R, 200, z -> {
            ServerPlayer o = z.owner();
            if (o == null || !o.isAlive()) {
                z.age = z.life;
                return;
            }
            // 0~40틱: 경고 표시 (붉은 고리가 점점 좁혀짐)
            if (z.age < 40) {
                if (z.age % 4 == 0) {
                    double rr = R * (1.0 - z.age / 80.0);
                    U.ring(z.level, Abilities.dust(0xFF3333, 1.6f), z.pos, rr, 48, z.pos.y + 0.2);
                    U.part(z.level, ParticleTypes.END_ROD, z.pos.x, z.pos.y + 20, z.pos.z, 3, 0.2, 18, 0.2, 0.01);
                }
                return;
            }
            // 40~200틱: 폭격. 0.5초마다 5곳
            if ((z.age - 40) % 10 == 0) {
                for (int i = 0; i < 5; i++) {
                    double a = RNG.nextDouble() * Math.PI * 2;
                    double rr = Math.sqrt(RNG.nextDouble()) * R;
                    Vec3 g = new Vec3(z.pos.x + Math.cos(a) * rr, z.pos.y, z.pos.z + Math.sin(a) * rr);
                    g = ground(z.level, g.x, z.pos.y + 2, g.z);
                    U.line(z.level, ParticleTypes.END_ROD, g.add(0, 26, 0), g, 2.0);
                    blast(o, z.level, g, 3.0, dmg, i == 0);
                }
            }
        });
    }
}
