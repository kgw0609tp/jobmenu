package com.jobmenu;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** 클라이언트 -> 서버: 0 = 스킬(C), 1 = 궁극기(X), 2 = 세 번째 스킬(V). */
public final class KeyPacket {
    public final int type;

    public KeyPacket(int type) {
        this.type = type;
    }

    public static void encode(KeyPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.type);
    }

    public static KeyPacket decode(FriendlyByteBuf buf) {
        return new KeyPacket(buf.readVarInt());
    }

    public static void handle(KeyPacket m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        if (sender != null && sender.isAlive() && !sender.isSpectator()) {
            if (m.type == 0) Abilities.useSkill(sender);
            else if (m.type == 2) Abilities.useSkillV(sender);
            else Abilities.useUlt(sender);
        }
        ctx.get().setPacketHandled(true);
    }
}
