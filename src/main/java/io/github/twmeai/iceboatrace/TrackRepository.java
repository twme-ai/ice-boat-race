package io.github.twmeai.iceboatrace;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

final class TrackRepository {
    private final IceBoatRacePlugin plugin;
    private final File file;
    private final Map<String, Track> tracks = new LinkedHashMap<>();

    TrackRepository(IceBoatRacePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "tracks.yml");
    }

    void load() {
        if (!file.exists()) {
            plugin.saveResource("tracks.yml", false);
        }
        tracks.clear();
        YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = configuration.getConfigurationSection("tracks");
        if (root == null) {
            return;
        }
        for (String name : root.getKeys(false)) {
            ConfigurationSection trackSection = root.getConfigurationSection(name);
            if (trackSection == null) {
                continue;
            }
            Track track = new Track(name);
            track.start(TrackPoint.fromSection(trackSection.getConfigurationSection("start")));
            loadPoints(trackSection.getConfigurationSection("checkpoints"), track::addCheckpoint);
            loadPoints(trackSection.getConfigurationSection("jump-pads"), track::addJumpPad);
            loadPoints(trackSection.getConfigurationSection("boosters"), track::addBooster);
            loadPoints(trackSection.getConfigurationSection("powerups"), track::addPowerup);
            tracks.put(normalize(name), track);
        }
    }

    void save() {
        YamlConfiguration configuration = new YamlConfiguration();
        ConfigurationSection root = configuration.createSection("tracks");
        for (Track track : tracks.values()) {
            ConfigurationSection section = root.createSection(track.name());
            if (track.start() != null) {
                track.start().write(section.createSection("start"));
            }
            savePoints(section.createSection("checkpoints"), track.checkpoints());
            savePoints(section.createSection("jump-pads"), track.jumpPads());
            savePoints(section.createSection("boosters"), track.boosters());
            savePoints(section.createSection("powerups"), track.powerups());
        }
        try {
            configuration.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to save tracks.yml", exception);
        }
    }

    Collection<Track> all() {
        return tracks.values().stream()
                .sorted(Comparator.comparing(Track::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    Optional<Track> find(String name) {
        return Optional.ofNullable(tracks.get(normalize(name)));
    }

    boolean exists(String name) {
        return tracks.containsKey(normalize(name));
    }

    Track create(String name) {
        Track track = new Track(name);
        tracks.put(normalize(name), track);
        return track;
    }

    boolean delete(String name) {
        return tracks.remove(normalize(name)) != null;
    }

    private static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private interface PointConsumer {
        void accept(TrackPoint point);
    }

    private void loadPoints(ConfigurationSection section, PointConsumer consumer) {
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false).stream().sorted(Comparator.comparingInt(TrackRepository::numericKey)).toList()) {
            TrackPoint point = TrackPoint.fromSection(section.getConfigurationSection(key));
            if (point != null) {
                consumer.accept(point);
            }
        }
    }

    private static int numericKey(String key) {
        try {
            return Integer.parseInt(key);
        } catch (NumberFormatException ignored) {
            return Integer.MAX_VALUE;
        }
    }

    private void savePoints(ConfigurationSection section, Collection<TrackPoint> points) {
        int index = 0;
        for (TrackPoint point : points) {
            point.write(section.createSection(Integer.toString(index++)));
        }
    }
}
