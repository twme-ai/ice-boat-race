package io.github.twmeai.iceboatrace;

import java.text.DecimalFormat;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

final class RaceManager {
    private static final DecimalFormat TIME_FORMAT = new DecimalFormat("0.00");

    private final IceBoatRacePlugin plugin;
    private final MessageService messages;
    private final ItemService items;
    private final Map<String, Race> racesByTrack = new HashMap<>();
    private final Map<UUID, Race> racesByPlayer = new HashMap<>();
    private ConfigSettings settings;
    private BukkitTask tickTask;

    RaceManager(IceBoatRacePlugin plugin, MessageService messages, ItemService items) {
        this.plugin = plugin;
        this.messages = messages;
        this.items = items;
    }

    void reload(ConfigSettings settings) {
        this.settings = settings;
        if (tickTask != null) {
            tickTask.cancel();
        }
        tickTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, settings.tickInterval());
    }

    void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        for (Race race : racesByTrack.values()) {
            race.cancelCountdown();
        }
        racesByTrack.clear();
        racesByPlayer.clear();
    }

    boolean join(Player player, Track track) {
        if (racesByPlayer.containsKey(player.getUniqueId())) {
            messages.send(player, "already-in-race");
            return false;
        }
        if (!track.ready()) {
            messages.send(player, "track-not-ready", MessageService.Template.of("track", track.name()));
            return false;
        }
        Race race = racesByTrack.computeIfAbsent(normalize(track.name()), ignored -> new Race(track));
        if (race.status() == RaceStatus.RUNNING) {
            messages.send(player, "race-already-running", MessageService.Template.of("track", track.name()));
            return false;
        }
        if (race.size() >= settings.maxPlayers()) {
            messages.send(player, "race-full", MessageService.Template.of("track", track.name()));
            return false;
        }
        Location start = track.start().toLocation(plugin.getServer());
        if (start == null) {
            messages.send(player, "track-not-ready", MessageService.Template.of("track", track.name()));
            return false;
        }
        race.add(player.getUniqueId());
        racesByPlayer.put(player.getUniqueId(), race);
        player.teleport(start);
        player.getInventory().addItem(items.raceBoat(player));
        messages.send(player, "race-joined", MessageService.Template.of("track", track.name()));
        return true;
    }

    boolean leave(Player player, boolean notify) {
        Race race = racesByPlayer.remove(player.getUniqueId());
        if (race == null) {
            if (notify) {
                messages.send(player, "not-in-race");
            }
            return false;
        }
        race.remove(player.getUniqueId());
        if (notify) {
            messages.send(player, "race-left");
        }
        if (race.empty()) {
            race.cancelCountdown();
            racesByTrack.remove(normalize(race.track().name()));
        }
        return true;
    }

    boolean start(CommandSender sender, Track track) {
        Race race = racesByTrack.get(normalize(track.name()));
        if (race == null || race.empty()) {
            messages.send(sender, "race-no-players", MessageService.Template.of("track", track.name()));
            return false;
        }
        if (race.status() != RaceStatus.QUEUED) {
            messages.send(sender, "race-already-running", MessageService.Template.of("track", track.name()));
            return false;
        }
        if (race.size() < settings.minPlayers()) {
            messages.send(sender, "race-not-enough-players",
                    MessageService.Template.of("current", race.size()),
                    MessageService.Template.of("required", settings.minPlayers()));
            return false;
        }
        race.status(RaceStatus.COUNTDOWN);
        int[] remaining = {settings.countdownSeconds()};
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (race.empty()) {
                race.cancelCountdown();
                racesByTrack.remove(normalize(track.name()));
                return;
            }
            if (remaining[0] > 0) {
                broadcast(race, "race-starting",
                        MessageService.Template.of("track", track.name()),
                        MessageService.Template.of("seconds", remaining[0]));
                remaining[0]--;
                return;
            }
            race.cancelCountdown();
            beginRace(race);
        }, 0L, 20L);
        race.countdownTask(task);
        return true;
    }

    boolean usePowerup(Player player, PowerupType requestedType) {
        Race race = racesByPlayer.get(player.getUniqueId());
        if (race == null || race.status() != RaceStatus.RUNNING) {
            messages.send(player, "not-in-race");
            return false;
        }
        Optional<RacerState> optionalState = race.racer(player.getUniqueId());
        if (optionalState.isEmpty()) {
            messages.send(player, "not-in-race");
            return false;
        }
        RacerState state = optionalState.get();
        PowerupType heldPowerup = state.powerup();
        if (heldPowerup == null || heldPowerup != requestedType) {
            messages.send(player, "powerup-empty");
            return false;
        }
        boolean used = switch (heldPowerup) {
            case FIREWORK_ATTACK -> useFireworkAttack(player, race);
            case POSITION_SWAPPER -> usePositionSwapper(player, race);
            case FROST_SHIELD -> useFrostShield(player, state);
        };
        if (used) {
            state.powerup(null);
        }
        return used;
    }

    boolean isRacing(Player player) {
        return racesByPlayer.containsKey(player.getUniqueId());
    }

    boolean isRacingPassenger(Entity vehicle) {
        for (Entity passenger : vehicle.getPassengers()) {
            if (passenger instanceof Player player && isRacing(player)) {
                return true;
            }
        }
        return false;
    }

    private void beginRace(Race race) {
        Location start = race.track().start().toLocation(plugin.getServer());
        long now = System.currentTimeMillis();
        race.status(RaceStatus.RUNNING);
        race.startedAtMillis(now);
        for (RacerState state : race.racers()) {
            Player player = plugin.getServer().getPlayer(state.playerId());
            if (player == null || start == null) {
                continue;
            }
            player.teleport(start);
            player.setVelocity(new Vector());
            messages.send(player, "race-started");
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8F, 1.6F);
        }
    }

    private void tick() {
        Iterator<Race> iterator = racesByTrack.values().iterator();
        while (iterator.hasNext()) {
            Race race = iterator.next();
            if (race.empty()) {
                iterator.remove();
                continue;
            }
            if (race.status() != RaceStatus.RUNNING) {
                continue;
            }
            if (tickRace(race)) {
                iterator.remove();
            }
        }
    }

    private boolean tickRace(Race race) {
        long now = System.currentTimeMillis();
        for (RacerState state : race.racers().stream().toList()) {
            Player player = plugin.getServer().getPlayer(state.playerId());
            if (player == null || !player.isOnline()) {
                racesByPlayer.remove(state.playerId());
                race.remove(state.playerId());
                continue;
            }
            Location location = trackedLocation(player);
            handleCheckpoint(race, state, player, location);
            handleFeatures(race, state, player, location, now);
            sendProgress(race, state, player);
        }
        return race.empty();
    }

    private void handleCheckpoint(Race race, RacerState state, Player player, Location location) {
        if (state.nextCheckpoint() >= race.track().checkpointCount()) {
            return;
        }
        TrackPoint checkpoint = race.track().checkpoints().get(state.nextCheckpoint());
        if (!checkpoint.isNear(location, settings.checkpointRadius())) {
            return;
        }
        state.advanceCheckpoint();
        if (state.nextCheckpoint() >= race.track().checkpointCount()) {
            finish(race, state, player);
            return;
        }
        messages.send(player, "checkpoint-reached",
                MessageService.Template.of("current", state.nextCheckpoint()),
                MessageService.Template.of("total", race.track().checkpointCount()));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7F, 1.4F);
    }

    private void handleFeatures(Race race, RacerState state, Player player, Location location, long now) {
        if (state.canUseFeature(now)) {
            if (nearAny(race.track().jumpPads(), location, settings.jumpPadRadius())) {
                applyJumpPad(player);
                state.markFeatureUsed(now, settings.featureCooldownMillis());
                return;
            }
            if (nearAny(race.track().boosters(), location, settings.boosterRadius())) {
                applyBooster(player);
                state.markFeatureUsed(now, settings.featureCooldownMillis());
            }
        }
        if (state.powerup() == null
                && state.canPickupPowerup(now)
                && nearAny(race.track().powerups(), location, settings.powerupRadius())) {
            PowerupType type = PowerupType.random();
            state.powerup(type);
            state.markPowerupPickup(now, settings.powerupCooldownMillis());
            player.getInventory().addItem(items.powerupItem(player, type));
            messages.send(player, "powerup-picked",
                    MessageService.Template.of("powerup", messages.plain(player, type.messageKey())));
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8F, 1.5F);
        }
    }

    private void sendProgress(Race race, RacerState state, Player player) {
        String powerupName = state.powerup() == null
                ? messages.plain(player, "powerup-none")
                : messages.plain(player, state.powerup().messageKey());
        messages.actionBar(player, "actionbar-progress",
                MessageService.Template.of("current", Math.min(state.nextCheckpoint() + 1, race.track().checkpointCount())),
                MessageService.Template.of("total", race.track().checkpointCount()),
                MessageService.Template.of("powerup", powerupName));
    }

    private void finish(Race race, RacerState state, Player player) {
        double seconds = (System.currentTimeMillis() - race.startedAtMillis()) / 1000.0D;
        String formattedTime = TIME_FORMAT.format(seconds);
        messages.send(player, "race-finished", MessageService.Template.of("time", formattedTime));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9F, 1.9F);
        if (!race.winnerAnnounced()) {
            race.winnerAnnounced(true);
            broadcast(race, "race-winner",
                    MessageService.Template.of("player", player.getName()),
                    MessageService.Template.of("track", race.track().name()),
                    MessageService.Template.of("time", formattedTime));
        }
        race.remove(state.playerId());
        racesByPlayer.remove(state.playerId());
    }

    private boolean useFireworkAttack(Player player, Race race) {
        Player target = target(player, race).orElse(null);
        if (target == null) {
            messages.send(player, "powerup-no-target");
            return false;
        }
        RacerState targetState = race.racer(target.getUniqueId()).orElse(null);
        long now = System.currentTimeMillis();
        if (targetState != null && targetState.shielded(now)) {
            messages.send(player, "powerup-blocked");
            messages.send(target, "powerup-blocked");
            return true;
        }
        Location launch = target.getLocation().add(0.0D, 1.0D, 0.0D);
        World world = target.getWorld();
        Firework firework = world.spawn(launch, Firework.class, CreatureSpawnEvent.SpawnReason.CUSTOM, entity -> {
            FireworkMeta meta = entity.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .with(FireworkEffect.Type.BURST)
                    .withColor(Color.AQUA, Color.WHITE)
                    .withFade(Color.BLUE)
                    .flicker(true)
                    .trail(true)
                    .build());
            meta.setPower(1);
            entity.setFireworkMeta(meta);
            entity.setShotAtAngle(true);
            entity.setVelocity(new Vector(0.0D, 0.35D, 0.0D));
        });
        plugin.getServer().getScheduler().runTaskLater(plugin, firework::detonate, 10L);
        Entity transport = transport(target);
        Vector knockback = target.getLocation().toVector().subtract(player.getLocation().toVector()).normalize().multiply(0.85D);
        knockback.setY(0.25D);
        transport.setVelocity(knockback);
        messages.send(player, "powerup-used-firework", MessageService.Template.of("target", target.getName()));
        target.playSound(target.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8F, 1.2F);
        return true;
    }

    private boolean usePositionSwapper(Player player, Race race) {
        Player target = target(player, race).orElse(null);
        if (target == null) {
            messages.send(player, "powerup-no-target");
            return false;
        }
        RacerState targetState = race.racer(target.getUniqueId()).orElse(null);
        long now = System.currentTimeMillis();
        if (targetState != null && targetState.shielded(now)) {
            messages.send(player, "powerup-blocked");
            messages.send(target, "powerup-blocked");
            return true;
        }
        Entity playerTransport = transport(player);
        Entity targetTransport = transport(target);
        Location playerLocation = playerTransport.getLocation().clone();
        Location targetLocation = targetTransport.getLocation().clone();
        Vector playerVelocity = playerTransport.getVelocity();
        Vector targetVelocity = targetTransport.getVelocity();
        playerTransport.teleport(targetLocation);
        targetTransport.teleport(playerLocation);
        playerTransport.setVelocity(targetVelocity);
        targetTransport.setVelocity(playerVelocity);
        messages.send(player, "powerup-used-swap", MessageService.Template.of("target", target.getName()));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8F, 1.2F);
        target.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8F, 0.9F);
        return true;
    }

    private boolean useFrostShield(Player player, RacerState state) {
        long seconds = Math.max(1L, settings.shieldDurationMillis() / 1000L);
        state.shieldUntil(System.currentTimeMillis() + settings.shieldDurationMillis());
        messages.send(player, "powerup-used-shield", MessageService.Template.of("seconds", seconds));
        player.getWorld().spawnParticle(Particle.SNOWFLAKE, player.getLocation().add(0.0D, 1.0D, 0.0D), 40, 0.8D, 0.6D, 0.8D, 0.04D);
        player.playSound(player.getLocation(), Sound.BLOCK_GLASS_PLACE, 0.8F, 1.8F);
        return true;
    }

    private Optional<Player> target(Player player, Race race) {
        return race.racers().stream()
                .filter(state -> !state.playerId().equals(player.getUniqueId()))
                .sorted(Comparator.comparingInt(RacerState::nextCheckpoint).reversed())
                .map(state -> plugin.getServer().getPlayer(state.playerId()))
                .filter(target -> target != null && target.isOnline())
                .findFirst();
    }

    private void applyJumpPad(Player player) {
        Entity transport = transport(player);
        Vector direction = horizontalDirection(transport);
        Vector velocity = direction.multiply(settings.jumpPadForwardVelocity());
        velocity.setY(settings.jumpPadUpwardVelocity());
        transport.setVelocity(velocity);
        transport.getWorld().spawnParticle(Particle.CLOUD, transport.getLocation(), 24, 0.4D, 0.2D, 0.4D, 0.08D);
        player.playSound(player.getLocation(), Sound.ENTITY_BOAT_PADDLE_LAND, 0.9F, 1.6F);
    }

    private void applyBooster(Player player) {
        Entity transport = transport(player);
        Vector direction = horizontalDirection(transport);
        Vector velocity = direction.multiply(settings.boosterVelocity());
        velocity.setY(settings.boosterUpwardVelocity());
        transport.setVelocity(velocity);
        transport.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, transport.getLocation(), 20, 0.5D, 0.2D, 0.5D, 0.1D);
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.8F, 1.3F);
    }

    private Entity transport(Player player) {
        Entity vehicle = player.getVehicle();
        return vehicle instanceof Vehicle ? vehicle : player;
    }

    private Location trackedLocation(Player player) {
        return transport(player).getLocation();
    }

    private Vector horizontalDirection(Entity entity) {
        Vector direction = entity.getLocation().getDirection();
        direction.setY(0.0D);
        if (direction.lengthSquared() < 0.0001D) {
            direction = entity.getVelocity();
            direction.setY(0.0D);
        }
        if (direction.lengthSquared() < 0.0001D) {
            return new Vector(0.0D, 0.0D, 1.0D);
        }
        return direction.normalize();
    }

    private boolean nearAny(Iterable<TrackPoint> points, Location location, double radius) {
        for (TrackPoint point : points) {
            if (point.isNear(location, radius)) {
                return true;
            }
        }
        return false;
    }

    private void broadcast(Race race, String key, MessageService.Template... templates) {
        for (RacerState state : race.racers()) {
            Player player = plugin.getServer().getPlayer(state.playerId());
            if (player != null) {
                messages.send(player, key, templates);
            }
        }
    }

    private String normalize(String trackName) {
        return trackName.toLowerCase(Locale.ROOT);
    }
}
