package com.jobmenu;

import java.util.ArrayList;
import java.util.List;

/** 클라이언트가 마지막으로 받은 직업 상태 (화면에 그릴 때 사용). 클라이언트 전용 클래스를 쓰지 않는다. */
public final class ClientState {
    private ClientState() {}

    public static final int V_CD_MAX = 12000;

    /** C 스킬 쿨타임 최대치. 검사(패링)는 30초, 나머지는 5분. */
    public static int skillCdMax(int jobId) {
        return jobId == 7 ? 600 : 6000;
    }

    public static int jobId, cd, cdv, skillCount, awakenCur, awakenMax;
    public static int activeLeft, activeTotal, immortal;
    public static int flashSkill, flashUlt; // 남은 연출 시간(틱)
    public static int flashJob;
    /** 방금 쓴 능력 이름을 잠깐 보여 주는 용도. popSlot 0 = C, 1 = V, 2 = X. */
    public static int popTime, popSlot;

    public static List<MarkersPacket.Mark> marks = new ArrayList<>();
    public static int marksTime;
    public static long[] orePos = new long[0];
    public static byte[] oreType = new byte[0];
    public static int oreTime;

    public static void update(StatePacket m) {
        int job = m.jobId;
        if (job != 0) {
            if (cd <= 0 && m.cd > 100 && jobId == job) {
                flashSkill = 14;
                flashJob = job;
                popSlot = 0;
                popTime = 50;
            }
            if (cdv <= 0 && m.cdv > 100 && jobId == job) {
                popSlot = 1;
                popTime = 50;
            }
            if (skillCount >= 20 && m.skillCount < 20 && jobId == job) {
                flashUlt = 50;
                flashJob = job;
                popSlot = 2;
                popTime = 50;
            }
        }
        jobId = job;
        cd = m.cd;
        cdv = m.cdv;
        skillCount = m.skillCount;
        awakenCur = m.awakenCur;
        awakenMax = m.awakenMax;
        activeLeft = m.activeLeft;
        activeTotal = m.activeTotal;
        immortal = m.immortal;
    }

    public static void reset() {
        jobId = 0;
        cd = 0;
        cdv = 0;
        skillCount = 0;
        awakenCur = 0;
        awakenMax = 0;
        activeLeft = 0;
        activeTotal = 0;
        immortal = 0;
        flashSkill = 0;
        flashUlt = 0;
        popTime = 0;
        marks = new ArrayList<>();
        marksTime = 0;
        orePos = new long[0];
        oreType = new byte[0];
        oreTime = 0;
    }
}
