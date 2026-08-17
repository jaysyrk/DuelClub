package dev.jaysyrk.duelclub.kit;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;

import java.util.List;

public record Kit(String id,
                  String display,
                  ItemStack[] contents,
                  ItemStack[] armor,
                  ItemStack offhand,
                  List<PotionEffect> effects,
                  boolean build,
                  boolean naturalRegen,
                  boolean hunger,
                  int boxingHits,
                  double maxHealth) {

    public boolean isBoxing() {
        return boxingHits > 0;
    }

    public void apply(Player player) {
        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        inventory.setArmorContents(null);

        for (PotionEffect active : List.copyOf(player.getActivePotionEffects())) {
            player.removePotionEffect(active.getType());
        }

        double max = maxHealth;
        var attribute = player.getAttribute(Attribute.MAX_HEALTH);
        if (attribute != null) {
            attribute.setBaseValue(maxHealth);
            max = attribute.getValue();
        }
        player.setHealth(max);
        player.setFoodLevel(20);
        player.setSaturation(20f);
        player.setExhaustion(0f);
        player.setFireTicks(0);
        player.setFreezeTicks(0);
        player.setFallDistance(0f);
        player.setLevel(0);
        player.setExp(0f);
        player.setVelocity(player.getVelocity().zero());

        for (int slot = 0; slot < contents.length && slot < 36; slot++) {
            if (contents[slot] != null) {
                inventory.setItem(slot, contents[slot].clone());
            }
        }
        ItemStack[] armorCopy = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            armorCopy[i] = armor[i] == null ? null : armor[i].clone();
        }
        inventory.setArmorContents(armorCopy);
        inventory.setItemInOffHand(offhand == null ? null : offhand.clone());
        inventory.setHeldItemSlot(0);

        for (PotionEffect effect : effects) {
            player.addPotionEffect(effect);
        }
        player.updateInventory();
    }
}
