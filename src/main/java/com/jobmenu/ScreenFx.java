package com.jobmenu;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

/** 서버에서 화면 연출 패킷을 보내는 도구. 모드가 없는 플레이어에게는 보내지 않는다. */
public final class ScreenFx {
    private ScreenFx() {}

    private static void send(ServerPlayer sp, int kind, float strength, int ticks, int rgb) {
        if (!Net.CHANNEL.isRemotePresent(sp.connection.connection)) return;
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new FxPacket(kind, strength, ticks, rgb));
    }

    /** 나만 흔들린다. */
    public static void shake(ServerPlayer p, float strength, int ticks) {
        send(p, 0, strength, ticks, 0);
    }

    /** 시전자는 전부, 반경 안의 다른 플레이어는 거리에 따라 약해진 흔들림. */
    public static void shakeNear(ServerPlayer caster, Vec3 center, double radius, float strength, int ticks) {
        ServerLevel lv = caster.serverLevel();
        for (ServerPlayer sp : lv.players()) {
            if (sp == caster) {
                send(sp, 0, strength, ticks, 0);
                continue;
            }
            double d = sp.position().distanceTo(center);
            if (d > radius) continue;
            float k = (float) (1.0 - d / radius);
            send(sp, 0, strength * k * k, ticks, 0);
        }
    }

    /** 시야각 변화. delta 는 도 단위 (양수 = 넓어짐, 음수 = 좁아짐). */
    public static void fov(ServerPlayer p, float delta, int ticks) {
        send(p, 1, delta, ticks, 0);
    }

    /** 화면 전체 번쩍임. alpha 0~1. */
    public static void flash(ServerPlayer p, int rgb, float alpha, int ticks) {
        send(p, 2, alpha, ticks, rgb);
    }
}
