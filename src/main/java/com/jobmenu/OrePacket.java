package com.jobmenu;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** 서버 -> 광부: 주변 광물(0)과 보관함(1) 위치. */
public final class OrePacket {
    public final long[] pos;
    public final byte[] type;

    public OrePacket(long[] pos, byte[] type) {
        this.pos = pos;
        this.type = type;
    }

    public static void encode(OrePacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.pos.length);
        for (int i = 0; i < m.pos.length; i++) {
            buf.writeLong(m.pos[i]);
            buf.writeByte(m.type[i]);
        }
    }

    public static OrePacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        long[] p = new long[n];
        byte[] t = new byte[n];
        for (int i = 0; i < n; i++) {
            p[i] = buf.readLong();
            t[i] = buf.readByte();
        }
        return new OrePacket(p, t);
    }

    public static void handle(OrePacket m, Supplier<NetworkEvent.Context> ctx) {
        ClientState.orePos = m.pos;
        ClientState.oreType = m.type;
        ClientState.oreTime = 60;
        ctx.get().setPacketHandled(true);
    }
}
