package dev.jaysyrk.duelclub.duel;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import dev.jaysyrk.duelclub.arena.Arena;
import dev.jaysyrk.duelclub.kit.Kit;
import dev.jaysyrk.duelclub.util.Msg;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DuelManager {

    private final DuelClubPlugin plugin;

    private final Map<UUID, Map<UUID, DuelRequest>> requests = new ConcurrentHashMap<>();
    private final List<Match> matches = new ArrayList<>();
    private final Map<UUID, Match> byPlayer = new HashMap<>();

    private BukkitTask task;

    public DuelManager(DuelClubPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Match match : List.copyOf(matches)) {
            match.finish(null, Match.Reason.SHUTDOWN);
            dispose(match);
        }
        requests.clear();
    }

    private void tick() {
        for (Match match : List.copyOf(matches)) {
            try {
                match.tick();
            } catch (RuntimeException ex) {
                plugin.getLogger().severe("Duel tick failed, ending match: " + ex);
                match.finish(null, Match.Reason.SHUTDOWN);
                dispose(match);
            }
        }
        requests.values().forEach(map -> map.values().removeIf(DuelRequest::expired));
        requests.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    public Match matchOf(Player player) {
        return matchOf(player.getUniqueId());
    }

    public Match matchOf(UUID uuid) {
        return byPlayer.get(uuid);
    }

    public boolean inMatch(Player player) {
        return byPlayer.containsKey(player.getUniqueId());
    }

    public List<Match> matches() {
        return List.copyOf(matches);
    }

    public String sendRequest(Player sender, Player target, Kit kit) {
        if (sender.equals(target)) {
            return "You cannot duel yourself.";
        }
        if (inMatch(sender)) {
            return "You are already in a duel.";
        }
        if (inMatch(target)) {
            return target.getName() + " is already in a duel.";
        }

        Map<UUID, DuelRequest> incoming = requests.get(sender.getUniqueId());
        if (incoming != null && incoming.containsKey(target.getUniqueId())) {
            return acceptRequest(sender, target);
        }

        int timeout = Math.max(5, plugin.getConfig().getInt("settings.request-timeout", 60));
        DuelRequest request = new DuelRequest(sender.getUniqueId(), target.getUniqueId(), kit,
                System.currentTimeMillis() + timeout * 1000L);
        requests.computeIfAbsent(target.getUniqueId(), key -> new ConcurrentHashMap<>())
                .put(sender.getUniqueId(), request);

        sender.sendMessage(Msg.of("<gray>Challenge sent to <white><target></white> <dark_gray>(</dark_gray><yellow><kit></yellow><dark_gray>)</dark_gray>, valid for <white><secs>s</white>.</gray>",
                "target", target.getName(), "kit", kit.display(), "secs", timeout));

        target.sendMessage(Msg.of("<white><sender></white> <gray>challenged you to a <yellow><kit></yellow> duel.</gray>",
                "sender", sender.getName(), "kit", kit.display()));
        target.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><green><bold>[ACCEPT]</bold></green>")
                .clickEvent(ClickEvent.runCommand("/duel accept " + sender.getName()))
                .hoverEvent(HoverEvent.showText(Msg.raw("<gray>Click to fight <white><n></white>", "n", sender.getName())))
                .append(Msg.raw("   <red><bold>[DENY]</bold></red>")
                        .clickEvent(ClickEvent.runCommand("/duel deny " + sender.getName()))
                        .hoverEvent(HoverEvent.showText(Msg.raw("<gray>Click to decline")))));
        target.playSound(target, Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.4f);
        return null;
    }

    public String acceptRequest(Player target, Player sender) {
        Map<UUID, DuelRequest> incoming = requests.get(target.getUniqueId());
        DuelRequest request = incoming == null ? null : incoming.get(sender.getUniqueId());
        if (request == null || request.expired()) {
            if (incoming != null) {
                incoming.remove(sender.getUniqueId());
            }
            return "No pending challenge from " + sender.getName() + ".";
        }
        if (inMatch(target)) {
            return "You are already in a duel.";
        }
        if (inMatch(sender)) {
            return sender.getName() + " is already in a duel.";
        }

        incoming.remove(sender.getUniqueId());
        clearRequestsInvolving(target.getUniqueId());
        clearRequestsInvolving(sender.getUniqueId());
        return startMatch(sender, target, request.kit());
    }

    public boolean denyRequest(Player target, Player sender) {
        Map<UUID, DuelRequest> incoming = requests.get(target.getUniqueId());
        return incoming != null && incoming.remove(sender.getUniqueId()) != null;
    }

    public void clearRequestsInvolving(UUID uuid) {
        requests.remove(uuid);
        requests.values().forEach(map -> map.remove(uuid));
        requests.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    public List<DuelRequest> incoming(Player player) {
        Map<UUID, DuelRequest> map = requests.get(player.getUniqueId());
        if (map == null) {
            return List.of();
        }
        return map.values().stream().filter(request -> !request.expired()).toList();
    }

    public String startMatch(Player a, Player b, Kit kit) {
        Arena arena = plugin.arenas().acquire();
        if (arena == null) {
            return "All duel arenas are busy right now, try again in a moment.";
        }
        Match match = new Match(plugin, arena, kit, a, b);
        try {
            match.begin();
        } catch (RuntimeException ex) {
            plugin.arenas().release(arena);
            return "Could not start the duel: " + ex.getMessage();
        }
        matches.add(match);
        byPlayer.put(a.getUniqueId(), match);
        byPlayer.put(b.getUniqueId(), match);
        return null;
    }

    public boolean addSpectator(Player spectator, Match match) {
        if (!match.addSpectator(spectator)) {
            return false;
        }
        byPlayer.put(spectator.getUniqueId(), match);
        return true;
    }

    public void removeSpectator(Player spectator, Match match) {
        match.removeSpectator(spectator, true);
        byPlayer.remove(spectator.getUniqueId());
    }

    public void dispose(Match match) {
        if (!matches.remove(match)) {
            return;
        }
        match.participants().forEach(byPlayer::remove);
        match.spectators().forEach(byPlayer::remove);
        match.cleanup();
    }

    public void handleQuit(Player player) {
        clearRequestsInvolving(player.getUniqueId());
        Match match = byPlayer.remove(player.getUniqueId());
        if (match == null) {
            return;
        }
        if (match.isParticipant(player.getUniqueId())) {
            match.restoreNow(player);
            match.finish(match.opponentOf(player.getUniqueId()), Match.Reason.QUIT);
        } else {
            match.removeSpectator(player, true);
        }
    }
}
