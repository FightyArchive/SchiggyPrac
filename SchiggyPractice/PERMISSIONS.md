# Permissions - SchiggyPractice

Alle Staff-Permissions haben Standard `false`. Nur die `schiggy.use.*`-Knoten gelten fuer jeden.

## Spieler (Standard: jeder) - Rolle `schiggy.player`
`schiggy.use.prac` `schiggy.use.duel` `schiggy.use.queue` `schiggy.use.spectate` `schiggy.use.party`
`schiggy.use.kiteditor` `schiggy.use.spawn` `schiggy.use.stats` `schiggy.use.leaderboard`

## Bausteine (Staff)
| Permission | Bedeutung |
|---|---|
| `schiggy.staff.gamemode.creative` / `.survival` / `.spectator` | /gmc /gms /gmsp |
| `schiggy.staff.gamemode.others` | Gamemode anderer aendern |
| `schiggy.staff.vanish` | /vanish |
| `schiggy.staff.vanish.see` | Vanished Staff sehen |
| `schiggy.staff.tp` / `schiggy.staff.tp.others` | /tp (zu sich / beliebige Spieler) |
| `schiggy.staff.tphere` | /tphere |
| `schiggy.punish` | /punish benutzen |
| `schiggy.punish.mute` / `schiggy.punish.ban` | Mutes bzw. Bans vergeben |
| `schiggy.punish.remove` | /unpunish |
| `schiggy.punish.alerts` | Staff-Alerts bei Strafen |
| `schiggy.punish.exempt` | Kann von Moderatoren nicht bestraft werden |
| `schiggy.banlogs` | /banlogs |
| `schiggy.sus` / `schiggy.sus.alerts` | /sus, Cheat-Alerts |
| `schiggy.admin` | /kit /arena /snpc /setspawn /susflag /schiggy reload |
| `schiggy.build` | In der Lobby bauen (nur im Creative) |
| `schiggy.bypass` | Befehls-/Inventar-Sperren umgehen |
| `schiggy.spawnelytra` | Spawn-Elytra + Wind Charges |
| `schiggy.party.size.<N>` | Party-Groesse N (alternativ LuckPerms-Meta `party-size`) |

## Rollen
| Rolle | Knoten | Enthaelt |
|---|---|---|
| Spieler | `schiggy.player` | alle `schiggy.use.*` |
| Tester | `schiggy.group.tester` | Spieler, alle Gamemodes, /tp, /vanish (+see), Spawn-Elytra |
| Helper | `schiggy.group.helper` | Spieler, /gms /gmsp, /vanish (+see), /tp /tphere, /punish (nur Mute), Alerts, /banlogs, /sus |
| Moderator | `schiggy.group.moderator` | Helper + Bans, Gamemode/Tp anderer |
| Admin | `schiggy.group.admin` | Moderator + `schiggy.admin`, /unpunish, /gmc, Build, Bypass, Exempt, Spawn-Elytra |
| Developer | `schiggy.group.developer` | Spieler + `schiggy.admin`, alle Gamemodes, /tp, /vanish, /sus, /banlogs, Build, Bypass (keine Strafen) |
| Owner | `schiggy.group.owner` | Admin + Developer + alle Strafen-Rechte |
