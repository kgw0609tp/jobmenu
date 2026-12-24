package com.jobmenu;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 능력용 3D 모델 연출. 아이템 디스플레이 엔티티에 모델(CustomModelData)을 입혀 소환하고,
 * 매 틱 위치/회전/크기를 바꿔서 움직이게 한다. 모델 파일은 모드 안(assets)에 들어 있다.
 * 엔티티에는 jm_fx 태그가 붙고, 능력이 끝나면 지운다. 혹시 남은 것은 sweep 이 5초마다 치운다.
 */
final class Models {
    private Models() {}

    static final int DRONE = 1001, ROTOR = 1002, BOMB = 1003, TURRET_BASE = 1004, TURRET_HEAD = 1005,
            MINE = 1006, MINE_ARMED = 1007, SATELLITE = 1008, ROD = 1009, DRONE_A = 1011, ROTOR_A = 1012,
            GRENADE = 1021, SHELL = 1022, JET = 1023, SPEAR = 1024, BULLET = 1025, SUN = 1026, BEAM = 1027,
            MEDCROSS = 1031, STAFF = 1032, SHIELD_MED = 1033, SYRINGE = 1034, RING_C = 1035, TOWER_SHIELD = 1036,
            HAMMER = 1037, BANNER = 1038, PILLAR = 1039, BUSH = 1040, THORN = 1041, SPIKE = 1042, RING_G = 1043, RING_N = 1044,
            SMOKE_BOMB = 1051, SCYTHE = 1052, SLASH_P = 1054, SLASH_I = 1055, RING_P = 1045, RING_L = 1046,
            SWORD_STAND = 1062, DYNAMITE = 1063, VOLCANO = 1071, LAVA_BALL = 1072;

    private static final String TAG = "jm_fx";
    private static final int MAX = 160;
    private static final Set<M> LIVE = new HashSet<>();

    static final class M {
        private final ServerLevel lv;
        private Display.ItemDisplay e;
        int cmd;
        boolean glow;
        boolean alive;
        private boolean flip;
        Vec3 pos = Vec3.ZERO;
        float yaw, pitch, spin, roll;
        float sx = 1, sy = 1, sz = 1;
        /** 바라보는 방향의 반대로 밀려나는 거리(블록). 반동 연출용. */
        float back;
        int interp = 2;

        private M(ServerLevel lv) {
            this.lv = lv;
        }

        M at(Vec3 p) {
            this.pos = p;
            return this;
        }

        M scale(float s) {
            sx = s;
            sy = s;
            sz = s;
            return this;
        }

        M scale(float x, float y, float z) {
            sx = x;
            sy = y;
            sz = z;
            return this;
        }

        /** 모델의 앞(+Z)을 d 방향으로 돌린다. */
        M face(Vec3 d) {
            double len = d.length();
            if (len < 1.0e-6) return this;
            yaw = (float) Math.atan2(d.x, d.z);
            pitch = (float) -Math.asin(Math.max(-1.0, Math.min(1.0, d.y / len)));
            return this;
        }

        /** 수평 방향만 바라본다. */
        M faceFlat(Vec3 d) {
            if (d.x * d.x + d.z * d.z < 1.0e-6) return this;
            yaw = (float) Math.atan2(d.x, d.z);
            pitch = 0;
            return this;
        }

        /** 바뀐 값을 엔티티에 반영한다. */
        void push() {
            if (!alive || e == null) return;
            CompoundTag t = new CompoundTag();
            ListTag pl = new ListTag();
            pl.add(DoubleTag.valueOf(pos.x));
            pl.add(DoubleTag.valueOf(pos.y));
            pl.add(DoubleTag.valueOf(pos.z));
            t.put("Pos", pl);
            ListTag rl = new ListTag();
            rl.add(FloatTag.valueOf(0f));
            rl.add(FloatTag.valueOf(0f));
            t.put("Rotation", rl);
            CompoundTag item = new CompoundTag();
            item.putString("id", "minecraft:paper");
            item.putByte("Count", (byte) 1);
            CompoundTag it = new CompoundTag();
            it.putInt("CustomModelData", cmd);
            item.put("tag", it);
            t.put("item", item);
            t.putString("item_display", "none");
            Quaternionf q = new Quaternionf().rotationY(yaw).rotateX(pitch).rotateY(spin).rotateZ(roll);
            Vector3f tr = new Vector3f(0f, 0f, -back);
            q.transform(tr);
            // 아이템 디스플레이는 모델을 Y축으로 180도 돌려서 그린다. 모델의 앞(+Z)이 바라보는 방향이 되도록 되돌린다.
            q.rotateY((float) Math.PI);
            CompoundTag tf = new CompoundTag();
            tf.put("left_rotation", floats(q.x, q.y, q.z, q.w));
            tf.put("right_rotation", floats(0f, 0f, 0f, 1f));
            tf.put("scale", floats(sx, sy, sz));
            tf.put("translation", floats(tr.x, tr.y, tr.z));
            t.put("transformation", tf);
            t.putInt("interpolation_duration", interp);
            flip = !flip;
            t.putInt("start_interpolation", flip ? 0 : 1);
            t.putFloat("view_range", 2.0f);
            t.putFloat("shadow_radius", 0f);
            if (glow) {
                CompoundTag b = new CompoundTag();
                b.putInt("block", 15);
                b.putInt("sky", 15);
                t.put("brightness", b);
            }
            ListTag tags = new ListTag();
            tags.add(StringTag.valueOf(TAG));
            t.put("Tags", tags);
            e.load(t);
        }

        void remove() {
            if (!alive) return;
            alive = false;
            LIVE.remove(this);
            if (e != null) e.discard();
            e = null;
        }
    }

    private static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v) l.add(FloatTag.valueOf(f));
        return l;
    }

    /** 모델 하나를 소환한다. 너무 많으면 아무것도 하지 않는 빈 객체를 돌려준다. */
    static M spawn(ServerLevel lv, int cmd, Vec3 pos, float scale, boolean glow) {
        M m = new M(lv);
        m.cmd = cmd;
        m.glow = glow;
        m.pos = pos;
        m.scale(scale);
        if (LIVE.size() >= MAX) return m;
        Display.ItemDisplay e = EntityType.ITEM_DISPLAY.create(lv);
        if (e == null) return m;
        m.e = e;
        m.alive = true;
        m.push();
        lv.addFreshEntity(e);
        LIVE.add(m);
        return m;
    }

    static void removeAll(M... ms) {
        for (M m : ms) if (m != null) m.remove();
    }

    /** 서버가 멈출 때 남은 모델을 모두 지운다. */
    static void discardAll() {
        for (M m : new ArrayList<>(LIVE)) m.remove();
        LIVE.clear();
    }

    /** 5초마다: 태그는 있는데 관리 목록에 없는 모델(비정상 종료로 남은 것)을 지운다. */
    static void sweep(MinecraftServer server) {
        if (server.getTickCount() % 100 != 7) return;
        Set<UUID> keep = new HashSet<>();
        for (M m : LIVE) if (m.e != null) keep.add(m.e.getUUID());
        for (ServerLevel lv : server.getAllLevels()) {
            List<Entity> junk = new ArrayList<>();
            for (Entity en : lv.getAllEntities()) {
                if (en instanceof Display.ItemDisplay && en.getTags().contains(TAG) && !keep.contains(en.getUUID())) junk.add(en);
            }
            for (Entity en : junk) en.discard();
        }
    }
}
