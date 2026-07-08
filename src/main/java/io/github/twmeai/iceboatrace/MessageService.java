package io.github.twmeai.iceboatrace;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

final class MessageService {
    private static final List<String> BUNDLED_LOCALES = List.of("en_us", "zh_tw");

    private final IceBoatRacePlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<String, YamlConfiguration> bundles = new HashMap<>();
    private String defaultLocale = "en_us";

    MessageService(IceBoatRacePlugin plugin) {
        this.plugin = plugin;
    }

    void reload(String configuredDefaultLocale) {
        defaultLocale = normalize(configuredDefaultLocale);
        File langDirectory = new File(plugin.getDataFolder(), "lang");
        if (!langDirectory.exists() && !langDirectory.mkdirs()) {
            plugin.getLogger().warning("Unable to create lang directory.");
        }
        for (String locale : BUNDLED_LOCALES) {
            plugin.saveResource("lang/" + locale + ".yml", false);
        }
        bundles.clear();
        File[] files = langDirectory.listFiles((directory, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            String fileName = file.getName();
            String locale = normalize(fileName.substring(0, fileName.length() - 4));
            bundles.put(locale, YamlConfiguration.loadConfiguration(file));
        }
    }

    void send(CommandSender recipient, String key, Template... templates) {
        recipient.sendMessage(component(recipient, "prefix").append(component(recipient, key, templates)));
    }

    void sendRaw(CommandSender recipient, String key, Template... templates) {
        recipient.sendMessage(component(recipient, key, templates));
    }

    void actionBar(Player player, String key, Template... templates) {
        player.sendActionBar(component(player, key, templates));
    }

    Component component(CommandSender recipient, String key, Template... templates) {
        return miniMessage.deserialize(template(recipient, key), resolver(templates));
    }

    String plain(CommandSender recipient, String key, Template... templates) {
        return miniMessage.stripTags(template(recipient, key), resolver(templates));
    }

    private TagResolver resolver(Template... templates) {
        TagResolver.Builder builder = TagResolver.builder();
        for (Template template : templates) {
            builder.resolver(Placeholder.unparsed(template.key(), template.value()));
        }
        return builder.build();
    }

    private String template(CommandSender recipient, String key) {
        YamlConfiguration bundle = bundleFor(recipient);
        String value = bundle.getString(key);
        if (value != null) {
            return value;
        }
        YamlConfiguration fallback = bundles.get("en_us");
        if (fallback != null) {
            value = fallback.getString(key);
            if (value != null) {
                return value;
            }
        }
        return "<red>Missing message: " + key + "</red>";
    }

    private YamlConfiguration bundleFor(CommandSender recipient) {
        if (recipient instanceof Player player) {
            String playerLocale = normalize(player.locale());
            YamlConfiguration exact = bundles.get(playerLocale);
            if (exact != null) {
                return exact;
            }
            String languageOnly = playerLocale.split("_", 2)[0];
            for (Map.Entry<String, YamlConfiguration> entry : bundles.entrySet()) {
                if (entry.getKey().startsWith(languageOnly + "_")) {
                    return entry.getValue();
                }
            }
        }
        YamlConfiguration configuredDefault = bundles.get(defaultLocale);
        if (configuredDefault != null) {
            return configuredDefault;
        }
        return bundles.getOrDefault("en_us", new YamlConfiguration());
    }

    private static String normalize(Locale locale) {
        if (locale == null) {
            return "en_us";
        }
        String country = locale.getCountry();
        if (country == null || country.isBlank()) {
            return normalize(locale.getLanguage());
        }
        return normalize(locale.getLanguage() + "_" + country);
    }

    private static String normalize(String locale) {
        if (locale == null || locale.isBlank()) {
            return "en_us";
        }
        return locale.toLowerCase(Locale.ROOT).replace('-', '_');
    }

    record Template(String key, String value) {
        static Template of(String key, Object value) {
            return new Template(key, String.valueOf(value));
        }
    }
}
