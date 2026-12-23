package com.jobmenu.client;

import com.jobmenu.JobMenuMod;
import com.jobmenu.ScreenFxState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /직업연출 [켜기|약하게|끄기] : 화면 흔들림, 시야각 변화, 화면 번쩍임을 내 화면에서만 조절한다. */
@Mod.EventBusSubscriber(modid = JobMenuMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientCommands {
    private ClientCommands() {}

    private static int say(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), false);
        return 1;
    }

    private static int status() {
        float s = ScreenFxState.scale;
        String now = s <= 0f ? "꺼짐" : (s < 0.9f ? "약하게" : "켜짐");
        return say("[직업연출] 화면 연출(흔들림, 시야 변화, 번쩍임): " + now + "  /직업연출 켜기, 약하게, 끄기");
    }

    private static int set(String mode, String label) {
        ClientFxConfig.set(mode);
        return say("[직업연출] 화면 연출을 " + label + " 했습니다. (파티클은 그대로입니다)");
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String root) {
        return Commands.literal(root)
                .executes(ctx -> status())
                .then(Commands.literal("끄기").executes(ctx -> set("off", "끔")))
                .then(Commands.literal("off").executes(ctx -> set("off", "끔")))
                .then(Commands.literal("켜기").executes(ctx -> set("on", "켬")))
                .then(Commands.literal("on").executes(ctx -> set("on", "켬")))
                .then(Commands.literal("약하게").executes(ctx -> set("weak", "약하게")))
                .then(Commands.literal("weak").executes(ctx -> set("weak", "약하게")));
    }

    @SubscribeEvent
    public static void onRegister(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(build("직업연출"));
        d.register(build("jobfx"));
    }
}
