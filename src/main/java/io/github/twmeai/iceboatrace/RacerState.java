package io.github.twmeai.iceboatrace;

import java.util.UUID;

final class RacerState {
    private final UUID playerId;
    private int nextCheckpoint;
    private PowerupType powerup;
    private long nextFeatureTime;
    private long nextPowerupPickupTime;
    private long shieldUntilTime;

    RacerState(UUID playerId) {
        this.playerId = playerId;
    }

    UUID playerId() {
        return playerId;
    }

    int nextCheckpoint() {
        return nextCheckpoint;
    }

    void advanceCheckpoint() {
        nextCheckpoint++;
    }

    PowerupType powerup() {
        return powerup;
    }

    void powerup(PowerupType powerup) {
        this.powerup = powerup;
    }

    boolean canUseFeature(long now) {
        return now >= nextFeatureTime;
    }

    void markFeatureUsed(long now, long cooldownMillis) {
        nextFeatureTime = now + cooldownMillis;
    }

    boolean canPickupPowerup(long now) {
        return now >= nextPowerupPickupTime;
    }

    void markPowerupPickup(long now, long cooldownMillis) {
        nextPowerupPickupTime = now + cooldownMillis;
    }

    boolean shielded(long now) {
        return now <= shieldUntilTime;
    }

    void shieldUntil(long shieldUntilTime) {
        this.shieldUntilTime = shieldUntilTime;
    }
}
