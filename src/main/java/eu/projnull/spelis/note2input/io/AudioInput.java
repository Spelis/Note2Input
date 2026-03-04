package eu.projnull.spelis.note2input.io;

import eu.projnull.spelis.note2input.config.ConfigManager;

import javax.sound.sampled.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// All of this is vibe coded, I know nothing about detecting pitch or actually getting audio input in the first place.
// The AudioOutput was also vibe coded, but I could probably figure that out
// Also this entire project is a side quest, so why should i even care
public final class AudioInput {

    private static final float SAMPLE_RATE = 48000f;
    private static final int BUFFER_SIZE = 2048;

    private static AudioInput INSTANCE;

    public static AudioInput getInstance() {
        if (INSTANCE == null) INSTANCE = new AudioInput();
        return INSTANCE;
    }

    private static final AudioFormat FORMAT =
            new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    private final float[] hannWindow = createHannWindow(BUFFER_SIZE / 2);
    private final AudioOutput audioOutput = AudioOutput.getInstance();

    private TargetDataLine line;
    private volatile boolean running;

    private volatile double currentMidi = -1;
    private volatile double currentLoudness = 0;
    private volatile boolean validMidi = false;

    private String activeDeviceName = "";

    private AudioInput() {}

    public void start() {
        try {
            line = createLineForSelectedDevice();
            line.open(FORMAT, BUFFER_SIZE);
            line.start();

            activeDeviceName = ConfigManager.get().selectedMic;
            running = true;

            Thread thread = new Thread(this::captureLoop, "Mic-Capture");
            thread.setDaemon(true);
            thread.start();

        } catch (LineUnavailableException e) {
            throw new RuntimeException("Mic unavailable", e);
        }
    }

    public synchronized void restart() {
        stop();
        start();
    }

    private void captureLoop() {
        byte[] buffer = new byte[BUFFER_SIZE];

        while (running) {
            int read = line.read(buffer, 0, buffer.length);
            if (read > 0) processAudio(buffer, read);
        }
    }

    private void processAudio(byte[] data, int length) {
        float[] samples = toFloatSamples(data, length);
        for (int i = 0; i < samples.length; i++) {
            samples[i] *= ConfigManager.get().gain;
        }

        // Compute loudness for RMS / dB calculations
        currentLoudness = calculateRMS(samples);

        if (currentLoudness > ConfigManager.get().loudnessThreshold && audioOutput != null) {
            audioOutput.write(data, length);
        }

        // Remove DC offset and smooth edges
        removeDC(samples);
        applyWindow(hannWindow);

        // Only attempt detection if loud enough
        if (currentLoudness < ConfigManager.get().loudnessThreshold) {
            validMidi = false;
            return;
        }

        // Ensemble pitch detection
        double freq1 = detectPitchAutocorrelation(samples);
        double freq2 = detectPitchAMDF(samples);
        double freq3 = detectPitchFFT(samples);

        // Convert to MIDI
        double midi1 = freq1 > 0 ? frequencyToMidi(freq1) : -1;
        double midi2 = freq2 > 0 ? frequencyToMidi(freq2) : -1;
        double midi3 = freq3 > 0 ? frequencyToMidi(freq3) : -1;

        // fuck it we ball (get the average note or something)
        double detectedMidi = medianOfPositive(midi1, midi2, midi3);

        // Debounce / smoothing: only accept new note if consistent with previous frame
        if (detectedMidi > 0) {
            if (Math.abs(detectedMidi - currentMidi) < 1.0 || !validMidi) {
                currentMidi = detectedMidi;
                validMidi = true;
            } else {
                // Small flicker protection: keep previous note
                validMidi = false;
            }
        } else {
            validMidi = false;
        }
    }

    /** Helper: median ignoring -1 (invalid) values */
    private double medianOfPositive(double... vals) {
        double[] positives = Arrays.stream(vals).filter(v -> v > 0).sorted().toArray();
        if (positives.length == 0) return -1;
        int mid = positives.length / 2;
        if (positives.length % 2 == 0) {
            return (positives[mid - 1] + positives[mid]) / 2.0;
        } else {
            return positives[mid];
        }
    }

    private static float[] toFloatSamples(byte[] data, int length) {
        int sampleCount = length / 2;
        float[] samples = new float[sampleCount];

        for (int i = 0, s = 0; i < length; i += 2, s++) {
            int low = data[i] & 0xff;
            int high = data[i + 1];
            int value = (high << 8) | low;
            samples[s] = value / 32768f;
        }

        return samples;
    }

    private static double calculateRMS(float[] samples) {
        double sum = 0;
        for (float s : samples) sum += s * s;
        return Math.sqrt(sum / samples.length);
    }

    private static void removeDC(float[] samples) {
        double mean = 0;
        for (float s : samples) mean += s;
        mean /= samples.length;
        for (int i = 0; i < samples.length; i++)
            samples[i] -= mean;
    }

    private void applyWindow(float[] samples) {
        for (int i = 0; i < samples.length && i < hannWindow.length; i++)
            samples[i] *= hannWindow[i];
    }

    private static float[] createHannWindow(int size) {
        float[] window = new float[size];
        for (int i = 0; i < size; i++) {
            window[i] = (float)(0.5 * (1 - Math.cos(2 * Math.PI * i / (size - 1))));
        }
        return window;
    }

    private double detectPitchAutocorrelation(float[] samples) {
        int size = samples.length;

        int minLag = (int)(SAMPLE_RATE / 1000.0); // max 1kHz
        int maxLag = (int)(SAMPLE_RATE / 50.0);   // min 50Hz

        double bestCorr = 0;
        int bestLag = -1;

        for (int lag = minLag; lag < maxLag; lag++) {
            double corr = 0;
            double norm1 = 0, norm2 = 0;

            for (int i = 0; i < size - lag; i++) {
                corr += samples[i] * samples[i + lag];
                norm1 += samples[i]*samples[i];
                norm2 += samples[i + lag]*samples[i + lag];
            }

            if (norm1 > 0 && norm2 > 0) {
                corr /= Math.sqrt(norm1 * norm2);
            }

            if (corr > bestCorr) {
                bestCorr = corr;
                bestLag = lag;
            }
        }

        // confidence check
        if (bestCorr < 0.2) return -1;

        // harmonic check: reduce octave doubling
        int halfLag = bestLag / 2;
        if (halfLag >= minLag) {
            double halfCorr = 0, norm = 0;
            for (int i = 0; i < size - halfLag; i++) {
                halfCorr += samples[i] * samples[i + halfLag];
                norm += samples[i]*samples[i];
            }
            if (norm > 0) halfCorr /= norm;
            if (halfCorr > bestCorr * 0.9) bestLag = halfLag;
        }

        return SAMPLE_RATE / bestLag;
    }

    private void fft(double[] re, double[] im) {
        int n = re.length;
        if (Integer.bitCount(n) != 1) throw new IllegalArgumentException("FFT size must be a power of 2");

        // Bit-reversal permutation
        for (int i = 0, j = 0; i < n; i++) {
            if (i < j) {
                double tempRe = re[i], tempIm = im[i];
                re[i] = re[j]; im[i] = im[j];
                re[j] = tempRe; im[j] = tempIm;
            }
            int bit = n >> 1;
            while ((j & bit) != 0) {
                j ^= bit;
                bit >>= 1;
            }
            j ^= bit;
        }

        // Cooley-Tukey
        for (int len = 2; len <= n; len <<= 1) {
            double angle = -2 * Math.PI / len;
            double wLenRe = Math.cos(angle);
            double wLenIm = Math.sin(angle);
            for (int i = 0; i < n; i += len) {
                double wRe = 1.0, wIm = 0.0;
                for (int j = 0; j < len / 2; j++) {
                    int u = i + j;
                    int v = i + j + len / 2;
                    double tRe = re[v] * wRe - im[v] * wIm;
                    double tIm = re[v] * wIm + im[v] * wRe;

                    re[v] = re[u] - tRe;
                    im[v] = im[u] - tIm;
                    re[u] += tRe;
                    im[u] += tIm;

                    double tempRe = wRe * wLenRe - wIm * wLenIm;
                    wIm = wRe * wLenIm + wIm * wLenRe;
                    wRe = tempRe;
                }
            }
        }
    }

    private double detectPitchFFT(float[] samples) {
        int n = samples.length;
        double[] re = new double[n];
        double[] im = new double[n];
        for (int i = 0; i < n; i++) re[i] = samples[i];
        Arrays.fill(im, 0);

        fft(re, im);

        double maxMag = 0;
        int maxBin = -1;
        for (int i = 1; i < n/2; i++) {
            double freq = i * SAMPLE_RATE / n;
            if (freq < 20 || freq > 500) continue; // bass range
            double mag = Math.sqrt(re[i]*re[i] + im[i]*im[i]);
            if (mag > maxMag) {
                maxMag = mag;
                maxBin = i;
            }
        }

        if (maxBin < 0) return -1;
        return maxBin * SAMPLE_RATE / n;
    }

    private double detectPitchAMDF(float[] samples) {
        int size = samples.length;
        int minLag = (int)(SAMPLE_RATE / 1000.0); // 1000 Hz
        int maxLag = (int)(SAMPLE_RATE / 50.0);   // 50 Hz

        double bestDiff = Double.MAX_VALUE;
        int bestLag = -1;

        for (int lag = minLag; lag < maxLag; lag++) {
            double diff = 0;
            for (int i = 0; i < size - lag; i++) {
                diff += Math.abs(samples[i] - samples[i + lag]);
            }
            diff /= size - lag;

            if (diff < bestDiff) {
                bestDiff = diff;
                bestLag = lag;
            }
        }

        if (bestLag <= 0) return -1;
        return SAMPLE_RATE / bestLag;
    }

    private static double frequencyToMidi(double f) {
        return 69 + 12 * (Math.log(f / 440.0) / Math.log(2));
    }

    // ---------- Device ----------

    private TargetDataLine createLineForSelectedDevice() throws LineUnavailableException {

        String selected = ConfigManager.get().selectedMic;

        for (Mixer.Info info : AudioSystem.getMixerInfo()) {

            if (!info.getName().equals(selected)) continue;

            Mixer mixer = AudioSystem.getMixer(info);
            Line.Info lineInfo = new DataLine.Info(TargetDataLine.class, FORMAT);

            if (mixer.isLineSupported(lineInfo))
                return (TargetDataLine) mixer.getLine(lineInfo);
        }

        return AudioSystem.getTargetDataLine(FORMAT);
    }

    // ---------- Public State ----------

    public double getCurrentMidi() { return currentMidi; }
    public double getCurrentLoudness() { return currentLoudness; }
    public boolean getCurrentMidiValidity() { return validMidi; }
    public String getActiveDeviceName() { return activeDeviceName; }

    public synchronized void stop() {
        running = false;
        if (line != null) {
            line.stop();
            line.flush();
            line.close();
            line = null;
        }
    }

    public static List<String> getInputDeviceNames() {
        List<String> names = new ArrayList<>();
        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            Mixer mixer = AudioSystem.getMixer(info);
            if (mixer.getTargetLineInfo().length > 0)
                names.add(info.getName());
        }
        return names;
    }
}
