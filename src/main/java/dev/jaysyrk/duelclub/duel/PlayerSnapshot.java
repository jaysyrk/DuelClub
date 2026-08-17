package dev.jaysyrk.duelclub.duel;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class PlayerSnapshot {

    private final Location location;
    private final ItemStack[] contents;
    private final ItemStack[] armor;
    private final ItemStack offhand;
    private final Collection<PotionEffect> effects;
    private final GameMode gameMode;
    private final double health;
    private final double maxHealth;
    private final int foodLevel;
    private final float saturation;
    private final float exhaustion;
    private final int level;
    private final float exp;
    private final int fireTicks;
    private final boolean allowFlight;
    private final boolean flying;

    private PlayerSnapshot(Location location, ItemStack[] contents, ItemStack[] armor, ItemStack offhand,
                           Collection<PotionEffect> effects, GameMode gameMode, double health, double maxHealth,
                           int foodLevel, float saturation, float exhaustion, int level, float exp,
                           int fireTicks, boolean allowFlight, boolean flying) {
        this.location = location;
        this.contents = contents;
        this.armor = armor;
        this.offhand = offhand;
        this.effects = effects;
        this.gameMode = gameMode;
        this.health = health;
        this.maxHealth = maxHealth;
        this.foodLevel = foodLevel;
        this.saturation = saturation;
        this.exhaustion = exhaustion;
        this.level = level;
        this.exp = exp;
        this.fireTicks = fireTicks;
        this.allowFlight = allowFlight;
        this.flying = flying;
    }

    public static PlayerSnapshot capture(Player player) {
        var attribute = player.getAttribute(Attribute.MAX_HEALTH);
        ItemStack held = player.getInventory().getItemInOffHand();
        return new PlayerSnapshot(
                player.getLocation().clone(),
                cloneAll(player.getInventory().getContents()),
                cloneAll(player.getInventory().getArmorContents()),
                held.getType().isAir() ? null : held.clone(),
                List.copyOf(player.getActivePotionEffects()),
                player.getGameMode(),
                player.getHealth(),
                attribute == null ? 20.0 : attribute.getBaseValue(),
                player.getFoodLevel(),
                player.getSaturation(),
                player.getExhaustion(),
                player.getLevel(),
                player.getExp(),
                player.getFireTicks(),
                player.getAllowFlight(),
                player.isFlying());
    }

    public Location location() {
        return location.clone();
    }

    public void save(ConfigurationSection section) {
        section.set("location", location);
        section.set("size", contents.length);
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null) {
                section.set("contents." + i, contents[i]);
            }
        }
        for (int i = 0; i < armor.length; i++) {
            if (armor[i] != null) {
                section.set("armor." + i, armor[i]);
            }
        }
        section.set("offhand", offhand);
        section.set("effects", new ArrayList<>(effects));
        section.set("gamemode", gameMode.name());
        section.set("health", health);
        section.set("max-health", maxHealth);
        section.set("food", foodLevel);
        section.set("saturation", saturation);
        section.set("exhaustion", exhaustion);
        section.set("level", level);
        section.set("exp", exp);
        section.set("fire-ticks", fireTicks);
        section.set("allow-flight", allowFlight);
        section.set("flying", flying);
    }

    public static PlayerSnapshot load(ConfigurationSection section) {
        int size = section.getInt("size", 41);
        ItemStack[] contents = new ItemStack[size];
        ConfigurationSection stored = section.getConfigurationSection("contents");
        if (stored != null) {
            for (String key : stored.getKeys(false)) {
                int index = Integer.parseInt(key);
                if (index >= 0 && index < size) {
                    contents[index] = stored.getItemStack(key);
                }
            }
        }
        ItemStack[] armor = new ItemStack[4];
        ConfigurationSection storedArmor = section.getConfigurationSection("armor");
        if (storedArmor != null) {
            for (String key : storedArmor.getKeys(false)) {
                int index = Integer.parseInt(key);
                if (index >= 0 && index < 4) {
                    armor[index] = storedArmor.getItemStack(key);
                }
            }
        }

        List<PotionEffect> effects = new ArrayList<>();
        for (Object raw : section.getList("effects", List.of())) {
            if (raw instanceof PotionEffect effect) {
                effects.add(effect);
            }
        }

        GameMode gameMode;
        try {
            gameMode = GameMode.valueOf(section.getString("gamemode", "SURVIVAL"));
        } catch (IllegalArgumentException ex) {
            gameMode = GameMode.SURVIVAL;
        }

        return new PlayerSnapshot(
                section.getLocation("location"),
                contents,
                armor,
                section.getItemStack("offhand"),
                effects,
                gameMode,
                section.getDouble("health", 20.0),
                section.getDouble("max-health", 20.0),
                section.getInt("food", 20),
                (float) section.getDouble("saturation", 5.0),
                (float) section.getDouble("exhaustion", 0.0),
                section.getInt("level", 0),
                (float) section.getDouble("exp", 0.0),
                section.getInt("fire-ticks", 0),
                section.getBoolean("allow-flight", false),
                section.getBoolean("flying", false));
    }

    public void restore(Player player) {
        var attribute = player.getAttribute(Attribute.MAX_HEALTH);
        if (attribute != null) {
            attribute.setBaseValue(maxHealth);
        }

        for (PotionEffect active : List.copyOf(player.getActivePotionEffects())) {
            player.removePotionEffect(active.getType());
        }
        player.getInventory().clear();
        player.getInventory().setContents(contents);
        player.getInventory().setArmorContents(armor);
        player.getInventory().setItemInOffHand(offhand);
        player.addPotionEffects(effects);

        player.setGameMode(gameMode);
        player.setHealth(Math.max(0.5, Math.min(health, maxHealth)));
        player.setFoodLevel(foodLevel);
        player.setSaturation(saturation);
        player.setExhaustion(exhaustion);
        player.setLevel(level);
        player.setExp(exp);
        player.setFireTicks(fireTicks);
        player.setFreezeTicks(0);
        player.setFallDistance(0f);
        player.setVelocity(player.getVelocity().zero());
        player.setAllowFlight(allowFlight);
        player.setFlying(allowFlight && flying);

        if (location != null && location.getWorld() != null) {
            player.teleport(location);
        }
        player.updateInventory();
    }

    private static ItemStack[] cloneAll(ItemStack[] source) {
        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) {
            copy[i] = source[i] == null ? null : source[i].clone();
        }
        return copy;
    }
}
