package com.jobmenu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 세 번째 스킬(V). 쿨타임 10분, 쓸 때마다 궁극기 게이지가 1 오른다.
 * 일반 직업과 각성 직업마다 하나씩 (id 1~9 / 11~19).
 */
final class SubSkills {
    private SubSkills() {}

    private static final Random RNG = Abilities.RNG;

    static boolean cast(ServerPlayer p, PState st, int id) {
        switch (id) {
            case 1: return grenade(p, false);
            case 11: return grenade(p, true);
            case 2: return markOne(p);
            case 12: return markMany(p);
            case 3: return shield(p, false);
            case 13: return shield(p, true);
            case 4: return shieldCharge(p);
            case 14: return groundSlam(p);
            case 5: return berries(p, false);
            case 15: return berries(p, true);
            case 6: return smoke(p);
            case 16: return markAssassin(p);
            case 7: return dodgeSlash(p);
            case 17: return swordWaves(p);
            case 8: return oreRain(p, false);
            case 18: return oreRain(p, true);
            case 9: return Engineer.droneStrike(p);
            case 19: return Engineer.droneSquad(p);
            default: return false;
        }
    }

    // =====================================================================
    //  군인 수류탄 / 아레스 집속탄
    // =====================================================================
    private static boolean grenade(ServerPlayer p, boolean cluster) {
        final ServerLevel lv = p.serverLevel();
        final float dmg = (cluster ? 20f : 35f) * U.mult(p);
        final double radius = cluster ? 3.0 : 4.0;
        final int fuse = cluster ? 30 : 40;
        final Vec3 look = p.getLookAngle();
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.TNT_PRIMED, 1.0f, 1.3f);
        final Models.M gm = Models.spawn(lv, Models.GRENADE, p.getEyePosition().add(look.scale(0.5)), cluster ? 1.5f : 1.8f, false);
        gm.interp = 1;
        Zone g = Zone.add(p, p.getEyePosition().add(look.scale(0.5)), 0.5, fuse + 2, z -> {
            ServerPlayer o = z.owner();
            if (o == null) return;
            if (z.age < fuse) {
                Vec3 np = z.pos.add(z.vel);
                BlockHitResult hit = z.level.clip(new ClipContext(z.pos, np, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, o));
                if (hit.getType() != HitResult.Type.MISS) {
                    z.pos = hit.getLocation();
                    z.vel = Vec3.ZERO;
                } else {
                    z.pos = np;
                    z.vel = z.vel.add(0, -0.04, 0);
                }
                U.part(z.level, ParticleTypes.SMOKE, z.pos.x, z.pos.y, z.pos.z, 2, 0.05, 0.05, 0.05, 0.01);
                gm.at(z.pos.add(0, 0.12, 0));
                gm.pitch = z.age * 0.7f;
                gm.push();
                if (z.age % 4 == 0) U.part(z.level, ParticleTypes.FLAME, z.pos.x, z.pos.y, z.pos.z, 1, 0, 0, 0, 0);
            }
            if (z.age == fuse) {
                gm.remove();
                if (!cluster) {
                    Abilities.shell(o, z.level, z.pos, radius, dmg);
                } else {
                    U.part(z.level, ParticleTypes.EXPLOSION, z.pos.x, z.pos.y + 0.5, z.pos.z, 3, 0.3, 0.3, 0.3, 0);
                    U.snd(z.level, z.pos.x, z.pos.y, z.pos.z, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.4f);
                    for (int i = 0; i < 6; i++) {
                        final Vec3 s = z.pos.add((RNG.nextDouble() - 0.5) * 8, 0, (RNG.nextDouble() - 0.5) * 8);
                        final int d = 4 + RNG.nextInt(12);
                        final Models.M bm = Models.spawn(z.level, Models.GRENADE, s.add(0, 8, 0), 1.2f, false);
                        bm.interp = 1;
                        Zone cz = Zone.add(o, s, 0, d + 1, zz -> {
                            ServerPlayer oo = zz.owner();
                            if (oo == null) return;
                            if (zz.age == d) {
                                bm.remove();
                                Abilities.shell(oo, zz.level, zz.pos, radius, dmg);
                            } else {
                                bm.at(s.add(0, 8.0 * (1.0 - (double) (zz.age + 1) / d), 0));
                                bm.pitch = zz.age * 0.8f;
                                bm.push();
                                if (zz.age % 3 == 0) U.part(zz.level, ParticleTypes.FLAME, zz.pos.x, zz.pos.y + 0.3, zz.pos.z, 2, 0.1, 0.2, 0.1, 0.01);
                            }
                        });
                        cz.end = bm::remove;
                    }
                }
            }
        });
        g.vel = look.scale(1.1).add(0, 0.2, 0);
        g.end = gm::remove;
        return true;
    }

    // =====================================================================
    //  저격수 표적 지정 / 아폴론 다중 표적
    // =====================================================================
    private static boolean markOne(ServerPlayer p) {
        LivingEntity t = U.rayEntity(p, 80, 0.4);
        if (t == null) {
            U.bar(p, "조준선 위에 대상이 없습니다.");
            return false;
        }
        Marks.add(t, p, 0.30f, 200, 0xFF3333);
        U.snd(p.serverLevel(), p.getX(), p.getY(), p.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 0.6f);
        return true;
    }

    private static boolean markMany(ServerPlayer p) {
        final ServerLevel lv = p.serverLevel();
        final Vec3 eye = p.getEyePosition();
        final Vec3 look = p.getLookAngle();
        List<LivingEntity> c = new ArrayList<>();
        for (LivingEntity e : U.enemies(lv, p.position(), 40)) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double len = to.length();
            if (len < 0.5) continue;
            if (look.dot(to.scale(1.0 / len)) < 0.8) continue;
            if (!p.hasLineOfSight(e)) continue;
            c.add(e);
        }
        if (c.isEmpty()) {
            U.bar(p, "시야 안에 대상이 없습니다.");
            return false;
        }
        c.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        int n = Math.min(3, c.size());
        for (int i = 0; i < n; i++) Marks.add(c.get(i), p, 0.30f, 200, 0xFFAA33);
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 0.5f);
        U.bar(p, "표식 " + n + "명!");
        return true;
    }

    // =====================================================================
    //  의사 보호막 주사 / 아스클레피오스 전체 보호막
    // =====================================================================
    private static void giveShield(ServerPlayer a) {
        a.setAbsorptionAmount(Math.max(a.getAbsorptionAmount(), 8f));
        Anim.shieldBubble(a);
        U.part(a.serverLevel(), ParticleTypes.HAPPY_VILLAGER, a.getX(), a.getY() + 1.2, a.getZ(), 12, 0.5, 0.6, 0.5, 0.05);
        U.part(a.serverLevel(), ParticleTypes.ENCHANT, a.getX(), a.getY() + 1.0, a.getZ(), 14, 0.5, 0.7, 0.5, 0.4);
    }

    private static boolean shield(ServerPlayer p, boolean all) {
        final ServerLevel lv = p.serverLevel();
        if (all) {
            for (ServerPlayer a : U.alliesAt(p.getServer(), lv, p.position(), 12)) {
                giveShield(a);
                if (a != p) a.sendSystemMessage(Component.literal("[의사] " + p.getGameProfile().getName() + " 님이 보호막을 주었습니다."));
            }
            U.ring(lv, Abilities.dust(0x55FF99, 1.4f), p.position(), 12, 60, p.getY() + 0.2);
        } else {
            ServerPlayer best = p;
            float bestRatio = p.getHealth() / p.getMaxHealth();
            for (ServerPlayer a : U.alliesAt(p.getServer(), lv, p.position(), 8)) {
                float r = a.getHealth() / a.getMaxHealth();
                if (r < bestRatio) {
                    bestRatio = r;
                    best = a;
                }
            }
            giveShield(best);
            if (best != p) best.sendSystemMessage(Component.literal("[의사] " + p.getGameProfile().getName() + " 님이 보호막을 주었습니다."));
        }
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.1f);
        return true;
    }

    // =====================================================================
    //  앞으로 짧게 이동하며 지나간 적을 치는 공용 동작 (탱커 돌진, 검사 회피 베기)
    // =====================================================================
    private static void lunge(ServerPlayer p, double dist, int ticks, final float dmg, final double knock, int immortal, final int style) {
        final Vec3 dir = Vec3.directionFromRotation(0f, p.getYRot());
        final Vec3 step = dir.scale(dist / ticks);
        final Set<Integer> hit = new HashSet<>();
        if (immortal > 0) {
            PState st = PState.of(p.getUUID());
            st.immortal = Math.max(st.immortal, immortal);
        }
        U.snd(p.serverLevel(), p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.7f);
        final Models.M sh = style == 1 ? Anim.tower(p) : null;
        Zone lz = Zone.add(p, p.position(), 0, ticks, z -> {
            ServerPlayer o = z.owner();
            if (o == null) return;
            AABB moved = o.getBoundingBox().move(step);
            if (!z.level.noCollision(o, moved)) {
                z.age = z.life;
                return;
            }
            Vec3 np = o.position().add(step);
            if (sh != null) {
                sh.at(np.add(dir.scale(1.2)).add(0, 1.0, 0)).faceFlat(dir);
                sh.interp = 1;
                sh.push();
            }
            if (style == 2) Anim.slashAt(o, z.level, np.add(dir.scale(1.0)).add(0, 1.0, 0), 1, 3.6f, dir, 0f);
            o.connection.teleport(np.x, np.y, np.z, o.getYRot(), o.getXRot());
            for (LivingEntity e : z.level.getEntitiesOfClass(LivingEntity.class, o.getBoundingBox().inflate(1.4), U::isEnemy)) {
                if (hit.add(e.getId())) {
                    U.dmg(o, e, dmg);
                    e.setDeltaMovement(dir.x * knock, 0.3, dir.z * knock);
                    e.hurtMarked = true;
                    U.part(z.level, ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 2, 0.3, 0.3, 0.3, 0);
                    U.part(z.level, ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 10, 0.4, 0.4, 0.4, 0.3);
                }
            }
            U.part(z.level, ParticleTypes.CLOUD, np.x, np.y + 0.3, np.z, 5, 0.3, 0.2, 0.3, 0.02);
        });
        if (sh != null) lz.end = sh::remove;
    }

    private static boolean shieldCharge(ServerPlayer p) {
        lunge(p, 8.0, 8, 10f * U.mult(p), 1.2, 0, 1);
        return true;
    }

    private static boolean dodgeSlash(ServerPlayer p) {
        lunge(p, 5.0, 4, 20f * U.mult(p), 0.5, 8, 2);
        return true;
    }

    // =====================================================================
    //  아틀라스 대지 강타
    // =====================================================================
    private static boolean groundSlam(ServerPlayer p) {
        final ServerLevel lv = p.serverLevel();
        final Vec3 c = p.position();
        final float dmg = 20f * U.mult(p);
        Anim.hammerSlam(p, c, () -> {
            U.snd(lv, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, 1.4f, 0.7f);
            U.part(lv, ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 4, 1.0, 0.1, 1.0, 0);
            for (double r = 2; r <= 6; r += 2) U.ring(lv, ParticleTypes.CLOUD, c, r, (int) (r * 8), c.y + 0.2);
            for (LivingEntity e : U.enemies(lv, c, 6)) {
                U.dmg(p, e, dmg);
                e.setDeltaMovement(0, 1.0, 0);
                e.hurtMarked = true;
                U.part(lv, ParticleTypes.CRIT, e.getX(), e.getY() + 0.5, e.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
            }
        });
        return true;
    }

    // =====================================================================
    //  농부 열매 심기 / 데메테르 풍요의 열매
    // =====================================================================
    private static boolean berries(ServerPlayer p, boolean awakened) {
        final ServerLevel lv = p.serverLevel();
        Vec3 at = U.aimPoint(p, 6);
        int stacks = awakened ? 8 : 2;
        for (int i = 0; i < stacks; i++) {
            ItemStack berry = new ItemStack(Items.GLOW_BERRIES, 4);
            berry.setHoverName(Component.literal("회복 열매").withStyle(net.minecraft.ChatFormatting.GREEN));
            berry.getOrCreateTag().putBoolean("jm_berry", true);
            Vec3 q = at.add((RNG.nextDouble() - 0.5) * 4, 0, (RNG.nextDouble() - 0.5) * 4);
            Abilities.drop(lv, q, berry);
        }
        Anim.bush(p, at, awakened ? 3 : 1);
        U.ring(lv, ParticleTypes.HAPPY_VILLAGER, at, 2.5, 24, at.y + 0.3);
        U.part(lv, ParticleTypes.COMPOSTER, at.x, at.y + 0.5, at.z, 20, 1.2, 0.4, 1.2, 0.02);
        U.snd(lv, at.x, at.y, at.z, SoundEvents.BONE_MEAL_USE, 1.4f, 0.9f);
        if (awakened) {
            for (ServerPlayer a : U.alliesAt(p.getServer(), lv, p.position(), 12)) {
                U.eff(a, MobEffects.REGENERATION, 200, 0);
                U.part(lv, ParticleTypes.HEART, a.getX(), a.getY() + 1.4, a.getZ(), 3, 0.4, 0.3, 0.4, 0.02);
            }
        }
        return true;
    }

    // =====================================================================
    //  암살자 연막탄 / 타나토스 표식
    // =====================================================================
    private static boolean smoke(ServerPlayer p) {
        final ServerLevel lv = p.serverLevel();
        U.effQ(p, MobEffects.INVISIBILITY, 160, 0);
        // 은신 중 처치가 각성 진행도에 들어가도록 (데이터팩이 stealth_time 으로 판단한다)
        ScoreUtil.set(p, "stealth_time", Math.max(ScoreUtil.get(p, "stealth_time"), 160));
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
        Anim.smokeBomb(p);
        Zone.add(p, p.position(), 5, 160, z -> {
            if (z.age % 2 == 0) {
                U.part(z.level, ParticleTypes.LARGE_SMOKE, z.pos.x, z.pos.y + 1.0, z.pos.z, 8, 2.4, 0.9, 2.4, 0.01);
                U.part(z.level, ParticleTypes.CAMPFIRE_COSY_SMOKE, z.pos.x, z.pos.y + 0.3, z.pos.z, 1, 2.0, 0.1, 2.0, 0.01);
            }
            if (z.age % 2 == 0) {
                for (LivingEntity e : U.enemies(z.level, z.pos, 5)) {
                    if (e instanceof Mob m) m.setTarget(null);
                }
            }
        });
        return true;
    }

    private static boolean markAssassin(ServerPlayer p) {
        LivingEntity t = U.rayEntity(p, 24, 0.8);
        if (t == null) {
            U.bar(p, "조준선 위에 대상이 없습니다.");
            return false;
        }
        Marks.add(t, p, 0.50f, 200, 0xAA33FF);
        Anim.scythe(p, t, 200);
        U.snd(p.serverLevel(), p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SPAWN, 0.5f, 1.6f);
        return true;
    }

    // =====================================================================
    //  티르 검기 3연
    // =====================================================================
    private static boolean swordWaves(ServerPlayer p) {
        final ServerLevel lv = p.serverLevel();
        final Vec3 s = p.getEyePosition().add(0, -0.3, 0);
        final Vec3 look = p.getLookAngle();
        final float dmg = 25f * U.mult(p);
        for (int i = -1; i <= 1; i++) {
            Vec3 d = look.yRot((float) Math.toRadians(i * 15));
            Vec3 e = s.add(d.scale(16));
            Anim.wave(p, s.add(d.scale(1.5)), d, 16, 1);
            U.line(lv, ParticleTypes.SWEEP_ATTACK, s.add(d.scale(1.5)), e, 2.0);
            U.line(lv, ParticleTypes.ENCHANTED_HIT, s.add(d.scale(1.5)), e, 0.6);
            for (LivingEntity le : U.enemiesOnLine(lv, s, e, 1.2)) U.dmg(p, le, dmg);
        }
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.8f);
        return true;
    }

    // =====================================================================
    //  광부 광물비 / 헤파이스토스 보석비
    // =====================================================================
    private static final class Rock {
        final BlockState state;
        final List<ItemStack> drops;

        Rock(BlockState state, List<ItemStack> drops) {
            this.state = state;
            this.drops = drops;
        }
    }

    private static BlockState filler(ServerLevel lv, BlockState s) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(s.getBlock());
        String path = id == null ? "" : id.getPath();
        if (lv.dimension() == Level.NETHER) return Blocks.NETHERRACK.defaultBlockState();
        if (lv.dimension() == Level.END) return Blocks.END_STONE.defaultBlockState();
        if (path.contains("deepslate")) return Blocks.DEEPSLATE.defaultBlockState();
        return Blocks.STONE.defaultBlockState();
    }

    private static boolean oreRain(ServerPlayer p, boolean gem) {
        final ServerLevel lv = p.serverLevel();
        final int maxOres = gem ? 40 : 20;
        final int duration = gem ? 280 : 200;
        final float dmg = (gem ? 12f : 8f) * U.mult(p);
        final BlockPos pp = p.blockPosition();
        ChunkPos cp = new ChunkPos(pp);
        int y0 = Math.max(lv.getMinBuildHeight(), pp.getY() - 30);
        int y1 = Math.min(lv.getMaxBuildHeight() - 1, pp.getY() + 30);

        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) {
            for (int zc = cp.getMinBlockZ(); zc <= cp.getMaxBlockZ(); zc++) {
                for (int y = y0; y <= y1; y++) {
                    mp.set(x, y, zc);
                    BlockState s = lv.getBlockState(mp);
                    if (s.isAir() || !s.is(Tags.Blocks.ORES)) continue;
                    if (lv.getBlockEntity(mp) != null) continue;
                    found.add(mp.immutable());
                }
            }
        }
        if (found.isEmpty()) {
            U.bar(p, "주변에 광석이 없습니다.");
            return false;
        }
        found.sort(Comparator.comparingDouble(b -> b.distSqr(pp)));

        final List<Rock> rocks = new ArrayList<>();
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        for (BlockPos bp : found) {
            if (rocks.size() >= maxOres) break;
            BlockState s = lv.getBlockState(bp);
            BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(lv, bp, s, p);
            if (MinecraftForge.EVENT_BUS.post(ev)) continue;
            List<ItemStack> drops = Block.getDrops(s, lv, bp, null, p, tool);
            if (drops.isEmpty()) continue;
            lv.setBlock(bp, filler(lv, s), 3);
            rocks.add(new Rock(s, drops));
        }
        if (rocks.isEmpty()) {
            U.bar(p, "주변에 캘 수 있는 광석이 없습니다.");
            return false;
        }

        final int n = rocks.size();
        final int[] spawned = {0};
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.6f, 0.6f);
        U.bar(p, (gem ? "보석비! 광석 " : "광물비! 광석 ") + n + "개");
        Zone.add(p, p.position(), 0, duration + 5, z -> {
            ServerPlayer o = z.owner();
            if (o == null) return;
            if (z.age < duration) {
                int target = (int) ((long) (z.age + 1) * n / duration);
                while (spawned[0] < target) {
                    dropRock(o, rocks.get(spawned[0]), dmg);
                    spawned[0]++;
                }
            } else {
                while (spawned[0] < n) {
                    dropRock(o, rocks.get(spawned[0]), dmg);
                    spawned[0]++;
                }
            }
        });
        return true;
    }

    /** 광석 한 개를 플레이어 주변 하늘에서 떨어뜨린다. 맞은 적은 피해를 받고, 땅에 닿으면 아이템이 된다. */
    private static void dropRock(ServerPlayer o, final Rock r, final float dmg) {
        final ServerLevel lv = o.serverLevel();
        final Vec3 base = o.position();
        Vec3 start = null;
        for (int tries = 0; tries < 6 && start == null; tries++) {
            double ang = RNG.nextDouble() * Math.PI * 2;
            double rad = tries == 5 ? 0 : Math.sqrt(RNG.nextDouble()) * 8;
            Vec3 from = new Vec3(base.x + Math.cos(ang) * rad, base.y + 1.0, base.z + Math.sin(ang) * rad);
            BlockPos fp = BlockPos.containing(from);
            if (!lv.getBlockState(fp).getCollisionShape(lv, fp).isEmpty()) continue;
            Vec3 top = from.add(0, 12, 0);
            BlockHitResult up = lv.clip(new ClipContext(from, top, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, o));
            double h = up.getType() == HitResult.Type.MISS ? 12 : up.getLocation().y - from.y - 0.6;
            if (h < 1.0) continue;
            start = from.add(0, h, 0);
        }
        if (start == null) {
            for (ItemStack s : r.drops) Abilities.drop(lv, base, s.copy());
            return;
        }
        Zone.add(o, start, 0, 60, z -> {
            ServerPlayer ow = z.owner();
            if (ow == null) return;
            Vec3 np = z.pos.add(0, -0.9, 0);
            BlockHitResult h = z.level.clip(new ClipContext(z.pos, np, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ow));
            boolean land = h.getType() != HitResult.Type.MISS;
            Vec3 lp = land ? h.getLocation() : np;
            if (!land && !U.enemies(z.level, np, 1.0).isEmpty()) land = true;
            z.pos = lp;
            U.part(z.level, new BlockParticleOption(ParticleTypes.BLOCK, r.state), lp.x, lp.y, lp.z, 4, 0.15, 0.15, 0.15, 0.02);
            if (land) {
                for (LivingEntity e : U.enemies(z.level, lp, 1.8)) {
                    U.dmg(ow, e, dmg);
                    U.part(z.level, ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 6, 0.3, 0.3, 0.3, 0.2);
                }
                U.part(z.level, new BlockParticleOption(ParticleTypes.BLOCK, r.state), lp.x, lp.y + 0.2, lp.z, 14, 0.3, 0.2, 0.3, 0.1);
                U.snd(z.level, lp.x, lp.y, lp.z, SoundEvents.STONE_BREAK, 1.0f, 0.8f);
                for (ItemStack s : r.drops) Abilities.drop(z.level, lp, s.copy());
                z.age = z.life;
            }
        });
    }
}
