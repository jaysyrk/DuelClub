# DuelClub

PvP-club style duels inside a normal survival server. **Server side only** — nothing to install on the client, works with a vanilla 1.21.11 client.

Players keep playing survival. `/duel <player> <kit>` drops both into a private arena, gives them a fixed loadout, and puts them back exactly where they were standing when it's over.

No arena building, no world setup, no second server.

## Install

1. Drop `DuelClub-1.0.0.jar` into `plugins/`
2. Restart

That's it. The arena world generates itself on first boot.

## Commands

| Command | What it does |
| --- | --- |
| `/duel <player> <kit>` | Challenge someone |
| `/duel <player>` | Same, with a clickable kit picker |
| `/duel accept [player]` | Accept a challenge |
| `/duel deny [player]` | Decline (no argument declines all) |
| `/duel cancel` | Withdraw your outstanding challenges |
| `/duel forfeit` | Give up the duel you're in |
| `/duel kits` | List the game modes |
| `/duel stats [player]` | Win / loss / draw record |
| `/spectate <player>` | Watch a live duel |
| `/spectate leave` | Stop watching |
| `/duel admin reload\|arenas\|stop <player>` | Operators only |

Aliases: `/d`, `/duels`, `/spec`

| Permission | Default |
| --- | --- |
| `duelclub.duel` | everyone |
| `duelclub.spectate` | everyone |
| `duelclub.admin` | operators |

## Kits

`nodebuff` · `debuff` · `gapple` · `sword` · `axe` · `classic` · `boxing` · `uhc`

All of them are plain config. Edit, add or delete them in `config.yml`, then `/duel admin reload`.

Per-kit options: `build`, `natural-regen`, `hunger`, `boxing-hits`, `max-health`.

Items support `slot`, `amount`, `name`, `lore`, `enchants`, `potion`, `splash`, `unbreakable` and `flags`, plus a `fill` block that copies one item into every empty slot — that's how NoDebuff gets its 34 pots.

```yaml
kits:
  mykit:
    display: "My Kit"
    natural-regen: false
    armor:
      helmet: {material: DIAMOND_HELMET, enchants: {protection: 2}, unbreakable: true}
    items:
      - {slot: 0, material: DIAMOND_SWORD, enchants: {sharpness: 1}, unbreakable: true}
    fill: {material: SPLASH_POTION, potion: strong_healing, splash: true}
```

## How it stays out of survival's way

- **Its own world.** `duelclub_arenas` generates completely empty and never touches your survival worlds. Arenas are built lazily, 512 blocks apart, on stone platforms ringed by invisible barrier walls.
- **Nobody ever dies.** The killing blow is intercepted and cancelled — no death screen, no dropped items, no lost XP, no death message.
- **Full state snapshot.** Inventory, armor, offhand, potion effects, health, max-health attribute, hunger, saturation, XP, gamemode, flight and exact location are captured on entry and restored on exit.
- **Crash safe.** Snapshots are written to disk when a duel starts. If the server is killed mid-duel, players are restored automatically the next time they log in.
- **Disconnect safe.** Quitting mid-duel restores your survival inventory before the server writes your player data, so nothing is lost and your opponent wins.
- **Arena self-repair.** Build kits can place blocks; every changed block is reverted and leftover items, arrows and thrown potions are swept when the arena is freed. Players can only break what they placed — the arena itself is indestructible.
- **Sealed off.** Teleports and ender pearls out of the arena are blocked, non-duellists take no damage in the arena world, explosions can't break arena blocks, and commands are limited to `allowed-commands` mid-duel.

## Configuration

```yaml
settings:
  arena-world: duelclub_arenas
  arena-count: 8        # concurrent duels
  request-timeout: 60   # seconds a challenge stays valid
  countdown: 5          # frozen seconds before FIGHT
  time-limit: 300       # 0 disables; on timeout most hits wins
  end-delay: 4          # seconds in-arena after the result
```

Stats persist to `plugins/DuelClub/stats.yml`.

## Tested

Paper 1.21.11 (build 132), Java 21+. Verified: kit loading, 8 concurrent duels in 8 distinct arenas, inventory restore, mid-duel disconnect, `SIGKILL` crash recovery, block revert on build kits, boxing hit-count win condition.

## Known limitations

- Only tested against 1.21.11. It may run on nearby 1.21.x builds, but that is untested.
- Not Folia compatible.
- Untested alongside other plugins that hook the same events — region protection, teleport managers and world managers are the likely friction points.
- No queue or matchmaking; duels are direct challenges only.
- Combos reset on any arm swing that doesn't land, so on the `uhc` kit mining breaks your combo.
- Arenas are a fixed generated platform; custom or per-kit arena layouts are not supported yet.

## Building

```bash
mvn clean package
```

Output lands in `target/DuelClub-1.0.0.jar`. No shaded dependencies.

## License

MIT — see [LICENSE](LICENSE).
