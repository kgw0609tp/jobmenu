package com.jobmenu.client;

import java.util.List;

import com.jobmenu.ClientState;
import com.jobmenu.Jobs;
import com.jobmenu.MarkersPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** 화면 왼쪽 아래의 스킬 쿨타임 / 궁극기 게이지 / 각성 진행도 / 지속시간 바와 사용 연출. */
public final class JobHud {
    private JobHud() {}

    private static final String[] DIR = {"앞", "앞 오른쪽", "오른쪽", "뒤 오른쪽", "뒤", "뒤 왼쪽", "왼쪽", "앞 왼쪽"};

    public static final IGuiOverlay OVERLAY = (gui, g, partialTick, w, h) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        Font font = mc.font;

        drawMarks(g, font, mc, w);

        int jid = ClientState.jobId;
        if (jid == 0) return;
        boolean awakened = Jobs.awakened(jid);
        int idx = Jobs.idx(jid);
        if (idx < 0) return;
        int color = Jobs.COLOR[idx];

        // ---- 사용 연출: 화면 번쩍임 + 큰 글씨 ----
        if (ClientState.flashSkill > 0) {
            int a = (int) (ClientState.flashSkill / 14f * 70);
            g.fill(0, 0, w, h, (a << 24) | color);
        }
        if (ClientState.flashUlt > 0) {
            float f = ClientState.flashUlt / 50f;
            g.fill(0, 0, w, h, (((int) (f * 110)) << 24) | color);
            g.fill(0, 0, w, 14, (((int) (f * 200)) << 24));
            g.fill(0, h - 14, w, h, (((int) (f * 200)) << 24));
            int ta = Math.max(5, (int) (f * 255));
            g.pose().pushPose();
            g.pose().scale(2.0f, 2.0f, 1.0f);
            g.drawCenteredString(font, Jobs.ultName(jid), w / 4, h / 8, (ta << 24) | color);
            g.pose().popPose();
        }
        if (ClientState.immortal > 0) {
            int a = 30 + (int) (20 * Math.sin(System.currentTimeMillis() / 120.0));
            g.fill(0, 0, w, h, (Math.max(5, a) << 24) | 0xFFFFAA);
            g.drawCenteredString(font, "무적 " + (ClientState.immortal / 20 + 1) + "초", w / 2, 36, 0xFFFFFFAA);
        }

        // ---- 게이지 바 ----
        int x = 8;
        int y = h - 74;
        String title = awakened ? Jobs.AWAKEN[idx] + " (각성)" : Jobs.NAME[idx];
        g.drawString(font, title, x, y, 0xFF000000 | color, true);

        // 스킬 쿨타임
        int by = y + 12;
        g.drawString(font, "스킬 [C]", x, by, 0xFFFFFFFF, true);
        float cdFrac = 1f - Math.min(1f, Math.max(0f, ClientState.cd / (float) ClientState.SKILL_CD_MAX));
        boolean skillReady = ClientState.cd <= 0;
        bar(g, x + 44, by, 90, 8, cdFrac, skillReady ? 0xFF55FF55 : 0xFFFF5555);
        String skillText = skillReady ? "사용 가능" : (ClientState.cd / 20) + "초";
        g.drawString(font, skillText, x + 140, by, skillReady ? 0xFF55FF55 : 0xFFFFAAAA, true);
        g.drawString(font, Jobs.skillName(jid), x + 196, by, 0xFFAAAAAA, true);

        // 궁극기 게이지 (20칸)
        int uy = by + 12;
        g.drawString(font, "궁극기 [X]", x, uy, 0xFFFFFFFF, true);
        boolean ready = ClientState.skillCount >= 20;
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 150.0);
        int segColor = ready ? (0xFF000000 | (255 << 16) | ((int) (170 + 85 * pulse) << 8)) : 0xFF55AAFF;
        int sx = x + 44;
        for (int i = 0; i < 20; i++) {
            int cx = sx + i * 5;
            g.fill(cx, uy, cx + 4, uy + 8, 0xAA000000);
            if (i < ClientState.skillCount) g.fill(cx, uy, cx + 4, uy + 8, segColor);
        }
        g.drawString(font, ready ? "준비 완료!" : ClientState.skillCount + "/20", x + 150, uy, ready ? 0xFFFFD700 : 0xFFAADDFF, true);
        g.drawString(font, Jobs.ultName(jid), x + 196, uy, 0xFFAAAAAA, true);

        // 각성 진행도
        int ay = uy + 12;
        g.drawString(font, "각성", x, ay, 0xFFFFFFFF, true);
        if (awakened) {
            bar(g, x + 44, ay, 90, 8, 1f, 0xFFFFD700);
            g.drawString(font, "각성 완료", x + 140, ay, 0xFFFFD700, true);
        } else {
            float frac = ClientState.awakenMax > 0 ? Math.min(1f, ClientState.awakenCur / (float) ClientState.awakenMax) : 0f;
            bar(g, x + 44, ay, 90, 8, frac, 0xFF55DD55);
            g.drawString(font, ClientState.awakenCur + "/" + ClientState.awakenMax, x + 140, ay, 0xFFCCFFCC, true);
        }

        // 능력 지속 시간
        if (ClientState.activeLeft > 0 && ClientState.activeTotal > 0) {
            int py = ay + 12;
            g.drawString(font, "지속", x, py, 0xFFFFFFFF, true);
            float frac = Math.min(1f, ClientState.activeLeft / (float) ClientState.activeTotal);
            bar(g, x + 44, py, 90, 8, frac, 0xFF000000 | color);
            g.drawString(font, String.format("%.1f초", ClientState.activeLeft / 20f), x + 140, py, 0xFFFFFFFF, true);
        }
    };

    /** 의사에게만 오는 사망자 위치 안내. */
    private static void drawMarks(GuiGraphics g, Font font, Minecraft mc, int w) {
        List<MarkersPacket.Mark> marks = ClientState.marks;
        if (marks == null || marks.isEmpty()) return;
        LocalPlayer pl = mc.player;
        String dim = mc.level == null ? "" : mc.level.dimension().location().toString();
        int y = 30;
        g.drawString(font, "사망한 아군", w - 8 - font.width("사망한 아군"), y, 0xFFFF5555, true);
        y += 11;
        for (MarkersPacket.Mark m : marks) {
            String line;
            if (!m.dim.equals(dim)) {
                line = m.name + " (다른 차원) " + m.left / 20 + "초";
            } else {
                double dx = m.x + 0.5 - pl.getX();
                double dz = m.z + 0.5 - pl.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                double ang = Math.toDegrees(Math.atan2(-dx, dz));
                double diff = Mth.wrapDegrees(ang - pl.getYRot());
                int k = (int) Math.round(diff / 45.0);
                k = ((k % 8) + 8) % 8;
                line = m.name + " " + DIR[k] + " " + (int) dist + "m (" + m.x + ", " + m.y + ", " + m.z + ") " + m.left / 20 + "초";
            }
            g.drawString(font, line, w - 8 - font.width(line), y, 0xFFFFFFFF, true);
            y += 10;
            if (y > 120) break;
        }
    }

    private static void bar(GuiGraphics g, int x, int y, int width, int height, float frac, int color) {
        g.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF000000);
        g.fill(x, y, x + width, y + height, 0xFF333333);
        int filled = (int) (width * Math.max(0f, Math.min(1f, frac)));
        if (filled > 0) {
            g.fill(x, y, x + filled, y + height, color);
            g.fill(x, y, x + filled, y + 2, 0x55FFFFFF);
        }
    }
}
