package com.jobmenu.client;

import org.lwjgl.glfw.GLFW;

import com.jobmenu.JobMenuMod;

import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JobMenuMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    public static final KeyMapping SKILL_KEY = new KeyMapping("key.jobmenu.skill", GLFW.GLFW_KEY_C, "key.categories.jobmenu");
    public static final KeyMapping SUB_KEY = new KeyMapping("key.jobmenu.sub", GLFW.GLFW_KEY_V, "key.categories.jobmenu");
    public static final KeyMapping ULT_KEY = new KeyMapping("key.jobmenu.ult", GLFW.GLFW_KEY_X, "key.categories.jobmenu");

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        ClientFxConfig.load();
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(SKILL_KEY);
        event.register(SUB_KEY);
        event.register(ULT_KEY);
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("job_hud", JobHud.OVERLAY);
    }
}
