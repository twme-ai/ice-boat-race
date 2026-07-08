package io.github.twmeai.iceboatrace;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.scheduler.BukkitTask;

final class Race {
    private final Track track;
    private final Map<UUID, RacerState> racers = new LinkedHashMap<>();
    private RaceStatus status = RaceStatus.QUEUED;
    private long startedAtMillis;
    private BukkitTask countdownTask;
    private boolean winnerAnnounced;

    Race(Track track) {
        this.track = track;
    }

    Track track() {
        return track;
    }

    RaceStatus status() {
        return status;
    }

    void status(RaceStatus status) {
        this.status = status;
    }

    long startedAtMillis() {
        return startedAtMillis;
    }

    void startedAtMillis(long startedAtMillis) {
        this.startedAtMillis = startedAtMillis;
    }

    BukkitTask countdownTask() {
        return countdownTask;
    }

    void countdownTask(BukkitTask countdownTask) {
        this.countdownTask = countdownTask;
    }

    boolean winnerAnnounced() {
        return winnerAnnounced;
    }

    void winnerAnnounced(boolean winnerAnnounced) {
        this.winnerAnnounced = winnerAnnounced;
    }

    Collection<RacerState> racers() {
        return racers.values();
    }

    Optional<RacerState> racer(UUID playerId) {
        return Optional.ofNullable(racers.get(playerId));
    }

    void add(UUID playerId) {
        racers.put(playerId, new RacerState(playerId));
    }

    RacerState remove(UUID playerId) {
        return racers.remove(playerId);
    }

    boolean contains(UUID playerId) {
        return racers.containsKey(playerId);
    }

    int size() {
        return racers.size();
    }

    boolean empty() {
        return racers.isEmpty();
    }

    void cancelCountdown() {
        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }
    }
}
