package dev.jaysyrk.duelclub.kit;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class KitManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final DuelClubPlugin plugin;
    private final Map<String, Kit> kits = new LinkedHashMap<>();

    public KitManager(DuelClubPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        kits.clear();
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("kits");
        if (root == null) {
            plugin.getLogger().warning("No 'kits' section in config.yml - /duel has nothing to offer.");
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) {
                continue;
            }
            try {
                Kit kit = parseKit(id.toLowerCase(Locale.ROOT), section);
                kits.put(kit.id(), kit);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Skipping kit '" + id + "': " + ex.getMessage());
            }
        }
        plugin.getLogger().info("Loaded " + kits.size() + " kits: " + String.join(", ", kits.keySet()));
    }

    public Kit get(String id) {
        return id == null ? null : kits.get(id.toLowerCase(Locale.ROOT));
    }

    public List<String> ids() {
        return List.copyOf(kits.keySet());
    }

    public List<Kit> all() {
        return List.copyOf(kits.values());
    }

    private Kit parseKit(String id, ConfigurationSection section) {
        ItemStack[] contents = new ItemStack[36];
        ItemStack[] armor = new ItemStack[4];

        List<?> rawItems = section.getList("items", List.of());
        int cursor = 0;
        for (Object raw : rawItems) {
            Map<?, ?> map = asMap(raw);
            if (map == null) {
                continue;
            }
            ItemStack item = parseItem(map);
            int slot = map.get("slot") instanceof Number number ? number.intValue() : -1;
            if (slot < 0 || slot > 35) {
                while (cursor < 36 && contents[cursor] != null) {
                    cursor++;
                }
                if (cursor >= 36) {
                    break;
                }
                slot = cursor;
            }
            contents[slot] = item;
        }

        Map<?, ?> fill = asMap(section.get("fill"));
        if (fill != null) {
            ItemStack template = parseItem(fill);
            for (int slot = 0; slot < 36; slot++) {
                if (contents[slot] == null) {
                    contents[slot] = template.clone();
                }
            }
        }

        ConfigurationSection armorSection = section.getConfigurationSection("armor");
        if (armorSection != null) {
            armor[0] = parseOptionalItem(armorSection.get("boots"));
            armor[1] = parseOptionalItem(armorSection.get("leggings"));
            armor[2] = parseOptionalItem(armorSection.get("chestplate"));
            armor[3] = parseOptionalItem(armorSection.get("helmet"));
        }

        ItemStack offhand = parseOptionalItem(section.get("offhand"));

        List<PotionEffect> effects = new ArrayList<>();
        for (Object raw : section.getList("effects", List.of())) {
            Map<?, ?> map = asMap(raw);
            if (map == null) {
                continue;
            }
            PotionEffectType type = effectType(String.valueOf(map.get("type")));
            if (type == null) {
                plugin.getLogger().warning("Kit '" + id + "' has unknown effect '" + map.get("type") + "'");
                continue;
            }
            int amplifier = map.get("amplifier") instanceof Number number ? number.intValue() : 0;
            int duration = map.get("duration") instanceof Number number
                    ? number.intValue() * 20
                    : PotionEffect.INFINITE_DURATION;
            effects.add(new PotionEffect(type, duration, amplifier, false, false, false));
        }

        return new Kit(
                id,
                section.getString("display", id),
                contents,
                armor,
                offhand,
                effects,
                section.getBoolean("build", false),
                section.getBoolean("natural-regen", true),
                section.getBoolean("hunger", true),
                section.getInt("boxing-hits", 0),
                section.getDouble("max-health", 20.0));
    }

    private ItemStack parseOptionalItem(Object raw) {
        Map<?, ?> map = asMap(raw);
        return map == null ? null : parseItem(map);
    }

    private ItemStack parseItem(Map<?, ?> map) {
        String materialName = String.valueOf(map.get("material")).toUpperCase(Locale.ROOT);
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            throw new IllegalArgumentException("unknown material '" + materialName + "'");
        }

        boolean splash = Boolean.TRUE.equals(map.get("splash"));
        if (splash && material == Material.POTION) {
            material = Material.SPLASH_POTION;
        }

        int amount = map.get("amount") instanceof Number number ? number.intValue() : 1;
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        if (map.get("name") instanceof String name) {
            meta.displayName(MM.deserialize(name).decoration(TextDecoration.ITALIC, false));
        }
        if (map.get("lore") instanceof List<?> lore) {
            List<Component> lines = new ArrayList<>();
            for (Object line : lore) {
                lines.add(MM.deserialize(String.valueOf(line)).decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(lines);
        }
        if (Boolean.TRUE.equals(map.get("unbreakable"))) {
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        }

        Map<?, ?> enchants = asMap(map.get("enchants"));
        if (enchants != null) {
            for (Map.Entry<?, ?> entry : enchants.entrySet()) {
                Enchantment enchantment = enchantment(String.valueOf(entry.getKey()));
                if (enchantment == null) {
                    plugin.getLogger().warning("Unknown enchantment '" + entry.getKey() + "'");
                    continue;
                }
                int level = entry.getValue() instanceof Number number ? number.intValue() : 1;
                meta.addEnchant(enchantment, level, true);
            }
        }

        if (map.get("potion") instanceof String potionName && meta instanceof PotionMeta potionMeta) {
            PotionType potionType = potionType(potionName);
            if (potionType == null) {
                throw new IllegalArgumentException("unknown potion type '" + potionName + "'");
            }
            potionMeta.setBasePotionType(potionType);
        }

        if (map.get("flags") instanceof List<?> flags) {
            for (Object flag : flags) {
                try {
                    meta.addItemFlags(ItemFlag.valueOf(String.valueOf(flag).toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                    plugin.getLogger().warning("Unknown item flag '" + flag + "'");
                }
            }
        }

        item.setItemMeta(meta);
        return item;
    }

    private static Map<?, ?> asMap(Object raw) {
        if (raw instanceof Map<?, ?> map) {
            return map;
        }
        if (raw instanceof ConfigurationSection section) {
            return section.getValues(false);
        }
        return null;
    }

    private static NamespacedKey key(String name) {
        String cleaned = name.toLowerCase(Locale.ROOT).trim();
        NamespacedKey parsed = NamespacedKey.fromString(cleaned);
        return parsed == null ? NamespacedKey.minecraft(cleaned) : parsed;
    }

    private static Enchantment enchantment(String name) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key(name));
    }

    private static PotionEffectType effectType(String name) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).get(key(name));
    }

    private static PotionType potionType(String name) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.POTION).get(key(name));
    }
}
