package eu.projnull.spelis.note2input;

import eu.projnull.spelis.note2input.config.ConfigManager;
import eu.projnull.spelis.note2input.io.AudioManager;
import eu.projnull.spelis.note2input.util.UtilityKeybinds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

public class Main implements ModInitializer {
    public static final String MOD_ID = "note2input";

    private final HudRenderer hudRenderer = new HudRenderer();
    private static final KeyMapper keyMapper = new KeyMapper();

    @Override
    public void onInitialize() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        AudioManager.startAll();

        UtilityKeybinds.register();
        keyMapper.register();

        HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR, Identifier.of(MOD_ID, "hud"), hudRenderer::render);

        ConfigManager.initializeDefaults();
    }

    private void tick(MinecraftClient client) {
        if (!AudioManager.audioInput.getActiveDeviceName().equals(ConfigManager.get().selectedMic)) {
            AudioManager.audioInput.restart();
        }
        if (!AudioManager.audioOutput.getActiveDeviceName().equals(ConfigManager.get().selectedOutput)) {
            AudioManager.audioOutput.restart();
        }
    }

    public static KeyMapper getKeyMapper() {
        return keyMapper;
    }

}
