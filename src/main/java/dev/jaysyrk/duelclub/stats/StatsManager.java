package dev.jaysyrk.duelclub.stats;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class StatsManager {

    private final DuelClubPlugin plugin;
    private final File file;
    private YamlConfiguration data;
    private boolean dirty;

    public StatsManager(DuelClubPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats.yml");
    }

    public void load() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create the plugin data folder; stats will not persist.");
        }
        data = YamlConfiguration.loadConfiguration(file);
        plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, this::saveIfDirty, 20L * 60, 20L * 60);
    }

    public void recordResult(UUID winner, UUID loser, String kitId) {
        bump(winner, "wins", kitId);
        bump(loser, "losses", kitId);
        dirty = true;
    }

    public void recordDraw(UUID a, UUID b, String kitId) {
        bump(a, "draws", kitId);
        bump(b, "draws", kitId);
        dirty = true;
    }

    private void bump(UUID uuid, String field, String kitId) {
        if (uuid == null) {
            return;
        }
        String base = uuid.toString();
        data.set(base + "." + field, data.getInt(base + "." + field) + 1);
        data.set(base + ".kits." + kitId + "." + field, data.getInt(base + ".kits." + kitId + "." + field) + 1);
    }

    public int wins(UUID uuid) {
        return data.getInt(uuid + ".wins");
    }

    public int losses(UUID uuid) {
        return data.getInt(uuid + ".losses");
    }

    public int draws(UUID uuid) {
        return data.getInt(uuid + ".draws");
    }

    public void saveIfDirty() {
        if (!dirty) {
            return;
        }
        dirty = false;
        try {
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save stats.yml: " + ex.getMessage());
        }
    }
}
