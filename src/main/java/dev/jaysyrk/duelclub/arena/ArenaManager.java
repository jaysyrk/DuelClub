package dev.jaysyrk.duelclub.arena;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class ArenaManager {

    private final DuelClubPlugin plugin;
    private final List<Arena> arenas = new ArrayList<>();
    private World world;

    public ArenaManager(DuelClubPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        String name = plugin.getConfig().getString("settings.arena-world", "duelclub_arenas");
        int count = Math.max(1, plugin.getConfig().getInt("settings.arena-count", 8));

        world = plugin.getServer().getWorld(name);
        if (world == null) {
            world = new WorldCreator(name)
                    .generator(new VoidGenerator())
                    .generateStructures(false)
                    .environment(World.Environment.NORMAL)
                    .createWorld();
        }
        if (world == null) {
            throw new IllegalStateException("DuelClub could not create the arena world '" + name + "'");
        }

        world.setDifficulty(Difficulty.NORMAL);
        world.setTime(6000L);
        world.setStorm(false);
        world.setThundering(false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setGameRule(GameRule.MOB_GRIEFING, false);
        world.setGameRule(GameRule.KEEP_INVENTORY, true);
        world.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        world.setGameRule(GameRule.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRule.FALL_DAMAGE, true);
        world.setGameRule(GameRule.SPAWN_RADIUS, 0);

        arenas.clear();
        for (int i = 0; i < count; i++) {
            arenas.add(new Arena(i, world));
        }
        plugin.getLogger().info("Arena world '" + name + "' ready with " + count + " arena slots.");
    }

    public World world() {
        return world;
    }

    public List<Arena> arenas() {
        return List.copyOf(arenas);
    }

    public Arena arenaAt(Location location) {
        for (Arena arena : arenas) {
            if (arena.contains(location)) {
                return arena;
            }
        }
        return null;
    }

    public Arena acquire() {
        for (Arena arena : arenas) {
            if (!arena.inUse()) {
                arena.buildIfNeeded();
                arena.setInUse(true);
                return arena;
            }
        }
        return null;
    }

    public void release(Arena arena) {
        arena.restoreDirty();
        for (Entity entity : world.getNearbyEntities(arena.bounds())) {
            if (!(entity instanceof Player)) {
                entity.remove();
            }
        }
        arena.setInUse(false);
    }
}
