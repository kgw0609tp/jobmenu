package com.jobmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** 서버 -> 의사: 최근 사망자의 위치 목록. */
public final class MarkersPacket {
    public static final class Mark {
        public final String name, dim;
        public final int x, y, z, left;

        public Mark(String name, String dim, int x, int y, int z, int left) {
            this.name = name;
            this.dim = dim;
            this.x = x;
            this.y = y;
            this.z = z;
            this.left = left;
        }
    }

    public final List<Mark> marks;

    public MarkersPacket(List<Mark> marks) {
        this.marks = marks;
    }

    public static void encode(MarkersPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.marks.size());
        for (Mark k : m.marks) {
            buf.writeUtf(k.name);
            buf.writeUtf(k.dim);
            buf.writeInt(k.x);
            buf.writeInt(k.y);
            buf.writeInt(k.z);
            buf.writeVarInt(k.left);
        }
    }

    public static MarkersPacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Mark> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(new Mark(buf.readUtf(), buf.readUtf(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt()));
        }
        return new MarkersPacket(list);
    }

    public static void handle(MarkersPacket m, Supplier<NetworkEvent.Context> ctx) {
        ClientState.marks = m.marks;
        ClientState.marksTime = 60;
        ctx.get().setPacketHandled(true);
    }
}
