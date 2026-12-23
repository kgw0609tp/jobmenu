package com.jobmenu;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.network.PacketDistributor;

/** 매 서버 틱마다 플레이어의 지속형 능력을 처리한다. */
public final class AbilityTick {
    private AbilityTick() {}

    private static final String AMMO = "GunCurrentAmmoCount";

    public static void tick(MinecraftServer sv) {
        ScoreUtil.ensure(sv);
        Fx.resetHitBudget();
        if (sv.getTickCount() % 100 == 0) Marks.prune(sv.getTickCount());
        for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
            PState st = PState.of(p.getUUID());
            int cdv = ScoreUtil.get(p, "job_cdv");
            if (cdv > 0) ScoreUtil.set(p, "job_cdv", cdv - 1);
            int id = ScoreUtil.get(p, "job_id");
            if (id != st.jobId) {
                boolean justAwakened = st.jobId >= 1 && st.jobId <= 9 && id == st.jobId + 10;
                reset(p, st);
                st.jobId = id;
                if (justAwakened) Fx.awaken(p, id);
            }
            if (st.immortal > 0) st.immortal--;
            if (!p.isAlive()) continue;
            if (st.parryCd > 0) st.parryCd--;
            if (st.beamCd > 0) st.beamCd--;
            if (st.ultLeft > 0) st.ultLeft--;
            if (st.dashLeft > 0) dash(p, st);
            if (st.skillLeft > 0) {
                st.skillLeft--;
                skillTick(p, st);
                if (st.skillLeft == 0) onSkillEnd(p, st);
            }
        }
    }

    /** 직업이 바뀌거나 접속이 끊길 때 능력 상태를 정리한다. */
    public static void reset(ServerPlayer p, PState st) {
        Abilities.setKb(p, false);
        Engineer.release(p.getUUID());
        AttributeInstance as = p.getAttribute(Attributes.ATTACK_SPEED);
        if (as != null) as.removeModifier(Abilities.AS_UUID);
        st.skillLeft = 0;
        st.skillTotal = 0;
        st.ultLeft = 0;
        st.ultTotal = 0;
        st.stacks = 0;
        st.dashLeft = 0;
        st.lastAmmo = -1;
        st.lastPatch = null;
    }

    private static void onSkillEnd(ServerPlayer p, PState st) {
        if (st.skillJob == 4 || st.skillJob == 14) Abilities.setKb(p, false);
        if (st.skillJob == 17) {
            AttributeInstance as = p.getAttribute(Attributes.ATTACK_SPEED);
            if (as != null) as.removeModifier(Abilities.AS_UUID);
            st.stacks = 0;
        }
        if (st.skillJob == 11) st.stacks = 0;
        U.bar(p, Jobs.skillName(st.skillJob) + " 종료");
    }

    private static void skillTick(ServerPlayer p, PState st) {
        ServerLevel lv = p.serverLevel();
        switch (st.skillJob) {
            case 1: // 전술 사격: 탄창 자동 충전
                ammo(p, st, 1, 0f);
                break;
            case 11: { // 전쟁의 광기: 사격/공격마다 중첩, 확률로 탄약 소모 없음
                int shots = ammo(p, st, 2, 0.35f);
                if (shots > 0) Stacks.add(p, st, shots);
                Stacks.tickAres(p, st);
                break;
            }
            case 2: { // 정조준: 멈춰 서 있을수록 강해진다
                double dx = p.getX() - st.lx;
                double dz = p.getZ() - st.lz;
                st.lx = p.getX();
                st.lz = p.getZ();
                if (dx * dx + dz * dz < 0.0004 && !p.isSprinting()) st.still++;
                else st.still = 0;
                boolean aim = st.still >= 10;
                ammo(p, st, aim ? 1 : 0, 0f);
                if (aim) {
                    U.effQ(p, MobEffects.DAMAGE_BOOST, 12, 2);
                    U.effQ(p, MobEffects.DAMAGE_RESISTANCE, 12, 0);
                    if (st.skillLeft % 10 == 0) {
                        U.part(lv, ParticleTypes.CRIT, p.getX(), p.getY() + 1.0, p.getZ(), 3, 0.3, 0.5, 0.3, 0.02);
                    }
                    if (st.skillLeft % 20 == 0) U.bar(p, "정조준 중 - 공격력 상승, 탄창 자동 충전");
                }
                break;
            }
            case 12: { // 태양의 눈: 적 투시 + 총을 쏠 때마다 빛의 광선
                if (st.skillLeft % 20 == 0) {
                    for (LivingEntity e : U.enemies(lv, p.position(), 34)) U.effQ(e, MobEffects.GLOWING, 40, 0);
                }
                int shots = ammo(p, st, 0, 0f);
                if (shots > 0 && st.beamCd <= 0) {
                    st.beamCd = 5;
                    Abilities.beam(p, 50, 0.7, 15f * U.mult(p));
                    U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, 0.5f, 1.8f);
                }
                break;
            }
            case 13: // 생명의 손길: 주변 아군 회복, 초과분은 보호막
                if (st.skillLeft % 20 == 0) {
                    for (ServerPlayer a : U.alliesAt(p.getServer(), lv, p.position(), 10)) {
                        if (a.getHealth() < a.getMaxHealth() - 0.01f) {
                            a.heal(2f);
                        } else {
                            a.setAbsorptionAmount(Math.min(8f, a.getAbsorptionAmount() + 2f));
                        }
                        U.part(lv, ParticleTypes.HEART, a.getX(), a.getY() + 1.5, a.getZ(), 1, 0.3, 0.2, 0.3, 0);
                    }
                    U.ring(lv, Abilities.dust(0x55FF55, 1.2f), p.position(), 10, 40, p.getY() + 0.2);
                }
                break;
            case 4: // 방패 올리기
                if (st.skillLeft % 10 == 0) {
                    U.part(lv, ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 8, 0.5, 0.7, 0.5, 0.3);
                }
                break;
            case 14:
                if (st.skillLeft % 10 == 0) {
                    U.ring(lv, Abilities.dust(0x7777FF, 1.2f), p.position(), 8, 30, p.getY() + 0.2);
                }
                break;
            case 6: // 은신 기동: 멀리 있는 적의 시선에서 사라진다
                if (st.skillLeft % 5 == 0) {
                    for (LivingEntity e : U.enemies(lv, p.position(), 20)) {
                        if (e instanceof Mob m && m.getTarget() == p && e.distanceToSqr(p) > 9) m.setTarget(null);
                    }
                }
                break;
            case 15:
                demeterTick(p, st);
                break;
            case 17:
                Stacks.tickTyr(p, st);
                break;
            case 8:
                if (st.scanCd-- <= 0) {
                    st.scanCd = 20;
                    scanOres(p);
                }
                break;
            default:
                break;
        }
    }

    // ---------- 탄약 ----------
    /** TaCZ 총의 탄창 수를 추적한다. mode 0 = 그대로, 1 = 항상 되돌림, 2 = 확률로 되돌림. 쏜 횟수를 돌려준다. */
    static int ammo(ServerPlayer p, PState st, int mode, float chance) {
        ItemStack gun = p.getMainHandItem();
        CompoundTag t = gun.getTag();
        if (t == null || !t.contains("GunId")) {
            st.lastAmmo = -1;
            st.lastGun = "";
            return 0;
        }
        String gid = t.getString("GunId");
        int slot = p.getInventory().selected;
        int cur = t.getInt(AMMO);
        if (st.lastAmmo < 0 || !gid.equals(st.lastGun) || slot != st.lastSlot) {
            st.lastGun = gid;
            st.lastSlot = slot;
            st.lastAmmo = cur;
            return 0;
        }
        int shots = 0;
        if (cur < st.lastAmmo) {
            shots = st.lastAmmo - cur;
            boolean refill = mode == 1 || (mode == 2 && p.getRandom().nextFloat() < chance);
            if (refill) {
                t.putInt(AMMO, st.lastAmmo);
                cur = st.lastAmmo;
            }
        }
        st.lastAmmo = cur;
        return shots;
    }

    // ---------- 데메테르: 지나간 자리에 생명의 땅 ----------
    private static void demeterTick(ServerPlayer p, PState st) {
        if (st.skillLeft % 10 != 0) return;
        Vec3 pos = p.position();
        if (st.lastPatch != null && st.lastPatch.distanceToSqr(pos) < 2.25) return;
        st.lastPatch = pos;
        final float dmg = 4f * U.mult(p);
        Zone.add(p, pos, 3, 160, z -> {
            ServerPlayer o = z.owner();
            if (o == null) return;
            if (z.age % 8 == 0) {
                U.ring(z.level, ParticleTypes.HAPPY_VILLAGER, z.pos, 3, 14, z.pos.y + 0.15);
                U.part(z.level, ParticleTypes.SPORE_BLOSSOM_AIR, z.pos.x, z.pos.y + 0.5, z.pos.z, 4, 1.5, 0.3, 1.5, 0.01);
            }
            if (z.age % 20 == 0) {
                for (ServerPlayer a : U.alliesAt(z.server, z.level, z.pos, 3)) {
                    U.eff(a, MobEffects.REGENERATION, 40, 0);
                    U.eff(a, MobEffects.MOVEMENT_SPEED, 40, 0);
                }
                for (LivingEntity e : U.enemies(z.level, z.pos, 3)) {
                    U.eff(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 1);
                    U.dmg(o, e, dmg);
                    U.part(z.level, ParticleTypes.COMPOSTER, e.getX(), e.getY() + 0.5, e.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
                }
            }
        });
    }

    // ---------- 검사: 발도술 돌진 ----------
    private static void dash(ServerPlayer p, PState st) {
        ServerLevel lv = p.serverLevel();
        Vec3 step = st.dashDir.scale(2.0);
        AABB moved = p.getBoundingBox().move(step);
        if (!lv.noCollision(p, moved)) {
            st.dashLeft = 0;
            return;
        }
        Vec3 np = p.position().add(step);
        p.connection.teleport(np.x, np.y, np.z, p.getYRot(), p.getXRot());
        final float dmg = 70f * U.mult(p);
        AABB hit = p.getBoundingBox().inflate(1.4);
        for (LivingEntity e : lv.getEntitiesOfClass(LivingEntity.class, hit, U::isEnemy)) {
            if (st.dashHit.add(e.getId())) {
                U.dmg(p, e, dmg);
                e.setDeltaMovement(st.dashDir.x * 0.8, 0.35, st.dashDir.z * 0.8);
                e.hurtMarked = true;
                U.part(lv, ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 2, 0.3, 0.3, 0.3, 0);
                U.part(lv, ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 12, 0.4, 0.4, 0.4, 0.3);
            }
        }
        U.part(lv, ParticleTypes.CLOUD, np.x, np.y + 0.3, np.z, 6, 0.3, 0.2, 0.3, 0.02);
        U.part(lv, ParticleTypes.SWEEP_ATTACK, np.x, np.y + 1.0, np.z, 1, 0, 0, 0, 0);
        st.dashLeft--;
    }

    // ---------- 광부: 광물과 보관함 위치를 클라이언트에 보낸다 ----------
    private static void scanOres(ServerPlayer p) {
        if (!Net.CHANNEL.isRemotePresent(p.connection.connection)) return;
        ServerLevel lv = p.serverLevel();
        BlockPos c = p.blockPosition();
        final int r = 20;
        List<long[]> found = new ArrayList<>();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    mp.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (!lv.hasChunkAt(mp)) continue;
                    BlockState s = lv.getBlockState(mp);
                    if (s.isAir()) continue;
                    long type = -1;
                    if (s.is(Tags.Blocks.ORES)) type = 0;
                    else if (s.getBlock() instanceof ChestBlock || s.getBlock() instanceof BarrelBlock || s.getBlock() instanceof ShulkerBoxBlock) type = 1;
                    if (type >= 0) found.add(new long[] {mp.asLong(), type, (long) (dx * dx + dy * dy + dz * dz)});
                }
            }
        }
        found.sort((a, b) -> Long.compare(a[2], b[2]));
        int n = Math.min(250, found.size());
        long[] pos = new long[n];
        byte[] type = new byte[n];
        for (int i = 0; i < n; i++) {
            pos[i] = found.get(i)[0];
            type[i] = (byte) found.get(i)[1];
        }
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new OrePacket(pos, type));
    }
}
