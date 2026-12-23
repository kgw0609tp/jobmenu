package com.jobmenu.client;

import java.util.Random;

import com.jobmenu.JobMenuMod;
import com.jobmenu.ScreenFxState;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 카메라 흔들림과 시야각 변화를 실제 화면에 적용한다. */
@Mod.EventBusSubscriber(modid = JobMenuMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ScreenFxEvents {
    private ScreenFxEvents() {}

    private static final Random R = new Random();

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        float s = ScreenFxState.shakeNow();
        if (s <= 0.001f) return;
        e.setYaw(e.getYaw() + (R.nextFloat() - 0.5f) * s * 5.0f);
        e.setPitch(e.getPitch() + (R.nextFloat() - 0.5f) * s * 4.0f);
        e.setRoll(e.getRoll() + (R.nextFloat() - 0.5f) * s * 6.0f);
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov e) {
        float d = ScreenFxState.fovNow();
        if (d != 0f) e.setFOV(e.getFOV() + d);
    }
}
