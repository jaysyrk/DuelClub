package dev.jaysyrk.duelclub.listener;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import dev.jaysyrk.duelclub.arena.Arena;
import dev.jaysyrk.duelclub.duel.Match;
import dev.jaysyrk.duelclub.util.Msg;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Locale;
import java.util.UUID;

public class MatchListener implements Listener {

    private final DuelClubPlugin plugin;

    public MatchListener(DuelClubPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean inArenaWorld(Location location) {
        return location.getWorld() != null && location.getWorld().equals(plugin.arenas().world());
    }

    private Match fightOf(Player player) {
        Match match = plugin.duels().matchOf(player);
        return match != null && match.isParticipant(player.getUniqueId()) ? match : null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            if (inArenaWorld(event.getEntity().getLocation())) {
                event.setCancelled(true);
            }
            return;
        }

        Match match = fightOf(victim);
        if (match == null) {
            if (inArenaWorld(victim.getLocation())) {
                event.setCancelled(true);
            }
            return;
        }

        if (match.state() != Match.State.FIGHTING) {
            event.setCancelled(true);
            return;
        }

        Player attacker = attackerOf(event);
        if (attacker != null) {
            if (!match.isParticipant(attacker.getUniqueId()) || attacker.equals(victim)) {
                event.setCancelled(true);
                return;
            }
            match.recordHit(attacker.getUniqueId());
        }

        if (match.kit().isBoxing()) {
            event.setDamage(0.0);
            return;
        }

        if (event.getFinalDamage() >= victim.getHealth() + victim.getAbsorptionAmount()) {
            event.setCancelled(true);
            UUID killer = attacker != null ? attacker.getUniqueId() : match.opponentOf(victim.getUniqueId());
            match.finish(killer, Match.Reason.DEFEAT);
        }
    }

    private Player attackerOf(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
            return null;
        }
        Entity damager = byEntity.getDamager();
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Match match = fightOf(player);
        if (match == null || match.kit().naturalRegen()) {
            return;
        }
        if (event.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED
                || event.getRegainReason() == EntityRegainHealthEvent.RegainReason.REGEN) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Match match = fightOf(player);
        if (match != null && !match.kit().hunger() && event.getFoodLevel() < player.getFoodLevel()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Match match = fightOf(player);
        if (match == null) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.deathMessage(null);
        match.finish(match.opponentOf(player.getUniqueId()), Match.Reason.DEFEAT);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (!inArenaWorld(event.getRespawnLocation())) {
            return;
        }
        Match match = plugin.duels().matchOf(event.getPlayer());
        event.setRespawnLocation(match != null ? match.arena().center() : plugin.mainSpawn());
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Match match = fightOf(event.getPlayer());
        if (match == null || match.state() == Match.State.FIGHTING) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() != to.getX() || from.getZ() != to.getZ() || to.getY() > from.getY()) {
            Location held = from.clone();
            held.setYaw(to.getYaw());
            held.setPitch(to.getPitch());
            event.setTo(held);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Match match = fightOf(event.getPlayer());
        if (match == null) {
            return;
        }
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN
                || event.getCause() == PlayerTeleportEvent.TeleportCause.UNKNOWN) {
            return;
        }
        if (!match.arena().contains(event.getTo())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Msg.of("<red>You cannot leave the arena mid-duel.</red>"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Match match = fightOf(player);
        if (match == null) {
            if (inArenaWorld(event.getBlock().getLocation()) && !player.hasPermission("duelclub.admin")) {
                event.setCancelled(true);
            }
            return;
        }
        Arena arena = match.arena();
        if (!match.kit().build() || match.state() != Match.State.FIGHTING
                || !arena.contains(event.getBlock().getLocation())) {
            event.setCancelled(true);
            return;
        }
        arena.markPlaced(event.getBlock(), event.getBlockReplacedState().getBlockData());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Match match = fightOf(player);
        if (match == null) {
            if (inArenaWorld(event.getBlock().getLocation()) && !player.hasPermission("duelclub.admin")) {
                event.setCancelled(true);
            }
            return;
        }
        Block block = event.getBlock();
        if (!match.kit().build() || match.state() != Match.State.FIGHTING || !match.arena().isPlaced(block)) {
            event.setCancelled(true);
            return;
        }
        event.setDropItems(false);
        event.setExpToDrop(0);
        match.arena().unmarkPlaced(block);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Match match = fightOf(event.getPlayer());
        if (match == null) {
            if (inArenaWorld(event.getBlock().getLocation()) && !event.getPlayer().hasPermission("duelclub.admin")) {
                event.setCancelled(true);
            }
            return;
        }
        if (!match.kit().build() || !match.arena().contains(event.getBlock().getLocation())) {
            event.setCancelled(true);
            return;
        }
        match.arena().markPlaced(event.getBlock(), event.getBlock().getBlockData());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        Match match = fightOf(event.getPlayer());
        if (match != null) {
            match.arena().markDirty(event.getBlock());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (inArenaWorld(event.getLocation())) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (inArenaWorld(event.getBlock().getLocation())) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Match match = fightOf(event.getPlayer());
        if (match != null && match.state() != Match.State.FIGHTING) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        Match match = fightOf(event.getPlayer());
        if (match != null) {
            match.recordSwing(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (fightOf(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (plugin.duels().matchOf(player) == null || player.hasPermission("duelclub.admin")) {
            return;
        }
        String typed = event.getMessage().split(" ")[0].toLowerCase(Locale.ROOT);
        for (String allowed : plugin.getConfig().getStringList("settings.allowed-commands")) {
            if (typed.equals(allowed.toLowerCase(Locale.ROOT))) {
                return;
            }
        }
        event.setCancelled(true);
        player.sendMessage(Msg.of("<red>You cannot use <white><cmd></white> during a duel.</red>", "cmd", typed));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.duels().handleQuit(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (plugin.recoverIfPending(player)) {
            return;
        }
        if (!inArenaWorld(player.getLocation()) || player.hasPermission("duelclub.admin")) {
            return;
        }
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(plugin.mainSpawn());
        player.sendMessage(Msg.of("<gray>Your duel ended while you were offline.</gray>"));
    }
}
