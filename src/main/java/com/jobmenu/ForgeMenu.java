package com.jobmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.common.collect.Multimap;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 헤파이스토스 일반 능력 "신화의 대장간": 무기와 방어구를 자원으로 영구 강화한다. */
public final class ForgeMenu {
    private ForgeMenu() {}

    private static final int MAX_LEVEL = 10;
    private static final String TAG = "jm_up";

    // 슬롯 -> 장비칸
    private static final int[] SLOTS = {10, 12, 13, 14, 15};
    private static final EquipmentSlot[] EQUIP = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] LABEL = {"손에 든 무기", "투구", "흉갑", "레깅스", "부츠"};

    public static void open(ServerPlayer p) {
        SimpleContainer c = new SimpleContainer(27);
        build(c, p);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, c, p), Component.literal("신화의 대장간")));
    }

    // ---------- 비용 ----------
    private static Item costItem(int next) {
        if (next <= 3) return Items.IRON_INGOT;
        if (next <= 6) return Items.DIAMOND;
        return Items.NETHERITE_SCRAP;
    }

    private static int costCount(int next) {
        if (next <= 3) return 8 * next;
        if (next <= 6) return 2 * (next - 3);
        return next - 6;
    }

    private static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static void take(ServerPlayer p, Item item, int n) {
        for (ItemStack s : p.getInventory().items) {
            if (n <= 0) break;
            if (s.is(item)) {
                int t = Math.min(n, s.getCount());
                s.shrink(t);
                n -= t;
            }
        }
    }

    private static boolean isGun(ItemStack s) {
        CompoundTag t = s.getTag();
        return t != null && t.contains("GunId");
    }

    private static boolean upgradable(ItemStack s, EquipmentSlot es) {
        if (s.isEmpty()) return false;
        if (es == EquipmentSlot.MAINHAND) {
            if (isGun(s)) return false;
            return s.getAttributeModifiers(EquipmentSlot.MAINHAND).containsKey(Attributes.ATTACK_DAMAGE);
        }
        return s.getItem() instanceof ArmorItem;
    }

    // ---------- 화면 ----------
    private static void build(Container c, ServerPlayer p) {
        ItemStack filler = icon(Items.GRAY_STAINED_GLASS_PANE, t(" ", ChatFormatting.GRAY), new ArrayList<>());
        for (int i = 0; i < 27; i++) c.setItem(i, filler.copy());

        List<Component> info = new ArrayList<>();
        info.add(t("강화할 장비를 클릭하세요. (최대 +" + MAX_LEVEL + ")", ChatFormatting.GRAY));
        info.add(t("+1~3: 철괴 8/16/24개", ChatFormatting.GRAY));
        info.add(t("+4~6: 다이아몬드 2/4/6개", ChatFormatting.GRAY));
        info.add(t("+7~10: 네더라이트 조각 1/2/3/4개", ChatFormatting.GRAY));
        info.add(t("총기는 강화할 수 없습니다.", ChatFormatting.DARK_GRAY));
        c.setItem(4, icon(Items.ANVIL, t("신화의 대장간", ChatFormatting.GOLD), info));

        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack s = p.getItemBySlot(EQUIP[i]);
            List<Component> lore = new ArrayList<>();
            if (!upgradable(s, EQUIP[i])) {
                lore.add(t(s.isEmpty() ? "장비 없음" : "강화할 수 없는 장비", ChatFormatting.RED));
                c.setItem(SLOTS[i], icon(Items.BARRIER, t(LABEL[i], ChatFormatting.RED), lore));
                continue;
            }
            int lv = s.hasTag() ? s.getTag().getInt(TAG) : 0;
            ItemStack show = s.copy();
            show.setCount(1);
            lore.add(t("현재 강화: +" + lv, ChatFormatting.YELLOW));
            if (lv >= MAX_LEVEL) {
                lore.add(t("최대 강화입니다.", ChatFormatting.GREEN));
            } else {
                int next = lv + 1;
                Item ci = costItem(next);
                int cc = costCount(next);
                boolean ok = count(p, ci) >= cc;
                lore.add(t("다음 비용: " + new ItemStack(ci).getHoverName().getString() + " x" + cc
                        + " (보유 " + count(p, ci) + ")", ok ? ChatFormatting.GREEN : ChatFormatting.RED));
                lore.add(t("클릭하여 강화", ChatFormatting.YELLOW));
            }
            addLore(show, lore);
            c.setItem(SLOTS[i], show);
        }
        c.setItem(22, icon(Items.BARRIER, t("닫기", ChatFormatting.RED), new ArrayList<>()));
    }

    private static void addLore(ItemStack s, List<Component> lines) {
        ListTag tag = s.getOrCreateTagElement("display").getList("Lore", 8);
        for (Component line : lines) tag.add(StringTag.valueOf(Component.Serializer.toJson(line)));
        s.getOrCreateTagElement("display").put("Lore", tag);
    }

    // ---------- 강화 ----------
    private static void upgrade(ServerPlayer p, int idx) {
        EquipmentSlot es = EQUIP[idx];
        ItemStack s = p.getItemBySlot(es);
        if (!upgradable(s, es)) {
            U.bar(p, "강화할 수 없는 장비입니다.");
            return;
        }
        CompoundTag tag = s.getOrCreateTag();
        int lv = tag.getInt(TAG);
        if (lv >= MAX_LEVEL) {
            U.bar(p, "이미 최대 강화입니다.");
            return;
        }
        int next = lv + 1;
        Item ci = costItem(next);
        int cc = costCount(next);
        if (count(p, ci) < cc) {
            U.bar(p, "재료가 부족합니다: " + new ItemStack(ci).getHoverName().getString() + " x" + cc);
            return;
        }
        take(p, ci, cc);

        // 기본 능력치가 사라지지 않도록, 처음 한 번 현재 능력치를 아이템에 옮겨 적는다.
        if (!tag.contains("AttributeModifiers", 9)) {
            Multimap<Attribute, AttributeModifier> base = s.getAttributeModifiers(es);
            for (Map.Entry<Attribute, AttributeModifier> en : base.entries()) {
                s.addAttributeModifier(en.getKey(), en.getValue(), es);
            }
        }
        ListTag list = tag.getList("AttributeModifiers", 10);
        list.removeIf(x -> x instanceof CompoundTag ct && "jm_up".equals(ct.getString("Name")));

        if (es == EquipmentSlot.MAINHAND) {
            s.addAttributeModifier(Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(uuid(es, "dmg"), "jm_up", 1.0 * next, AttributeModifier.Operation.ADDITION), es);
        } else {
            s.addAttributeModifier(Attributes.ARMOR,
                    new AttributeModifier(uuid(es, "armor"), "jm_up", 0.75 * next, AttributeModifier.Operation.ADDITION), es);
            s.addAttributeModifier(Attributes.ARMOR_TOUGHNESS,
                    new AttributeModifier(uuid(es, "tough"), "jm_up", 0.25 * next, AttributeModifier.Operation.ADDITION), es);
        }
        tag.putInt(TAG, next);

        // 설명 줄 갱신
        CompoundTag display = s.getOrCreateTagElement("display");
        ListTag lore = display.getList("Lore", 8);
        lore.removeIf(x -> x instanceof StringTag st && st.getAsString().contains("대장간 강화"));
        lore.add(StringTag.valueOf(Component.Serializer.toJson(t("대장간 강화 +" + next, ChatFormatting.GOLD))));
        display.put("Lore", lore);

        var lv2 = p.serverLevel();
        U.snd(lv2, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.ANVIL_USE, 0.8f, 1.2f);
        U.part(lv2, net.minecraft.core.particles.ParticleTypes.LAVA, p.getX(), p.getY() + 1, p.getZ(), 10, 0.4, 0.4, 0.4, 0.1);
        U.bar(p, "강화 성공! +" + next);
    }

    private static UUID uuid(EquipmentSlot es, String kind) {
        return UUID.nameUUIDFromBytes(("jobmenu_up_" + es.getName() + "_" + kind).getBytes());
    }

    // ---------- 메뉴 ----------
    private static final class Menu extends ChestMenu {
        private final Container box;
        private final ServerPlayer owner;

        Menu(int id, Inventory inv, Container container, ServerPlayer owner) {
            super(MenuType.GENERIC_9x3, id, inv, container, 3);
            this.box = container;
            this.owner = owner;
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            if (player instanceof ServerPlayer sp && slot >= 0 && slot < 27) {
                if (slot == 22) {
                    sp.closeContainer();
                    return;
                }
                for (int i = 0; i < SLOTS.length; i++) {
                    if (SLOTS[i] == slot) {
                        upgrade(sp, i);
                        build(box, sp);
                        break;
                    }
                }
            }
            if (player instanceof ServerPlayer) this.sendAllDataToRemote();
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
    private static Component t(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(Style.EMPTY.withColor(color).withItalic(false));
    }

    private static ItemStack icon(Item item, Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(item);
        stack.setHoverName(name);
        ListTag tag = new ListTag();
        for (Component line : lore) tag.add(StringTag.valueOf(Component.Serializer.toJson(line)));
        stack.getOrCreateTagElement("display").put("Lore", tag);
        stack.getOrCreateTag().putInt("HideFlags", 127);
        return stack;
    }
}
