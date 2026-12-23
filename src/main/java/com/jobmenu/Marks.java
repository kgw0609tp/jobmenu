package com.jobmenu;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** 표식: 표식을 남긴 플레이어가 그 적에게 주는 피해가 일정 시간 늘어난다 (저격수 표적 지정, 타나토스 표식). */
public final class Marks {
    private Marks() {}

    private static final class Mark {
        final UUID owner;
        final float bonus;
        final long until;

        Mark(UUID owner, float bonus, long until) {
            this.owner = owner;
            this.bonus = bonus;
            this.until = until;
        }
    }

    private static final Map<Integer, Mark> MAP = new HashMap<>();

    /** 대상에게 표식을 남긴다. bonus 0.3 = 피해 +30%. */
    public static void add(LivingEntity target, ServerPlayer owner, float bonus, int ticks, int rgb) {
        MinecraftServer sv = owner.getServer();
        if (sv == null) return;
        MAP.put(target.getId(), new Mark(owner.getUUID(), bonus, sv.getTickCount() + ticks));
        U.effQ(target, MobEffects.GLOWING, ticks, 0);
        final LivingEntity t = target;
        final int color = rgb;
        Zone.add(owner, target.position(), 0, ticks, z -> {
            if (!t.isAlive()) {
                z.age = z.life;
                return;
            }
            if (t.level() == z.level && z.age % 6 == 0) {
                U.part(z.level, Abilities.dust(color, 1.5f), t.getX(), t.getY() + t.getBbHeight() + 0.6, t.getZ(), 4, 0.2, 0.1, 0.2, 0);
                U.part(z.level, ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 2, 0.3, 0.4, 0.3, 0.05);
            }
        });
    }

    /** attacker 가 victim 에게 줄 때 늘어나는 비율. 없으면 0. */
    public static float bonus(LivingEntity victim, ServerPlayer attacker) {
        if (MAP.isEmpty()) return 0f;
        Mark m = MAP.get(victim.getId());
        if (m == null || !m.owner.equals(attacker.getUUID())) return 0f;
        MinecraftServer sv = attacker.getServer();
        if (sv == null || sv.getTickCount() > m.until) return 0f;
        return m.bonus;
    }

    public static void prune(long now) {
        Iterator<Map.Entry<Integer, Mark>> it = MAP.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().until < now) it.remove();
        }
    }

    public static void clear() {
        MAP.clear();
    }
}
