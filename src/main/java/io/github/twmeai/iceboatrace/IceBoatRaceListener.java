package io.github.twmeai.iceboatrace;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class IceBoatRaceListener implements Listener {
    private final TrackRepository tracks;
    private final RaceManager races;
    private final MessageService messages;
    private final ItemService items;
    private final IceBoatRaceCommand commandBridge;

    IceBoatRaceListener(TrackRepository tracks, RaceManager races, MessageService messages, ItemService items, IceBoatRaceCommand commandBridge) {
        this.tracks = tracks;
        this.races = races;
        this.messages = messages;
        this.items = items;
        this.commandBridge = commandBridge;
    }

    @EventHandler
    void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        ItemStack item = event.getItem();
        if (items.isEditorTool(item)) {
            handleEditorTool(event, item);
            return;
        }
        if (items.isPowerupItem(item) && event.getAction().isRightClick()) {
            event.setCancelled(true);
            items.powerup(item).ifPresent(type -> {
                if (races.usePowerup(event.getPlayer(), type)) {
                    item.setAmount(item.getAmount() - 1);
                    if (item.getAmount() <= 0) {
                        event.getPlayer().getInventory().setItemInMainHand(new ItemStack(Material.AIR));
                    }
                }
            });
        }
    }

    @EventHandler
    void onQuit(PlayerQuitEvent event) {
        races.leave(event.getPlayer(), false);
    }

    @EventHandler
    void onVehicleDestroy(VehicleDestroyEvent event) {
        if (races.isRacingPassenger(event.getVehicle())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof org.bukkit.entity.Player player && races.isRacing(player)) {
            event.setCancelled(true);
        }
    }

    private void handleEditorTool(PlayerInteractEvent event, ItemStack item) {
        event.setCancelled(true);
        String trackName = items.track(item).orElse("");
        Track track = commandBridge.requireTrackByName(event.getPlayer(), trackName);
        if (track == null) {
            return;
        }
        EditorMode mode = items.editorMode(item);
        Action action = event.getAction();
        if (action.isLeftClick()) {
            EditorMode nextMode = mode.next();
            event.getPlayer().getInventory().setItemInMainHand(items.editorTool(event.getPlayer(), track.name(), nextMode));
            messages.send(event.getPlayer(), "tool-mode", MessageService.Template.of("mode", nextMode.id()));
            return;
        }
        if (!action.isRightClick()) {
            return;
        }
        Location location = event.getInteractionPoint();
        if (location == null && event.getClickedBlock() != null) {
            location = event.getClickedBlock().getLocation().add(0.5D, 1.0D, 0.5D);
        }
        if (location == null) {
            location = event.getPlayer().getLocation();
        }
        if (mode == EditorMode.START) {
            location.setYaw(event.getPlayer().getLocation().getYaw());
            location.setPitch(event.getPlayer().getLocation().getPitch());
        }
        commandBridge.applyPoint(event.getPlayer(), track, mode, location);
        tracks.save();
        messages.send(event.getPlayer(), "tool-applied",
                MessageService.Template.of("track", track.name()),
                MessageService.Template.of("mode", mode.id()));
    }
}
