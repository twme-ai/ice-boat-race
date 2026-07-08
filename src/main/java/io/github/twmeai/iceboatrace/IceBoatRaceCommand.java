package io.github.twmeai.iceboatrace;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

final class IceBoatRaceCommand implements CommandExecutor, TabCompleter {
    private static final Set<String> PLAYER_COMMANDS = Set.of("help", "join", "leave", "list", "start");
    private static final Set<String> ADMIN_COMMANDS = Set.of(
            "admin", "create", "delete", "setstart", "checkpoint", "jumppad", "booster", "powerup", "tool", "save", "reload");

    private final IceBoatRacePlugin plugin;
    private final TrackRepository tracks;
    private final RaceManager races;
    private final MessageService messages;
    private final ItemService items;

    IceBoatRaceCommand(IceBoatRacePlugin plugin, TrackRepository tracks, RaceManager races, MessageService messages, ItemService items) {
        this.plugin = plugin;
        this.tracks = tracks;
        this.races = races;
        this.messages = messages;
        this.items = items;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            messages.send(sender, "usage-help");
            return true;
        }
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        if (ADMIN_COMMANDS.contains(subcommand)) {
            if (!sender.hasPermission("iceboatrace.admin")) {
                messages.send(sender, "no-permission");
                return true;
            }
            return handleAdmin(sender, subcommand, args);
        }
        if (!PLAYER_COMMANDS.contains(subcommand)) {
            messages.send(sender, "unknown-command");
            return true;
        }
        if (!sender.hasPermission("iceboatrace.play")) {
            messages.send(sender, "no-permission");
            return true;
        }
        return switch (subcommand) {
            case "join" -> join(sender, args);
            case "leave" -> leave(sender);
            case "list" -> list(sender);
            case "start" -> start(sender, args);
            default -> {
                messages.send(sender, "unknown-command");
                yield true;
            }
        };
    }

    private boolean handleAdmin(CommandSender sender, String subcommand, String[] args) {
        return switch (subcommand) {
            case "admin" -> {
                messages.send(sender, "usage-admin");
                yield true;
            }
            case "create" -> create(sender, args);
            case "delete" -> delete(sender, args);
            case "setstart" -> setPoint(sender, args, EditorMode.START);
            case "checkpoint" -> setPoint(sender, args, EditorMode.CHECKPOINT);
            case "jumppad" -> setPoint(sender, args, EditorMode.JUMP_PAD);
            case "booster" -> setPoint(sender, args, EditorMode.BOOSTER);
            case "powerup" -> setPoint(sender, args, EditorMode.POWERUP);
            case "tool" -> tool(sender, args);
            case "save" -> {
                tracks.save();
                messages.send(sender, "track-saved");
                yield true;
            }
            case "reload" -> {
                plugin.reloadPlugin();
                messages.send(sender, "track-reloaded");
                yield true;
            }
            default -> {
                messages.send(sender, "unknown-command");
                yield true;
            }
        };
    }

    private boolean join(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        Track track = requireTrack(sender, args, 1);
        if (track == null) {
            return true;
        }
        races.join(player, track);
        return true;
    }

    private boolean leave(CommandSender sender) {
        Player player = requirePlayer(sender);
        if (player != null) {
            races.leave(player, true);
        }
        return true;
    }

    private boolean start(CommandSender sender, String[] args) {
        Track track = requireTrack(sender, args, 1);
        if (track != null) {
            races.start(sender, track);
        }
        return true;
    }

    private boolean list(CommandSender sender) {
        Collection<Track> allTracks = tracks.all();
        if (allTracks.isEmpty()) {
            messages.send(sender, "track-list-empty");
            return true;
        }
        messages.send(sender, "track-list-header");
        for (Track track : allTracks) {
            messages.sendRaw(sender, "track-list-entry",
                    MessageService.Template.of("track", track.name()),
                    MessageService.Template.of("checkpoints", track.checkpoints().size()),
                    MessageService.Template.of("jump_pads", track.jumpPads().size()),
                    MessageService.Template.of("boosters", track.boosters().size()),
                    MessageService.Template.of("powerups", track.powerups().size()));
        }
        return true;
    }

    private boolean create(CommandSender sender, String[] args) {
        String trackName = requireTrackName(sender, args, 1, false);
        if (trackName == null) {
            return true;
        }
        if (tracks.exists(trackName)) {
            messages.send(sender, "track-exists", MessageService.Template.of("track", trackName));
            return true;
        }
        tracks.create(trackName);
        tracks.save();
        messages.send(sender, "track-created", MessageService.Template.of("track", trackName));
        return true;
    }

    private boolean delete(CommandSender sender, String[] args) {
        String trackName = requireTrackName(sender, args, 1, true);
        if (trackName != null && tracks.delete(trackName)) {
            tracks.save();
            messages.send(sender, "track-deleted", MessageService.Template.of("track", trackName));
        }
        return true;
    }

    private boolean setPoint(CommandSender sender, String[] args, EditorMode mode) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        Track track = requireTrack(sender, args, 1);
        if (track == null) {
            return true;
        }
        applyPoint(player, track, mode, player.getLocation());
        tracks.save();
        return true;
    }

    private boolean tool(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return true;
        }
        Track track = requireTrack(sender, args, 1);
        if (track == null) {
            return true;
        }
        EditorMode mode = args.length >= 3 ? EditorMode.find(args[2]).orElse(EditorMode.START) : EditorMode.START;
        player.getInventory().addItem(items.editorTool(player, track.name(), mode));
        messages.send(player, "tool-given",
                MessageService.Template.of("track", track.name()),
                MessageService.Template.of("mode", mode.id()));
        return true;
    }

    void applyPoint(Player player, Track track, EditorMode mode, Location location) {
        TrackPoint point = TrackPoint.from(location);
        switch (mode) {
            case START -> {
                track.start(point);
                messages.send(player, "start-set", MessageService.Template.of("track", track.name()));
            }
            case CHECKPOINT -> {
                track.addCheckpoint(point);
                messages.send(player, "checkpoint-added",
                        MessageService.Template.of("track", track.name()),
                        MessageService.Template.of("index", track.checkpoints().size()));
            }
            case JUMP_PAD -> {
                track.addJumpPad(point);
                messages.send(player, "jump-pad-added", MessageService.Template.of("track", track.name()));
            }
            case BOOSTER -> {
                track.addBooster(point);
                messages.send(player, "booster-added", MessageService.Template.of("track", track.name()));
            }
            case POWERUP -> {
                track.addPowerup(point);
                messages.send(player, "powerup-added", MessageService.Template.of("track", track.name()));
            }
        }
    }

    Track requireTrackByName(CommandSender sender, String trackName) {
        return tracks.find(trackName).orElseGet(() -> {
            messages.send(sender, "track-not-found", MessageService.Template.of("track", trackName));
            return null;
        });
    }

    private Track requireTrack(CommandSender sender, String[] args, int index) {
        String trackName = requireTrackName(sender, args, index, true);
        return trackName == null ? null : requireTrackByName(sender, trackName);
    }

    private String requireTrackName(CommandSender sender, String[] args, int index, boolean mustExist) {
        if (args.length <= index) {
            messages.send(sender, "usage-help");
            return null;
        }
        String trackName = args[index];
        if (!trackName.matches("[A-Za-z0-9_-]{1,32}")) {
            messages.send(sender, "invalid-track-name");
            return null;
        }
        if (mustExist && !tracks.exists(trackName)) {
            messages.send(sender, "track-not-found", MessageService.Template.of("track", trackName));
            return null;
        }
        return trackName;
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        messages.send(sender, "player-only");
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> commands = new ArrayList<>(PLAYER_COMMANDS);
            if (sender.hasPermission("iceboatrace.admin")) {
                commands.addAll(ADMIN_COMMANDS);
            }
            return prefix(commands, args[0]);
        }
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && needsTrack(subcommand)) {
            return prefix(tracks.all().stream().map(Track::name).toList(), args[1]);
        }
        if (args.length == 3 && subcommand.equals("tool")) {
            return prefix(List.of("start", "checkpoint", "jump_pad", "booster", "powerup"), args[2]);
        }
        return List.of();
    }

    private boolean needsTrack(String subcommand) {
        return Set.of("join", "start", "delete", "setstart", "checkpoint", "jumppad", "booster", "powerup", "tool").contains(subcommand);
    }

    private List<String> prefix(Collection<String> values, String input) {
        String normalized = input.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(normalized))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}
