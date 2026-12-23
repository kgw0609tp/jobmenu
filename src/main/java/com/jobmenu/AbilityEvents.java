package com.jobmenu;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 피해, 사망, 아이템 사용 같은 게임 이벤트에 반응하는 능력들. */
@Mod.EventBusSubscriber(modid = JobMenuMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AbilityEvents {
    private AbilityEvents() {}

    private static boolean active(ServerPlayer p, int job) {
        PState s = PState.of(p.getUUID());
        return s.skillLeft > 0 && s.skillJob == job;
    }

    // ---------- 피해를 받기 직전: 무적, 패링 ----------
    /** 대장간 강화(jm_up)를 장비의 능력치로 바꿔 준다. 아이템의 기본 능력치(공격속도 등)는 그대로 둔다. */
    @SubscribeEvent
    public static void onItemAttributes(ItemAttributeModifierEvent e) {
        ItemStack s = e.getItemStack();
        CompoundTag t = s.getTag();
        if (t == null) return;
        int lv = t.getInt("jm_up");
        if (lv <= 0) return;
        // 예전 방식으로 강화한 장비는 이미 아이템 안에 능력치가 적혀 있으므로 건너뛴다.
        if (t.contains("AttributeModifiers", 9)) {
            ListTag list = t.getList("AttributeModifiers", 10);
            for (int i = 0; i < list.size(); i++) {
                if ("jm_up".equals(list.getCompound(i).getString("Name"))) return;
            }
        }
        EquipmentSlot slot = e.getSlotType();
        if (s.getItem() instanceof ArmorItem ai) {
            if (slot != ai.getEquipmentSlot()) return;
            e.addModifier(Attributes.ARMOR, new AttributeModifier(ForgeMenu.uuid(slot, "armor"), "jm_up", 0.75 * lv, AttributeModifier.Operation.ADDITION));
            e.addModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(ForgeMenu.uuid(slot, "tough"), "jm_up", 0.25 * lv, AttributeModifier.Operation.ADDITION));
        } else if (slot == EquipmentSlot.MAINHAND) {
            e.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(ForgeMenu.uuid(slot, "dmg"), "jm_up", 1.0 * lv, AttributeModifier.Operation.ADDITION));
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PState st = PState.of(p.getUUID());
        DamageSource src = e.getSource();
        if (st.immortal > 0 && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            e.setCanceled(true);
            return;
        }
        if (U.internal || st.parryCd > 0 || !active(p, 7)) return;
        Entity direct = src.getDirectEntity();
        Entity owner = src.getEntity();
        boolean melee = owner instanceof LivingEntity l && U.isEnemy(l) && direct == owner;
        boolean proj = direct instanceof Projectile && owner != p;
        if (!melee && !proj) return;
        e.setCanceled(true);
        st.parryCd = 15;
        ServerLevel lv = p.serverLevel();
        U.snd(lv, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BLOCK, 1.2f, 1.5f);
        U.part(lv, ParticleTypes.CRIT, p.getX(), p.getY() + 1.2, p.getZ(), 20, 0.4, 0.4, 0.4, 0.4);
        U.part(lv, ParticleTypes.ENCHANTED_HIT, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.4, 0.4, 0.4, 0.3);
        if (melee) {
            LivingEntity att = (LivingEntity) owner;
            U.dmg(p, att, 12f * U.mult(p));
            att.knockback(0.9, p.getX() - att.getX(), p.getZ() - att.getZ());
            U.bar(p, "패링 성공!");
        } else {
            direct.discard();
            U.bar(p, "투사체를 튕겨냈다!");
        }
    }

    // ---------- 피해량 조정: 탱커, 아틀라스, 공격 능력 ----------
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        LivingEntity victim = e.getEntity();
        DamageSource src = e.getSource();

        // 공병 패시브: 폭발물 전문가 (폭발 피해 일반 50%, 각성 80% 감소)
        if (victim instanceof ServerPlayer ep && src.is(DamageTypeTags.IS_EXPLOSION)) {
            int ej = ScoreUtil.get(ep, "job_id");
            if (ej == 9) e.setAmount(e.getAmount() * 0.5f);
            else if (ej == 19) e.setAmount(e.getAmount() * 0.2f);
        }

        if (victim instanceof ServerPlayer vp) {
            float amt = e.getAmount();
            if (active(vp, 4)) {
                amt *= isFront(vp, src) ? 0.25f : 0.7f;
            }
            if (active(vp, 14) && !U.internal) {
                Entity a = src.getEntity();
                if (a instanceof LivingEntity al && al != vp) {
                    boolean old = U.internal;
                    U.internal = true;
                    try {
                        al.hurt(vp.level().damageSources().thorns(vp), amt * 0.4f);
                    } finally {
                        U.internal = old;
                    }
                    U.part(vp.serverLevel(), ParticleTypes.ENCHANTED_HIT, al.getX(), al.getY() + 1, al.getZ(), 6, 0.3, 0.4, 0.3, 0.2);
                }
            }
            // 주변 아틀라스가 일부 대신 맞는다 (체력 6 이하이면 중단)
            MinecraftServer sv = vp.getServer();
            if (sv != null) {
                for (ServerPlayer a : sv.getPlayerList().getPlayers()) {
                    if (a == vp || !a.isAlive() || a.level() != vp.level()) continue;
                    if (!active(a, 14) || a.getHealth() <= 6f || a.distanceToSqr(vp) > 64) continue;
                    float share = amt * 0.3f;
                    amt -= share;
                    a.setHealth(Math.max(1f, a.getHealth() - share));
                    U.part(vp.serverLevel(), ParticleTypes.ENCHANT, a.getX(), a.getY() + 1, a.getZ(), 8, 0.4, 0.6, 0.4, 0.3);
                    break;
                }
            }
            e.setAmount(amt);
        }

        Entity ae = src.getEntity();
        if (ae instanceof ServerPlayer mp && victim != mp) {
            float mb = Marks.bonus(victim, mp);
            if (mb > 0f) e.setAmount(e.getAmount() * (1f + mb));
        }
        if (ae instanceof ServerPlayer ap && !U.internal && victim != ap) {
            PState as = PState.of(ap.getUUID());
            if (as.skillLeft <= 0) return;
            switch (as.skillJob) {
                case 11:
                    Stacks.add(ap, as, 1);
                    break;
                case 6:
                    if (isBehind(ap, victim)) {
                        e.setAmount(e.getAmount() * 2.5f);
                        ServerLevel lv = ap.serverLevel();
                        U.part(lv, ParticleTypes.CRIT, victim.getX(), victim.getY() + 1, victim.getZ(), 20, 0.4, 0.5, 0.4, 0.4);
                        U.snd(lv, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.8f);
                        U.bar(ap, "배후 치명타!");
                    }
                    break;
                case 17:
                    Stacks.tyrHit(ap, as, victim);
                    break;
                default:
                    break;
            }
        }
    }

    /** 공격이 피해자의 정면에서 왔는지. */
    private static boolean isFront(ServerPlayer p, DamageSource src) {
        Entity a = src.getEntity();
        if (a == null) a = src.getDirectEntity();
        if (a == null) return false;
        Vec3 to = a.position().subtract(p.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        if (flat.lengthSqr() < 1.0E-4) return true;
        Vec3 look = p.getLookAngle();
        Vec3 lf = new Vec3(look.x, 0, look.z);
        if (lf.lengthSqr() < 1.0E-4) return true;
        return lf.normalize().dot(flat.normalize()) > 0.2;
    }

    /** 공격자가 피해자의 등 뒤에 있는지. */
    private static boolean isBehind(ServerPlayer attacker, LivingEntity victim) {
        Vec3 to = attacker.position().subtract(victim.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        if (flat.lengthSqr() < 1.0E-4) return true;
        Vec3 look = victim.getLookAngle();
        Vec3 lf = new Vec3(look.x, 0, look.z);
        if (lf.lengthSqr() < 1.0E-4) return false;
        return lf.normalize().dot(flat.normalize()) < -0.2;
    }

    // ---------- 사망 ----------
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead instanceof ServerPlayer dp) {
            Deaths.onDeath(dp);
            AbilityTick.reset(dp, PState.of(dp.getUUID()));
        }
        Entity k = e.getSource().getEntity();
        if (k instanceof ServerPlayer kp && dead != kp && active(kp, 16)) {
            PState ks = PState.of(kp.getUUID());
            MinecraftServer sv = kp.getServer();
            long now = sv == null ? 0 : sv.getTickCount();
            if (now - ks.thanatosLast >= 100) {
                ks.thanatosLast = now;
                ScoreUtil.set(kp, "job_cd", 0);
                U.effQ(kp, MobEffects.INVISIBILITY, 80, 0);
                U.part(kp.serverLevel(), ParticleTypes.SOUL, kp.getX(), kp.getY() + 1, kp.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
                U.bar(kp, "죽음의 그림자: 은신, 쿨타임 초기화!");
            }
        }
    }

    // ---------- 농부: 수확량과 식량 효율 ----------
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !active(p, 5)) return;
        if (!(e.getLevel() instanceof ServerLevel lv)) return;
        BlockState s = e.getState();
        if (s.getBlock() instanceof CropBlock c && c.isMaxAge(s)) {
            List<ItemStack> drops = Block.getDrops(s, lv, e.getPos(), lv.getBlockEntity(e.getPos()), p, p.getMainHandItem());
            for (ItemStack d : drops) Block.popResource(lv, e.getPos(), d.copy());
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !active(p, 5)) return;
        if (!(e.getEntity() instanceof Animal)) return;
        List<ItemEntity> extra = new ArrayList<>();
        for (ItemEntity d : e.getDrops()) {
            ItemStack s = d.getItem();
            if (s.isEdible()) {
                extra.add(new ItemEntity(d.level(), d.getX(), d.getY(), d.getZ(), s.copy()));
            }
        }
        e.getDrops().addAll(extra);
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack it = e.getItem();
        if (it.hasTag() && it.getTag().getBoolean("jm_berry")) {
            p.heal(8f);
            U.part(p.serverLevel(), ParticleTypes.HEART, p.getX(), p.getY() + 1.5, p.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
        }
        if (!active(p, 5)) return;
        FoodProperties fp = it.getFoodProperties(p);
        if (fp != null) {
            p.getFoodData().eat(fp.getNutrition(), fp.getSaturationModifier());
            p.heal(fp.getNutrition() * 0.5f);
        }
    }

    // ---------- 접속과 서버 종료 정리 ----------
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            PState st = PState.of(p.getUUID());
            AbilityTick.reset(p, st);
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        Models.discardAll();
        Zone.clear();
        Engineer.clear();
        Marks.clear();
        PState.clearAll();
        Deaths.RECS.clear();
    }
}
