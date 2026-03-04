package eu.projnull.spelis.note2input.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import eu.projnull.spelis.note2input.util.Note;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public class ConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("note2input.json");

    private static Config config;

    public static Config get() {
        if (config == null) load();
        return config;
    }

    public static void load() {

        if (!Files.exists(CONFIG_PATH)) {
            config = new Config();
            initializeDefaults();
            save();
            return;
        }

        try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
            config = GSON.fromJson(reader, Config.class);
            if (config == null) {
                config = new Config();
            }
        } catch (IOException e) {
            e.printStackTrace();
            config = new Config();
        }

        initializeDefaults();
    }

    public static void save() {
        if (config == null) return;

        try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
            GSON.toJson(config, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Utility functions

    public static void initializeDefaults() {
        for (String note : Note.getSupportedNotes()) {
            ConfigManager.get().noteToKeyName.putIfAbsent(note, "NONE");
        }
    }

    public static KeyBinding getKeyBinding(String note) {
        String keyName = ConfigManager.get().noteToKeyName.get(note);
        if (keyName == null || keyName.equals("NONE")) return null;
        return KeyBinding.byId(keyName);
    }

    public static List<String> getAllKeyBindingNames() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return List.of();

        return Arrays.stream(client.options.allKeys)
                .map(KeyBinding::getId)
                .distinct()
                .sorted()
                .toList();
    }

}
