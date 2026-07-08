package io.github.twmeai.iceboatrace;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

enum EditorMode {
    START("start"),
    CHECKPOINT("checkpoint"),
    JUMP_PAD("jump_pad"),
    BOOSTER("booster"),
    POWERUP("powerup");

    private static final EditorMode[] VALUES = values();

    private final String id;

    EditorMode(String id) {
        this.id = id;
    }

    String id() {
        return id;
    }

    EditorMode next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    static Optional<EditorMode> find(String input) {
        String normalized = input.toLowerCase(Locale.ROOT).replace('-', '_');
        return Arrays.stream(VALUES)
                .filter(mode -> mode.id.equals(normalized) || mode.name().toLowerCase(Locale.ROOT).equals(normalized))
                .findFirst();
    }
}
