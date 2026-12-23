package com.jobmenu;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 직업 연출용 파티클(모양 10종 x 색 9종)과 효과음 등록. 서버와 클라이언트 양쪽에서 등록된다. */
public final class FxReg {
    private FxReg() {}

    /** 0~3 은 기본 모양, 4~9 는 연출 강화용: ring 확장 고리, glow 빛 구, bolt 번개, slash 베기 호, spark 반짝임, shard 조각. */
    public static final String[] SHAPES = {"orb", "star", "rune", "wisp", "ring", "glow", "bolt", "slash", "spark", "shard"};
    public static final String[] COLORS = {"gold", "red", "blue", "green", "purple", "orange", "cyan", "pink", "white"};
    public static final String[] SOUND_NAMES = {"fire", "arcane", "holy", "guard", "nature", "dark", "slash", "earth", "ult_cast", "ult_impact", "ready", "awaken", "boom", "zap", "whoosh", "crystal"};

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, JobMenuMod.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, JobMenuMod.MODID);

    private static final Map<String, RegistryObject<SimpleParticleType>> P = new HashMap<>();
    private static final Map<String, RegistryObject<SoundEvent>> S = new HashMap<>();

    static {
        for (String shape : SHAPES) {
            for (String color : COLORS) {
                String name = shape + "_" + color;
                P.put(name, PARTICLES.register(name, () -> new SimpleParticleType(true)));
            }
        }
        for (String n : SOUND_NAMES) {
            final String id = "fx." + n;
            S.put(n, SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(JobMenuMod.MODID, id))));
        }
    }

    public static SimpleParticleType get(String shape, String color) {
        return P.get(shape + "_" + color).get();
    }

    public static SoundEvent sound(String name) {
        return S.get(name).get();
    }
}
