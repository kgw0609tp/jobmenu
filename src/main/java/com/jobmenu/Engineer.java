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
    private static final float MINE_SCALE = 1.6f;

    private static final class Mine {
        Vec3 pos;
        int fuse = -1; // -1 = 대기, 0 이상 = 폭발까지 남은 틱
        boolean done;
        Models.M mdl;
        boolean armed;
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
        for (Mine m : list) {
            m.mdl = Models.spawn(lv, Models.MINE, m.pos.add(0, 0.1, 0), 0.05f, false);
            m.mdl.yaw = (float) (RNG.nextDouble() * Math.PI);
            m.mdl.push();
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
                // 설치 연출: 작은 상태에서 커지며 땅에 자리잡는다
                if (zone.age < 6) {
                    m.mdl.scale(MINE_SCALE * (zone.age + 1) / 6f);
                    m.mdl.at(m.pos.add(0, 0.1 * (zone.age + 1) / 6.0, 0));
                    m.mdl.push();
                    if (zone.age == 5) U.part(zone.level, ParticleTypes.CRIT, m.pos.x, m.pos.y + 0.1, m.pos.z, 5, 0.3, 0.05, 0.3, 0.05);
                }
                // 20틱 뒤 가동: 빨간 불이 들어오고 깜빡인다
                if (m.fuse < 0 && zone.age >= 20 && zone.age % 10 == 0) {
                    boolean on = (zone.age / 10) % 2 == 0;
                    m.mdl.cmd = on ? Models.MINE_ARMED : Models.MINE;
                    m.mdl.glow = true;
                    m.mdl.push();
                }
                if (m.fuse < 0 && zone.age >= 20 && zone.age % 2 == 0) {
                    if (!U.enemies(zone.level, m.pos.add(0, 0.4, 0), 1.4).isEmpty()) {
                        m.fuse = 0;
                        // 터지기 직전 튀어 오른다
                        m.mdl.cmd = Models.MINE_ARMED;
                        m.mdl.interp = 3;
                        m.mdl.at(m.pos.add(0, 0.9, 0));
                        m.mdl.push();
                        U.snd(zone.level, m.pos.x, m.pos.y, m.pos.z, SoundEvents.TRIPWIRE_CLICK_ON, 1.0f, 1.6f);
                    }
                }
                if (m.fuse >= 0) {
                    if (m.fuse > 0) {
                        m.fuse--;
                        continue;
                    }
                    m.done = true;
                    m.mdl.remove();
                    blast(o, zone.level, m.pos, radius, dmg, true);
                    if (chain) {
                        for (Mine n : list) {
                            if (n.done || n.fuse >= 0) continue;
                            if (n.pos.distanceToSqr(m.pos) <= 4.0 * 4.0) {
                                n.fuse = 5;
                                n.mdl.cmd = Models.MINE_ARMED;
                                n.mdl.glow = true;
                                n.mdl.push();
                            }
                        }
                    }
                }
            }
            if (!any) zone.age = zone.life;
        });
        z.end = () -> {
            for (Mine m : list) if (m.mdl != null) m.mdl.remove();
        };
        MINES.put(id, z);
    }

    // =====================================================================
    //  V: 드론 폭격 (일반)
    // =====================================================================
    private static final float DRONE_SCALE = 1.1f;
    private static final double ROTOR_UP = 2.8 / 16.0 * DRONE_SCALE;

    /** 드론 본체와 프로펠러를 같이 움직인다. */
    private static void placeDrone(Models.M body, Models.M rotor, Vec3 d, Vec3 faceDir, float tilt, float spin) {
        body.at(d).faceFlat(faceDir);
        body.pitch = tilt;
        body.push();
        rotor.at(d.add(0, ROTOR_UP, 0));
        rotor.yaw = body.yaw;
        rotor.pitch = tilt;
        rotor.spin = spin;
        rotor.push();
    }

    static boolean droneStrike(ServerPlayer p) {
        final ServerLevel lv = p.serverLevel();
        final Vec3 target = U.aimPoint(p, 40);
        final Vec3 start = p.position().add(0, 3.0, 0);
        final Vec3 hover = target.add(0, 12, 0);
        final float dmg = 14f * U.mult(p);
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 1.4f);
        U.line(lv, ParticleTypes.END_ROD, p.getEyePosition(), target, 1.5);
        final Models.M body = Models.spawn(lv, Models.DRONE, start, DRONE_SCALE, false);
        final Models.M rotor = Models.spawn(lv, Models.ROTOR, start.add(0, ROTOR_UP, 0), DRONE_SCALE, false);
        final Vec3 fwd = new Vec3(target.x - start.x, 0, target.z - start.z);
        Zone z = Zone.add(p, target, 4, 80, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null || !o.isAlive()) {
                zn.age = zn.life;
                return;
            }
            // 드론 위치: 0~20틱 날아감, 20~56틱 폭탄 투하, 그 뒤 위로 사라짐
            Vec3 d;
            float tilt;
            if (zn.age < 20) {
                d = start.lerp(hover, zn.age / 20.0);
                tilt = 0.35f;
            } else if (zn.age < 56) {
                d = hover.add(0, Math.sin(zn.age * 0.3) * 0.12, 0);
                tilt = 0f;
            } else {
                d = hover.add(0, (zn.age - 56) * 1.2, 0);
                tilt = -0.4f;
            }
            placeDrone(body, rotor, d, fwd, tilt, zn.age * 1.3f);
            if (zn.age % 6 == 0) U.part(zn.level, ParticleTypes.SMOKE, d.x, d.y, d.z, 1, 0.2, 0.1, 0.2, 0.01);
            if (zn.age % 8 == 0) U.snd(zn.level, d.x, d.y, d.z, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.5f, 1.6f);
            // 폭탄 6발 (20, 26, 32, 38, 44, 50)
            if (zn.age >= 20 && zn.age <= 50 && (zn.age - 20) % 6 == 0) {
                final Vec3 hit = target.add((RNG.nextDouble() - 0.5) * 7, 0, (RNG.nextDouble() - 0.5) * 7);
                final Vec3 from = d.add(0, -0.3, 0);
                final Models.M bomb = Models.spawn(zn.level, Models.BOMB, from, 1.4f, false);
                bomb.interp = 1;
                U.snd(zn.level, d.x, d.y, d.z, SoundEvents.PISTON_EXTEND, 0.6f, 1.8f);
                Zone bz = Zone.add(o, hit, 3, 10, b -> {
                    ServerPlayer bo = b.owner();
                    if (bo == null) {
                        b.age = b.life;
                        return;
                    }
                    double t = Math.min(1.0, b.age / 9.0);
                    Vec3 q = from.lerp(hit, t * t * 0.6 + t * 0.4);
                    bomb.at(q).face(hit.subtract(q).add(0, -0.01, 0));
                    bomb.pitch = Math.max(bomb.pitch, 0.9f);
                    bomb.push();
                    U.part(b.level, ParticleTypes.SMOKE, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
                    if (b.age == 9) {
                        bomb.remove();
                        blast(bo, b.level, hit, 3.0, dmg, true);
                        b.age = b.life;
                    }
                });
                bz.end = bomb::remove;
            }
        });
        z.end = () -> {
            U.part(lv, ParticleTypes.POOF, hover.x, hover.y + 30, hover.z, 1, 0, 0, 0, 0);
            Models.removeAll(body, rotor);
        };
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
        final Models.M[] bodies = new Models.M[3];
        final Models.M[] rotors = new Models.M[3];
        for (int i = 0; i < 3; i++) {
            bodies[i] = Models.spawn(lv, Models.DRONE_A, p.position().add(0, 2.6, 0), DRONE_SCALE, false);
            rotors[i] = Models.spawn(lv, Models.ROTOR_A, p.position().add(0, 2.6 + ROTOR_UP, 0), DRONE_SCALE, false);
        }
        Zone z = Zone.add(p, p.position(), 16, life, zone -> {
            ServerPlayer o = zone.owner();
            if (o == null || !o.isAlive()) {
                zone.age = zone.life;
                return;
            }
            Vec3[] pos = new Vec3[3];
            Vec3[] aim = new Vec3[3];
            for (int i = 0; i < 3; i++) {
                double a = zone.age * 0.12 + i * Math.PI * 2 / 3;
                pos[i] = o.position().add(Math.cos(a) * 2.6, 2.6 + Math.sin(zone.age * 0.2 + i) * 0.25, Math.sin(a) * 2.6);
                if (zone.age % 4 == 0) U.part(zone.level, Abilities.dust(0xFFD45A, 0.9f), pos[i].x, pos[i].y - 0.1, pos[i].z, 1, 0.05, 0, 0.05, 0);
            }
            if (zone.age % 10 == 5) {
                List<LivingEntity> near = U.enemies(zone.level, o.position(), 16);
                if (!near.isEmpty()) {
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
                        aim[i] = tp.subtract(pos[i]);
                        U.line(zone.level, ParticleTypes.CRIT, pos[i], tp, 1.0);
                        U.part(zone.level, ParticleTypes.FLASH, pos[i].x, pos[i].y, pos[i].z, 1, 0, 0, 0, 0);
                        U.dmg(o, best, dmg);
                    }
                    U.snd(zone.level, o.getX(), o.getY() + 2, o.getZ(), SoundEvents.CROSSBOW_SHOOT, 0.4f, 1.8f);
                }
            }
            for (int i = 0; i < 3; i++) {
                double a = zone.age * 0.12 + i * Math.PI * 2 / 3;
                Vec3 face = aim[i] != null ? aim[i] : new Vec3(-Math.sin(a), 0, Math.cos(a));
                placeDrone(bodies[i], rotors[i], pos[i], face, aim[i] != null ? 0.3f : 0.1f, zone.age * 1.3f + i);
            }
        });
        z.end = () -> {
            Models.removeAll(bodies);
            Models.removeAll(rotors);
        };
        DRONES.put(id, z);
        return true;
    }

    // =====================================================================
    //  X: 자동 포탑 (일반)
    // =====================================================================
    private static final float TURRET_SCALE = 1.4f;
    private static final int DEPLOY = 8;

    static void turret(ServerPlayer p, PState st) {
        final ServerLevel lv = p.serverLevel();
        final UUID id = p.getUUID();
        kill(TURRET, id);
        final float dmg = 6f * U.mult(p);
        final int active = (int) (400 * dur(false));
        Vec3 f = flatLook(p);
        final Vec3 base = ground(lv, p.getX() + f.x * 2.5, p.getY(), p.getZ() + f.z * 2.5);
        Abilities.ultAct(st, active);
        U.snd(lv, base.x, base.y, base.z, SoundEvents.ANVIL_PLACE, 0.8f, 1.2f);
        U.part(lv, ParticleTypes.CRIT, base.x, base.y + 0.5, base.z, 14, 0.4, 0.4, 0.4, 0.2);
        final float S = TURRET_SCALE;
        final double baseY = 8.0 / 16.0 * S;
        final double pivotY = 11.0 / 16.0 * S;
        final Models.M tBase = Models.spawn(lv, Models.TURRET_BASE, base.add(0, baseY, 0), 0.05f, false);
        final Models.M tHead = Models.spawn(lv, Models.TURRET_HEAD, base.add(0, pivotY * 0.3, 0), 0.05f, false);
        tBase.yaw = (float) Math.atan2(f.x, f.z);
        tHead.faceFlat(f);
        tBase.push();
        tHead.push();
        final Vec3[] dir = {f};
        final LivingEntity[] cur = {null};
        final int total = active + DEPLOY;
        Zone z = Zone.add(p, base, 20, total, zone -> {
            ServerPlayer o = zone.owner();
            if (o == null || !o.isAlive()) {
                zone.age = zone.life;
                return;
            }
            // 설치(펼치기) / 철수(접기) 연출
            float k = 1f;
            if (zone.age < DEPLOY) k = (zone.age + 1f) / DEPLOY;
            else if (zone.age >= active) k = Math.max(0.05f, 1f - (zone.age - active + 1f) / DEPLOY);
            tBase.scale(S * k);
            tBase.at(base.add(0, baseY * k, 0));
            tBase.push();
            Vec3 pivot = base.add(0, pivotY * k, 0);
            boolean working = zone.age >= DEPLOY && zone.age < active;
            if (working && zone.age % 5 == 0) {
                LivingEntity best = null;
                double bd = Double.MAX_VALUE;
                for (LivingEntity e : U.enemies(zone.level, pivot, 20)) {
                    double d = e.distanceToSqr(pivot.x, pivot.y, pivot.z);
                    if (d < bd) {
                        bd = d;
                        best = e;
                    }
                }
                cur[0] = best;
            }
            if (working) {
                if (cur[0] != null && cur[0].isAlive()) {
                    Vec3 tp = cur[0].position().add(0, cur[0].getBbHeight() * 0.6, 0);
                    dir[0] = tp.subtract(pivot).normalize();
                    tHead.interp = 3;
                } else {
                    double a = zone.age * 0.05;
                    dir[0] = new Vec3(Math.sin(a), -0.05, Math.cos(a)).normalize();
                    tHead.interp = 4;
                }
            }
            tHead.scale(S * k);
            tHead.at(pivot);
            tHead.face(dir[0]);
            tHead.back = 0f;
            Vec3 muzzle = pivot.add(dir[0].scale(14.0 / 16.0 * S));
            if (working && zone.age % 10 == 0 && cur[0] != null && cur[0].isAlive()) {
                Vec3 tp = cur[0].position().add(0, cur[0].getBbHeight() * 0.6, 0);
                U.line(zone.level, ParticleTypes.CRIT, muzzle, tp, 1.0);
                U.part(zone.level, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.05, 0.05, 0.05, 0.02);
                U.part(zone.level, ParticleTypes.FLASH, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
                U.snd(zone.level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.CROSSBOW_SHOOT, 0.5f, 1.5f);
                U.dmg(o, cur[0], dmg);
                tHead.back = 0.22f * S;
                tHead.interp = 1;
            }
            tHead.push();
        });
        z.end = () -> {
            U.part(lv, ParticleTypes.POOF, base.x, base.y + 0.4, base.z, 6, 0.3, 0.2, 0.3, 0.02);
            Models.removeAll(tBase, tHead);
        };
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
        final Vec3 satPos = target.add(0, 34, 0);
        final Models.M sat = Models.spawn(lv, Models.SATELLITE, satPos, 0.1f, true);
        Zone z = Zone.add(p, target, R, 200, zn -> {
            ServerPlayer o = zn.owner();
            if (o == null || !o.isAlive()) {
                zn.age = zn.life;
                return;
            }
            // 위성: 하늘에서 커지며 나타나 천천히 돈다
            sat.scale(3.0f * Math.min(1f, (zn.age + 1) / 20f));
            sat.at(satPos.add(0, Math.sin(zn.age * 0.1) * 0.4, 0));
            sat.yaw = zn.age * 0.04f;
            sat.interp = 2;
            sat.push();
            // 0~40틱: 경고 표시 (붉은 고리가 점점 좁혀짐)
            if (zn.age < 40) {
                if (zn.age % 4 == 0) {
                    double rr = R * (1.0 - zn.age / 80.0);
                    U.ring(zn.level, Abilities.dust(0xFF3333, 1.6f), zn.pos, rr, 48, zn.pos.y + 0.2);
                    U.part(zn.level, ParticleTypes.END_ROD, zn.pos.x, zn.pos.y + 20, zn.pos.z, 3, 0.2, 18, 0.2, 0.01);
                }
                return;
            }
            // 40~200틱: 폭격. 0.5초마다 5곳. 위성에서 빛기둥이 떨어진다
            if ((zn.age - 40) % 10 == 0) {
                for (int i = 0; i < 5; i++) {
                    double a = RNG.nextDouble() * Math.PI * 2;
                    double rr = Math.sqrt(RNG.nextDouble()) * R;
                    Vec3 g0 = new Vec3(zn.pos.x + Math.cos(a) * rr, zn.pos.y, zn.pos.z + Math.sin(a) * rr);
                    final Vec3 g = ground(zn.level, g0.x, zn.pos.y + 2, g0.z);
                    final boolean sound = i == 0;
                    final Vec3 top = g.add(0, 28, 0);
                    final Models.M rod = Models.spawn(zn.level, Models.ROD, top, 1f, true);
                    rod.scale(1.0f, 1.0f, 2.2f);
                    rod.face(new Vec3(0, -1, 0));
                    rod.interp = 1;
                    U.snd(zn.level, top.x, top.y - 20, top.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.4f, 0.6f);
                    Zone rz = Zone.add(o, g, 3, 7, r -> {
                        ServerPlayer ro = r.owner();
                        if (ro == null) {
                            r.age = r.life;
                            return;
                        }
                        if (r.age < 5) {
                            rod.at(top.lerp(g.add(0, 1.8, 0), (r.age + 1) / 5.0));
                            rod.push();
                        } else if (r.age == 5) {
                            rod.remove();
                            blast(ro, r.level, g, 3.0, dmg, sound);
                            r.age = r.life;
                        }
                    });
                    rz.end = rod::remove;
                }
            }
        });
        z.end = () -> {
            U.part(lv, ParticleTypes.END_ROD, satPos.x, satPos.y, satPos.z, 12, 1.0, 1.0, 1.0, 0.1);
            sat.remove();
        };
    }
}
