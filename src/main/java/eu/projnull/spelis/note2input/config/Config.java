package eu.projnull.spelis.note2input.config;

import java.util.HashMap;
import java.util.Map;

public class Config {

    public double loudnessThreshold = 0.02;
    public double feedbackThreshold = 0.02;
    public String selectedMic = "";
    public String selectedOutput = "";
    public boolean enable = true;

    public float gain = 1.0f;

    public Map<String, String> noteToKeyName = new HashMap<>();
}
