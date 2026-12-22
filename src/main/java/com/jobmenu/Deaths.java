package com.jobmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;

/** 최근 사망자 기록. 의사(3)와 아스클레피오스(13)에게만 위치를 보여준다. */
public final class Deaths {
    private Deaths() {}

    public static final int WINDOW = 600; // 30초

    public static final class Rec {
        public UUID uuid;
        public String name;
        public ResourceKey<Level> dim;
        public double x, y, z;
        public long tick;
    }

    public static final List<Rec> RECS = new ArrayList<>();

    public static boolean isDoctor(ServerPlayer p) {
        int id = ScoreUtil.get(p, "job_id");
        return id == 3 || id == 13;
    }

    public static void onDeath(ServerPlayer dead) {
        MinecraftServer sv = dead.getServer();
        if (sv == null) return;
        RECS.removeIf(r -> r.uuid.equals(dead.getUUID()));
        Rec r = new Rec();
        r.uuid = dead.getUUID();
        r.name = dead.getGameProfile().getName();
        r.dim = dead.level().dimension();
        r.x = dead.getX();
        r.y = dead.getY();
        r.z = dead.getZ();
        r.tick = sv.getTickCount();
        RECS.add(r);
        for (ServerPlayer d : sv.getPlayerList().getPlayers()) {
            if (d != dead && d.isAlive() && isDoctor(d)) {
                d.sendSystemMessage(Component.literal("[의사] " + r.name + " 님이 사망했습니다. 위치: "
                        + (int) r.x + ", " + (int) r.y + ", " + (int) r.z + " (30초 안에 부활 가능)"));
                send(d, sv);
            }
        }
    }

    private static void send(ServerPlayer d, MinecraftServer sv) {
        long now = sv.getTickCount();
        List<MarkersPacket.Mark> list = new ArrayList<>();
        for (Rec r : RECS) {
            int left = (int) (WINDOW - (now - r.tick));
            if (left > 0) {
                list.add(new MarkersPacket.Mark(r.name, r.dim.location().toString(), (int) r.x, (int) r.y, (int) r.z, left));
            }
        }
        if (Net.CHANNEL.isRemotePresent(d.connection.connection)) {
            Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> d), new MarkersPacket(list));
        }
    }

    public static void tick(MinecraftServer sv) {
        long now = sv.getTickCount();
        RECS.removeIf(r -> now - r.tick > WINDOW);
        if (now % 20 != 0) return;
        for (ServerPlayer d : sv.getPlayerList().getPlayers()) {
            if (!d.isAlive() || !isDoctor(d)) continue;
            send(d, sv);
            if (now % 20 == 0) {
                ServerLevel lv = d.serverLevel();
                for (Rec r : RECS) {
                    if (!r.dim.equals(lv.dimension())) continue;
                    for (int h = 0; h < 24; h += 2) {
                        lv.sendParticles(d, ParticleTypes.END_ROD, true, r.x, r.y + h, r.z, 1, 0.1, 0, 0.1, 0);
                    }
                }
            }
        }
    }
}
