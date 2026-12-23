package com.jobmenu;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

@Mod(JobMenuMod.MODID)
public class JobMenuMod {
    public static final String MODID = "jobmenu";

    public JobMenuMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        FxReg.PARTICLES.register(modBus);
        FxReg.SOUNDS.register(modBus);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::register);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        for (String name : new String[] {"직업", "job"}) {
            dispatcher.register(Commands.literal(name).executes(ctx -> {
                ServerPlayer player = ctx.getSource().getPlayerOrException();
                JobMenu.open(player);
                return 1;
            }));
        }
        for (String name : new String[] {"직업정보", "jobinfo"}) {
            dispatcher.register(Commands.literal(name)
                .executes(ctx -> JobInfo.showMine(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("전체").executes(ctx -> JobInfo.showAll(ctx.getSource().getPlayerOrException()))));
        }
    }

    /** 매 틱 능력을 처리하고, 2틱마다 각 플레이어에게 상태(쿨타임, 게이지, 지속시간)를 보낸다. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        AbilityTick.tick(server);
        Zone.tickAll();
        Models.sweep(server);
        Deaths.tick(server);

        if (server.getTickCount() % 2 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!Net.CHANNEL.isRemotePresent(p.connection.connection)) continue;
            PState st = PState.of(p.getUUID());
            int left = st.ultLeft > 0 ? st.ultLeft : st.skillLeft;
            int total = st.ultLeft > 0 ? st.ultTotal : st.skillTotal;
            Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                    new StatePacket(
                            ScoreUtil.get(p, "job_id"),
                            ScoreUtil.get(p, "job_cd"),
                            ScoreUtil.get(p, "skill_count"),
                            ScoreUtil.get(p, "prog_cur"),
                            ScoreUtil.get(p, "prog_max"),
                            ScoreUtil.get(p, "job_cdv"),
                            left, total, st.immortal));
        }
    }
}
