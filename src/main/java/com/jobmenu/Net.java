package com.jobmenu;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private Net() {}

    private static final String PROTOCOL = "2";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(JobMenuMod.MODID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(v -> true)
            .serverAcceptedVersions(v -> true)
            .simpleChannel();

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(StatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StatePacket::encode).decoder(StatePacket::decode)
                .consumerMainThread(StatePacket::handle).add();
        CHANNEL.messageBuilder(KeyPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(KeyPacket::encode).decoder(KeyPacket::decode)
                .consumerMainThread(KeyPacket::handle).add();
        CHANNEL.messageBuilder(MarkersPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MarkersPacket::encode).decoder(MarkersPacket::decode)
                .consumerMainThread(MarkersPacket::handle).add();
        CHANNEL.messageBuilder(OrePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OrePacket::encode).decoder(OrePacket::decode)
                .consumerMainThread(OrePacket::handle).add();
        CHANNEL.messageBuilder(FxPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode).decoder(FxPacket::decode)
                .consumerMainThread(FxPacket::handle).add();
    }
}
