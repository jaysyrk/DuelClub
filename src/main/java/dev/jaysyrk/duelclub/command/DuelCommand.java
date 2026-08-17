package dev.jaysyrk.duelclub.command;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import dev.jaysyrk.duelclub.arena.Arena;
import dev.jaysyrk.duelclub.duel.DuelRequest;
import dev.jaysyrk.duelclub.duel.Match;
import dev.jaysyrk.duelclub.kit.Kit;
import dev.jaysyrk.duelclub.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class DuelCommand implements CommandExecutor, TabCompleter {

    private static final Set<String> SUBCOMMANDS =
            Set.of("accept", "deny", "cancel", "kits", "stats", "forfeit", "admin", "help");

    private final DuelClubPlugin plugin;

    public DuelCommand(DuelClubPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("admin")) {
            return admin(sender, args);
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Msg.of("<red>Only players can duel. Try /duel admin.</red>"));
            return true;
        }
        if (!player.hasPermission("duelclub.duel")) {
            player.sendMessage(Msg.of("<red>You do not have permission to duel.</red>"));
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            help(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "kits" -> {
                showKits(player, null);
                return true;
            }
            case "cancel" -> {
                plugin.duels().clearRequestsInvolving(player.getUniqueId());
                player.sendMessage(Msg.of("<gray>Your outstanding challenges were withdrawn.</gray>"));
                return true;
            }
            case "forfeit" -> {
                forfeit(player);
                return true;
            }
            case "stats" -> {
                stats(player, args.length > 1 ? args[1] : player.getName());
                return true;
            }
            case "accept" -> {
                accept(player, args.length > 1 ? args[1] : null);
                return true;
            }
            case "deny" -> {
                deny(player, args.length > 1 ? args[1] : null);
                return true;
            }
            default -> {
            }
        }

        Player target = plugin.getServer().getPlayerExact(args[0]);
        if (target == null || !player.canSee(target)) {
            player.sendMessage(Msg.of("<red>No player named <white><name></white> is online.</red>", "name", args[0]));
            return true;
        }
        if (args.length < 2) {
            showKits(player, target);
            return true;
        }
        Kit kit = plugin.kits().get(args[1]);
        if (kit == null) {
            player.sendMessage(Msg.of("<red>Unknown kit <white><kit></white>.</red>", "kit", args[1]));
            showKits(player, target);
            return true;
        }
        String error = plugin.duels().sendRequest(player, target, kit);
        if (error != null) {
            player.sendMessage(Msg.of("<red><error></red>", "error", error));
        }
        return true;
    }

    private void help(Player player) {
        player.sendMessage(Msg.of("<gray>Duels</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/duel <player> <kit></yellow> <dark_gray>-</dark_gray> <gray>challenge someone</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/duel accept <player></yellow> <dark_gray>-</dark_gray> <gray>fight them</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/duel deny <player></yellow> <dark_gray>-</dark_gray> <gray>decline</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/duel cancel</yellow> <dark_gray>-</dark_gray> <gray>withdraw your challenges</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/duel forfeit</yellow> <dark_gray>-</dark_gray> <gray>give up the current duel</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/duel kits</yellow> <dark_gray>-</dark_gray> <gray>list the game modes</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/duel stats [player]</yellow> <dark_gray>-</dark_gray> <gray>win/loss record</gray>"));
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><yellow>/spectate <player></yellow> <dark_gray>-</dark_gray> <gray>watch a duel</gray>"));
    }

    private void showKits(Player player, Player target) {
        List<Kit> kits = plugin.kits().all();
        if (kits.isEmpty()) {
            player.sendMessage(Msg.of("<red>No kits are configured.</red>"));
            return;
        }
        player.sendMessage(target == null
                ? Msg.of("<gray>Game modes</gray>")
                : Msg.of("<gray>Pick a game mode for <white><name></white></gray>", "name", target.getName()));

        Component line = Component.empty();
        for (int i = 0; i < kits.size(); i++) {
            Kit kit = kits.get(i);
            Component entry = Msg.raw("<yellow>[<display>]</yellow>", "display", kit.display());
            if (target != null) {
                entry = entry
                        .clickEvent(ClickEvent.runCommand("/duel " + target.getName() + " " + kit.id()))
                        .hoverEvent(HoverEvent.showText(Msg.raw(
                                "<gray>Challenge <white><name></white> to <yellow><kit></yellow>",
                                "name", target.getName(), "kit", kit.display())));
            } else {
                entry = entry.hoverEvent(HoverEvent.showText(
                        Msg.raw("<gray>/duel <player> <id>", "id", kit.id())));
            }
            line = line.append(entry);
            if (i < kits.size() - 1) {
                line = line.append(Msg.raw("<dark_gray> · </dark_gray>"));
            }
        }
        player.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray>").append(line));
    }

    private void accept(Player player, String name) {
        List<DuelRequest> incoming = plugin.duels().incoming(player);
        if (incoming.isEmpty()) {
            player.sendMessage(Msg.of("<red>You have no pending challenges.</red>"));
            return;
        }
        Player challenger;
        if (name != null) {
            challenger = plugin.getServer().getPlayerExact(name);
        } else if (incoming.size() == 1) {
            challenger = plugin.getServer().getPlayer(incoming.get(0).sender());
        } else {
            player.sendMessage(Msg.of("<red>You have several challenges - use /duel accept <player>.</red>"));
            return;
        }
        if (challenger == null) {
            player.sendMessage(Msg.of("<red>That player is no longer online.</red>"));
            return;
        }
        String error = plugin.duels().acceptRequest(player, challenger);
        if (error != null) {
            player.sendMessage(Msg.of("<red><error></red>", "error", error));
        }
    }

    private void deny(Player player, String name) {
        List<DuelRequest> incoming = plugin.duels().incoming(player);
        if (incoming.isEmpty()) {
            player.sendMessage(Msg.of("<red>You have no pending challenges.</red>"));
            return;
        }
        if (name == null) {
            for (DuelRequest request : incoming) {
                Player challenger = plugin.getServer().getPlayer(request.sender());
                if (challenger != null) {
                    plugin.duels().denyRequest(player, challenger);
                    challenger.sendMessage(Msg.of("<gray><name> declined your challenge.</gray>", "name", player.getName()));
                }
            }
            player.sendMessage(Msg.of("<gray>Declined all challenges.</gray>"));
            return;
        }
        Player challenger = plugin.getServer().getPlayerExact(name);
        if (challenger == null || !plugin.duels().denyRequest(player, challenger)) {
            player.sendMessage(Msg.of("<red>No pending challenge from <white><name></white>.</red>", "name", name));
            return;
        }
        challenger.sendMessage(Msg.of("<gray><name> declined your challenge.</gray>", "name", player.getName()));
        player.sendMessage(Msg.of("<gray>Challenge declined.</gray>"));
    }

    private void forfeit(Player player) {
        Match match = plugin.duels().matchOf(player);
        if (match == null || !match.isParticipant(player.getUniqueId())) {
            player.sendMessage(Msg.of("<red>You are not in a duel.</red>"));
            return;
        }
        match.finish(match.opponentOf(player.getUniqueId()), Match.Reason.QUIT);
    }

    private void stats(Player player, String name) {
        OfflinePlayer target = plugin.getServer().getOfflinePlayer(name);
        int wins = plugin.stats().wins(target.getUniqueId());
        int losses = plugin.stats().losses(target.getUniqueId());
        int draws = plugin.stats().draws(target.getUniqueId());
        String ratio = losses == 0 ? String.valueOf(wins) : String.format("%.2f", (double) wins / losses);
        player.sendMessage(Msg.of("<white><name></white> <dark_gray>|</dark_gray> <green><w>W</green> <red><l>L</red> <yellow><d>D</yellow> <dark_gray>|</dark_gray> <gray>W/L <white><r></white></gray>",
                "name", target.getName() == null ? name : target.getName(),
                "w", wins, "l", losses, "d", draws, "r", ratio));
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duelclub.admin")) {
            sender.sendMessage(Msg.of("<red>You do not have permission.</red>"));
            return true;
        }
        String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "help";
        switch (action) {
            case "reload" -> {
                plugin.reloadAll();
                sender.sendMessage(Msg.of("<green>Config and kits reloaded.</green>"));
            }
            case "arenas" -> {
                sender.sendMessage(Msg.of("<gray>Arenas in <white><world></white>:</gray>",
                        "world", plugin.arenas().world().getName()));
                for (Arena arena : plugin.arenas().arenas()) {
                    sender.sendMessage(Msg.raw("<dark_gray>  ┃ </dark_gray><white>#<id></white> ", "id", arena.id())
                            .append(Msg.raw(arena.inUse() ? "<red>in use</red>" : "<green>free</green>")));
                }
            }
            case "stop" -> {
                if (args.length < 3) {
                    sender.sendMessage(Msg.of("<red>Usage: /duel admin stop <player></red>"));
                    return true;
                }
                Player target = plugin.getServer().getPlayerExact(args[2]);
                Match match = target == null ? null : plugin.duels().matchOf(target);
                if (match == null) {
                    sender.sendMessage(Msg.of("<red>That player is not in a duel.</red>"));
                    return true;
                }
                match.finish(null, Match.Reason.SHUTDOWN);
                sender.sendMessage(Msg.of("<green>Duel stopped.</green>"));
            }
            default -> sender.sendMessage(Msg.of("<gray>/duel admin <reload|arenas|stop ></gray>"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(SUBCOMMANDS);
            if (sender instanceof Player player) {
                plugin.getServer().getOnlinePlayers().stream()
                        .filter(other -> !other.equals(player) && player.canSee(other))
                        .map(Player::getName)
                        .forEach(out::add);
            }
        } else if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "accept", "deny", "stats" -> plugin.getServer().getOnlinePlayers()
                        .forEach(other -> out.add(other.getName()));
                case "admin" -> out.addAll(List.of("reload", "arenas", "stop"));
                case "kits", "cancel", "forfeit", "help" -> {
                }
                default -> out.addAll(plugin.kits().ids());
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("stop")) {
            plugin.getServer().getOnlinePlayers().forEach(other -> out.add(other.getName()));
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return out.stream().filter(entry -> entry.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
    }
}
