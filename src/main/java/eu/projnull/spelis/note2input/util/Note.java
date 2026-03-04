package eu.projnull.spelis.note2input.util;

import java.util.ArrayList;
import java.util.List;

public class Note {
    private static final String[] NOTE_NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};

    public static String midiToNoteName(double midi) {
        if (midi <= 0) return "Unknown";

        int rounded = (int) Math.round(midi); // round to nearest semitone
        int noteIndex = rounded % 12;         // 0=C, 1=C#, etc.
        int octave = (rounded / 12) - 1;      // MIDI 60 → C4

        return NOTE_NAMES[noteIndex] + octave;
    }

    public static List<String> getSupportedNotes() {
        List<String> notes = new ArrayList<>();

        for (int midi = 31; midi <= 83; midi++) {
            notes.add(Note.midiToNoteName(midi));
        }

        return notes;
    }
}
