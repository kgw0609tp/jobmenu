package com.jobmenu.client;

import java.util.ArrayList;

import com.jobmenu.ClientState;
import com.jobmenu.JobMenuMod;
import com.jobmenu.KeyPacket;
import com.jobmenu.Net;
import com.jobmenu.ScreenFxState;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JobMenuMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;

        boolean remote = Net.CHANNEL.isRemotePresent(mc.getConnection().getConnection());
        while (ClientSetup.SKILL_KEY.consumeClick()) {
            if (remote && mc.screen == null) Net.CHANNEL.sendToServer(new KeyPacket(0));
        }
        while (ClientSetup.SUB_KEY.consumeClick()) {
            if (remote && mc.screen == null) Net.CHANNEL.sendToServer(new KeyPacket(2));
        }
        while (ClientSetup.ULT_KEY.consumeClick()) {
            if (remote && mc.screen == null) Net.CHANNEL.sendToServer(new KeyPacket(1));
        }
        ScreenFxState.tick();
        if (ClientState.popTime > 0) ClientState.popTime--;
        if (ClientState.flashSkill > 0) ClientState.flashSkill--;
        if (ClientState.flashUlt > 0) ClientState.flashUlt--;
        if (ClientState.oreTime > 0) ClientState.oreTime--;
        if (ClientState.marksTime > 0) {
            ClientState.marksTime--;
            if (ClientState.marksTime == 0) ClientState.marks = new ArrayList<>();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.reset();
        ScreenFxState.reset();
    }
}
