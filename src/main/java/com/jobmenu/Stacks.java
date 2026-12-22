package com.jobmenu;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** 중첩형 능력: 아레스의 광기, 티르의 검기와 공격 속도. */
public final class Stacks {
    private Stacks() {}

    public static final int ARES_MAX = 8;
    public static final int TYR_MAX = 20;

    public static void add(ServerPlayer p, PState st, int n) {
        st.stacks = Math.min(ARES_MAX, st.stacks + n);
        st.stackDecay = 100;
    }

    public static void tickAres(ServerPlayer p, PState st) {
        if (st.stackDecay > 0 && --st.stackDecay == 0) st.stacks = 0;
        if (st.stacks > 0 && st.skillLeft % 10 == 0) {
            U.effQ(p, MobEffects.DAMAGE_BOOST, 40, Math.min(3, st.stacks / 2));
            U.effQ(p, MobEffects.MOVEMENT_SPEED, 40, Math.min(2, st.stacks / 3));
            U.part(p.serverLevel(), ParticleTypes.FLAME, p.getX(), p.getY() + 1.0, p.getZ(), st.stacks, 0.4, 0.6, 0.4, 0.02);
            U.bar(p, "전쟁의 광기 x" + st.stacks);
        }
    }

    /** 티르: 근접 공격이 적중할 때마다 호출. 검기를 날리고 공격 속도를 올린다. */
    public static void tyrHit(ServerPlayer p, PState st, LivingEntity victim) {
        st.stacks = Math.min(TYR_MAX, st.stacks + 1);
        st.stackDecay = 100;
        AttributeInstance as = p.getAttribute(Attributes.ATTACK_SPEED);
        if (as != null) {
            as.removeModifier(Abilities.AS_UUID);
            as.addTransientModifier(new AttributeModifier(Abilities.AS_UUID, "jm_as", 0.2 * st.stacks, AttributeModifier.Operation.ADDITION));
        }
        ServerLevel lv = p.serverLevel();
        Vec3 s = p.getEyePosition().add(0, -0.3, 0);
        Vec3 d = p.getLookAngle();
        Vec3 e = s.add(d.scale(16));
        U.line(lv, ParticleTypes.SWEEP_ATTACK, s.add(d.scale(1.5)), e, 2.0);
        U.line(lv, ParticleTypes.ENCHANTED_HIT, s.add(d.scale(1.5)), e, 0.6);
        float dmg = 12f * U.mult(p);
        for (LivingEntity le : U.enemiesOnLine(lv, s, e, 1.2)) {
            if (le != victim) U.dmg(p, le, dmg);
        }
        U.snd(lv, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.0f + st.stacks * 0.03f);
    }

    public static void tickTyr(ServerPlayer p, PState st) {
        if (st.stackDecay > 0 && --st.stackDecay == 0) {
            st.stacks = 0;
            AttributeInstance as = p.getAttribute(Attributes.ATTACK_SPEED);
            if (as != null) as.removeModifier(Abilities.AS_UUID);
        }
        if (st.stacks > 0 && st.skillLeft % 20 == 0) U.bar(p, "전신의 검기 x" + st.stacks);
    }
}
