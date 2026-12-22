package com.jobmenu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

/** /직업정보 : 능력 설명을 채팅창에 보여 준다. 설명은 능력 코드의 실제 수치를 기준으로 썼다. */
public final class JobInfo {
    private JobInfo() {}

    /** 한 직업당 4줄: 스킬, 궁극기, 각성 스킬, 각성 궁극기. "피해 N"은 게임 날짜 배율(1~3배)이 곱해진다. */
    private static final String[][] D = {
        { // 1 군인
            "30초간 이동속도 II. 들고 있는 TaCZ 총의 탄창이 쏠 때마다 자동으로 다시 찬다.",
            "조준한 곳(최대 40칸)에 5초간 포격. 반경 7칸 안에 포탄이 계속 떨어진다. 포탄당 피해 30 (반경 3.5칸).",
            "30초간 전쟁의 광기. 사격하거나 공격할 때마다 중첩(최대 8). 중첩이 쌓이면 공격력과 이동속도가 오르고, 35% 확률로 탄약이 소모되지 않는다. 5초간 공격이 없으면 중첩이 사라진다.",
            "주변 20칸의 아군에게 15초간 힘 IV와 저항 I. 반경 14칸 안에 5초간 포탄이 쏟아진다. 포탄당 피해 25.",
        },
        { // 2 저격수
            "30초간 정조준. 0.5초 이상 가만히 서 있으면 힘 III와 저항 I을 받고 탄창이 자동으로 다시 찬다. 움직이면 풀린다.",
            "조준선 위의 적(최대 80칸) 1명에게 방어 무시 피해 150. 대상이 없으면 발동되지 않는다.",
            "20초간 태양의 눈. 34칸 안의 적이 빛나서 벽 너머로 보인다. 총을 쏠 때마다 빛의 광선이 나가 피해 15를 준다 (0.25초에 1번까지).",
            "1초간 충전한 뒤 65칸 길이의 광선을 쏜다. 광선에 닿은 모든 적에게 피해 120.",
        },
        { // 3 의사
            "즉시 발동. 8칸 안에서 체력 비율이 가장 낮은 아군(나 포함)을 체력 20(하트 10칸) 회복하고 나쁜 효과를 지운다.",
            "15초간 반경 32칸 안의 아군 전원에게 1초마다 재생 II, 이동속도 II, 체력 2 회복.",
            "30초간 생명의 손길. 1초마다 10칸 안의 아군을 체력 2 회복한다. 체력이 가득 찬 아군은 대신 보호막(최대 8)이 생긴다.",
            "죽은 지 30초 안의 아군 전원을 사망 위치에서 되살린다. 8초간 32칸 안의 아군 전원이 죽지 않고 재생 III를 받는다.",
        },
        { // 4 탱커
            "15초간 받는 피해가 정면에서는 75%, 그 밖에서는 30% 줄고 밀려나지 않는다.",
            "10초간 저항 II와 보호막 12. 반경 12칸 안의 적이 나를 목표로 삼는다.",
            "20초간 티탄의 갑주. 밀려나지 않고, 나를 때린 적에게 받은 피해의 40%를 되돌려 준다. 8칸 안의 아군이 맞는 피해의 30%를 대신 맞는다 (내 체력이 6 이하이면 중단). 체력이 4 이하이면 발동되지 않는다.",
            "10초간 반경 10칸의 결계. 안의 적은 이동불가 수준으로 느려지고 약해지며 공격을 멈춘다. 안의 아군은 저항 V와 불사 상태가 된다.",
        },
        { // 5 농부
            "60초간 다 자란 작물을 캐면 수확물이 2배. 동물 고기 드롭 2배. 음식을 먹으면 허기와 체력이 더 회복된다.",
            "조준한 곳(최대 8칸)에 20초간 가시덤불 덫(반경 5칸). 안의 적은 거의 못 움직이고, 1초마다 피해 8를 받는다.",
            "30초간 풍요의 대지. 지나간 자리에 생명의 땅(반경 3칸)이 8초간 남는다. 안의 아군은 재생 I과 이동속도 I, 적은 감속과 1초마다 피해 4를 받는다.",
            "즉시 발동. 반경 12칸의 적에게 피해 20를 주고 공중에 띄운다. 아군은 10초간 재생 III. 주변에 회복 열매 6더미가 떨어진다 (먹으면 체력 8).",
        },
        { // 6 암살자
            "15초간 투명. 3칸보다 먼 적은 나를 놓친다. 적의 등 뒤에서 공격하면 피해 2.5배. 이 동안 처치하면 각성 진행도가 오른다.",
            "조준한 적(최대 16칸)의 등 뒤로 순간이동해 0.8초간 연속 베기. 반경 2.5칸에 3틱마다 피해 22. 등 뒤에 설 공간이 없으면 발동되지 않는다.",
            "20초간 죽음의 그림자. 플레이어가 적을 처치하면 쿨타임이 즉시 초기화되고 4초간 투명해진다 (5초에 1번).",
            "반경 16칸에서 체력이 35% 이하인 적을 즉시 처형. 8초간 주변 적은 나를 잃고 도망간다.",
        },
        { // 7 검사
            "10초간 패링. 근접 공격과 투사체를 튕겨 낸다. 근접 공격은 공격자에게 피해 12를 되돌리고 밀어낸다 (0.75초에 1번).",
            "바라보는 방향으로 12칸을 순식간에 돌진한다. 지나간 적 모두에게 피해 70.",
            "20초간 전신의 검기. 근접 공격이 맞을 때마다 앞 16칸으로 검기가 나가 다른 적에게 피해 12. 맞을 때마다 공격 속도가 오른다 (최대 20중첩). 5초간 안 맞으면 사라진다.",
            "10초간 반경 8칸의 결투장. 안에 있으면 힘 III, 안의 적은 0.5초마다 피해 15.",
        },
        { // 8 광부
            "40초간 성급함 IV. 20칸 안의 광물과 보관함(상자, 통, 셜커 상자)이 벽 너머로 표시된다.",
            "다이너마이트를 던진다. 닿거나 3초 뒤에 폭발한다. 반경 3칸 피해 60. 블록은 부서지지 않는다.",
            "C키를 누르면 신화의 대장간 창이 열린다. 손에 든 무기나 방어구를 재료로 최대 +10까지 강화한다. 쿨타임 10분이 적용된다.",
            "10초간 반경 7칸에서 화산이 폭발한다. 0.5초마다 피해 25와 불. 중심에 광물과 장비(다이아 3, 에메랄드 2, 네더라이트 조각 2, 금 8, 철 12, 다이아 흉갑, 다이아 검)가 떨어진다.",
        },
    };

    private static final ChatFormatting[] COLOR = {
        ChatFormatting.RED, ChatFormatting.AQUA, ChatFormatting.GREEN, ChatFormatting.BLUE,
        ChatFormatting.YELLOW, ChatFormatting.DARK_PURPLE, ChatFormatting.LIGHT_PURPLE, ChatFormatting.GOLD};
    private static final String[] NAME = {"군인", "저격수", "의사", "탱커", "농부", "암살자", "검사", "광부"};
    private static final String[] ANAME = {"아레스", "아폴론", "아스클레피오스", "아틀라스", "데메테르", "타나토스", "티르", "헤파이스토스"};

    private static Component t(String s, ChatFormatting c, boolean b) {
        return Component.literal(s).withStyle(Style.EMPTY.withColor(c).withBold(b).withItalic(false));
    }

    private static void line(ServerPlayer p, String label, String name, String desc, ChatFormatting c) {
        p.sendSystemMessage(t(label + " " + name, c, true));
        p.sendSystemMessage(t("  " + desc, ChatFormatting.GRAY, false));
    }

    /** 한 직업의 설명을 보낸다. */
    public static void show(ServerPlayer p, int idx) {
        ChatFormatting c = COLOR[idx];
        p.sendSystemMessage(t("━━ " + NAME[idx] + " / " + ANAME[idx] + " ━━", c, true));
        line(p, "[C 스킬]", Jobs.SKILL[idx], D[idx][0], c);
        line(p, "[X 궁극기]", Jobs.ULT[idx], D[idx][1], c);
        line(p, "[각성 C]", Jobs.ASKILL[idx], D[idx][2], ChatFormatting.GOLD);
        line(p, "[각성 X]", Jobs.AULT[idx], D[idx][3], ChatFormatting.GOLD);
    }

    /** 내 직업의 설명. 직업이 없으면 안내만 한다. */
    public static int showMine(ServerPlayer p) {
        int idx = Jobs.idx(ScoreUtil.get(p, "job_id"));
        if (idx < 0) {
            p.sendSystemMessage(t("아직 직업이 없습니다. /직업 으로 직업을 고르세요. 전체 설명은 /직업정보 전체", ChatFormatting.YELLOW, false));
            return 0;
        }
        show(p, idx);
        p.sendSystemMessage(t("※ '피해'는 게임 날짜에 따라 1~3배로 커집니다. 쿨타임 10분. 궁극기는 스킬 20번으로 채워집니다.", ChatFormatting.DARK_GRAY, false));
        return 1;
    }

    public static int showAll(ServerPlayer p) {
        for (int i = 0; i < 8; i++) show(p, i);
        p.sendSystemMessage(t("※ '피해'는 게임 날짜에 따라 1~3배로 커집니다. 쿨타임 10분. 궁극기는 스킬 20번으로 채워집니다.", ChatFormatting.DARK_GRAY, false));
        return 8;
    }
}
