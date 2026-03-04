package eu.projnull.spelis.note2input;

import eu.projnull.spelis.note2input.config.ConfigManager;
import eu.projnull.spelis.note2input.io.AudioManager;
import eu.projnull.spelis.note2input.util.Note;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

public class KeyMapper {

    private final MinecraftClient client = MinecraftClient.getInstance();
    private KeyBinding activeBinding = null;

    public void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> update());
    }

    private void update() {
        if (!ConfigManager.get().enable) {
            releaseActive();
            return;
        }

        if (client.player == null || AudioManager.audioInput == null) {
            releaseActive();
            return;
        }

        double midi = AudioManager.audioInput.getCurrentMidi();
        boolean valid = AudioManager.audioInput.getCurrentMidiValidity();
        double loudness = AudioManager.audioInput.getCurrentLoudness();

        KeyBinding newBinding = null;

        if (midi > 0
                && loudness > ConfigManager.get().loudnessThreshold
                && valid) {

            String note = Note.midiToNoteName(midi);
            newBinding = ConfigManager.getKeyBinding(note);
        }

        handleBindingChange(newBinding);
    }

    private void handleBindingChange(KeyBinding newBinding) {
        if (newBinding == activeBinding) return;

        // Release old key if we owned one
        if (activeBinding != null) {
            activeBinding.setPressed(false);
        }

        activeBinding = newBinding;

        // Press new key
        if (activeBinding != null) {
            activeBinding.setPressed(true);
        }
    }

    private void releaseActive() {
        if (activeBinding != null) {
            activeBinding.setPressed(false);
            activeBinding = null;
        }
    }

    public KeyBinding getActiveBinding() {
        return activeBinding;
    }
}
