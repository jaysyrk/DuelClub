package dev.jaysyrk.duelclub.duel;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SnapshotStore {

    private final DuelClubPlugin plugin;
    private final File folder;

    public SnapshotStore(DuelClubPlugin plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "pending");
    }

    public void init() {
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().severe("Could not create " + folder + " - duels will not survive a server crash.");
        }
    }

    public void put(UUID uuid, PlayerSnapshot snapshot) {
        YamlConfiguration config = new YamlConfiguration();
        snapshot.save(config.createSection("snapshot"));
        try {
            config.save(fileFor(uuid));
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not persist duel snapshot for " + uuid + ": " + ex.getMessage());
        }
    }

    public void clear(UUID uuid) {
        File file = fileFor(uuid);
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Could not delete stale snapshot " + file);
        }
    }

    public Map<UUID, PlayerSnapshot> loadAll() {
        Map<UUID, PlayerSnapshot> out = new HashMap<>();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return out;
        }
        for (File file : files) {
            String name = file.getName().substring(0, file.getName().length() - 4);
            try {
                UUID uuid = UUID.fromString(name);
                ConfigurationSection section = YamlConfiguration.loadConfiguration(file)
                        .getConfigurationSection("snapshot");
                if (section == null) {
                    plugin.getLogger().warning("Snapshot " + file.getName() + " is empty, deleting.");
                    clear(uuid);
                    continue;
                }
                out.put(uuid, PlayerSnapshot.load(section));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Ignoring unreadable snapshot file " + file.getName());
            }
        }
        return out;
    }

    private File fileFor(UUID uuid) {
        return new File(folder, uuid + ".yml");
    }
}
