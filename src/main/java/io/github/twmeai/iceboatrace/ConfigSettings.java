package io.github.twmeai.iceboatrace;

import org.bukkit.configuration.file.FileConfiguration;

record ConfigSettings(
        String defaultLocale,
        int tickInterval,
        int countdownSeconds,
        int minPlayers,
        int maxPlayers,
        long featureCooldownMillis,
        long powerupCooldownMillis,
        double checkpointRadius,
        double jumpPadRadius,
        double boosterRadius,
        double powerupRadius,
        double jumpPadForwardVelocity,
        double jumpPadUpwardVelocity,
        double boosterVelocity,
        double boosterUpwardVelocity,
        long shieldDurationMillis
) {
    static ConfigSettings from(FileConfiguration config) {
        return new ConfigSettings(
                config.getString("settings.default-locale", "en_us"),
                Math.max(1, config.getInt("settings.tick-interval", 2)),
                Math.max(1, config.getInt("settings.countdown-seconds", 5)),
                Math.max(1, config.getInt("settings.min-players", 1)),
                Math.max(1, config.getInt("settings.max-players", 12)),
                ticksToMillis(config.getLong("settings.feature-cooldown-ticks", 20L)),
                ticksToMillis(config.getLong("settings.powerup-cooldown-ticks", 80L)),
                Math.max(0.5D, config.getDouble("settings.checkpoint-radius", 4.0D)),
                Math.max(0.5D, config.getDouble("settings.jump-pad-radius", 2.5D)),
                Math.max(0.5D, config.getDouble("settings.booster-radius", 2.5D)),
                Math.max(0.5D, config.getDouble("settings.powerup-radius", 2.5D)),
                config.getDouble("settings.jump-pad-forward-velocity", 1.35D),
                config.getDouble("settings.jump-pad-upward-velocity", 0.85D),
                config.getDouble("settings.booster-velocity", 1.75D),
                config.getDouble("settings.booster-upward-velocity", 0.05D),
                ticksToMillis(config.getLong("settings.shield-duration-ticks", 120L))
        );
    }

    private static long ticksToMillis(long ticks) {
        return Math.max(1L, ticks) * 50L;
    }
}
