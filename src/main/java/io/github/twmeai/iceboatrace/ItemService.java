package io.github.twmeai.iceboatrace;

import java.util.List;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

final class ItemService {
    private final MessageService messages;
    private final NamespacedKey itemTypeKey;
    private final NamespacedKey trackKey;
    private final NamespacedKey editorModeKey;
    private final NamespacedKey powerupKey;

    ItemService(IceBoatRacePlugin plugin, MessageService messages) {
        this.messages = messages;
        this.itemTypeKey = new NamespacedKey(plugin, "item_type");
        this.trackKey = new NamespacedKey(plugin, "track");
        this.editorModeKey = new NamespacedKey(plugin, "editor_mode");
        this.powerupKey = new NamespacedKey(plugin, "powerup");
    }

    ItemStack raceBoat(Player player) {
        ItemStack item = new ItemStack(Material.OAK_BOAT);
        item.editMeta(meta -> {
            meta.displayName(messages.component(player, "item-race-boat-name"));
            meta.lore(List.of(messages.component(player, "item-race-boat-lore")));
            meta.addItemFlags(ItemFlag.values());
            PersistentDataContainer data = meta.getPersistentDataContainer();
            data.set(itemTypeKey, PersistentDataType.STRING, "race_boat");
        });
        return item;
    }

    ItemStack powerupItem(Player player, PowerupType type) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        item.editMeta(meta -> {
            meta.displayName(messages.component(player, "item-powerup-name"));
            meta.lore(List.of(messages.component(player, "item-powerup-lore",
                    MessageService.Template.of("powerup", messages.plain(player, type.messageKey())))));
            meta.addItemFlags(ItemFlag.values());
            PersistentDataContainer data = meta.getPersistentDataContainer();
            data.set(itemTypeKey, PersistentDataType.STRING, "powerup");
            data.set(powerupKey, PersistentDataType.STRING, type.id());
        });
        return item;
    }

    ItemStack editorTool(CommandSender sender, String track, EditorMode mode) {
        ItemStack item = new ItemStack(Material.BLAZE_ROD);
        item.editMeta(meta -> {
            meta.displayName(messages.component(sender, "item-editor-name"));
            meta.lore(List.of(
                    messages.component(sender, "item-editor-lore-track", MessageService.Template.of("track", track)),
                    messages.component(sender, "item-editor-lore-mode", MessageService.Template.of("mode", mode.id())),
                    messages.component(sender, "item-editor-lore-use")
            ));
            meta.addItemFlags(ItemFlag.values());
            PersistentDataContainer data = meta.getPersistentDataContainer();
            data.set(itemTypeKey, PersistentDataType.STRING, "editor");
            data.set(trackKey, PersistentDataType.STRING, track);
            data.set(editorModeKey, PersistentDataType.STRING, mode.id());
        });
        return item;
    }

    boolean isEditorTool(ItemStack item) {
        return "editor".equals(itemType(item));
    }

    boolean isPowerupItem(ItemStack item) {
        return "powerup".equals(itemType(item));
    }

    Optional<String> track(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(meta.getPersistentDataContainer().get(trackKey, PersistentDataType.STRING));
    }

    EditorMode editorMode(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        if (meta == null) {
            return EditorMode.START;
        }
        String value = meta.getPersistentDataContainer().get(editorModeKey, PersistentDataType.STRING);
        return value == null ? EditorMode.START : EditorMode.find(value).orElse(EditorMode.START);
    }

    Optional<PowerupType> powerup(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        String value = meta.getPersistentDataContainer().get(powerupKey, PersistentDataType.STRING);
        return value == null ? Optional.empty() : PowerupType.find(value);
    }

    private String itemType(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        if (meta == null) {
            return "";
        }
        return meta.getPersistentDataContainer().getOrDefault(itemTypeKey, PersistentDataType.STRING, "");
    }
}
