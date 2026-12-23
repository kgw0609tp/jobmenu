package com.jobmenu;

/** 직업 이름과 능력 이름 모음. 직업 번호: 1~9 = 일반, 11~19 = 각성. */
public final class Jobs {
    private Jobs() {}

    public static final String[] NAME = {"군인", "저격수", "의사", "탱커", "농부", "암살자", "검사", "광부", "공병"};
    public static final String[] AWAKEN = {"아레스", "아폴론", "아스클레피오스", "아틀라스", "데메테르", "타나토스", "티르", "헤파이스토스", "프로메테우스"};
    public static final String[] SKILL = {"전술 사격", "정조준", "응급 처치", "방패 올리기", "자급자족", "은신 기동", "패링", "자원 탐지", "지뢰 설치"};
    public static final String[] ULT = {"지원 폭격", "헤드샷", "아드레날린 투여", "도발의 함성", "가시덤불 덫", "급소 찌르기", "발도술", "다이너마이트", "자동 포탑"};
    public static final String[] ASKILL = {"전쟁의 광기", "태양의 눈", "생명의 손길", "티탄의 갑주", "풍요의 대지", "죽음의 그림자", "전신의 검기", "신화의 대장간", "연쇄 지뢰밭"};
    public static final String[] AULT = {"아레스의 강림", "심판의 광선", "기적의 소생", "천공의 결계", "대지의 분노", "사신의 선고", "무한의 결투장", "화산 폭발", "궤도 폭격"};
    public static final String[] VSKILL = {"수류탄", "표적 지정", "보호막 주사", "방패 돌진", "열매 심기", "연막탄", "회피 베기", "광물비", "드론 폭격"};
    public static final String[] AVSKILL = {"집속탄", "다중 표적", "전체 보호막", "대지 강타", "풍요의 열매", "표식", "검기 3연", "보석비", "드론 편대"};
    public static final int[] COLOR = {0xFF5555, 0x55FFFF, 0x55FF55, 0x5555FF, 0xFFFF55, 0xAA00AA, 0xFF55FF, 0xFFAA00, 0xB0B8C8};

    public static boolean awakened(int id) {
        return id >= 11;
    }

    /** 0~8, 직업이 없으면 -1. */
    public static int idx(int id) {
        int i = (id >= 11 ? id - 10 : id) - 1;
        return (i < 0 || i > 8) ? -1 : i;
    }

    public static String skillName(int id) {
        int i = idx(id);
        return i < 0 ? "?" : (awakened(id) ? ASKILL[i] : SKILL[i]);
    }

    public static String vSkillName(int id) {
        int i = idx(id);
        return i < 0 ? "?" : (awakened(id) ? AVSKILL[i] : VSKILL[i]);
    }

    public static String ultName(int id) {
        int i = idx(id);
        return i < 0 ? "?" : (awakened(id) ? AULT[i] : ULT[i]);
    }
}
