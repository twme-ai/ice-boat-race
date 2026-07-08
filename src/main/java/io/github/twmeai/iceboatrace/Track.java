package io.github.twmeai.iceboatrace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class Track {
    private final String name;
    private TrackPoint start;
    private final List<TrackPoint> checkpoints = new ArrayList<>();
    private final List<TrackPoint> jumpPads = new ArrayList<>();
    private final List<TrackPoint> boosters = new ArrayList<>();
    private final List<TrackPoint> powerups = new ArrayList<>();

    Track(String name) {
        this.name = name;
    }

    String name() {
        return name;
    }

    TrackPoint start() {
        return start;
    }

    void start(TrackPoint start) {
        this.start = start;
    }

    List<TrackPoint> checkpoints() {
        return Collections.unmodifiableList(checkpoints);
    }

    List<TrackPoint> jumpPads() {
        return Collections.unmodifiableList(jumpPads);
    }

    List<TrackPoint> boosters() {
        return Collections.unmodifiableList(boosters);
    }

    List<TrackPoint> powerups() {
        return Collections.unmodifiableList(powerups);
    }

    void addCheckpoint(TrackPoint point) {
        checkpoints.add(point);
    }

    void addJumpPad(TrackPoint point) {
        jumpPads.add(point);
    }

    void addBooster(TrackPoint point) {
        boosters.add(point);
    }

    void addPowerup(TrackPoint point) {
        powerups.add(point);
    }

    boolean ready() {
        return start != null && !checkpoints.isEmpty();
    }

    int checkpointCount() {
        return checkpoints.size();
    }
}
