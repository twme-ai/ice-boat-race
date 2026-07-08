package io.github.twmeai.iceboatrace;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class IceBoatRacePlugin extends JavaPlugin {
    private ConfigSettings settings;
    private MessageService messages;
    private TrackRepository tracks;
    private ItemService items;
    private RaceManager races;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new MessageService(this);
        tracks = new TrackRepository(this);
        items = new ItemService(this, messages);
        races = new RaceManager(this, messages, items);
        reloadPlugin();

        IceBoatRaceCommand command = new IceBoatRaceCommand(this, tracks, races, messages, items);
        PluginCommand pluginCommand = getCommand("iceboatrace");
        if (pluginCommand == null) {
            throw new IllegalStateException("Command iceboatrace is missing from plugin.yml");
        }
        pluginCommand.setExecutor(command);
        pluginCommand.setTabCompleter(command);
        getServer().getPluginManager().registerEvents(new IceBoatRaceListener(tracks, races, messages, items, command), this);
    }

    @Override
    public void onDisable() {
        if (races != null) {
            races.shutdown();
        }
        if (tracks != null) {
            tracks.save();
        }
    }

    void reloadPlugin() {
        reloadConfig();
        settings = ConfigSettings.from(getConfig());
        messages.reload(settings.defaultLocale());
        tracks.load();
        races.reload(settings);
    }
}
