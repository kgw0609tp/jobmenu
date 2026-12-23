package com.jobmenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

public final class ScoreUtil {
    private ScoreUtil() {}

    /** 모드가 직접 쓰는 점수판(V 스킬 쿨타임)이 없으면 만든다. 데이터팩이 먼저 만들었으면 아무 일도 하지 않는다. */
    public static void ensure(net.minecraft.server.MinecraftServer sv) {
        Scoreboard sb = sv.getScoreboard();
        if (sb.getObjective("job_cdv") == null) {
            sb.addObjective("job_cdv", net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,
                    net.minecraft.network.chat.Component.literal("job_cdv"),
                    net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER);
        }
    }

    public static int get(ServerPlayer p, String objectiveName) {
        Scoreboard sb = p.getScoreboard();
        Objective obj = sb.getObjective(objectiveName);
        if (obj == null) return 0;
        return sb.getOrCreatePlayerScore(p.getScoreboardName(), obj).getScore();
    }

    public static void set(ServerPlayer p, String objectiveName, int value) {
        Scoreboard sb = p.getScoreboard();
        Objective obj = sb.getObjective(objectiveName);
        if (obj == null) return;
        sb.getOrCreatePlayerScore(p.getScoreboardName(), obj).setScore(value);
    }
}
