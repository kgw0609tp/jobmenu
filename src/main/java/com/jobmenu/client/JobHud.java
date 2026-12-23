package com.jobmenu.client;

import java.util.List;

import com.jobmenu.ClientState;
import com.jobmenu.JobMenuMod;
import com.jobmenu.Jobs;
import com.jobmenu.MarkersPacket;
import com.jobmenu.ScreenFxState;
import com.mojang.blaze3d.systems.RenderSystem;

import org.joml.Quaternionf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** 화면 왼쪽 위 HUD: 엠블렘, C/V/X 스킬 아이콘, 궁극기/각성 바, 사용 연출. */
public final class JobHud {
    private JobHud() {}

    private static final String[] DIR = {"앞", "앞 오른쪽", "오른쪽", "뒤 오른쪽", "뒤", "뒤 왼쪽", "왼쪽", "앞 왼쪽"};

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(JobMenuMod.MODID, "textures/gui/" + name + ".png");
    }

    private static final ResourceLocation[] FRAME = new ResourceLocation[9];
    private static final ResourceLocation[] FRAME_AWK = new ResourceLocation[9];
    /** [직업][0 C, 1 V, 2 X, 3 각성 C, 4 각성 V, 5 각성 X] */
    private static final ResourceLocation[][] GLY = new ResourceLocation[9][6];
    private static final String[] GN = {"c", "v", "x", "ca", "va", "xa"};

    /** 직업별 배치. {엠블렘x,y, 제목x,y, C x,y, V x,y, X x,y, 궁극기바 x,y,w,h, 각성바 x,y,w,h, 지속바 x,y,w,h} (h가 w보다 크면 세로 바) */
    private static final int[][] LAY = {
        /* 군인   가로 */ {0, 0, 34, 3,   0, 42,  44, 42,  88, 42,    0, 82, 124, 9,    0, 94, 124, 9,    0, 106, 124, 7},
        /* 저격수 피라미드 */ {0, 0, 34, 3,   0, 62,  88, 62,  44, 42,    0, 102, 124, 9,   0, 114, 124, 9,   0, 126, 124, 7},
        /* 의사   십자 */ {48, 84, 0, 3,   0, 66,  88, 66,  44, 42,    0, 116, 124, 9,   0, 128, 124, 9,   0, 140, 124, 7},
        /* 탱커   세로 */ {0, 0, 34, 3,   0, 42,  0, 82,  0, 122,    44, 42, 14, 116,  62, 42, 14, 116,  80, 42, 11, 116},
        /* 농부   물결 */ {0, 0, 34, 3,   0, 42,  44, 54,  88, 42,    0, 94, 124, 9,    0, 106, 124, 9,   0, 118, 124, 7},
        /* 암살자 사선 아래 */ {0, 0, 34, 3,   0, 42,  40, 64,  80, 86,    0, 128, 124, 9,   0, 140, 124, 9,   0, 152, 124, 7},
        /* 검사   사선 위 */ {0, 0, 34, 3,   0, 86,  40, 64,  80, 42,    0, 128, 124, 9,   0, 140, 124, 9,   0, 152, 124, 7},
        /* 광부   격자 */ {0, 0, 34, 3,   0, 42,  44, 42,  0, 82,     44, 88, 80, 9,    44, 100, 80, 9,   44, 112, 80, 7},
        /* 공병   아치 (V가 가운데 위) */ {0, 0, 34, 3,   0, 62,  44, 44,  88, 62,    0, 102, 124, 9,   0, 114, 124, 9,   0, 126, 124, 7},
    };
    /** 직업별 테두리 색 (각성하면 금색). */
    private static final int[] EDGE = {0xFF969CA6, 0xFF3AC4CC, 0xFFEEF6F2, 0xFF5A80D0, 0xFF9A703A, 0xFF8A44C0, 0xFFE69CE0, 0xFFB08456, 0xFFB0B8C8};
    /** 궁극기 바 칸 모양: true = 칸마다 떨어진 조각, false = 가는 눈금 */
    private static final boolean[] CELLS = {true, false, false, true, false, false, false, true, true};

    static {
        for (int i = 0; i < 9; i++) {
            FRAME[i] = tex("f" + i);
            FRAME_AWK[i] = tex("f" + i + "a");
            for (int k = 0; k < 6; k++) GLY[i][k] = tex("g" + i + "_" + GN[k]);
        }
    }
    private static final ResourceLocation VIGNETTE = tex("vignette");
    private static final ResourceLocation RING = tex("burst_ring");
    private static final ResourceLocation BANNER = tex("banner");

    private static final ResourceLocation[] ICON = new ResourceLocation[9];
    private static final ResourceLocation[] ICON_AWK = new ResourceLocation[9];

    static {
        for (int i = 0; i < 9; i++) {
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

        // ---- 왼쪽 위 HUD: 직업마다 배치와 모양이 다르다 ----
        final int px = 6;
        final int py = 6;
        final int[] L = LAY[idx];
        final int edge = awakened ? 0xFFFFD45A : EDGE[idx];
        final int lc = light(color); // 어두운 배경에서도 잘 보이게 밝힌 직업 색
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 180.0);

        // 엠블렘 + 직업 이름
        outline(g, px + L[0] - 1, py + L[1] - 1, 30, 30, edge);
        g.blit(awakened ? ICON_AWK[idx] : ICON[idx], px + L[0], py + L[1], 28, 28, 0, 0, 32, 32, 32, 32);
        String title = awakened ? Jobs.AWAKEN[idx] : Jobs.NAME[idx];
        g.drawString(font, title, px + L[2], py + L[3], 0xFF000000 | lc, true);
        small(g, font, awakened ? "각성 직업" : "일반 직업", px + L[2], py + L[3] + 13, awakened ? 0xFFFFD45A : 0xFFB8A070);

        // 능력을 쓴 순간에만 뜨는 능력 이름
        if (ClientState.popTime > 0) {
            float pf = Math.min(1f, ClientState.popTime / 15f);
            int pa = Math.max(5, (int) (pf * 255));
            String pn = ClientState.popSlot == 0 ? Jobs.skillName(jid) : (ClientState.popSlot == 1 ? Jobs.vSkillName(jid) : Jobs.ultName(jid));
            small(g, font, pn, px, py + 31, (pa << 24) | (lc & 0xFFFFFF));
        }

        // 스킬 아이콘 3개
        final int o = awakened ? 3 : 0;
        boolean cReady = ClientState.cd <= 0;
        float cCover = cReady ? 0f : Math.min(1f, ClientState.cd / (float) ClientState.skillCdMax(jid));
        slot(g, font, px + L[4], py + L[5], idx, GLY[idx][o], "C", color, awakened, cReady, cCover, 0f, cReady ? null : clock(ClientState.cd), pulse);

        boolean vReady = ClientState.cdv <= 0;
        float vCover = vReady ? 0f : Math.min(1f, ClientState.cdv / (float) ClientState.V_CD_MAX);
        slot(g, font, px + L[6], py + L[7], idx, GLY[idx][o + 1], "V", color, awakened, vReady, vCover, 0f, vReady ? null : clock(ClientState.cdv), pulse);

        boolean uReady = ClientState.skillCount >= 20;
        float uFrac = Math.min(1f, ClientState.skillCount / 20f);
        slot(g, font, px + L[8], py + L[9], idx, GLY[idx][o + 2], "X", color, awakened, uReady, 0f, uReady ? 0f : uFrac, uReady ? null : ClientState.skillCount + "/20", pulse);

        // 궁극기 바 (20칸)
        bar(g, font, px + L[10], py + L[11], L[12], L[13], uFrac, uReady ? 0xFFD45A : lc, edge, CELLS[idx], uReady ? (float) (0.25 + 0.4 * pulse) : 0f,
                uReady ? "궁극기 준비!" : "궁극기 " + ClientState.skillCount + "/20", uReady ? 0xFFFFE680 : 0xFFE8F0FF);

        // 각성 바
        if (awakened) {
            bar(g, font, px + L[14], py + L[15], L[16], L[17], 1f, 0xFFD45A, edge, false, (float) (0.15 + 0.25 * pulse), "각성 완료", 0xFFFFF0B0);
        } else {
            float frac = ClientState.awakenMax > 0 ? Math.min(1f, ClientState.awakenCur / (float) ClientState.awakenMax) : 0f;
            bar(g, font, px + L[14], py + L[15], L[16], L[17], frac, 0x66DD66, edge, false, 0f,
                    "각성 " + ClientState.awakenCur + "/" + ClientState.awakenMax, 0xFFE8FFE8);
        }

        // 능력 지속 시간 (쓰는 동안에만)
        if (ClientState.activeLeft > 0 && ClientState.activeTotal > 0) {
            float frac = Math.min(1f, ClientState.activeLeft / (float) ClientState.activeTotal);
            bar(g, font, px + L[18], py + L[19], L[20], L[21], frac, lc, edge, false, 0f,
                    String.format("지속 %.1f초", ClientState.activeLeft / 20f), 0xFFFFFFFF);
        }
        untint();
    };

    /** 직업 색을 흰색 쪽으로 45% 섞어 어두운 바탕에서도 읽히게 한다. */
    private static int light(int rgb) {
        int r = (rgb >> 16) & 255, gg = (rgb >> 8) & 255, b = rgb & 255;
        r += (255 - r) * 45 / 100;
        gg += (255 - gg) * 45 / 100;
        b += (255 - b) * 45 / 100;
        return (r << 16) | (gg << 8) | b;
    }

    private static String clock(int ticks) {
        int sec = (ticks + 19) / 20;
        if (sec >= 60) return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
        return String.valueOf(sec);
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int argb) {
        g.fill(x, y, x + w, y + 1, argb);
        g.fill(x, y + h - 1, x + w, y + h, argb);
        g.fill(x, y, x + 1, y + h, argb);
        g.fill(x + w - 1, y, x + w, y + h, argb);
    }

    /** 스킬 아이콘 한 칸. cover = 쿨타임이 남은 비율(위에서 어둡게 덮음), rise = 아래에서 차오르는 비율(궁극기). */
    private static void slot(GuiGraphics g, Font font, int x, int y, int idx, ResourceLocation glyph, String key, int rgb,
                             boolean awk, boolean ready, float cover, float rise, String text, double pulse) {
        ResourceLocation fr = awk ? FRAME_AWK[idx] : FRAME[idx];
        g.blit(fr, x, y, 0, 0, 36, 36, 36, 36);
        if (ready) tint(rgb, 1f);
        else tint(0x999999, 0.5f);
        g.blit(glyph, x + 6, y + 6, 0, 0, 24, 24, 24, 24);
        untint();
        if (cover > 0f) {
            g.fill(x + 3, y + 3, x + 33, y + 3 + (int) (30 * cover), 0x90000000);
        }
        if (rise > 0f) {
            int hh = (int) (30 * rise);
            g.fill(x + 3, y + 33 - hh, x + 33, y + 33, (0x55 << 24) | (rgb & 0xFFFFFF));
        }
        if (ready) {
            tint(0xFFF2A0, (float) (0.2 + 0.4 * pulse));
            g.blit(fr, x, y, 0, 0, 36, 36, 36, 36);
            untint();
        }
        if (text != null) g.drawCenteredString(font, text, x + 18, y + 14, 0xFFFFFFFF);
        small(g, font, key, x + 5, y + 26, 0xFFE8C870);
    }

    /** 바 (가로 또는 세로). 세로는 아래에서 위로 차오르고 글자는 옆으로 눕는다. cells = 칸마다 떨어진 조각, 아니면 가는 눈금. */
    private static void bar(GuiGraphics g, Font font, int x, int y, int w, int h, float frac, int rgb, int edge, boolean cells,
                            float glow, String label, int labelColor) {
        final boolean vert = h > w;
        frac = Math.max(0f, Math.min(1f, frac));
        g.fill(x, y, x + w, y + h, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1A140C);
        int iw = w - 2;
        int ih = h - 2;
        if (vert) {
            int fh = (int) (ih * frac);
            if (fh > 0) {
                g.fill(x + 1, y + 1 + ih - fh, x + 1 + iw, y + 1 + ih, 0xFF000000 | rgb);
                g.fill(x + 1, y + 1 + ih - fh, x + 2, y + 1 + ih, 0x66FFFFFF);
            }
        } else {
            int fw = (int) (iw * frac);
            if (fw > 0) {
                g.fill(x + 1, y + 1, x + 1 + fw, y + 1 + ih, 0xFF000000 | rgb);
                g.fill(x + 1, y + 1, x + 1 + fw, y + 2, 0x66FFFFFF);
            }
        }
        if (label != null && label.startsWith("궁극기")) { // 20칸 구분선
            for (int i = 1; i < 20; i++) {
                if (!cells && i % 5 != 0) continue;
                int col = cells ? 0xAA000000 : 0x66000000;
                if (vert) {
                    int sy = y + 1 + (int) (ih * i / 20f);
                    g.fill(x + 1, sy, x + w - 1, sy + 1, col);
                } else {
                    int sx = x + 1 + (int) (iw * i / 20f);
                    g.fill(sx, y + 1, sx + 1, y + h - 1, col);
                }
            }
        }
        if (glow > 0f) outline(g, x, y, w, h, (Math.min(255, (int) (glow * 255)) << 24) | 0xFFF2A0);
        if (label != null) {
            if (vert) {
                g.pose().pushPose();
                g.pose().translate((float) (x + 3), (float) (y + h - 3), 0.0f);
                g.pose().mulPose(new Quaternionf().rotateZ((float) Math.toRadians(-90.0)));
                g.pose().scale(0.75f, 0.75f, 1.0f);
                g.drawString(font, label, 0, 0, labelColor, true);
                g.pose().popPose();
            } else {
                small(g, font, label, x + 4, y + (h >= 9 ? 1 : 0), labelColor);
            }
        }
    }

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

    /** 능력 이름처럼 길 수 있는 글자는 80% 크기로 그려서 칸 안에 들어오게 한다. */
    private static void small(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate((float) x, (float) y, 0.0f);
        g.pose().scale(0.8f, 0.8f, 1.0f);
        g.drawString(font, text, 0, 0, color, true);
        g.pose().popPose();
    }
}
