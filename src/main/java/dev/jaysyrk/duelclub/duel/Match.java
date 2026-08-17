package dev.jaysyrk.duelclub.duel;

import dev.jaysyrk.duelclub.DuelClubPlugin;
import dev.jaysyrk.duelclub.arena.Arena;
import dev.jaysyrk.duelclub.kit.Kit;
import dev.jaysyrk.duelclub.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Match {

    public enum State {
        COUNTDOWN,
        FIGHTING,
        ENDED
    }

    public enum Reason {
        DEFEAT,
        VOID,
        QUIT,
        TIMEOUT,
        DRAW,
        SHUTDOWN
    }

    private static final Title.Times QUICK =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(600), Duration.ofMillis(200));
    private static final Title.Times RESULT =
            Title.Times.times(Duration.ZERO, Duration.ofSeconds(2), Duration.ofMillis(500));

    private final DuelClubPlugin plugin;
    private final Arena arena;
    private final Kit kit;
    private final UUID playerA;
    private final UUID playerB;

    private final Map<UUID, PlayerSnapshot> snapshots = new HashMap<>();
    private final Map<UUID, PlayerSnapshot> spectatorSnapshots = new HashMap<>();
    private final Set<UUID> spectators = new LinkedHashSet<>();
    private final Map<UUID, Integer> hits = new HashMap<>();
    private final Map<UUID, Integer> combo = new HashMap<>();
    private final Map<UUID, Integer> bestCombo = new HashMap<>();
    private final Map<UUID, Integer> swingTick = new HashMap<>();
    private final Map<UUID, Integer> lastHitTick = new HashMap<>();

    private State state = State.COUNTDOWN;
    private int ticks;
    private int countdownRemaining;
    private int fightTicks;
    private int endTicks;
    private UUID winner;
    private Reason reason = Reason.DRAW;

    public Match(DuelClubPlugin plugin, Arena arena, Kit kit, Player a, Player b) {
        this.plugin = plugin;
        this.arena = arena;
        this.kit = kit;
        this.playerA = a.getUniqueId();
        this.playerB = b.getUniqueId();
        this.countdownRemaining = Math.max(1, plugin.getConfig().getInt("settings.countdown", 5));
    }

    public Arena arena() {
        return arena;
    }

    public Kit kit() {
        return kit;
    }

    public State state() {
        return state;
    }

    public boolean isParticipant(UUID uuid) {
        return playerA.equals(uuid) || playerB.equals(uuid);
    }

    public boolean isSpectator(UUID uuid) {
        return spectators.contains(uuid);
    }

    public UUID opponentOf(UUID uuid) {
        if (playerA.equals(uuid)) {
            return playerB;
        }
        if (playerB.equals(uuid)) {
            return playerA;
        }
        return null;
    }

    public List<UUID> participants() {
        return List.of(playerA, playerB);
    }

    public Set<UUID> spectators() {
        return Set.copyOf(spectators);
    }

    public int hitsOf(UUID uuid) {
        return hits.getOrDefault(uuid, 0);
    }

    private Player online(UUID uuid) {
        return uuid == null ? null : plugin.getServer().getPlayer(uuid);
    }

    public void begin() {
        Player a = online(playerA);
        Player b = online(playerB);
        if (a == null || b == null) {
            throw new IllegalStateException("both duellists must be online");
        }
        prepare(a, arena.spawnA());
        prepare(b, arena.spawnB());

        broadcast(Msg.of("<gray>Duel starting: <yellow><kit></yellow> <dark_gray>|</dark_gray> <white><a></white> <gray>vs</gray> <white><b></white>",
                "kit", kit.display(), "a", a.getName(), "b", b.getName()));
    }

    private void prepare(Player player, Location spawn) {
        PlayerSnapshot snapshot = PlayerSnapshot.capture(player);
        snapshots.put(player.getUniqueId(), snapshot);
        plugin.snapshots().put(player.getUniqueId(), snapshot);
        player.closeInventory();
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(spawn);
        kit.apply(player);
        player.setNoDamageTicks(0);
        hits.put(player.getUniqueId(), 0);
        combo.put(player.getUniqueId(), 0);
        bestCombo.put(player.getUniqueId(), 0);
    }

    public void tick() {
        ticks++;
        switch (state) {
            case COUNTDOWN -> tickCountdown();
            case FIGHTING -> tickFighting();
            case ENDED -> tickEnded();
        }
    }

    private void tickCountdown() {
        if (ticks % 20 != 0) {
            return;
        }
        if (countdownRemaining > 0) {
            Component number = Msg.raw("<gradient:#ff5f6d:#ffc371><bold><n></bold></gradient>", "n", countdownRemaining);
            for (Player player : onlineViewers()) {
                player.showTitle(Title.title(number, Component.empty(), QUICK));
                player.playSound(player, Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
            }
            countdownRemaining--;
            return;
        }
        state = State.FIGHTING;
        for (Player player : onlineViewers()) {
            player.showTitle(Title.title(Msg.raw("<green><bold>FIGHT!</bold></green>"), Component.empty(), QUICK));
            player.playSound(player, Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.6f);
        }
    }

    private void tickFighting() {
        fightTicks++;
        expireMissedSwings();

        for (UUID uuid : participants()) {
            Player player = online(uuid);
            if (player == null) {
                finish(opponentOf(uuid), Reason.QUIT);
                return;
            }
            if (player.getLocation().getY() < Arena.FLOOR_Y - 3) {
                finish(opponentOf(uuid), Reason.VOID);
                return;
            }
            if (!arena.contains(player.getLocation())) {
                player.teleport(playerA.equals(uuid) ? arena.spawnA() : arena.spawnB());
            }
        }

        if (ticks % 10 == 0) {
            updateActionBars();
        }

        int limit = plugin.getConfig().getInt("settings.time-limit", 300);
        if (limit > 0 && fightTicks >= limit * 20) {
            int hitsA = hitsOf(playerA);
            int hitsB = hitsOf(playerB);
            if (hitsA == hitsB) {
                finish(null, Reason.TIMEOUT);
            } else {
                finish(hitsA > hitsB ? playerA : playerB, Reason.TIMEOUT);
            }
        }
    }

    private void tickEnded() {
        endTicks++;
        int delay = Math.max(1, plugin.getConfig().getInt("settings.end-delay", 4));
        if (endTicks >= delay * 20) {
            plugin.duels().dispose(this);
        }
    }

    private void updateActionBars() {
        for (UUID uuid : participants()) {
            Player player = online(uuid);
            Player opponent = online(opponentOf(uuid));
            if (player == null || opponent == null) {
                continue;
            }
            if (kit.isBoxing()) {
                player.sendActionBar(Msg.raw("<gray>Hits <white><you></white> <dark_gray>|</dark_gray> <white><them></white> <gray>to <yellow><goal></yellow>",
                        "you", hitsOf(uuid), "them", hitsOf(opponent.getUniqueId()), "goal", kit.boxingHits()));
            } else {
                player.sendActionBar(Msg.raw("<gray><name> <dark_gray>|</dark_gray> <red><hearts> <dark_red>❤</dark_red></red> <dark_gray>|</dark_gray> <gray>combo <white><combo></white>",
                        "name", opponent.getName(),
                        "hearts", String.format("%.1f", opponent.getHealth() / 2.0),
                        "combo", combo.getOrDefault(uuid, 0)));
            }
        }
    }

    public void recordSwing(UUID attacker) {
        if (state == State.FIGHTING) {
            swingTick.putIfAbsent(attacker, ticks);
        }
    }

    private void expireMissedSwings() {
        for (UUID uuid : participants()) {
            Integer swung = swingTick.get(uuid);
            if (swung == null || ticks - swung < 2) {
                continue;
            }
            swingTick.remove(uuid);
            if (Math.abs(lastHitTick.getOrDefault(uuid, Integer.MIN_VALUE) - swung) > 1) {
                combo.put(uuid, 0);
            }
        }
    }

    public void recordHit(UUID attacker) {
        hits.merge(attacker, 1, Integer::sum);
        lastHitTick.put(attacker, ticks);
        swingTick.remove(attacker);
        int current = combo.merge(attacker, 1, Integer::sum);
        bestCombo.merge(attacker, current, Math::max);
        UUID victim = opponentOf(attacker);
        if (victim != null) {
            combo.put(victim, 0);
            swingTick.remove(victim);
        }
        if (kit.isBoxing() && hits.get(attacker) >= kit.boxingHits()) {
            finish(attacker, Reason.DEFEAT);
        }
    }

    public void finish(UUID winnerUuid, Reason why) {
        if (state == State.ENDED) {
            return;
        }
        state = State.ENDED;
        this.winner = winnerUuid;
        this.reason = why;

        for (UUID uuid : participants()) {
            Player player = online(uuid);
            if (player == null) {
                continue;
            }
            player.setFireTicks(0);
            player.setVelocity(player.getVelocity().zero());
            for (var effect : List.copyOf(player.getActivePotionEffects())) {
                player.removePotionEffect(effect.getType());
            }
        }

        broadcast(buildSummary());

        if (winnerUuid != null) {
            Player win = online(winnerUuid);
            Player lose = online(opponentOf(winnerUuid));
            if (win != null) {
                win.showTitle(Title.title(Msg.raw("<green><bold>VICTORY</bold></green>"),
                        Msg.raw("<gray><kit></gray>", "kit", kit.display()), RESULT));
                win.playSound(win, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            }
            if (lose != null) {
                lose.showTitle(Title.title(Msg.raw("<red><bold>DEFEAT</bold></red>"),
                        Msg.raw("<gray><kit></gray>", "kit", kit.display()), RESULT));
                lose.playSound(lose, Sound.ENTITY_VILLAGER_NO, 1f, 0.8f);
            }
            plugin.stats().recordResult(winnerUuid, opponentOf(winnerUuid), kit.id());
        } else {
            for (Player player : onlineViewers()) {
                player.showTitle(Title.title(Msg.raw("<yellow><bold>DRAW</bold></yellow>"), Component.empty(), RESULT));
            }
            plugin.stats().recordDraw(playerA, playerB, kit.id());
        }
    }

    private Component buildSummary() {
        Player a = online(playerA);
        Player b = online(playerB);

        Component result;
        if (winner == null) {
            result = Msg.of("<yellow>Draw</yellow> <dark_gray>|</dark_gray> <white><a></white> <gray>vs</gray> <white><b></white>",
                    "a", a == null ? "?" : a.getName(),
                    "b", b == null ? "?" : b.getName());
        } else {
            Player win = online(winner);
            Player lose = online(opponentOf(winner));
            result = Msg.of("<green><winner></green> <gray>beat</gray> <red><loser></red> <dark_gray>|</dark_gray> <red><hp>❤</red> <gray>left</gray>",
                    "winner", win == null ? "?" : win.getName(),
                    "loser", lose == null ? "?" : lose.getName(),
                    "hp", win == null ? "?" : String.format("%.1f", win.getHealth() / 2.0));
        }

        result = result.append(Msg.raw("\n<dark_gray>  ┃ </dark_gray><gray>hits <white><ha></white>/<white><hb></white>  best combo <white><ca></white>/<white><cb></white>  <time>s</gray>",
                "ha", hitsOf(playerA),
                "hb", hitsOf(playerB),
                "ca", bestCombo.getOrDefault(playerA, 0),
                "cb", bestCombo.getOrDefault(playerB, 0),
                "time", fightTicks / 20));

        String footnote = switch (reason) {
            case VOID -> "<gray>fell out of the arena.</gray>";
            case QUIT -> "<gray>logged out.</gray>";
            case TIMEOUT -> "<gray>Time limit reached.</gray>";
            case SHUTDOWN -> "<gray>Duel cancelled: server stopping.</gray>";
            default -> "";
        };
        if (!footnote.isEmpty()) {
            result = result.append(Msg.raw("\n<dark_gray>  ┃ </dark_gray>")).append(Msg.raw(footnote));
        }
        return result;
    }

    public boolean addSpectator(Player player) {
        if (!spectators.add(player.getUniqueId())) {
            return false;
        }
        PlayerSnapshot snapshot = PlayerSnapshot.capture(player);
        spectatorSnapshots.put(player.getUniqueId(), snapshot);
        plugin.snapshots().put(player.getUniqueId(), snapshot);
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(arena.spectatorSpot());
        broadcast(Msg.of("<gray><name> is now spectating.</gray>", "name", player.getName()));
        return true;
    }

    public void removeSpectator(Player player, boolean restore) {
        if (!spectators.remove(player.getUniqueId())) {
            return;
        }
        PlayerSnapshot snapshot = spectatorSnapshots.remove(player.getUniqueId());
        if (restore && snapshot != null) {
            snapshot.restore(player);
        }
        plugin.snapshots().clear(player.getUniqueId());
    }

    public void cleanup() {
        for (UUID uuid : participants()) {
            Player player = online(uuid);
            PlayerSnapshot snapshot = snapshots.remove(uuid);
            if (player != null && snapshot != null) {
                snapshot.restore(player);
                plugin.snapshots().clear(uuid);
            }
        }
        for (UUID uuid : Set.copyOf(spectators)) {
            Player player = online(uuid);
            spectators.remove(uuid);
            PlayerSnapshot snapshot = spectatorSnapshots.remove(uuid);
            if (player != null && snapshot != null) {
                snapshot.restore(player);
                plugin.snapshots().clear(uuid);
            }
        }
        plugin.arenas().release(arena);
    }

    public void restoreNow(Player player) {
        UUID uuid = player.getUniqueId();
        PlayerSnapshot snapshot = snapshots.remove(uuid);
        if (snapshot == null) {
            snapshot = spectatorSnapshots.remove(uuid);
        }
        spectators.remove(uuid);
        if (snapshot != null) {
            snapshot.restore(player);
            plugin.snapshots().clear(uuid);
        }
    }

    private List<Player> onlineViewers() {
        List<Player> out = new ArrayList<>();
        for (UUID uuid : participants()) {
            Player player = online(uuid);
            if (player != null) {
                out.add(player);
            }
        }
        for (UUID uuid : spectators) {
            Player player = online(uuid);
            if (player != null) {
                out.add(player);
            }
        }
        return out;
    }

    public void broadcast(Component component) {
        for (Player player : onlineViewers()) {
            player.sendMessage(component);
        }
    }
}
