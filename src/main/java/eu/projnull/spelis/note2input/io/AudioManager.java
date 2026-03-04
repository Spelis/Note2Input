package eu.projnull.spelis.note2input.io;

// I had bigger plans for this class but ended up becoming a lazy duct tape situation
// at least there aren't 100 AudioInput.getInstance() calls everywhere.
public class AudioManager {
    public static final AudioInput audioInput = AudioInput.getInstance();
    public static final AudioOutput audioOutput = AudioOutput.getInstance();

    public static void startAll() {
        audioOutput.start();
        audioInput.start();
    }
}
