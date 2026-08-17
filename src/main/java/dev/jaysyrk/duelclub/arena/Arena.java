package dev.jaysyrk.duelclub.arena;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.BoundingBox;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class Arena {

    public static final int HALF_X = 25;
    public static final int HALF_Z = 15;
    public static final int FLOOR_Y = 63;
    public static final int WALL_HEIGHT = 8;
    public static final int SPACING = 512;

    private final int id;
    private final World world;
    private final int originX;
    private final int originZ;
    private final BoundingBox bounds;
    private final Location spawnA;
    private final Location spawnB;

    private final Map<Block, BlockData> dirty = new LinkedHashMap<>();
    private final Set<Block> placed = new HashSet<>();

    private boolean built;
    private boolean inUse;

    public Arena(int id, World world) {
        this.id = id;
        this.world = world;
        this.originX = id * SPACING;
        this.originZ = 0;
        this.spawnA = new Location(world, originX - 18 + 0.5, FLOOR_Y + 1, originZ + 0.5, 90f, 0f);
        this.spawnB = new Location(world, originX + 18 + 0.5, FLOOR_Y + 1, originZ + 0.5, -90f, 0f);
        this.bounds = new BoundingBox(
                originX - HALF_X - 3, FLOOR_Y - 4, originZ - HALF_Z - 3,
                originX + HALF_X + 4, FLOOR_Y + 64, originZ + HALF_Z + 4);
    }

    public int id() {
        return id;
    }

    public World world() {
        return world;
    }

    public Location spawnA() {
        return spawnA.clone();
    }

    public Location spawnB() {
        return spawnB.clone();
    }

    public Location center() {
        return new Location(world, originX + 0.5, FLOOR_Y + 1, originZ + 0.5);
    }

    public Location spectatorSpot() {
        return new Location(world, originX + 0.5, FLOOR_Y + 12, originZ + 0.5, 0f, 45f);
    }

    public BoundingBox bounds() {
        return bounds;
    }

    public boolean contains(Location location) {
        return location.getWorld() != null
                && location.getWorld().equals(world)
                && bounds.contains(location.toVector());
    }

    public boolean inUse() {
        return inUse;
    }

    public void setInUse(boolean inUse) {
        this.inUse = inUse;
    }

    public void markDirty(Block block) {
        dirty.computeIfAbsent(block, Block::getBlockData);
    }

    public void markDirty(Block block, BlockData original) {
        dirty.putIfAbsent(block, original);
    }

    public void markPlaced(Block block, BlockData original) {
        markDirty(block, original);
        placed.add(block);
    }

    public boolean isPlaced(Block block) {
        return placed.contains(block);
    }

    public void unmarkPlaced(Block block) {
        placed.remove(block);
    }

    public void restoreDirty() {
        for (Map.Entry<Block, BlockData> entry : dirty.entrySet()) {
            entry.getKey().setBlockData(entry.getValue(), false);
        }
        dirty.clear();
        placed.clear();
    }

    public void buildIfNeeded() {
        if (built) {
            return;
        }
        for (int dx = -HALF_X - 1; dx <= HALF_X + 1; dx++) {
            for (int dz = -HALF_Z - 1; dz <= HALF_Z + 1; dz++) {
                boolean edge = Math.abs(dx) > HALF_X || Math.abs(dz) > HALF_Z;
                int x = originX + dx;
                int z = originZ + dz;

                world.getBlockAt(x, FLOOR_Y - 1, z).setType(Material.BEDROCK, false);
                world.getBlockAt(x, FLOOR_Y, z).setType(edge ? Material.BEDROCK : Material.SMOOTH_STONE, false);

                for (int dy = 1; dy <= WALL_HEIGHT; dy++) {
                    world.getBlockAt(x, FLOOR_Y + dy, z).setType(edge ? Material.BARRIER : Material.AIR, false);
                }
            }
        }
        built = true;
    }
}
