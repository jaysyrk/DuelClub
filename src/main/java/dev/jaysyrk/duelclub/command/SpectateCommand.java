package dev.jaysyrk.duelclub.command;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import dev.jaysyrk.duelclub.duel.Match;
import dev.jaysyrk.duelclub.util.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class SpectateCommand implements CommandExecutor, TabCompleter {

    private final DuelClubPlugin plugin;

    public SpectateCommand(DuelClubPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Msg.of("<red>Players only.</red>"));
            return true;
        }
        if (!player.hasPermission("duelclub.spectate")) {
            player.sendMessage(Msg.of("<red>You do not have permission to spectate.</red>"));
            return true;
        }

        Match current = plugin.duels().matchOf(player);
        if (args.length == 0 || args[0].equalsIgnoreCase("leave") || args[0].equalsIgnoreCase("stop")) {
            if (current == null || !current.isSpectator(player.getUniqueId())) {
                player.sendMessage(Msg.of("<red>Usage: /spectate <player></red>"));
                return true;
            }
            plugin.duels().removeSpectator(player, current);
            player.sendMessage(Msg.of("<gray>Stopped spectating.</gray>"));
            return true;
        }

        if (current != null && current.isParticipant(player.getUniqueId())) {
            player.sendMessage(Msg.of("<red>You cannot spectate while duelling.</red>"));
            return true;
        }
        if (current != null && current.isSpectator(player.getUniqueId())) {
            plugin.duels().removeSpectator(player, current);
        }

        Player target = plugin.getServer().getPlayerExact(args[0]);
        Match match = target == null ? null : plugin.duels().matchOf(target);
        if (target == null || match == null || !match.isParticipant(target.getUniqueId())) {
            player.sendMessage(Msg.of("<red><name> is not duelling right now.</red>",
                    "name", target == null ? args[0] : target.getName()));
            return true;
        }
        if (plugin.duels().addSpectator(player, match)) {
            player.sendMessage(Msg.of("<gray>Spectating. Use <white>/spectate leave</white> to return.</gray>"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        names.add("leave");
        for (Match match : plugin.duels().matches()) {
            for (UUID uuid : match.participants()) {
                Player player = plugin.getServer().getPlayer(uuid);
                if (player != null) {
                    names.add(player.getName());
                }
            }
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return names.stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
    }
}
