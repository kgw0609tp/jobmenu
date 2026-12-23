package com.jobmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.level.BlockEvent;

/** 스킬(C)과 궁극기(X)의 발동. 지속 효과의 틱 처리는 AbilityTick, 이벤트 처리는 AbilityEvents. */
public final class Abilities {
    private Abilities() {}

    public static final int COOLDOWN = 6000; // C 스킬 5분
    public static final int PARRY_COOLDOWN = 600; // 검사 패링 30초
    public static final int V_COOLDOWN = 12000; // V 스킬 10분
    public static final int ULT_NEED = 20; // 궁극기 게이지(V 스킬 사용 횟수)

    /** C 스킬 쿨타임. 검사(7)의 패링만 30초. */
    public static int skillCd(int id) {
        return id == 7 ? PARRY_COOLDOWN : COOLDOWN;
    }
    public static final UUID KB_UUID = UUID.fromString("7c1e4e0a-2f6b-4a55-9d0e-1a2b3c4d5e01");
    public static final UUID AS_UUID = UUID.fromString("7c1e4e0a-2f6b-4a55-9d0e-1a2b3c4d5e02");
    static final Random RNG = new Random();

    // =====================================================================
    //  입구
    // =====================================================================
    public static void useSkill(ServerPlayer p) {
        int id = ScoreUtil.get(p, "job_id");
        if (Jobs.idx(id) < 0) {
            U.bar(p, "직업이 없습니다. /직업 으로 선택하세요.");
            return;
        }
        int cd = ScoreUtil.get(p, "job_cd");
        if (cd > 0) {
            U.bar(p, "[스킬] 쿨타임 중입니다. (" + (cd / 20 + 1) + "초)");
            return;
        }
        PState st = PState.of(p.getUUID());
        if (st.jobId != id) {
            AbilityTick.reset(p, st);
            st.jobId = id;
        }
        if (!castSkill(p, st, id)) return;
        ScoreUtil.set(p, "job_cd", skillCd(id));
        U.bar(p, "◆ " + Jobs.skillName(id) + " 발동!");
    }

    /** 세 번째 스킬(V). 쓸 때마다 궁극기 게이지가 1 오른다. */
    public static void useSkillV(ServerPlayer p) {
        int id = ScoreUtil.get(p, "job_id");
        if (Jobs.idx(id) < 0) {
            U.bar(p, "직업이 없습니다. /직업 으로 선택하세요.");
            return;
        }
        if (p.getServer() != null) ScoreUtil.ensure(p.getServer());
        int cd = ScoreUtil.get(p, "job_cdv");
        if (cd > 0) {
            U.bar(p, "[V 스킬] 쿨타임 중입니다. (" + (cd / 20 + 1) + "초)");
            return;
        }
        PState st = PState.of(p.getUUID());
        if (st.jobId != id) {
            AbilityTick.reset(p, st);
            st.jobId = id;
        }
        if (!SubSkills.cast(p, st, id)) return;
        castFx(p, id, 1);
        ScoreUtil.set(p, "job_cdv", V_COOLDOWN);
        int cnt = ScoreUtil.get(p, "skill_count");
        if (cnt < ULT_NEED) {
            ScoreUtil.set(p, "skill_count", cnt + 1);
            if (cnt + 1 == ULT_NEED) {
                p.sendSystemMessage(Component.literal("[궁극기] 에너지가 가득 찼습니다! (X 키로 궁극기 사용 가능)"));
                Fx.ready(p);
            }
        }
        U.bar(p, "◆ " + Jobs.vSkillName(id) + " 발동!");
    }

    public static void useUlt(ServerPlayer p) {
        int id = ScoreUtil.get(p, "job_id");
        if (Jobs.idx(id) < 0) return;
        int cnt = ScoreUtil.get(p, "skill_count");
        if (cnt < ULT_NEED) {
            U.bar(p, "[궁극기] 에너지가 부족합니다. V 스킬을 더 쓰세요. (" + cnt + "/" + ULT_NEED + ")");
            return;
        }
        PState st = PState.of(p.getUUID());
        if (st.jobId != id) {
            AbilityTick.reset(p, st);
            st.jobId = id;
        }
        if (!castUlt(p, st, id)) return;
        ScoreUtil.set(p, "skill_count", 0);
        U.bar(p, "★ " + Jobs.ultName(id) + "!");
    }

    // =====================================================================
    //  공용 도구
    // =====================================================================
    static ParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), size);
    }

    static void act(PState st, int ticks) {
        st.skillLeft = ticks;
        st.skillTotal = ticks;
    }

    static void ultAct(PState st, int ticks) {
        st.ultLeft = ticks;
        st.ultTotal = ticks;
    }

    /** 시전 연출: 직업별 고유 이펙트와 소리 (Fx). */
    static void castFx(ServerPlayer p, int id, boolean ult) {
        Fx.cast(p, id, ult);
    }

    /** slot: 0 = C, 1 = V, 2 = X. */
    static void castFx(ServerPlayer p, int id, int slot) {
        Fx.cast(p, id, slot);
    }

    static void setKb(ServerPlayer p, boolean on) {
        AttributeInstance a = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (a == null) return;
        a.removeModifier(KB_UUID);
        if (on) a.addTransientModifier(new AttributeModifier(KB_UUID, "jm_kb", 1.0, AttributeModifier.Operation.ADDITION));
    }

    static void shell(ServerPlayer o, ServerLevel lv, Vec3 pos, double radius, float dmg) {
        U.part(lv, ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.5, pos.z, 1, 0, 0, 0, 0);
        U.part(lv, ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 0.5, pos.z, 12, 0.8, 0.5, 0.8, 0.05);
        U.part(lv, ParticleTypes.FLAME, pos.x, pos.y + 0.5, pos.z, 18, 1.0, 0.4, 1.0, 0.1);
        U.snd(lv, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, 1.2f, 0.9f);
        for (LivingEntity e : U.enemies(lv, pos, radius)) U.dmg(o, e, dmg);
    }

    static void drop(ServerLevel lv, Vec3 c, ItemStack s) {
        ItemEntity ie = new ItemEntity(lv, c.x, c.y + 1.0, c.z, s);
        ie.setDeltaMovement((RNG.nextDouble() - 0.5) * 0.5, 0.4 + RNG.nextDouble() * 0.3, (RNG.nextDouble() - 0.5) * 0.5);
        lv.addFreshEntity(ie);
    }

    static void cleanse(LivingEntity t) {
        for (MobEffectInstance e : new ArrayList<>(t.getActiveEffects())) {
            if (!e.getEffect().isBeneficial()) t.removeEffect(e.getEffect());
        }
    }

    // =====================================================================
    //  스킬 (C)
    // =====================================================================
    private static boolean castSkill(ServerPlayer p, PState st, int id) {
        ServerLevel lv = p.serverLevel();
        st.skillJob = id;
        switch (id) {
            case 1: // 군인 - 전술 사격
                act(st, 600);
                st.lastAmmo = -1;
                U.eff(p, MobEffects.MOVEMENT_SPEED, 600, 1);
                break;
            case 9: // 공병 - 지뢰 설치
                Engineer.mines(p, st, false);
                break;
            case 19: // 프로메테우스 - 연쇄 지뢰밭
                Engineer.mines(p, st, true);
                break;
            case 11: // 아레스 - 전쟁의 광기
                act(st, 600);
                st.lastAmmo = -1;
                st.stacks = 0;
                st.stackDecay = 0;
                break;
            case 2: // 저격수 - 정조준
                act(st, 600);
                st.lastAmmo = -1;
                st.still = 0;
                break;
            case 12: // 아폴론 - 태양의 눈
                act(st, 400);
                st.lastAmmo = -1;
                st.beamCd = 0;
                break;
            case 3:
                medicSkill(p);
                break;
            case 13: // 아스클레피오스 - 생명의 손길
                act(st, 600);
                break;
            case 4: // 탱커 - 방패 올리기
                act(st, 300);
                setKb(p, true);
                break;
            case 14: // 아틀라스 - 티탄의 갑주
                if (p.getHealth() <= 4f) {
                    U.bar(p, "체력이 너무 낮아 발동할 수 없습니다.");
                    return false;
                }
                act(st, 400);
                setKb(p, true);
                break;
            case 5: // 농부 - 자급자족
                act(st, 1200);
                break;
            case 15: // 데메테르 - 풍요의 대지
                act(st, 600);
                st.lastPatch = null;
                break;
            case 6: // 암살자 - 은신 기동
                act(st, 300);
                U.effQ(p, MobEffects.INVISIBILITY, 300, 0);
                ScoreUtil.set(p, "stealth_time", 300);
                break;
            case 16: // 타나토스 - 죽음의 그림자
                act(st, 400);
                break;
            case 7: // 검사 - 패링
                act(st, 200);
                st.parryCd = 0;
                break;
            case 17: // 티르 - 전신의 검기
                act(st, 400);
                st.stacks = 0;
                st.stackDecay = 0;
                break;
            case 8: // 광부 - 자원 탐지
                act(st, 800);
                st.scanCd = 0;
                U.eff(p, MobEffects.DIG_SPEED, 800, 3);
                break;
            case 18: // 헤파이스토스 - 신화의 대장간
                ForgeMenu.open(p);
                break;
            default:
                return false;
        }
        castFx(p, id, false);
        return true;
    }

    private static void medicSkill(ServerPlayer p) {
        MinecraftServer sv = p.getServer();
        ServerLevel lv = p.serverLevel();
        ServerPlayer best = p;
        float bestRatio = p.getHealth() / p.getMaxHealth();
        for (ServerPlayer a : U.alliesAt(sv, lv, p.position(), 8)) {
            float r = a.getHealth() / a.getMaxHealth();
            if (r < bestRatio) {
                bestRatio = r;
                best = a;
            }
        }
        best.heal(20f);
        cleanse(best);
        U.part(lv, ParticleTypes.HEART, best.getX(), best.getY() + 1.2, best.getZ(), 10, 0.5, 0.5, 0.5, 0.05);
        U.part(lv, ParticleTypes.HAPPY_VILLAGER, best.getX(), best.getY() + 1.0, best.getZ(), 16, 0.5, 0.6, 0.5, 0.05);
        U.snd(lv, best.getX(), best.getY(), best.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.3f);
        Anim.rise(p, lv, best.position().add(0, 2.3, 0), Models.MEDCROSS, 0.9f, 1.2, 24, true);
        if (best != p) best.sendSystemMessage(Component.literal("[의사] " + p.getGameProfile().getName() + " 님이 응급 처치를 해주었습니다."));
    }

    // =====================================================================
    //  궁극기 (X)
    // =====================================================================
    private static boolean castUlt(ServerPlayer p, PState st, int id) {
        final ServerLevel lv = p.serverLevel();
        final MinecraftServer sv = p.getServer();
        final float mult = U.mult(p);
        final Vec3 c = p.position();
        switch (id) {
            case 9: // 공병 - 자동 포탑
                Engineer.turret(p, st);
                break;
            case 19: // 프로메테우스 - 궤도 폭격
                Engineer.orbital(p, st);
                break;
            case 1: { // 지원 폭격
                final Vec3 target = U.aimPoint(p, 40);
                ultAct(st, 100);
                final float dmg = 30f * mult;
                U.snd(lv, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, 2f, 0.6f);
                Anim.jetPass(p, target, 100);
                Zone.add(p, target, 7, 100, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 4 == 0) U.part(z.level, ParticleTypes.CAMPFIRE_COSY_SMOKE, z.pos.x, z.pos.y + 1, z.pos.z, 2, 0.1, 6.0, 0.1, 0.01);
                    if (z.age % 3 == 0) U.ring(z.level, dust(0xFF5555, 1.4f), z.pos, 7, 40, z.pos.y + 0.2);
                    if (z.age >= 20 && z.age % 8 == 4) {
                        Vec3 s = z.pos.add((RNG.nextDouble() - 0.5) * 12, 0, (RNG.nextDouble() - 0.5) * 12);
                        Anim.shellFall(o, z.level, s, 3.5, dmg, false);
                    }
                });
                break;
            }
            case 11: { // 아레스의 강림
                ultAct(st, 300);
                final float dmg = 25f * mult;
                for (ServerPlayer a : U.alliesAt(sv, lv, c, 20)) {
                    U.eff(a, MobEffects.DAMAGE_BOOST, 300, 3);
                    U.eff(a, MobEffects.DAMAGE_RESISTANCE, 300, 0);
                    U.ring(lv, dust(0xFFAA00, 1.2f), a.position(), 1.2, 16, a.getY() + 0.1);
                }
                U.snd(lv, c.x, c.y, c.z, SoundEvents.WARDEN_ROAR, 1.5f, 0.9f);
                Zone.add(p, c, 14, 100, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 5 == 0) {
                        for (int i = 0; i < 2; i++) {
                            Vec3 s = z.pos.add((RNG.nextDouble() - 0.5) * 28, 0, (RNG.nextDouble() - 0.5) * 28);
                            U.line(z.level, ParticleTypes.FLAME, s.add(0, 22, 0), s, 0.9);
                            Anim.shellFall(o, z.level, s, 3.5, dmg, true);
                        }
                    }
                });
                break;
            }
            case 2: { // 헤드샷
                LivingEntity t = U.rayEntity(p, 80, 0.4);
                if (t == null) {
                    U.bar(p, "조준선 위에 대상이 없습니다.");
                    return false;
                }
                U.trueDmg(p, t, 150f * mult);
                Vec3 a = p.getEyePosition().add(0, -0.2, 0);
                Vec3 b = t.position().add(0, t.getBbHeight() * 0.9, 0);
                U.line(lv, ParticleTypes.CRIT, a, b, 0.4);
                U.line(lv, ParticleTypes.END_ROD, a, b, 1.0);
                Anim.bullet(p, a, b, 1.6f);
                U.part(lv, ParticleTypes.FLASH, b.x, b.y, b.z, 1, 0, 0, 0, 0);
                U.part(lv, ParticleTypes.EXPLOSION, b.x, b.y, b.z, 3, 0.3, 0.3, 0.3, 0);
                U.snd(lv, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 1.6f);
                ultAct(st, 10);
                break;
            }
            case 12: { // 심판의 광선
                ultAct(st, 20);
                U.snd(lv, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, 2f, 0.7f);
                final float dmg = 120f * mult;
                final Models.M sun = Models.spawn(lv, Models.SUN, p.getEyePosition(), 1.3f, true);
                final Models.M beamM = Models.spawn(lv, Models.BEAM, p.getEyePosition(), 0.1f, true);
                Zone sz = Zone.add(p, c, 0, 20, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    Vec3 s = o.getEyePosition().add(0, -0.25, 0);
                    Vec3 d = o.getLookAngle();
                    Vec3 e = s.add(d.scale(65));
                    // 등 뒤에 태양 후광이 돌고, 광선 모델이 앞으로 뻗는다
                    sun.at(s.add(0, 0.9, 0).subtract(d.scale(1.2))).face(d);
                    sun.roll = z.age * 0.3f;
                    sun.interp = 1;
                    sun.push();
                    float th = z.age >= 19 ? 2.4f : 0.18f;
                    beamM.at(s.add(d.scale(1.5 + 31.75))).face(d).scale(th, th, 63.5f / 16f);
                    beamM.interp = 1;
                    beamM.push();
                    if (z.age < 19) {
                        U.line(z.level, dust(0xFFFF55, 1.0f), s.add(d.scale(1.5)), e, 3.0);
                        U.part(z.level, ParticleTypes.END_ROD, s.x + d.x * 1.5, s.y + d.y * 1.5, s.z + d.z * 1.5, 3, 0.2, 0.2, 0.2, 0.05);
                    } else {
                        U.line(z.level, ParticleTypes.END_ROD, s.add(d.scale(1.5)), e, 0.5);
                        U.line(z.level, dust(0xFFFFAA, 2.2f), s.add(d.scale(1.5)), e, 0.5);
                        U.snd(z.level, o.getX(), o.getY(), o.getZ(), SoundEvents.WARDEN_SONIC_BOOM, 1.5f, 1.2f);
                        for (LivingEntity le : U.enemiesOnLine(z.level, s, e, 1.5)) {
                            U.dmg(o, le, dmg);
                            U.line(z.level, ParticleTypes.END_ROD, le.position(), le.position().add(0, 25, 0), 1.0);
                        }
                    }
                });
                sz.end = () -> Models.removeAll(sun, beamM);
                break;
            }
            case 3: { // 아드레날린 투여
                ultAct(st, 300);
                Anim.syringe(p, c);
                Zone.add(p, c, 32, 300, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 20 == 0) {
                        for (ServerPlayer a : U.alliesAt(z.server, o.serverLevel(), o.position(), 32)) {
                            U.eff(a, MobEffects.REGENERATION, 60, 1);
                            U.eff(a, MobEffects.MOVEMENT_SPEED, 60, 1);
                            a.heal(2f);
                            U.part(o.serverLevel(), ParticleTypes.HEART, a.getX(), a.getY() + 1.4, a.getZ(), 3, 0.4, 0.3, 0.4, 0.02);
                            Anim.rise(o, o.serverLevel(), a.position().add(0, 2.3, 0), Models.MEDCROSS, 0.6f, 0.9, 20, true);
                        }
                    }
                });
                break;
            }
            case 13: { // 기적의 소생
                reviveAll(p);
                ultAct(st, 160);
                for (ServerPlayer a : U.alliesAt(sv, lv, c, 32)) {
                    PState.of(a.getUUID()).immortal = 160;
                    U.eff(a, MobEffects.REGENERATION, 160, 2);
                    U.part(lv, ParticleTypes.TOTEM_OF_UNDYING, a.getX(), a.getY() + 1, a.getZ(), 30, 0.5, 0.8, 0.5, 0.3);
                }
                PState.of(p.getUUID()).immortal = 160;
                U.snd(lv, c.x, c.y, c.z, SoundEvents.TOTEM_USE, 1.5f, 1f);
                Anim.staff(p);
                Anim.ringBurst(p, lv, c, 32, Models.RING_G, 24);
                break;
            }
            case 4: { // 도발의 함성
                ultAct(st, 200);
                U.eff(p, MobEffects.DAMAGE_RESISTANCE, 200, 1);
                p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 12f));
                U.snd(lv, c.x, c.y, c.z, SoundEvents.RAVAGER_ROAR, 1.5f, 0.7f);
                Anim.banner(p, 200);
                Zone.add(p, c, 12, 200, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 10 == 0) {
                        U.ring(z.level, dust(0x5555FF, 1.5f), o.position(), 12, 48, o.getY() + 0.2);
                        for (LivingEntity e : U.enemies(z.level, o.position(), 12)) {
                            if (e instanceof Mob m) m.setTarget(o);
                            U.part(z.level, ParticleTypes.ANGRY_VILLAGER, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 1, 0.1, 0.1, 0.1, 0);
                        }
                    }
                });
                break;
            }
            case 14: { // 천공의 결계
                ultAct(st, 200);
                U.snd(lv, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, 2f, 0.6f);
                Anim.pillars(p, c, 10, 200);
                Zone.add(p, c, 10, 200, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 4 == 0) {
                        U.ring(z.level, dust(0x7777FF, 1.8f), z.pos, 10, 60, z.pos.y + 0.2);
                        U.ring(z.level, dust(0x7777FF, 1.8f), z.pos, 10, 60, z.pos.y + 3.5);
                        U.part(z.level, ParticleTypes.ENCHANT, z.pos.x, z.pos.y + 1, z.pos.z, 20, 4, 2, 4, 0.5);
                    }
                    if (z.age % 8 == 0) {
                        for (LivingEntity e : U.enemies(z.level, z.pos, 10)) {
                            U.eff(e, MobEffects.MOVEMENT_SLOWDOWN, 30, 9);
                            U.eff(e, MobEffects.WEAKNESS, 30, 3);
                            if (e instanceof Mob m) m.setTarget(null);
                        }
                        for (ServerPlayer a : U.alliesAt(z.server, z.level, z.pos, 10)) {
                            U.eff(a, MobEffects.DAMAGE_RESISTANCE, 30, 4);
                            PState.of(a.getUUID()).immortal = Math.max(PState.of(a.getUUID()).immortal, 12);
                        }
                    }
                });
                break;
            }
            case 5: { // 가시덤불 덫
                ultAct(st, 400);
                final Vec3 target = U.aimPoint(p, 8);
                final float dmg = 8f * mult;
                U.snd(lv, target.x, target.y, target.z, SoundEvents.BONE_MEAL_USE, 1.5f, 0.8f);
                Anim.thorns(p, target, 5, 400);
                Zone.add(p, target, 5, 400, z -> {
                    if (z.age % 5 == 0) {
                        U.ring(z.level, ParticleTypes.COMPOSTER, z.pos, 5, 30, z.pos.y + 0.1);
                        U.part(z.level, ParticleTypes.HAPPY_VILLAGER, z.pos.x, z.pos.y + 0.3, z.pos.z, 8, 2.5, 0.2, 2.5, 0.01);
                    }
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 10 == 0) {
                        for (LivingEntity e : U.enemies(z.level, z.pos, 5)) U.eff(e, MobEffects.MOVEMENT_SLOWDOWN, 25, 9);
                    }
                    if (z.age % 20 == 10) {
                        for (LivingEntity e : U.enemies(z.level, z.pos, 5)) {
                            U.dmg(o, e, dmg);
                            U.part(z.level, ParticleTypes.CRIMSON_SPORE, e.getX(), e.getY() + 0.5, e.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
                        }
                    }
                });
                break;
            }
            case 15: { // 대지의 분노
                ultAct(st, 40);
                final float dmg = 20f * mult;
                U.snd(lv, c.x, c.y, c.z, SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.6f);
                Anim.ringBurst(p, lv, c, 12, Models.RING_N, 16);
                int spikes = 0;
                for (LivingEntity e : U.enemies(lv, c, 12)) {
                    if (spikes++ < 10) Anim.spike(p, e.position());
                    U.dmg(p, e, dmg);
                    e.setDeltaMovement(0, 1.1, 0);
                    e.hurtMarked = true;
                    U.eff(e, MobEffects.LEVITATION, 50, 0);
                    U.eff(e, MobEffects.MOVEMENT_SLOWDOWN, 80, 4);
                    for (double y = 0; y < 4; y += 0.5) {
                        U.part(lv, ParticleTypes.COMPOSTER, e.getX(), e.getY() + y, e.getZ(), 2, 0.3, 0, 0.3, 0.02);
                    }
                }
                for (ServerPlayer a : U.alliesAt(sv, lv, c, 12)) {
                    U.eff(a, MobEffects.REGENERATION, 200, 2);
                }
                for (int i = 0; i < 6; i++) {
                    ItemStack berry = new ItemStack(Items.GLOW_BERRIES, 4);
                    berry.setHoverName(Component.literal("회복 열매").withStyle(net.minecraft.ChatFormatting.GREEN));
                    berry.getOrCreateTag().putBoolean("jm_berry", true);
                    Vec3 q = c.add((RNG.nextDouble() - 0.5) * 6, 0, (RNG.nextDouble() - 0.5) * 6);
                    drop(lv, q, berry);
                }
                U.ring(lv, ParticleTypes.HAPPY_VILLAGER, c, 12, 80, c.y + 0.3);
                break;
            }
            case 6: { // 급소 찌르기
                final LivingEntity t = U.rayEntity(p, 16, 0.8);
                if (t == null) {
                    U.bar(p, "조준선 위에 대상이 없습니다.");
                    return false;
                }
                Vec3 look = t.getLookAngle();
                Vec3 flat = new Vec3(look.x, 0, look.z);
                flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : flat.normalize();
                Vec3 dest = t.position().subtract(flat.scale(1.6));
                AABB moved = p.getBoundingBox().move(dest.subtract(p.position()));
                if (!lv.noCollision(p, moved)) {
                    dest = t.position();
                    moved = p.getBoundingBox().move(dest.subtract(p.position()));
                    if (!lv.noCollision(p, moved)) {
                        U.bar(p, "대상 뒤에 설 공간이 없습니다.");
                        return false;
                    }
                }
                float yaw = (float) (Mth.atan2(t.getZ() - dest.z, t.getX() - dest.x) * 57.29577951308232) - 90f;
                U.part(lv, ParticleTypes.PORTAL, c.x, c.y + 1, c.z, 40, 0.4, 0.8, 0.4, 0.6);
                p.connection.teleport(dest.x, dest.y, dest.z, yaw, 0f);
                U.part(lv, ParticleTypes.PORTAL, dest.x, dest.y + 1, dest.z, 40, 0.4, 0.8, 0.4, 0.6);
                U.snd(lv, dest.x, dest.y, dest.z, SoundEvents.ENDERMAN_TELEPORT, 1.2f, 1.2f);
                ultAct(st, 16);
                final float dmg = 22f * mult;
                Zone.add(p, dest, 3, 16, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 3 == 0) {
                        Vec3 tp = t.isAlive() ? t.position() : z.pos;
                        Anim.slashAt(o, z.level, tp.add(0, 1.0, 0), 0, 4.5f, null, 0f);
                        for (LivingEntity e : U.enemies(z.level, tp.add(0, 0.5, 0), 2.5)) {
                            U.dmg(o, e, dmg);
                            U.part(z.level, ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 2, 0.3, 0.3, 0.3, 0);
                            U.part(z.level, ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 10, 0.3, 0.3, 0.3, 0.3);
                        }
                        U.snd(z.level, tp.x, tp.y, tp.z, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.4f);
                    }
                });
                break;
            }
            case 16: { // 사신의 선고
                ultAct(st, 160);
                int exec = 0;
                for (LivingEntity e : U.enemies(lv, c, 16)) {
                    float hp = e.getHealth() + e.getAbsorptionAmount();
                    if (hp <= e.getMaxHealth() * 0.35f) {
                        U.trueDmg(p, e, hp + 20f);
                        U.part(lv, ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 20, 0.3, 0.6, 0.3, 0.1);
                        exec++;
                    }
                }
                U.snd(lv, c.x, c.y, c.z, SoundEvents.ELDER_GUARDIAN_CURSE, 1.5f, 0.8f);
                Anim.scytheSweep(p);
                Anim.ringBurst(p, lv, c, 16, Models.RING_P, 20);
                if (exec > 0) U.bar(p, "★ 사신의 선고! 처형 " + exec + "마리");
                Zone.add(p, c, 16, 160, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 4 == 0) U.ring(z.level, ParticleTypes.SOUL_FIRE_FLAME, o.position(), 16, 60, o.getY() + 0.2);
                    if (z.age % 5 == 0) {
                        for (LivingEntity e : U.enemies(z.level, o.position(), 16)) {
                            if (e instanceof Mob m) {
                                m.setTarget(null);
                                Vec3 away = e.position().subtract(o.position());
                                away = new Vec3(away.x, 0, away.z);
                                away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize().scale(12);
                                m.getNavigation().moveTo(e.getX() + away.x, e.getY(), e.getZ() + away.z, 1.5);
                            }
                            U.part(z.level, ParticleTypes.SQUID_INK, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
                        }
                    }
                });
                break;
            }
            case 7: { // 발도술
                Vec3 d = p.getLookAngle();
                Vec3 flat = new Vec3(d.x, 0, d.z);
                if (flat.lengthSqr() < 1.0E-4) return false;
                st.dashDir = flat.normalize();
                st.dashLeft = 6;
                st.dashHit.clear();
                ultAct(st, 6);
                U.snd(lv, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
                Anim.iaido(p, flat.normalize());
                break;
            }
            case 17: { // 무한의 결투장
                ultAct(st, 200);
                final float dmg = 15f * mult;
                U.snd(lv, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, 2f, 0.5f);
                Anim.arena(p, c, 8, 200);
                for (double y = 0; y < 8; y += 0.5) U.part(lv, ParticleTypes.CRIT, c.x, c.y + y, c.z, 3, 0.15, 0, 0.15, 0.02);
                Zone.add(p, c, 8, 200, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 4 == 0) {
                        U.ring(z.level, dust(0xFF55FF, 1.6f), z.pos, 8, 48, z.pos.y + 0.2);
                        U.ring(z.level, dust(0xFF55FF, 1.6f), z.pos, 8, 48, z.pos.y + 2.5);
                    }
                    if (o.position().distanceToSqr(z.pos) <= 64) U.eff(o, MobEffects.DAMAGE_BOOST, 30, 2);
                    if (z.age % 10 == 5) {
                        int strikes = 0;
                        for (LivingEntity e : U.enemies(z.level, z.pos, 8)) {
                            if (strikes++ < 6) Anim.slashAt(o, z.level, e.position().add(0, e.getBbHeight() / 2, 0), 1, 3.5f, null, 0f);
                            U.dmg(o, e, dmg);
                            U.part(z.level, ParticleTypes.SWEEP_ATTACK, e.getX() + (RNG.nextDouble() - 0.5), e.getY() + e.getBbHeight() / 2, e.getZ() + (RNG.nextDouble() - 0.5), 2, 0.4, 0.4, 0.4, 0);
                            U.part(z.level, ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 8, 0.4, 0.4, 0.4, 0.2);
                        }
                        U.snd(z.level, z.pos.x, z.pos.y, z.pos.z, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.1f);
                    }
                });
                break;
            }
            case 8: { // 다이너마이트
                ultAct(st, 60);
                final float dmg = 60f * mult;
                Vec3 look = p.getLookAngle();
                final Models.M dm = Anim.dynamite(p, p.getEyePosition().add(look.scale(0.5)));
                Zone bomb = Zone.add(p, p.getEyePosition().add(look.scale(0.5)), 3, 60, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    Vec3 np = z.pos.add(z.vel);
                    BlockHitResult hit = z.level.clip(new ClipContext(z.pos, np, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, o));
                    boolean boom = z.age >= z.life - 1;
                    if (hit.getType() != HitResult.Type.MISS) {
                        z.pos = hit.getLocation();
                        boom = true;
                    } else {
                        z.pos = np;
                        z.vel = z.vel.add(0, -0.04, 0);
                        U.part(z.level, ParticleTypes.SMOKE, z.pos.x, z.pos.y, z.pos.z, 3, 0.05, 0.05, 0.05, 0.01);
                        U.part(z.level, ParticleTypes.FLAME, z.pos.x, z.pos.y, z.pos.z, 1, 0, 0, 0, 0);
                        if (!U.enemies(z.level, z.pos, 1.2).isEmpty()) boom = true;
                    }
                    dm.at(z.pos);
                    if (z.vel.lengthSqr() > 1.0e-4) dm.face(z.vel);
                    dm.roll = z.age * 0.6f;
                    dm.push();
                    if (boom) {
                        dm.remove();
                        dynamite(o, z.level, z.pos, 3, dmg);
                        z.age = z.life;
                    }
                });
                bomb.end = dm::remove;
                bomb.vel = look.scale(1.1).add(0, 0.15, 0);
                U.snd(lv, c.x, c.y, c.z, SoundEvents.TNT_PRIMED, 1.2f, 1.0f);
                break;
            }
            case 18: { // 화산 폭발
                ultAct(st, 200);
                final float dmg = 25f * mult;
                U.snd(lv, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, 2f, 0.5f);
                U.part(lv, ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
                Anim.volcano(p, c, 200);
                Anim.ringBurst(p, lv, c, 7, Models.RING_L, 18);
                Zone.add(p, c, 7, 200, z -> {
                    ServerPlayer o = z.owner();
                    if (o == null) return;
                    if (z.age % 3 == 0) {
                        U.ring(z.level, ParticleTypes.LAVA, z.pos, 7, 20, z.pos.y + 0.2);
                        for (int i = 0; i < 3; i++) {
                            double x = z.pos.x + (RNG.nextDouble() - 0.5) * 14;
                            double zz = z.pos.z + (RNG.nextDouble() - 0.5) * 14;
                            U.part(z.level, ParticleTypes.FLAME, x, z.pos.y + 0.3, zz, 6, 0.1, 1.2, 0.1, 0.05);
                            U.part(z.level, ParticleTypes.LAVA, x, z.pos.y + 0.5, zz, 2, 0.1, 0.3, 0.1, 0);
                        }
                    }
                    if (z.age % 10 == 5) {
                        for (LivingEntity e : U.enemies(z.level, z.pos, 7)) {
                            U.dmg(o, e, dmg);
                            e.setSecondsOnFire(4);
                        }
                        U.snd(z.level, z.pos.x, z.pos.y, z.pos.z, SoundEvents.LAVA_POP, 1.2f, 0.7f);
                    }
                });
                break;
            }
            default:
                return false;
        }
        castFx(p, id, true);
        return true;
    }

    // =====================================================================
    //  세부 동작
    // =====================================================================
    /** 광부의 폭탄: 피해를 주고, 광물/보관함/기반암을 제외한 블록을 부순다. */
    static void dynamite(ServerPlayer o, ServerLevel lv, Vec3 pos, int r, float dmg) {
        U.part(lv, ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        U.part(lv, ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 20, 1, 1, 1, 0.05);
        U.snd(lv, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, 1.6f, 0.8f);
        for (LivingEntity e : U.enemies(lv, pos, r + 1)) U.dmg(o, e, dmg);
        BlockPos center = BlockPos.containing(pos);
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r * r + 1) continue;
                    BlockPos bp = center.offset(dx, dy, dz);
                    BlockState bs = lv.getBlockState(bp);
                    if (bs.isAir()) continue;
                    if (!bs.getFluidState().isEmpty()) continue;
                    if (bs.getDestroySpeed(lv, bp) < 0) continue;
                    if (bs.is(Tags.Blocks.ORES)) continue;
                    if (lv.getBlockEntity(bp) != null) continue;
                    BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(lv, bp, bs, o);
                    if (MinecraftForge.EVENT_BUS.post(ev)) continue;
                    lv.destroyBlock(bp, true, o);
                }
            }
        }
    }

    /** 죽은 지 30초 안의 다른 플레이어를 죽은 자리에서 되살린다. */
    static void reviveAll(ServerPlayer caster) {
        MinecraftServer sv = caster.getServer();
        long now = sv.getTickCount();
        int n = 0;
        for (Deaths.Rec r : new ArrayList<>(Deaths.RECS)) {
            if (now - r.tick > Deaths.WINDOW) continue;
            ServerPlayer t = sv.getPlayerList().getPlayer(r.uuid);
            if (t == null || t == caster || t.isAlive()) continue;
            ServerLevel lv = sv.getLevel(r.dim);
            if (lv == null) continue;
            ServerPlayer nt = sv.getPlayerList().respawn(t, false);
            nt.teleportTo(lv, r.x, r.y, r.z, nt.getYRot(), nt.getXRot());
            nt.setHealth(nt.getMaxHealth());
            PState.of(nt.getUUID()).immortal = 160;
            U.part(lv, ParticleTypes.TOTEM_OF_UNDYING, r.x, r.y + 1, r.z, 40, 0.5, 1.0, 0.5, 0.3);
            nt.sendSystemMessage(Component.literal("[의사] 기적의 소생으로 부활했습니다!"));
            Deaths.RECS.remove(r);
            n++;
        }
        if (n > 0) caster.sendSystemMessage(Component.literal("[의사] " + n + "명을 부활시켰습니다."));
    }

    /** 일직선 광선: 벽과 적을 관통한다. */
    static void beam(ServerPlayer p, double len, double width, float dmg) {
        ServerLevel lv = p.serverLevel();
        Vec3 s = p.getEyePosition().add(0, -0.25, 0);
        Vec3 d = p.getLookAngle();
        Vec3 e = s.add(d.scale(len));
        U.line(lv, ParticleTypes.END_ROD, s.add(d.scale(1.0)), e, 0.8);
        U.line(lv, dust(0xFFFF77, 1.0f), s.add(d.scale(1.0)), e, 0.8);
        for (LivingEntity le : U.enemiesOnLine(lv, s, e, width)) U.dmg(p, le, dmg);
    }

    static List<ServerPlayer> none() {
        return new ArrayList<>();
    }
}
