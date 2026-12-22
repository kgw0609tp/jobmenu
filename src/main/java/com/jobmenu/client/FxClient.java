package com.jobmenu.client;

import com.jobmenu.FxReg;
import com.jobmenu.JobMenuMod;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JobMenuMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FxClient {
    private FxClient() {}

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        for (int s = 0; s < FxReg.SHAPES.length; s++) {
            final int kind = s;
            for (String color : FxReg.COLORS) {
                event.registerSpriteSet(FxReg.get(FxReg.SHAPES[s], color), sprites -> new FxParticle.Provider(sprites, kind));
            }
        }
    }
}
