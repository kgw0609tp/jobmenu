package com.jobmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 일정 시간 동안 매 틱 실행되는 능력 효과 (포격, 결계, 덫 등). */
public final class Zone {
    public interface Fn {
        void tick(Zone z);
    }

    private static final List<Zone> ALL = new ArrayList<>();

    public final MinecraftServer server;
    public final ServerLevel level;
    public final UUID ownerId;
    public Vec3 pos;
    public Vec3 vel = Vec3.ZERO;
    public final double radius;
    public int age;
    public final int life;
    public final Fn fn;
    public Runnable end;

    private Zone(ServerPlayer owner, Vec3 pos, double radius, int life, Fn fn) {
        this.server = owner.getServer();
        this.level = owner.serverLevel();
        this.ownerId = owner.getUUID();
        this.pos = pos;
        this.radius = radius;
        this.life = life;
        this.fn = fn;
    }

    public static Zone add(ServerPlayer owner, Vec3 pos, double radius, int life, Fn fn) {
        Zone z = new Zone(owner, pos, radius, life, fn);
        ALL.add(z);
        return z;
    }

    public ServerPlayer owner() {
        return server.getPlayerList().getPlayer(ownerId);
    }

    public static void tickAll() {
        if (ALL.isEmpty()) return;
        for (Zone z : new ArrayList<>(ALL)) {
            boolean dead = z.age >= z.life || z.owner() == null;
            if (!dead) {
                try {
                    z.fn.tick(z);
                } catch (RuntimeException ex) {
                    dead = true;
                    ex.printStackTrace();
                }
                z.age++;
            }
            if (dead) {
                if (z.end != null) {
                    try {
                        z.end.run();
                    } catch (RuntimeException ex) {
                        ex.printStackTrace();
                    }
                }
                ALL.remove(z);
            }
        }
    }

    public static void clear() {
        ALL.clear();
    }
}
