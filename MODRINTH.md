# Modrinth listing details

Copy-paste reference for creating the project. Not shipped in the jar.

## Project settings

- **Name:** DuelClub
- **Slug:** duelclub
- **Summary:** PvP-club style duels inside your survival server. No client mod, no arena building.
- **License:** MIT
- **Project type:** Plugin
- **Categories:** Adventure, Game Mechanics, Minigame
- **Environment:** Server side required, client side unsupported

## Version upload

- **Version number:** 1.0.0
- **Channel:** Release
- **Loaders:** Paper, Purpur
- **Game versions:** 1.21.11 only

Do not tick versions you have not run. Add more as you test them.

## Description body

DuelClub adds PvP-practice style duels to a server people are already playing survival on.

`/duel <player> <kit>` sends a challenge. They click accept. Both players are pulled into a private arena, handed a fixed loadout, given a five second countdown, and put back exactly where they were standing when it ends.

**No setup.** The arena world generates itself the first time the plugin loads. You do not build anything, you do not run a second server, and players do not install anything.

### Kits

NoDebuff, Debuff, Gapple, Sword, Axe, Classic, Boxing and Build UHC ship by default. All of them are plain config — change the loadouts, add your own, or delete the ones you don't want, then `/duel admin reload`.

Per-kit rules: block building, natural regen, hunger drain, max health, and a boxing mode where damage is nullified and first to N hits wins.

### It does not touch survival

Nobody dies in a duel. The killing blow is intercepted and cancelled, so there is no death screen, no dropped items and no lost XP.

Everything about a player is snapshotted on entry and restored on exit: inventory, armor, offhand, potion effects, health, max-health attribute, hunger, saturation, XP, gamemode, flight and exact position.

Snapshots are written to disk, so a server crash mid-duel does not eat anyone's inventory — they are restored on next login. Disconnecting mid-duel restores you before your player data is saved, and hands your opponent the win.

Build kits can place blocks; every one is reverted when the arena frees up, and the arena itself cannot be broken.

### Commands

- `/duel <player> [kit]` — challenge, or open a clickable kit picker
- `/duel accept|deny|cancel|forfeit`
- `/duel kits` — list game modes
- `/duel stats [player]` — win/loss record
- `/spectate <player>` — watch a live duel
- `/duel admin reload|arenas|stop <player>`

### Requirements

Paper 1.21.11 or a fork of it, Java 21 or newer. No dependencies.

### Known limitations

- Only tested on 1.21.11
- Not Folia compatible
- No queue or matchmaking yet — direct challenges only
- Untested alongside region protection, teleport or world management plugins
- Arena layout is a fixed generated platform

## Gallery shots worth taking

1. The chat challenge with the green ACCEPT button
2. Two players facing off on the platform during the countdown
3. The end-of-duel summary with hits and best combo
4. `/duel kits` output showing the clickable kit list
