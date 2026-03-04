package eu.projnull.spelis.note2input.io;

import eu.projnull.spelis.note2input.config.ConfigManager;

import javax.sound.sampled.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;

// this is vibe coded, except for getOutputDeviceNames, which is vibe coded slightly differently
public final class AudioOutput {

    private static final float SAMPLE_RATE = 48000f;
    private static final int BUFFER_SIZE = 2048;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    private static AudioOutput INSTANCE;
    private final LinkedBlockingQueue<byte[]> audioQueue = new LinkedBlockingQueue<>();
    private SourceDataLine line;
    private volatile boolean running;
    private String activeDeviceName = "";

    private AudioOutput() {
    }

    public static AudioOutput getInstance() {
        if (INSTANCE == null) INSTANCE = new AudioOutput();
        return INSTANCE;
    }

    public static List<String> getOutputDeviceNames() {
        List<String> names = new ArrayList<>();
        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            Mixer mixer = AudioSystem.getMixer(info);
            if (mixer.getSourceLineInfo().length > 0) names.add(info.getName());
        }
        return names;
    }

    private static SourceDataLine createLineForDevice(String deviceName) throws LineUnavailableException {

        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            if (!info.getName().equals(deviceName)) continue;

            Mixer mixer = AudioSystem.getMixer(info);
            Line.Info lineInfo = new DataLine.Info(SourceDataLine.class, FORMAT);

            if (mixer.isLineSupported(lineInfo)) return (SourceDataLine) mixer.getLine(lineInfo);
        }

        // fallback to default
        return (SourceDataLine) AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, FORMAT));
    }

    public synchronized void start(String deviceName) {
        try {
            line = createLineForDevice(deviceName);
            line.open(FORMAT, BUFFER_SIZE);
            line.start();

            activeDeviceName = deviceName;
            running = true;

            Thread playbackThread = new Thread(this::playbackLoop, "Speaker-Playback");
            playbackThread.setDaemon(true);
            playbackThread.start();

        } catch (LineUnavailableException e) {
            throw new RuntimeException("Speaker unavailable: " + deviceName, e);
        }
    }

    public synchronized void start() {
        start(ConfigManager.get().selectedOutput);
    }

    public synchronized void stop() {
        running = false;
        if (line != null) {
            line.drain();
            line.stop();
            line.flush();
            line.close();
            line = null;
        }
        audioQueue.clear();
    }

    public synchronized void restart() {
        stop();
        start();
    }

    public void write(byte[] data, int length) {
        if (!running) return;

        byte[] copy = new byte[length];
        System.arraycopy(data, 0, copy, 0, length);
        audioQueue.offer(copy);
    }

    // ---------- Internal ----------

    public String getActiveDeviceName() {
        return activeDeviceName;
    }

    private void playbackLoop() {
        while (running) {
            try {
                byte[] data = audioQueue.take();
                line.write(data, 0, data.length);
            } catch (InterruptedException ignored) {
            }
        }
    }
}
