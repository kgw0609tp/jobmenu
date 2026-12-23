package com.jobmenu;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** 서버 -> 클라이언트: 화면 연출. kind 0 = 카메라 흔들림, 1 = 시야각 변화, 2 = 화면 번쩍임. */
public final class FxPacket {
    public final int kind, ticks, rgb;
    public final float strength;

    public FxPacket(int kind, float strength, int ticks, int rgb) {
        this.kind = kind;
        this.strength = strength;
        this.ticks = ticks;
        this.rgb = rgb;
    }

    public static void encode(FxPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.kind);
        buf.writeFloat(m.strength);
        buf.writeVarInt(m.ticks);
        buf.writeInt(m.rgb);
    }

    public static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readVarInt(), buf.readFloat(), buf.readVarInt(), buf.readInt());
    }

    public static void handle(FxPacket m, Supplier<NetworkEvent.Context> ctx) {
        ScreenFxState.add(m.kind, m.strength, m.ticks, m.rgb);
        ctx.get().setPacketHandled(true);
    }
}
