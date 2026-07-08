package io.github.twmeai.iceboatrace;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

enum PowerupType {
    FIREWORK_ATTACK("firework", "powerup-firework"),
    POSITION_SWAPPER("swap", "powerup-swap"),
    FROST_SHIELD("shield", "powerup-shield");

    private static final PowerupType[] VALUES = values();

    private final String id;
    private final String messageKey;

    PowerupType(String id, String messageKey) {
        this.id = id;
        this.messageKey = messageKey;
    }

    String id() {
        return id;
    }

    String messageKey() {
        return messageKey;
    }

    static PowerupType random() {
        return VALUES[ThreadLocalRandom.current().nextInt(VALUES.length)];
    }

    static Optional<PowerupType> find(String id) {
        String normalized = id.toLowerCase(Locale.ROOT);
        for (PowerupType type : VALUES) {
            if (type.id.equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
