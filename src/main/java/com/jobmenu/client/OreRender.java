package com.jobmenu.client;

import java.util.OptionalDouble;

import com.jobmenu.ClientState;
import com.jobmenu.JobMenuMod;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 광부 "자원 탐지": 벽 너머의 광물과 보관함에 상자 모양 테두리를 그린다. */
@Mod.EventBusSubscriber(modid = JobMenuMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class OreRender {
    private OreRender() {}

    /** 깊이 검사를 끈 선 렌더 타입 (벽 뒤에서도 보인다). */
    private static final class Lines extends RenderType {
        private Lines(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        static final RenderType OVERLAY = create("jobmenu_overlay_lines",
                DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 256, false, false,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_LINES_SHADER)
                        .setLineState(new LineStateShard(OptionalDouble.of(3.0)))
                        .setLayeringState(NO_LAYERING)
                        .setTransparencyState(NO_TRANSPARENCY)
                        .setDepthTestState(NO_DEPTH_TEST)
                        .setCullState(NO_CULL)
                        .setLightmapState(NO_LIGHTMAP)
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .createCompositeState(false));
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (ClientState.oreTime <= 0 || ClientState.orePos.length == 0) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(Lines.OVERLAY);
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        for (int i = 0; i < ClientState.orePos.length; i++) {
            BlockPos bp = BlockPos.of(ClientState.orePos[i]);
            AABB bb = new AABB(bp).inflate(0.002);
            if (ClientState.oreType[i] == 0) LevelRenderer.renderLineBox(ps, vc, bb, 1.0f, 0.85f, 0.2f, 1.0f);
            else LevelRenderer.renderLineBox(ps, vc, bb, 1.0f, 0.3f, 1.0f, 1.0f);
        }
        ps.popPose();
        buf.endBatch(Lines.OVERLAY);
    }
}
