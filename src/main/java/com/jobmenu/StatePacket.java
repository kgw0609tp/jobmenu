package com.jobmenu;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** 서버 -> 클라이언트: 직업 상태. */
public final class StatePacket {
    public final int jobId, cd, skillCount, awakenCur, awakenMax, cdv;
    public final int activeLeft, activeTotal, immortal;

    public StatePacket(int jobId, int cd, int skillCount, int awakenCur, int awakenMax, int cdv, int activeLeft, int activeTotal, int immortal) {
        this.jobId = jobId;
        this.cd = cd;
        this.skillCount = skillCount;
        this.awakenCur = awakenCur;
        this.awakenMax = awakenMax;
        this.cdv = cdv;
        this.activeLeft = activeLeft;
        this.activeTotal = activeTotal;
        this.immortal = immortal;
    }

    public static void encode(StatePacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.jobId);
        buf.writeVarInt(m.cd);
        buf.writeVarInt(m.skillCount);
        buf.writeVarInt(m.awakenCur);
        buf.writeVarInt(m.awakenMax);
        buf.writeVarInt(m.cdv);
        buf.writeVarInt(m.activeLeft);
        buf.writeVarInt(m.activeTotal);
        buf.writeVarInt(m.immortal);
    }

    public static StatePacket decode(FriendlyByteBuf buf) {
        return new StatePacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(StatePacket m, Supplier<NetworkEvent.Context> ctx) {
        ClientState.update(m);
        ctx.get().setPacketHandled(true);
    }
}
