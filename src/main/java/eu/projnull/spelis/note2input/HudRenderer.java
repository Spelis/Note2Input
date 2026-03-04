package eu.projnull.spelis.note2input;

import eu.projnull.spelis.note2input.config.ConfigManager;
import eu.projnull.spelis.note2input.io.AudioManager;
import eu.projnull.spelis.note2input.util.MiscUtil;
import eu.projnull.spelis.note2input.util.Note;
import eu.projnull.spelis.note2input.util.UtilityKeybinds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

public class HudRenderer {

    private float smoothedAlpha = 0f;
    private float attackIndicator = 0f;
    private float lastTime = System.nanoTime();

    void render(DrawContext drawContext, RenderTickCounter tickCounter) {
        var config = ConfigManager.get();
        if (!config.enable) return;

        MinecraftClient client = MinecraftClient.getInstance();
        double midi = AudioManager.audioInput.getCurrentMidi();
        double loudness = AudioManager.audioInput.getCurrentLoudness();
        double db = 20.0 * Math.log10(loudness); // convert rms to db

        // Smooth alpha for input handling
        float targetAlpha = MiscUtil.normalizeDb(db);
        smoothedAlpha = smoothedAlpha * 0.85f + targetAlpha * 0.15f;

        attackIndicator = Math.max((float) loudness, attackIndicator * 0.9f);

        // Apply key input to player rotation (render-thread smoothing)
        long now = System.nanoTime();
        float deltaSeconds = (now-lastTime) / 10000000f;
        lastTime = now;
        UtilityKeybinds.applyLookInput(client, deltaSeconds);

        // HUD dimensions
        int x = 10, y = 10;
        int width = 160, height = 39;
        drawContext.fill(x - 4, y - 4, x + width, y + height, 0x88000000);

        // Draw note info
        String noteName = AudioManager.audioInput.getCurrentMidiValidity() ? Note.midiToNoteName(midi) : "Unknown";
        int noteColor = getNoteColor(noteName, AudioManager.audioInput.getCurrentMidiValidity());
        drawContext.drawText(client.textRenderer, "Note: " + noteName, x, y, noteColor, true);
        KeyBinding currentKey = Main.getKeyMapper().getActiveBinding();
        if (currentKey != null) {
            drawContext.drawText(client.textRenderer, Text.translatable(Main.getKeyMapper().getActiveBinding().getId()), x, y + 11, 0xFFAAAAAA, false);
        }

        // Draw loudness bar
        drawLoudnessBar(drawContext, x, y + 25, loudness);

        int attackWidth = (int) (140 * attackIndicator);
        drawContext.fill(x, y + 33, x + attackWidth, y + 35, 0xAAFFFF00);
    }

    private int getNoteColor(String noteName, boolean valid) {
        if (!valid) return 0xFFFFFFFF;

        return switch (noteName.charAt(0)) {
            case 'C' -> 0xFFFF5555;
            case 'D' -> 0xFFFFAA00;
            case 'E' -> 0xFFFFFF55;
            case 'F' -> 0xFF55FF55;
            case 'G' -> 0xFF55FFFF;
            case 'A' -> 0xFF5555FF;
            case 'B' -> 0xFFFF55FF;
            default -> 0xFFFFFFFF;
        };
    }

    private void drawLoudnessBar(DrawContext ctx, int x, int y, double loudness) {
        var config = ConfigManager.get();

        double normalized = MathHelper.clamp(loudness, 0f, 1f);
        int filled = (int) (140 * normalized);

        // Background
        ctx.fill(x, y, x + 140, y + 6, 0xFF333333);

        int barColor;
        if (normalized <= 0.5) {
            // green -> yellow
            int green = 255;
            int red = (int) (normalized * 2 * 255);
            barColor = 0xFF000000 | (red << 16) | (green << 8);
        } else {
            // yellow -> red
            int red = 255;
            int green = (int) ((1 - normalized) * 2 * 255);
            barColor = 0xFF000000 | (red << 16) | (green << 8);
        }

        ctx.fill(x, y, x + filled, y + 6, barColor);

        double threshold = MathHelper.clamp(config.loudnessThreshold, 0.0, 1.0);
        int thresholdX = x + (int) (140 * threshold);
        int thresholdColor = 0xFFFFFFFF; // white marker
        ctx.fill(thresholdX, y, thresholdX + 1, y + 6, thresholdColor);

        if (normalized >= threshold) {
            int highlightAlpha = (int) (Math.min(1.0, (normalized - threshold) / (1 - threshold)) * 120);
            ctx.fill(x, y, x + filled, y + 6, (highlightAlpha << 24) | 0xFFFFFF00);
        }
    }

}
