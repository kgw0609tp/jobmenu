package com.jobmenu.client;

import java.nio.file.Files;
import java.nio.file.Path;

import com.jobmenu.ScreenFxState;

import net.minecraftforge.fml.loading.FMLPaths;

/** /직업연출 설정을 config/jobmenu-fx.txt 에 저장한다 (on, weak, off). */
public final class ClientFxConfig {
    private ClientFxConfig() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("jobmenu-fx.txt");
    }

    public static float scaleOf(String mode) {
        if ("off".equals(mode)) return 0f;
        if ("weak".equals(mode)) return 0.4f;
        return 1f;
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) ScreenFxState.scale = scaleOf(Files.readString(f).trim());
        } catch (Exception ex) {
            ScreenFxState.scale = 1f;
        }
    }

    public static void set(String mode) {
        ScreenFxState.scale = scaleOf(mode);
        if (ScreenFxState.scale <= 0f) ScreenFxState.reset();
        try {
            Files.writeString(file(), mode);
        } catch (Exception ex) {
            // 저장하지 못해도 이번 접속에서는 적용된다.
        }
    }
}
