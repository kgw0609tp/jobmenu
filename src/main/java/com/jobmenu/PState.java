package com.jobmenu;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.world.phys.Vec3;

/** 플레이어별 능력 진행 상태 (서버 메모리, 저장하지 않음). */
public final class PState {
    private static final Map<UUID, PState> MAP = new HashMap<>();

    public static PState of(UUID id) {
        return MAP.computeIfAbsent(id, k -> new PState());
    }

    public static void clearAll() {
        MAP.clear();
    }

    public int jobId;
    public int skillJob, skillLeft, skillTotal;
    public int ultLeft, ultTotal;

    // 총 탄약 추적
    public int lastAmmo = -1;
    public String lastGun = "";
    public int lastSlot = -1;

    public int stacks, stackDecay;
    public int still;
    public double lx, lz;
    public int beamCd;
    public long thanatosLast = -1000;
    public int parryCd;
    public int dashLeft;
    public Vec3 dashDir = Vec3.ZERO;
    public final Set<Integer> dashHit = new HashSet<>();
    public int immortal;
    public Vec3 lastPatch;
    public int scanCd;
}
