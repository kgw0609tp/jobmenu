package com.jobmenu.client;

import java.util.List;

import com.jobmenu.ClientState;
import com.jobmenu.JobMenuMod;
import com.jobmenu.Jobs;
import com.jobmenu.MarkersPacket;
import com.jobmenu.ScreenFxState;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** 화면 왼쪽 아래의 RPG 스타일 패널: 엠블렘, 스킬/궁극기/각성/지속 게이지, 사용 연출. */
public final class JobHud {
    private JobHud() {}

    private static final String[] DIR = {"앞", "앞 오른쪽", "오른쪽", "뒤 오른쪽", "뒤", "뒤 왼쪽", "왼쪽", "앞 왼쪽"};

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(JobMenuMod.MODID, "textures/gui/" + name + ".png");
    }

    private static final ResourceLocation PANEL = tex("panel");
    private static final ResourceLocation EMB = tex("emblem_frame");
    private static final ResourceLocation EMB_AWK = tex("emblem_frame_awk");
    private static final ResourceLocation BAR_FRAME = tex("bar_frame");
    private static final ResourceLocation BAR_BACK = tex("bar_back");
    private static final ResourceLocation BAR_FILL = tex("bar_fill");
    private static final ResourceLocation BAR_SEG = tex("bar_seg");
    private static final ResourceLocation LBL_SKILL = tex("lbl_skill");
    private static final ResourceLocation LBL_ULT = tex("lbl_ult");
    private static final ResourceLocation LBL_AWK = tex("lbl_awk");
    private static final ResourceLocation LBL_DUR = tex("lbl_dur");
    private static final ResourceLocation VIGNETTE = tex("vignette");
    private static final ResourceLocation RING = tex("burst_ring");
    private static final ResourceLocation BANNER = tex("banner");

    private static final ResourceLocation[] ICON = new ResourceLocation[8];
    private static final ResourceLocation[] ICON_AWK = new ResourceLocation[8];

    static {
        for (int i = 0; i < 8; i++) {
            ICON[i] = tex("job_" + i);
            ICON_AWK[i] = tex("job_a" + i);
        }
    }

    private static void tint(int rgb, float a) {
        RenderSystem.setShaderColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, a);
    }

    private static void untint() {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    public static final IGuiOverlay OVERLAY = (gui, g, partialTick, w, h) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        Font font = mc.font;

        float flashA = ScreenFxState.flashAlphaNow();
        if (flashA > 0.01f) {
            g.fill(0, 0, w, h, (Math.min(255, (int) (flashA * 255f)) << 24) | (ScreenFxState.flashRgb() & 0xFFFFFF));
        }

        drawMarks(g, font, mc, w);

        int jid = ClientState.jobId;
        if (jid == 0) return;
        boolean awakened = Jobs.awakened(jid);
        int idx = Jobs.idx(jid);
        if (idx < 0) return;
        int color = Jobs.COLOR[idx];

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // ---- 사용 연출: 화면 가장자리 빛 + 퍼지는 고리 + 큰 글씨 ----
        if (ClientState.flashSkill > 0) {
            float f = ClientState.flashSkill / 14f;
            tint(color, 0.75f * f);
            g.blit(VIGNETTE, 0, 0, w, h, 0, 0, 128, 128, 128, 128);
            int size = (int) (60 + (1f - f) * 300);
            tint(color, 0.85f * f);
            g.blit(RING, w / 2 - size / 2, h / 2 - size / 2, size, size, 0, 0, 128, 128, 128, 128);
            untint();
        }
        if (ClientState.flashUlt > 0) {
            float f = ClientState.flashUlt / 50f;
            tint(color, Math.min(1f, 1.1f * f));
            g.blit(VIGNETTE, 0, 0, w, h, 0, 0, 128, 128, 128, 128);
            float prog = 1f - f;
            int size = (int) (80 + prog * 520);
            tint(color, 0.9f * f);
            g.blit(RING, w / 2 - size / 2, h / 2 - size / 2, size, size, 0, 0, 128, 128, 128, 128);
            int size2 = (int) (40 + prog * 320);
            tint(0xFFFFFF, 0.8f * f);
            g.blit(RING, w / 2 - size2 / 2, h / 2 - size2 / 2, size2, size2, 0, 0, 128, 128, 128, 128);
            // 글자 뒤 띠
            int bh = 52;
            int by = h / 4 - 10;
            float ba = f > 0.85f ? (1f - f) / 0.15f : Math.min(1f, f * 2.2f);
            tint(color, 0.85f * ba);
            g.blit(BANNER, 0, by, w, bh, 0, 0, 256, 26, 256, 26);
            untint();
            g.fill(0, 0, w, 14, (((int) (f * 200)) << 24));
            g.fill(0, h - 14, w, h, (((int) (f * 200)) << 24));
            int ta = Math.max(5, (int) (Math.min(1f, f * 3f) * 255));
            String name = Jobs.ultName(jid);
            g.pose().pushPose();
            g.pose().scale(2.0f, 2.0f, 1.0f);
            g.drawCenteredString(font, name, w / 4, (by + 14) / 2, (ta << 24) | 0xFFFFFF);
            g.pose().popPose();
            String sub = awakened ? Jobs.AWAKEN[idx] : Jobs.NAME[idx];
            g.drawCenteredString(font, "- " + sub + " -", w / 2, by + bh + 2, (ta << 24) | (color & 0xFFFFFF));
        }
        if (ClientState.immortal > 0) {
            int a = 30 + (int) (20 * Math.sin(System.currentTimeMillis() / 120.0));
            g.fill(0, 0, w, h, (Math.max(5, a) << 24) | 0xFFFFAA);
            g.drawCenteredString(font, "무적 " + (ClientState.immortal / 20 + 1) + "초", w / 2, 36, 0xFFFFFFAA);
        }

        // ---- RPG 패널 ----
        final int px = 6;
        final int py = h - 88;
        g.blit(PANEL, px, py, 0, 0, 292, 82, 292, 82);

        // 엠블렘 (아이콘 + 프레임)
        g.blit(awakened ? ICON_AWK[idx] : ICON[idx], px + 13, py + 25, 0, 0, 32, 32, 32, 32);
        g.blit(awakened ? EMB_AWK : EMB, px + 5, py + 17, 0, 0, 48, 48, 48, 48);

        // 제목과 키 안내
        String title = awakened ? Jobs.AWAKEN[idx] + " (각성)" : Jobs.NAME[idx];
        g.drawString(font, title, px + 56, py + 5, 0xFF000000 | color, true);
        String keys = "C 스킬 · V 보조 · X 궁극기";
        g.drawString(font, keys, px + 292 - 8 - font.width(keys), py + 5, 0xFFB8A070, true);

        final int bx = px + 68;
        int row = py + 19;

        // 스킬 쿨타임
        boolean skillReady = ClientState.cd <= 0;
        float cdFrac = 1f - Math.min(1f, Math.max(0f, ClientState.cd / (float) ClientState.skillCdMax(jid)));
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 180.0);
        g.blit(LBL_SKILL, px + 56, row + 1, 0, 0, 10, 10, 10, 10);
        gauge(g, bx, row, cdFrac, skillReady ? 0x55FF77 : 0xFF6655, skillReady ? (float) (0.25 + 0.4 * pulse) : 0f, false);
        String skillText = skillReady ? "사용 가능" : (ClientState.cd / 20) + "초";
        g.drawString(font, skillText, bx + 112, row + 2, skillReady ? 0xFF77FF99 : 0xFFFFAAAA, true);
        small(g, font, Jobs.skillName(jid), bx + 158, row + 3, 0xFFC8C8C8);

        // V 스킬 (패널 바로 위 한 줄)
        int vrow = py - 14;
        boolean vReady = ClientState.cdv <= 0;
        float vFrac = 1f - Math.min(1f, Math.max(0f, ClientState.cdv / (float) ClientState.V_CD_MAX));
        g.drawString(font, "V", px + 58, vrow + 2, 0xFFFFE066, true);
        gauge(g, bx, vrow, vFrac, vReady ? 0x66DDFF : 0xFF6655, vReady ? (float) (0.2 + 0.35 * pulse) : 0f, false);
        String vText = vReady ? "사용 가능" : (ClientState.cdv / 20) + "초";
        g.drawString(font, vText, bx + 112, vrow + 2, vReady ? 0xFF88DDFF : 0xFFFFAAAA, true);
        small(g, font, Jobs.vSkillName(jid), bx + 158, vrow + 3, 0xFFC8C8C8);

        // 궁극기 (20칸)
        row += 14;
        boolean ready = ClientState.skillCount >= 20;
        float ultFrac = Math.min(1f, ClientState.skillCount / 20f);
        g.blit(LBL_ULT, px + 56, row + 1, 0, 0, 10, 10, 10, 10);
        gauge(g, bx, row, ultFrac, ready ? 0xFFD45A : 0x5AB4FF, ready ? (float) (0.3 + 0.5 * pulse) : 0f, true);
        String ultText = ready ? "준비 완료!" : ClientState.skillCount + "/20";
        g.drawString(font, ultText, bx + 112, row + 2, ready ? 0xFFFFD700 : 0xFFAADDFF, true);
        small(g, font, Jobs.ultName(jid), bx + 158, row + 3, 0xFFC8C8C8);

        // 각성 진행도
        row += 14;
        g.blit(LBL_AWK, px + 56, row + 1, 0, 0, 10, 10, 10, 10);
        if (awakened) {
            gauge(g, bx, row, 1f, 0xFFD45A, (float) (0.15 + 0.25 * pulse), false);
            g.drawString(font, "각성 완료", bx + 112, row + 2, 0xFFFFD700, true);
        } else {
            float frac = ClientState.awakenMax > 0 ? Math.min(1f, ClientState.awakenCur / (float) ClientState.awakenMax) : 0f;
            gauge(g, bx, row, frac, 0x66DD66, 0f, false);
            g.drawString(font, ClientState.awakenCur + "/" + ClientState.awakenMax, bx + 112, row + 2, 0xFFCCFFCC, true);
        }

        // 능력 지속 시간 (항상 자리를 차지해서 패널이 흔들리지 않는다)
        row += 14;
        g.blit(LBL_DUR, px + 56, row + 1, 0, 0, 10, 10, 10, 10);
        if (ClientState.activeLeft > 0 && ClientState.activeTotal > 0) {
            float frac = Math.min(1f, ClientState.activeLeft / (float) ClientState.activeTotal);
            gauge(g, bx, row, frac, color, 0f, false);
            g.drawString(font, String.format("%.1f초", ClientState.activeLeft / 20f), bx + 112, row + 2, 0xFFFFFFFF, true);
        } else {
            gauge(g, bx, row, 0f, color, 0f, false);
            g.drawString(font, "-", bx + 112, row + 2, 0xFF777777, true);
        }
        untint();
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

    /** 능력 이름처럼 길 수 있는 글자는 80% 크기로 그려서 패널 안에 들어오게 한다. */
    private static void small(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate((float) x, (float) y, 0.0f);
        g.pose().scale(0.8f, 0.8f, 1.0f);
        g.drawString(font, text, 0, 0, color, true);
        g.pose().popPose();
    }

    /** RPG 게이지: 뒷판 + 직업 색으로 칠한 채움 + 금속 프레임. */
    private static void gauge(GuiGraphics g, int x, int y, float frac, int rgb, float glow, boolean seg) {
        g.blit(BAR_BACK, x + 4, y + 2, 0, 0, 100, 8, 100, 8);
        int fw = (int) (100 * Math.max(0f, Math.min(1f, frac)));
        if (fw > 0) {
            tint(rgb, 1f);
            g.blit(BAR_FILL, x + 4, y + 2, 0, 0, fw, 8, 100, 8);
            untint();
        }
        if (seg) g.blit(BAR_SEG, x + 4, y + 2, 0, 0, 100, 8, 100, 8);
        g.blit(BAR_FRAME, x, y, 0, 0, 108, 12, 108, 12);
        if (glow > 0f) {
            tint(0xFFF2A0, Math.min(1f, glow));
            g.blit(BAR_FRAME, x, y, 0, 0, 108, 12, 108, 12);
            untint();
        }
    }
}
