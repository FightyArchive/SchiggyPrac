# SchiggyPractice 1.1 - Plugin fuer SchiggyPVP

Paper-Plugin fuer **Minecraft 1.21.11** (Java 21, Maven). Optional: **LuckPerms**.

## Bauen und installieren

```bash
mvn clean package
```
Ergebnis: `target/SchiggyPractice.jar` in den `plugins`-Ordner kopieren, Server neu starten.
(In IntelliJ: Maven -> Lifecycle -> package.)

Beim ersten Start entstehen: `config.yml`, `kits.yml`, `arenas.yml`, `punishments.yml`, `stats.yml`,
`customkits.yml`, `data.yml`. Alle Einstellungen stehen in YAML, `/schiggy reload` laedt Config, Kits, Arenen neu.

## Erste Einrichtung

```text
/setspawn                    Lobby-Spawn
/prac setspawn               Spawn der Practice-Welt

/arena create arena1         erstellt + waehlt die Arena aus
/arena setpos1               Ecke 1 (ohne Namen = ausgewaehlte Arena)
/arena setpos2               Ecke 2
/arena setspawn 1            Spawn Team 1
/arena setspawn 2            Spawn Team 2
/arena spectator             Zuschauer-Punkt (optional)
/arena                       Arena-Menue: Modi pro Arena per Klick waehlen
```

## Kits (MCTiers / Subtiers / Custom)

Es gibt drei Kategorien. Standard-Kits (MCTiers): Sword, Axe, UHC, Crystal, Netherite Pot, Diamond Pot,
SMP, Mace, Shield, NethPot. **Angelegt sind nur Struktur, Icon, Beschreibung und Regeln** - die echten Items
stellst du selbst ein (es gibt bewusst keine erfundenen "offiziellen" Kit-Inhalte):

```text
# Inventar + Ruestung + Offhand so ausruesten, wie das Kit sein soll, dann:
/kit update sword
/kit rule uhc regen false        Regeln: build, hunger, regen, nodamage, waterdeath, ranked, editable, duel, practice
/kit display sword <aqua>Sword   Name (MiniMessage)
/kit description sword Reines Schwert-Duell.
/kit icon sword                  Icon = Item in der Hand

# Eigene Kits
/kit create bridge subtiers      Kategorie: mctiers | subtiers | custom
/kit create meinkit custom duel
/kit create prac_crystal custom practice     Kit fuer den Practice-Modus (/prac)
/kit category bridge mctiers
/kit delete bridge
```
Kits ohne Items sind in den Menues als "Noch nicht eingerichtet" markiert und nicht waehlbar.
Elo und Statistiken (Siege, Niederlagen, Winstreak) werden **pro Kit** gespeichert.

## Arenen pro Modus (Admin)

`/arena` oeffnet das Admin-Menue. Arena anklicken -> Kits (Modi) per Klick erlauben/sperren, oder
"Alle Modi" / "Nur MCTiers" / "Nur Subtiers" / "Nur Custom". Per Befehl:
```text
/arena modes arena1 sword axe          nur diese Kits
/arena modes arena1 mctiers            alle Kits einer Kategorie
/arena modes arena1 alle               keine Einschraenkung
```
Vor einem Duell waehlt der Spieler Kategorie -> Kit -> Arena (frei/belegt, oder zufaellig). Jede Arena wird
nur fuer ein Duell gleichzeitig benutzt; `/arena list` zeigt die Auslastung (z. B. 2/5).

## Staff-Befehle

| Befehl | Zweck |
|---|---|
| `/gmc` `/gms` `/gmsp` `[Spieler]` | Gamemode (nur in der Lobby) |
| `/vanish` | Unsichtbar, auch in der Tablist |
| `/tp <Spieler>` / `/tphere <Spieler>` | Teleport (nicht in laufende Duelle) |
| `/spawn` `/setspawn` | Spawn |
| `/punish <Spieler> <Grund> [Clip-URL]` | bestrafen |
| `/unpunish <Spieler> [ban\|mute]` | Strafen aufheben |
| `/banlogs <Spieler> [Seite]` | Strafverlauf, Clip-Links sind klickbar |
| `/sus` | Liste von Spielern mit Cheat-Flags |

## Strafen

Standard (aenderbar in `config.yml` unter `punishments.reasons`):

| Grund | Strafe |
|---|---|
| racism | 30 Tage Mute |
| hate_speech | 6 Stunden Mute |
| cheating | 3 Tage Ban |
| lying_to_staff | 1 Tag Ban |
| macros | 2 Tage Ban |
| exploiting | 2 Tage Ban |
| toxicity | 12 Stunden Mute |

Gespeichert wird: Staff, Zeitpunkt, Grund, Dauer, Clip-Link, Aufhebung. Alles liegt in `punishments.yml`
und bleibt nach Neustarts bestehen. Bans greifen schon beim Login (per UUID, optional zusaetzlich per IP:
`punishments.ip-check: true`). Gemutete koennen weder chatten noch `/msg`, `/me`, `/pc`, `/party chat` nutzen.
Staff mit `schiggy.punish.alerts` bekommen bei jeder Strafe einen Alert.
Beispiel: `/punish Steve Cheating https://youtu.be/xyz`

## Tab, Scoreboard, Ranks (LuckPerms)

Die Tablist wird nach der **LuckPerms-Prioritaet** sortiert: hoechstes Gruppen-Gewicht oben, bei gleichem
Gewicht alphabetisch. Es zaehlt das hoechste Gewicht aller Gruppen des Spielers (auch geerbte). Aenderungen
an Raengen erscheinen sofort. Der Prefix steht in Tab, ueber dem Kopf und im Chat.

```text
/lp creategroup owner
/lp group owner setweight 1000
/lp group owner meta setprefix 1000 "&b[Owner] "
/lp creategroup helper
/lp group helper setweight 400
/lp group helper meta setprefix 400 "&3[Helper] "
/lp user <Name> parent set helper
```
`tab.sort-by-rank: false` schaltet die Sortierung aus. Scoreboard-Zeilen pro Modus stehen in `config.yml`
(Kills, Deaths, Wins, Losses, Elo, Winstreak, Kit, Rang ...).

Leaderboards: `/leaderboard` (kills), `/leaderboard wins|elo|winstreak|practice`, `/leaderboard elo <kit>`, `/stats [Spieler]`.

## Permissions und Rollen

Fertige Rollen-Knoten (Kinder werden von LuckPerms automatisch aufgeloest):

```text
/lp group owner     permission set schiggy.group.owner true
/lp group admin     permission set schiggy.group.admin true
/lp group moderator permission set schiggy.group.moderator true
/lp group helper    permission set schiggy.group.helper true
/lp group developer permission set schiggy.group.developer true
/lp group tester    permission set schiggy.group.tester true
/lp group default   permission set schiggy.player true      (Spieler; gilt ohnehin standardmaessig)
```
Alle Staff-Permissions sind standardmaessig **aus**. Die komplette Liste steht in `PERMISSIONS.md`.

## Anticheat anbinden (/sus)

Java: `SchiggyPractice.get().sus().flag(player, "KillAura", 1.0, "Info")`.
Fremder Anticheat: als Alert-/Punishment-Befehl `susflag %player% %check% %vl%` eintragen.
Eingebaute Checks (Reach, AutoClicker) in `sus.*` konfigurierbar.

## Weitere Features

Ranked/Unranked-Queue mit Elo, Duell-Anfragen mit Klick-Annehmen, Partys (`/party`, `/pc`), Spectator,
Kit-Editor (`/kiteditor`), NPCs (`/snpc`), Practice-Modus (`/prac`) mit RTP/Killstreaks/Combat-Tag,
Spawn-Elytra mit Wind Charges fuer Raenge (`schiggy.spawnelytra`).

## Bekannte Grenzen

* Inventar-Snapshots vor Duell/Practice liegen nur im Arbeitsspeicher. Bei einem Server-Crash im Match
  bekommt der Spieler beim naechsten Join neue Lobby-Items (`lobby.reset-on-join`).
* Arena-Reset stellt Bloecke wieder her, aber keinen Kisten-Inhalt.
* Die eingebauten Sus-Checks sind einfach gehalten; ein echter Anticheat bleibt besser.
