package eu.projnull.spelis.note2input.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import eu.projnull.spelis.note2input.io.AudioInput;
import eu.projnull.spelis.note2input.io.AudioOutput;
import eu.projnull.spelis.note2input.util.Note;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Objects;

public class ConfigScreen implements ModMenuApi {
    public static Screen create(Screen parent) {
        Config configManager = ConfigManager.get();

        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Text.translatable("config.note2input.title"));

        ConfigEntryBuilder entryBuilder = builder.entryBuilder();

        ConfigCategory general = builder.getOrCreateCategory(Text.translatable("config.note2input.category.general"));
        ConfigCategory keys = builder.getOrCreateCategory(Text.translatable("config.note2input.category.keys"));

        addGeneralSettings(general, entryBuilder, configManager);
        addDeviceSettings(general, entryBuilder, configManager);
        addKeyMappings(keys, entryBuilder, configManager);

        builder.setSavingRunnable(ConfigManager::save);

        return builder.build();
    }

    private static void addGeneralSettings(
            ConfigCategory category,
            ConfigEntryBuilder entryBuilder,
            Config config
    ) {
        category.addEntry(entryBuilder
                .startBooleanToggle(Text.translatable("config.note2input.enable"), config.enable)
                .setSaveConsumer(value -> config.enable = value)
                .build());

        category.addEntry(entryBuilder
                .startDoubleField(Text.translatable("config.note2input.input_threshold"), config.loudnessThreshold)
                .setMin(0.0)
                .setMax(1.0)
                .setSaveConsumer(value -> config.loudnessThreshold = value)
                .build());

        category.addEntry(entryBuilder
                .startDoubleField(Text.translatable("config.note2input.feedback_threshold"), config.feedbackThreshold)
                .setMin(0.0)
                .setMax(1.0)
                .setSaveConsumer(value -> config.feedbackThreshold = value)
                .build());

        category.addEntry(entryBuilder
                .startFloatField(Text.translatable("config.note2input.gain"), config.gain)
                .setMin(0.1f)
                .setMax(10.0f)
                .setSaveConsumer(value -> config.gain = value)
                .build());

    }

    private static void addDeviceSettings(
            ConfigCategory category,
            ConfigEntryBuilder entryBuilder,
            Config config
    ) {
        List<String> inputDevices = AudioInput.getInputDeviceNames();
        List<String> outputDevices = AudioOutput.getOutputDeviceNames();

        addDropdown(
                category,
                entryBuilder,
                Text.translatable("config.note2input.input_device"),
                inputDevices,
                config.selectedMic,
                value -> config.selectedMic = value
        );

        addDropdown(
                category,
                entryBuilder,
                Text.translatable("config.note2input.output_device"),
                outputDevices,
                config.selectedOutput,
                value -> config.selectedOutput = value
        );
    }

    private static void addDropdown(
            ConfigCategory category,
            ConfigEntryBuilder entryBuilder,
            Text label,
            List<String> selections,
            String currentValue,
            java.util.function.Consumer<String> saveConsumer
    ) {
        category.addEntry(entryBuilder
                .startStringDropdownMenu(label, Objects.requireNonNullElse(currentValue, ""))
                .setSelections(selections)
                .setSaveConsumer(saveConsumer)
                .build());
    }

    private static void addKeyMappings(
            ConfigCategory category,
            ConfigEntryBuilder entryBuilder,
            Config config
    ) {
        List<String> keyNames = ConfigManager.getAllKeyBindingNames();

        for (String note : Note.getSupportedNotes()) {
            String currentMapping = config.noteToKeyName.getOrDefault(note, "");

            category.addEntry(entryBuilder
                    .startStringDropdownMenu(Text.translatable("config.note2input.note_to_key", note), currentMapping)
                    .setSelections(keyNames)
                    .setSaveConsumer(value -> config.noteToKeyName.put(note, value))
                    .build());
        }
    }

    // ModMenu hook
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return ConfigScreen::create;
    }
}
