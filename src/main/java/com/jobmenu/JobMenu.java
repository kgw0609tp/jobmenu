package com.jobmenu;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

/** /직업 으로 여는 상자형 직업 선택창 (job_system 데이터팩의 스코어보드를 사용). */
public final class JobMenu {
    private JobMenu() {}

    private static final String[] NAME = {"군인", "저격수", "의사", "탱커", "농부", "암살자", "검사", "광부", "공병"};
    private static final String[] AWAKEN = {"아레스", "아폴론", "아스클레피오스", "아틀라스", "데메테르", "타나토스", "티르", "헤파이스토스", "프로메테우스"};
    private static final String[] SKILL = Jobs.SKILL;
    private static final String[] ULT = Jobs.ULT;
    private static final String[] COND = {"처치 2000회", "처치 2000회", "황금사과 제작 32개", "받은 피해 20000", "작물 수확 10000회", "은신 기동 사용 중 처치 300회", "처치 2000회", "곡괭이 사용 20000회", "처치 2500회"};
    private static final int[] MAX = {2000, 2000, 32, 20000, 10000, 300, 2000, 20000, 2500};
    private static final Item[] ICON = {Items.CROSSBOW, Items.SPYGLASS, Items.GOLDEN_APPLE, Items.SHIELD, Items.IRON_HOE, Items.ENDER_PEARL, Items.DIAMOND_SWORD, Items.IRON_PICKAXE, Items.TNT};
    private static final ChatFormatting[] COLOR = {ChatFormatting.RED, ChatFormatting.AQUA, ChatFormatting.GREEN, ChatFormatting.BLUE, ChatFormatting.YELLOW, ChatFormatting.DARK_PURPLE, ChatFormatting.LIGHT_PURPLE, ChatFormatting.GOLD, ChatFormatting.WHITE};

    public static void open(ServerPlayer player) {
        if (player.getScoreboard().getObjective("job_select") == null) {
            player.sendSystemMessage(Component.literal("[직업] job_system 데이터팩이 설치되어 있지 않습니다."));
            return;
        }
        SimpleContainer container = new SimpleContainer(27);
        build(container, player);
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new Menu(id, inv, container, player),
                Component.literal("직업 선택")));
    }

    // ---------- 화면 구성 ----------
    private static void build(Container c, ServerPlayer p) {
        ItemStack filler = icon(Items.GRAY_STAINED_GLASS_PANE, t(" ", ChatFormatting.GRAY, false), new ArrayList<>(), false);
        for (int i = 0; i < 27; i++) c.setItem(i, filler.copy());

        int jid = score(p, "job_id");
        boolean claimed = score(p, "job_claimed") == 1;
        boolean awakened = jid >= 11;
        int base = awakened ? jid - 10 : jid; // 0 = 직업 없음

        // 현재 직업 안내
        List<Component> info = new ArrayList<>();
        if (base == 0) {
            info.add(t("아직 직업이 없습니다.", ChatFormatting.GRAY, false));
            info.add(t("아래에서 직업을 선택하세요.", ChatFormatting.GRAY, false));
        } else if (awakened) {
            info.add(t("각성 완료!", ChatFormatting.GOLD, true));
        } else {
            info.add(t("각성 진행도: " + score(p, "awaken_" + base) + " / " + MAX[base - 1], ChatFormatting.GREEN, false));
            info.add(t("조건: " + COND[base - 1], ChatFormatting.GRAY, false));
        }
        String cur = base == 0 ? "없음" : (awakened ? AWAKEN[base - 1] : NAME[base - 1]);
        c.setItem(4, icon(Items.NETHER_STAR, t("현재 직업: " + cur, ChatFormatting.WHITE, true), info, false));

        // 직업 9종 (슬롯 9~17)
        for (int i = 0; i < 9; i++) {
            List<Component> lore = new ArrayList<>();
            lore.add(t("스킬 (C): " + SKILL[i] + (i == 6 ? "  [30초]" : "  [5분]"), ChatFormatting.WHITE, false));
            lore.add(t("보조 (V): " + Jobs.VSKILL[i] + "  [10분]", ChatFormatting.AQUA, false));
            lore.add(t("궁극기 (X): " + ULT[i] + "  [V 20번 충전]", ChatFormatting.YELLOW, false));
            lore.add(t(" ", ChatFormatting.GRAY, false));
            lore.add(t("각성: " + AWAKEN[i] + " (" + COND[i] + ")", ChatFormatting.GOLD, true));
            lore.add(t("  C " + Jobs.ASKILL[i] + (i == 6 ? "  [5분]" : ""), ChatFormatting.GOLD, false));
            lore.add(t("  V " + Jobs.AVSKILL[i], ChatFormatting.GOLD, false));
            lore.add(t("  X " + Jobs.AULT[i], ChatFormatting.GOLD, false));
            lore.add(t(" ", ChatFormatting.GRAY, false));
            boolean mine = base == i + 1;
            if (mine) lore.add(t("▶ 현재 직업", ChatFormatting.GREEN, true));
            else if (claimed) lore.add(t("이미 직업을 선택했습니다.", ChatFormatting.RED, false));
            else lore.add(t("클릭하여 선택", ChatFormatting.YELLOW, true));
            c.setItem(9 + i, icon(ICON[i], t(NAME[i], COLOR[i], true), lore, mine));
        }

        // 쿨타임 초기화 / 직업 변경 / 닫기
        List<Component> cd = new ArrayList<>();
        cd.add(t("비용: 경험치 10레벨", ChatFormatting.GRAY, false));
        cd.add(t("스킬 쿨타임을 즉시 초기화합니다.", ChatFormatting.GRAY, false));
        c.setItem(20, icon(Items.CLOCK, t("쿨타임 초기화", ChatFormatting.GREEN, true), cd, false));

        c.setItem(22, icon(Items.BARRIER, t("닫기", ChatFormatting.RED, true), new ArrayList<>(), false));

        List<Component> ch = new ArrayList<>();
        ch.add(t("비용: 경험치 30레벨", ChatFormatting.GRAY, false));
        ch.add(t("직업과 각성 진행도를 초기화합니다.", ChatFormatting.GRAY, false));
        c.setItem(24, icon(Items.EXPERIENCE_BOTTLE, t("직업 변경", ChatFormatting.YELLOW, true), ch, false));
    }

    // ---------- 클릭 처리 ----------
    private static void handle(ServerPlayer p, int slot) {
        if (slot >= 9 && slot <= 17) {
            if (score(p, "job_claimed") == 1) {
                p.sendSystemMessage(Component.literal("[직업] 이미 직업을 선택했습니다. 변경하려면 직업 변경(30레벨)을 사용하세요."));
                return;
            }
            p.closeContainer();
            setScore(p, "job_select", slot - 8);
        } else if (slot == 20) {
            p.closeContainer();
            setScore(p, "cd_reset", 1);
        } else if (slot == 24) {
            p.closeContainer();
            setScore(p, "job_change", 1);
        } else if (slot == 22) {
            p.closeContainer();
        }
    }

    private static final class Menu extends ChestMenu {
        Menu(int id, Inventory inv, Container container, ServerPlayer owner) {
            super(MenuType.GENERIC_9x3, id, inv, container, 3);
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            // 아이템 이동은 전부 막고, 윗칸 클릭만 처리한다.
            if (player instanceof ServerPlayer sp && slot >= 0 && slot < 27) {
                handle(sp, slot);
            }
            if (player instanceof ServerPlayer) {
                this.sendAllDataToRemote();
            }
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    // ---------- 도우미 ----------
    private static int score(ServerPlayer p, String objectiveName) {
        Scoreboard sb = p.getScoreboard();
        Objective obj = sb.getObjective(objectiveName);
        if (obj == null) return 0;
        return sb.getOrCreatePlayerScore(p.getScoreboardName(), obj).getScore();
    }

    private static void setScore(ServerPlayer p, String objectiveName, int value) {
        MinecraftServer server = p.getServer();
        if (server == null) return;
        CommandSourceStack src = server.createCommandSourceStack().withSuppressedOutput();
        server.getCommands().performPrefixedCommand(src,
                "scoreboard players set " + p.getScoreboardName() + " " + objectiveName + " " + value);
    }

    private static Component t(String text, ChatFormatting color, boolean bold) {
        return Component.literal(text).withStyle(Style.EMPTY.withColor(color).withBold(bold).withItalic(false));
    }

    private static ItemStack icon(Item item, Component name, List<Component> lore, boolean glow) {
        ItemStack stack = new ItemStack(item);
        stack.setHoverName(name);
        ListTag tag = new ListTag();
        for (Component line : lore) {
            tag.add(StringTag.valueOf(Component.Serializer.toJson(line)));
        }
        stack.getOrCreateTagElement("display").put("Lore", tag);
        stack.getOrCreateTag().putInt("HideFlags", 127);
        if (glow) stack.getOrCreateTag().put("Enchantments", new ListTag());
        return stack;
    }
}
