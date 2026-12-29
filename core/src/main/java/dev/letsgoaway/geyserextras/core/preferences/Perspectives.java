package dev.letsgoaway.geyserextras.core.preferences;

import dev.letsgoaway.geyserextras.core.locale.BedrockLocale;
import org.geysermc.geyser.api.bedrock.camera.preset.CameraPresets;
import org.geysermc.geyser.api.bedrock.camera.preset.PerspectivePreset;
import org.geysermc.geyser.session.GeyserSession;

import java.util.LinkedHashMap;

public enum Perspectives {
    OFF,
    FIRST_PERSON,
    THIRD_PERSON_BACK,
    THIRD_PERSON_FRONT;

    public static String translate(Perspectives perspective) {
        switch (perspective) {
            case OFF -> {
                return BedrockLocale.OPTIONS.OFF;
            }
            case FIRST_PERSON -> {
                return BedrockLocale.OPTIONS.FIRST_PERSON;
            }
            case THIRD_PERSON_BACK -> {
                return BedrockLocale.OPTIONS.THIRD_PERSON_BACK;
            }
            case THIRD_PERSON_FRONT -> {
                return BedrockLocale.OPTIONS.THIRD_PERSON_FRONT;
            }
        }
        return perspective.name();
    }

    public PerspectivePreset getGeyser() {
        return switch (this) {
            case OFF -> null;
            case FIRST_PERSON -> CameraPresets.FIRST_PERSON;
            case THIRD_PERSON_BACK -> CameraPresets.THIRD_PERSON;
            case THIRD_PERSON_FRONT -> CameraPresets.THIRD_PERSON_FRONT;
        };
    }

    // I'm sure there is a better way to do this but good enough for now
    public Perspectives getNext() {
        switch (this) {
            case FIRST_PERSON -> {
                return THIRD_PERSON_BACK;
            }
            case THIRD_PERSON_BACK -> {
                return THIRD_PERSON_FRONT;
            }
            case THIRD_PERSON_FRONT -> {
                return FIRST_PERSON;
            }
        }
        return THIRD_PERSON_BACK;
    }

    public static LinkedHashMap<String, Perspectives> buildTranslations(GeyserSession session) {
        LinkedHashMap<String, Perspectives> translations = new LinkedHashMap<>();
        for (Perspectives perspective : Perspectives.values()) {
            translations.put(translate(perspective), perspective);
        }
        return translations;
    }
}
