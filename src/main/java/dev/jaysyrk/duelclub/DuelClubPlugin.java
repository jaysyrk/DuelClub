package dev.jaysyrk.duelclub;

import dev.jaysyrk.duelclub.arena.ArenaManager;
import dev.jaysyrk.duelclub.command.DuelCommand;
import dev.jaysyrk.duelclub.command.SpectateCommand;
import dev.jaysyrk.duelclub.duel.DuelManager;
import dev.jaysyrk.duelclub.duel.PlayerSnapshot;
import dev.jaysyrk.duelclub.duel.SnapshotStore;
import dev.jaysyrk.duelclub.kit.KitManager;
import dev.jaysyrk.duelclub.listener.MatchListener;
import dev.jaysyrk.duelclub.stats.StatsManager;
import dev.jaysyrk.duelclub.util.Msg;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DuelClubPlugin extends JavaPlugin {

    private ArenaManager arenas;
    private KitManager kits;
    private DuelManager duels;
    private StatsManager stats;
    private SnapshotStore snapshots;
    private final Map<UUID, PlayerSnapshot> orphans = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Msg.setPrefix(getConfig().getString("settings.prefix", ""));

        arenas = new ArenaManager(this);
        try {
            arenas.load();
        } catch (RuntimeException ex) {
            getLogger().severe(ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        kits = new KitManager(this);
        kits.load();

        stats = new StatsManager(this);
        stats.load();

        snapshots = new SnapshotStore(this);
        snapshots.init();

        duels = new DuelManager(this);
        duels.start();

        getServer().getPluginManager().registerEvents(new MatchListener(this), this);
        register("duel", new DuelCommand(this));
        register("spectate", new SpectateCommand(this));

        recoverInterrupted();

        getLogger().info("DuelClub enabled.");
    }

    private void recoverInterrupted() {
        orphans.putAll(snapshots.loadAll());
        if (orphans.isEmpty()) {
            return;
        }
        getLogger().warning(orphans.size() + " duel(s) were interrupted by an unclean shutdown; "
                + "those players will be restored as they log in.");
        for (Player player : getServer().getOnlinePlayers()) {
            recoverIfPending(player);
        }
    }

    public boolean recoverIfPending(Player player) {
        PlayerSnapshot snapshot = orphans.remove(player.getUniqueId());
        if (snapshot == null) {
            return false;
        }
        snapshot.restore(player);
        snapshots.clear(player.getUniqueId());
        player.sendMessage(Msg.of("<gray>Your duel was interrupted by a server restart; "
                + "your items and position have been restored.</gray>"));
        getLogger().info("Restored interrupted duel state for " + player.getName());
        return true;
    }

    @Override
    public void onDisable() {
        if (duels != null) {
            duels.stop();
        }
        if (stats != null) {
            stats.saveIfDirty();
        }
    }

    private <T extends CommandExecutor & TabCompleter> void register(String name, T handler) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Command /" + name + " is missing from plugin.yml");
            return;
        }
        command.setExecutor(handler);
        command.setTabCompleter(handler);
    }

    public void reloadAll() {
        reloadConfig();
        Msg.setPrefix(getConfig().getString("settings.prefix", ""));
        kits.load();
    }

    public Location mainSpawn() {
        for (World world : getServer().getWorlds()) {
            if (!world.equals(arenas.world())) {
                return world.getSpawnLocation();
            }
        }
        return arenas.world().getSpawnLocation();
    }

    public ArenaManager arenas() {
        return arenas;
    }

    public KitManager kits() {
        return kits;
    }

    public DuelManager duels() {
        return duels;
    }

    public StatsManager stats() {
        return stats;
    }

    public SnapshotStore snapshots() {
        return snapshots;
    }
}
