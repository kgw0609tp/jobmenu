package com.jobmenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

public final class ScoreUtil {
    private ScoreUtil() {}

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
