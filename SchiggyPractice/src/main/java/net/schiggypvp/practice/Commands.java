package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Alle Befehle des Plugins an einer Stelle. */
public final class Commands implements TabExecutor {
    private final SchiggyPractice plugin;

    public Commands(SchiggyPractice plugin) { this.plugin = plugin; }

    // ---------------------------------------------------------------- Verteiler

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        switch (c.getName().toLowerCase(Locale.ROOT)) {
            case "prac" -> prac(s, a);
            case "duel" -> duel(s, a);
            case "queue" -> queue(s, a);
            case "spectate" -> spectate(s, a);
            case "party" -> party(s, a);
            case "pc" -> pc(s, a);
            case "kit" -> kit(s, a);
            case "kiteditor" -> kiteditor(s, a);
            case "arena" -> arena(s, a);
            case "spawn" -> spawn(s);
            case "setspawn" -> setspawn(s);
            case "sus" -> sus(s, a);
            case "susflag" -> susflag(s, a);
            case "susclear" -> susclear(s, a);
            case "susalerts" -> susalerts(s);
            case "snpc" -> snpc(s, a);
            case "stats" -> stats(s, a);
            case "leaderboard" -> leaderboard(s, a);
            case "schiggy" -> schiggy(s, a);
            default -> {
                return false;
            }
        }
        return true;
    }

    private Player me(CommandSender s) {
        if (s instanceof Player p) return p;
        Text.send(s, "<red>Dieser Befehl geht nur ingame.");
        return null;
    }

    private static String join(String[] a, int from) {
        return String.join(" ", Arrays.copyOfRange(a, from, a.length));
    }

    // ---------------------------------------------------------------- /prac

    private void prac(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "" -> plugin.practice().enter(p);
            case "leave" -> plugin.practice().leave(p);
            case "kit", "kits" -> plugin.practice().openKitGui(p);
            case "rtp" -> plugin.practice().rtp(p);
            case "setspawn" -> {
                if (!p.hasPermission("schiggy.admin")) {
                    Text.send(p, "<red>Dafuer hast du keine Rechte.");
                    return;
                }
                plugin.data().set("practice-spawn", p.getLocation());
                Text.send(p, "<green>Practice-Spawn gesetzt.");
            }
            default -> Text.send(p, "<gray>Benutzung: <white>/prac [leave|kit|rtp]");
        }
    }

    // ---------------------------------------------------------------- /duel, /queue, /spectate

    private void duel(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        if (a.length == 0) {
            Text.send(p, "<gray>Benutzung: <white>/duel [Spieler] [Kit] <gray>oder <white>/duel accept|deny [Spieler]");
            return;
        }
        String f = a[0].toLowerCase(Locale.ROOT);
        if ((f.equals("accept") || f.equals("deny")) && a.length >= 2) {
            Player from = Bukkit.getPlayerExact(a[1]);
            if (from == null) {
                Text.send(p, "<red>Spieler nicht gefunden.");
                return;
            }
            if (f.equals("accept")) plugin.duels().accept(p, from);
            else plugin.duels().deny(p, from);
            return;
        }
        Player target = Bukkit.getPlayerExact(a[0]);
        if (target == null) {
            Text.send(p, "<red>Spieler nicht gefunden.");
            return;
        }
        if (a.length >= 2) {
            Kit k = plugin.kits().get(a[1]);
            if (k == null || !k.duel) {
                Text.send(p, "<red>Dieses Kit gibt es nicht.");
                return;
            }
            plugin.duels().request(p, target, k, a.length > 2 ? a[2] : null);
        } else {
            plugin.menus().duelKitMenu(p, target);
        }
    }

    private void queue(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        String sub = a.length == 0 ? "unranked" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "leave" -> plugin.queue().leave(p, true);
            case "ranked" -> plugin.menus().queueMenu(p, true);
            default -> plugin.menus().queueMenu(p, false);
        }
    }

    private void spectate(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        if (a.length == 0 || a[0].equalsIgnoreCase("leave")) {
            plugin.duels().leaveSpectate(p);
            return;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) {
            Text.send(p, "<red>Spieler nicht gefunden.");
            return;
        }
        plugin.duels().spectate(p, t);
    }

    // ---------------------------------------------------------------- Party

    private void party(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        PartyManager pm = plugin.parties();
        String sub = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> pm.create(p);
            case "invite" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null) Text.send(p, "<red>Spieler nicht gefunden.");
                else pm.invite(p, t);
            }
            case "accept" -> pm.accept(p, a.length > 1 ? a[1] : null);
            case "leave" -> pm.leave(p);
            case "kick" -> pm.kick(p, a.length > 1 ? a[1] : "");
            case "promote" -> pm.promote(p, a.length > 1 ? a[1] : "");
            case "disband" -> pm.disband(p);
            case "list", "info" -> pm.info(p);
            case "chat" -> {
                if (a.length < 2) Text.send(p, "<red>/party chat [Nachricht]");
                else pm.chat(p, join(a, 1));
            }
            default -> {
                Text.raw(p, "<gradient:#00c6ff:#0072ff><bold>━━ Party-Befehle ━━");
                Text.raw(p, "<white>/party create <gray>- Party erstellen");
                Text.raw(p, "<white>/party invite [Name] <gray>- Spieler einladen");
                Text.raw(p, "<white>/party accept [Name] <gray>- Einladung annehmen");
                Text.raw(p, "<white>/party leave | kick | promote | disband | list");
                Text.raw(p, "<white>/pc [Nachricht] <gray>- Party-Chat");
                Text.raw(p, "<white>/duel [Spieler] <gray>- als Leader: Party gegen Party");
                Text.raw(p, "<gray>Maximale Groesse: <yellow>" + pm.maxSize(p) + " <gray>(haengt von deinem Rang ab)");
            }
        }
    }

    private void pc(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        if (a.length == 0) {
            Text.send(p, "<red>/pc [Nachricht]");
            return;
        }
        plugin.parties().chat(p, join(a, 0));
    }

    // ---------------------------------------------------------------- /kit (Admin)

    private void kit(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        if (a.length == 0) {
            Text.raw(p, "<gray>/kit create [name] [mctiers|subtiers|custom] [duel|practice|both] | update | delete | list | get | icon | display | description | category | rule [name] [regel] [true|false]");
            Text.raw(p, "<gray>Regeln: build, hunger, regen, nodamage, waterdeath, ranked, editable, duel, practice");
            return;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        KitManager km = plugin.kits();
        switch (sub) {
            case "list" -> {
                for (Kit k : km.all()) {
                    Text.raw(p, "<white>" + k.name + " <gray>→ " + k.display + " <dark_gray>[" + k.category + " " + (k.duel ? "duel " : "")
                            + (k.practice ? "practice" : "") + "]");
                }
                if (km.all().isEmpty()) Text.send(p, "<gray>Noch keine Kits.");
            }
            case "create" -> {
                if (a.length < 2) {
                    Text.send(p, "<red>/kit create [name] [mctiers|subtiers|custom] [duel|practice|both]");
                    return;
                }
                String name = a[1].toLowerCase(Locale.ROOT);
                if (km.get(name) != null) {
                    Text.send(p, "<red>Dieses Kit gibt es schon. <gray>(/kit update " + name + ")");
                    return;
                }
                Kit k = new Kit(name);
                k.contents = KitManager.copy(p.getInventory().getContents());
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (!hand.getType().isAir()) k.icon = hand.getType();
                String cat = a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "custom";
                if (!KitManager.CATEGORIES.contains(cat)) {
                    Text.send(p, "<red>Kategorie: mctiers, subtiers oder custom");
                    return;
                }
                k.category = cat;
                String where = a.length > 3 ? a[3].toLowerCase(Locale.ROOT) : "duel";
                k.duel = where.equals("duel") || where.equals("both");
                k.practice = where.equals("practice") || where.equals("both");
                if (k.practice) {
                    k.hunger = false;
                    k.build = true;
                }
                km.put(k);
                Text.send(p, "<green>Kit <white>" + name + "<green> aus deinem Inventar erstellt.");
            }
            case "update" -> {
                Kit k = a.length > 1 ? km.get(a[1]) : null;
                if (k == null) {
                    Text.send(p, "<red>Kit nicht gefunden.");
                    return;
                }
                k.contents = KitManager.copy(p.getInventory().getContents());
                km.put(k);
                Text.send(p, "<green>Kit <white>" + k.name + "<green> aktualisiert.");
            }
            case "delete" -> {
                if (a.length < 2 || !km.remove(a[1])) Text.send(p, "<red>Kit nicht gefunden.");
                else Text.send(p, "<green>Kit geloescht.");
            }
            case "get" -> {
                Kit k = a.length > 1 ? km.get(a[1]) : null;
                if (k == null) {
                    Text.send(p, "<red>Kit nicht gefunden.");
                    return;
                }
                p.getInventory().setContents(KitManager.copy(k.contents));
                Text.send(p, "<green>Kit in dein Inventar geladen.");
            }
            case "icon" -> {
                Kit k = a.length > 1 ? km.get(a[1]) : null;
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (k == null || hand.getType().isAir()) {
                    Text.send(p, "<red>/kit icon [name] (mit Item in der Hand)");
                    return;
                }
                k.icon = hand.getType();
                km.put(k);
                Text.send(p, "<green>Icon gesetzt.");
            }
            case "display" -> {
                Kit k = a.length > 2 ? km.get(a[1]) : null;
                if (k == null) {
                    Text.send(p, "<red>/kit display [name] [MiniMessage-Text]");
                    return;
                }
                k.display = join(a, 2);
                km.put(k);
                Text.send(p, "<green>Anzeigename: " + k.display);
            }
            case "description" -> {
                Kit k = a.length > 2 ? km.get(a[1]) : null;
                if (k == null) {
                    Text.send(p, "<red>/kit description [name] [Text]");
                    return;
                }
                k.description = join(a, 2);
                km.put(k);
                Text.send(p, "<aqua>Beschreibung gesetzt.");
            }
            case "category" -> {
                Kit k = a.length > 2 ? km.get(a[1]) : null;
                String cat = a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "";
                if (k == null || !KitManager.CATEGORIES.contains(cat)) {
                    Text.send(p, "<red>/kit category [name] [mctiers|subtiers|custom]");
                    return;
                }
                k.category = cat;
                km.put(k);
                Text.send(p, "<aqua>Kategorie gesetzt: " + cat);
            }
            case "rule" -> {
                Kit k = a.length > 3 ? km.get(a[1]) : null;
                if (k == null) {
                    Text.send(p, "<red>/kit rule [name] [regel] [true|false]");
                    return;
                }
                boolean v = Boolean.parseBoolean(a[3]);
                switch (a[2].toLowerCase(Locale.ROOT)) {
                    case "build" -> k.build = v;
                    case "hunger" -> k.hunger = v;
                    case "regen" -> k.regen = v;
                    case "nodamage" -> k.noDamage = v;
                    case "waterdeath" -> k.waterDeath = v;
                    case "ranked" -> k.ranked = v;
                    case "editable" -> k.editable = v;
                    case "duel" -> k.duel = v;
                    case "practice" -> k.practice = v;
                    default -> {
                        Text.send(p, "<red>Unbekannte Regel.");
                        return;
                    }
                }
                km.put(k);
                Text.send(p, "<green>Regel <white>" + a[2] + "<green> = " + v);
            }
            default -> Text.send(p, "<red>Unbekannter Unterbefehl.");
        }
    }

    private void kiteditor(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "save" -> plugin.editor().save(p);
            case "reset" -> plugin.editor().reset(p);
            case "cancel" -> plugin.editor().cancel(p);
            default -> plugin.menus().editorMenu(p);
        }
    }

    // ---------------------------------------------------------------- /arena (Admin)

    private final java.util.Map<java.util.UUID, String> selectedArena = new java.util.HashMap<>();

    private void arena(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        ArenaManager am = plugin.arenas();
        if (a.length == 0 || a[0].equalsIgnoreCase("menu")) {
            plugin.menus().arenaAdminMenu(p);
            return;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        String selected = selectedArena.get(p.getUniqueId());

        if (sub.equals("help")) {
            Text.raw(p, "<aqua>/arena <gray>- Arena-Menue (Modi per Klick waehlen)");
            Text.raw(p, "<aqua>/arena create|delete|select [Name]");
            Text.raw(p, "<aqua>/arena setpos1|setpos2|spectator [Name]");
            Text.raw(p, "<aqua>/arena setspawn [Name] [1|2]");
            Text.raw(p, "<aqua>/arena modes [Name] [Kit|mctiers|subtiers|custom|alle ...]");
            Text.raw(p, "<aqua>/arena list | tp [Name]");
            return;
        }
        if (sub.equals("list")) {
            Text.raw(p, "<aqua>Arenen <gray>(" + am.usage() + " belegt)");
            for (Arena ar : am.all()) {
                Text.raw(p, "<white>" + ar.name + " " + (ar.complete() ? "<green>fertig" : "<red>unvollstaendig")
                        + (ar.inUse ? " <yellow>(belegt)" : "") + " <gray>Modi: <white>"
                        + (ar.kits.isEmpty() ? "alle" : String.join(", ", ar.kits)));
            }
            if (am.all().isEmpty()) Text.send(p, "<gray>Noch keine Arenen.");
            return;
        }
        if (sub.equals("create")) {
            if (a.length < 2) {
                Text.send(p, "<red>/arena create [Name]");
                return;
            }
            if (am.get(a[1]) != null) {
                Text.send(p, "<red>Arena existiert schon.");
                return;
            }
            Arena ar = am.create(a[1]);
            selectedArena.put(p.getUniqueId(), ar.name);
            Text.send(p, "<aqua>Arena <white>" + ar.name + "<aqua> erstellt und ausgewaehlt. <gray>Setze jetzt setpos1, setpos2, setspawn 1, setspawn 2 (optional spectator).");
            return;
        }
        if (sub.equals("setspawn")) {
            String name;
            String which;
            if (a.length >= 3) {
                name = a[1];
                which = a[2];
            } else if (a.length == 2) {
                name = selected;
                which = a[1];
            } else {
                Text.send(p, "<red>/arena setspawn [Name] [1|2]");
                return;
            }
            Arena ar = name == null ? null : am.get(name);
            if (ar == null) {
                Text.send(p, "<red>Arena nicht gefunden. <gray>(Waehle eine mit /arena select [Name])");
                return;
            }
            if (which.equals("1")) ar.spawn1 = p.getLocation();
            else if (which.equals("2")) ar.spawn2 = p.getLocation();
            else {
                Text.send(p, "<red>/arena setspawn [Name] [1|2]");
                return;
            }
            am.save();
            Text.send(p, "<aqua>Spawn " + which + " fuer <white>" + ar.name + "<aqua> gesetzt." + (ar.complete() ? " <gray>(Arena ist einsatzbereit)" : ""));
            return;
        }

        String name = a.length > 1 ? a[1] : selected;
        if (name == null) {
            Text.send(p, "<red>Arena-Name fehlt. <gray>Waehle eine mit /arena select [Name].");
            return;
        }
        Arena ar = am.get(name);
        if (ar == null) {
            Text.send(p, "<red>Arena nicht gefunden.");
            return;
        }
        Location here = p.getLocation();
        switch (sub) {
            case "select" -> {
                selectedArena.put(p.getUniqueId(), ar.name);
                Text.send(p, "<aqua>Arena <white>" + ar.name + "<aqua> ausgewaehlt.");
                return;
            }
            case "setpos1", "pos1" -> ar.pos1 = here;
            case "setpos2", "pos2" -> ar.pos2 = here;
            case "spawn1" -> ar.spawn1 = here;
            case "spawn2" -> ar.spawn2 = here;
            case "spectator", "setspectator" -> ar.spectator = here;
            case "modes", "kits" -> {
                if (a.length < 3) {
                    plugin.menus().arenaModesMenu(p, ar);
                    return;
                }
                java.util.Set<String> set = new java.util.LinkedHashSet<>();
                for (int i = 2; i < a.length; i++) {
                    String t = a[i].toLowerCase(Locale.ROOT);
                    if (t.equals("alle") || t.equals("all")) {
                        set.clear();
                        break;
                    } else if (KitManager.CATEGORIES.contains(t)) {
                        for (Kit k : plugin.kits().kitsOf(t)) set.add(k.name.toLowerCase(Locale.ROOT));
                    } else if (plugin.kits().get(t) != null) {
                        set.add(t);
                    } else {
                        Text.send(p, "<red>Unbekanntes Kit/Kategorie: " + Text.escape(t));
                        return;
                    }
                }
                ar.kits.clear();
                ar.kits.addAll(set);
                am.save();
                Text.send(p, "<aqua>Erlaubte Modi fuer <white>" + ar.name + "<aqua>: <white>" + (ar.kits.isEmpty() ? "alle" : String.join(", ", ar.kits)));
                return;
            }
            case "delete" -> {
                if (ar.inUse) {
                    Text.send(p, "<red>Die Arena ist gerade belegt.");
                    return;
                }
                am.delete(ar.name);
                selectedArena.values().remove(ar.name);
                Text.send(p, "<aqua>Arena geloescht.");
                return;
            }
            case "tp" -> {
                Location l = ar.spawn1 != null ? ar.spawn1 : ar.pos1;
                if (l == null) Text.send(p, "<red>Diese Arena hat noch keinen Punkt.");
                else p.teleport(l);
                return;
            }
            default -> {
                Text.send(p, "<red>Unbekannter Unterbefehl. <gray>(/arena help)");
                return;
            }
        }
        am.save();
        Text.send(p, "<aqua>" + sub + " fuer <white>" + ar.name + "<aqua> gesetzt." + (ar.complete() ? " <gray>(Arena ist einsatzbereit)" : ""));
    }

    // ---------------------------------------------------------------- Spawn

    private void spawn(CommandSender s) {
        Player p = me(s);
        if (p == null) return;
        Location sp = plugin.data().get("spawn");
        if (sp == null) {
            Text.send(p, "<red>Der Spawn ist noch nicht gesetzt.");
            return;
        }
        switch (plugin.state().mode(p)) {
            case LOBBY -> {
                p.teleport(sp);
                Text.send(p, "<gray>Zum Spawn teleportiert.");
            }
            case PRACTICE -> plugin.practice().leave(p);
            case SPECTATE -> plugin.duels().leaveSpectate(p);
            case EDITOR -> plugin.editor().cancel(p);
            default -> Text.send(p, "<red>Im Duell kannst du das nicht benutzen.");
        }
    }

    private void setspawn(CommandSender s) {
        Player p = me(s);
        if (p == null) return;
        plugin.data().set("spawn", p.getLocation());
        Text.send(p, "<green>Lobby-Spawn gesetzt.");
    }

    // ---------------------------------------------------------------- /sus

    private void sus(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        if (a.length >= 2 && a[0].equalsIgnoreCase("tp")) {
            plugin.sus().teleport(p, a[1]);
            return;
        }
        plugin.sus().openGui(p);
    }

    private void susflag(CommandSender s, String[] a) {
        if (a.length < 2) {
            Text.send(s, "<red>/susflag [Spieler] [Check] [VL] [Info...]");
            return;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) {
            Text.send(s, "<red>Spieler nicht gefunden.");
            return;
        }
        double vl = 1.0;
        int infoFrom = 2;
        if (a.length > 2) {
            try {
                vl = Double.parseDouble(a[2]);
                infoFrom = 3;
            } catch (NumberFormatException ignored) {
            }
        }
        String info = a.length > infoFrom ? join(a, infoFrom) : "";
        plugin.sus().flag(t, a[1], vl, info);
    }

    private void susclear(CommandSender s, String[] a) {
        if (a.length < 1) {
            Text.send(s, "<red>/susclear [Spieler]");
            return;
        }
        java.util.UUID id = plugin.stats().find(a[0]);
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t != null) id = t.getUniqueId();
        if (id == null) {
            Text.send(s, "<red>Spieler nicht gefunden.");
            return;
        }
        plugin.sus().clear(id);
        Text.send(s, "<green>Flags von <white>" + a[0] + "<green> geloescht.");
    }

    private void susalerts(CommandSender s) {
        Player p = me(s);
        if (p == null) return;
        boolean on = plugin.sus().toggleAlerts(p);
        Text.send(p, on ? "<green>Sus-Alerts an." : "<gray>Sus-Alerts aus.");
    }

    // ---------------------------------------------------------------- NPCs

    private void snpc(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> {
                if (a.length < 3) {
                    Text.send(p, "<red>/snpc create [Entity-Typ] [Aktion] [Name...]");
                    return;
                }
                EntityType type;
                try {
                    type = EntityType.valueOf(a[1].toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    Text.send(p, "<red>Unbekannter Entity-Typ (z.B. VILLAGER, ZOMBIE, PIGLIN, ARMOR_STAND).");
                    return;
                }
                String name = a.length > 3 ? join(a, 3) : "<white>NPC";
                if (plugin.npcs().create(p.getLocation(), type, a[2], name) == null) {
                    Text.send(p, "<red>Dieser Typ geht nicht als NPC.");
                    return;
                }
                Text.send(p, "<green>NPC erstellt. <gray>Aktion: <white>" + Text.escape(a[2]));
            }
            case "remove" -> {
                if (plugin.npcs().removeNearest(p.getLocation(), 5)) Text.send(p, "<green>NPC entfernt.");
                else Text.send(p, "<red>Kein NPC in 5 Bloecken Umgebung.");
            }
            case "list" -> {
                for (String line : plugin.npcs().describe()) Text.raw(p, line);
                if (plugin.npcs().count() == 0) Text.send(p, "<gray>Keine NPCs.");
            }
            case "actions" -> {
                Text.raw(p, "<gray>Aktionen: <white>" + Text.escape(Actions.HELP));
                Text.raw(p, "<gray>Name-Platzhalter: <white>%unranked% %ranked% %duels% %practice% %online%");
            }
            default -> Text.send(p, "<gray>/snpc create [typ] [aktion] [name...] | remove | list | actions");
        }
    }

    // ---------------------------------------------------------------- Stats

    private void stats(CommandSender s, String[] a) {
        if (a.length > 0) {
            plugin.stats().show(s, a[0]);
        } else if (s instanceof Player p) {
            plugin.stats().show(s, p.getName());
        } else {
            Text.send(s, "<red>/stats [Spieler]");
        }
    }

    private void leaderboard(CommandSender s, String[] a) {
        String kind = a.length == 0 ? "kills" : a[0].toLowerCase(Locale.ROOT);
        if (kind.equals("elo") && a.length >= 2) {
            kind = "elo:" + a[1].toLowerCase(Locale.ROOT);
        }
        plugin.stats().leaderboard(s, kind);
    }

    // ---------------------------------------------------------------- /schiggy

    private void schiggy(CommandSender s, String[] a) {
        if (a.length > 0 && a[0].equalsIgnoreCase("reload")) {
            plugin.reloadConfig();
            plugin.kits().load();
            plugin.arenas().load();
            Text.send(s, "<green>Config, Kits und Arenen neu geladen.");
            return;
        }
        Text.send(s, "<gray>/schiggy reload");
    }

    // ---------------------------------------------------------------- Tab-Completion

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> out = new ArrayList<>();
        String cmd = c.getName().toLowerCase(Locale.ROOT);
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);

        switch (cmd) {
            case "prac" -> {
                if (a.length == 1) out.addAll(List.of("leave", "kit", "rtp", "setspawn"));
            }
            case "queue" -> {
                if (a.length == 1) out.addAll(List.of("ranked", "unranked", "leave"));
            }
            case "party" -> {
                if (a.length == 1) out.addAll(List.of("create", "invite", "accept", "leave", "kick", "promote", "disband", "list", "chat"));
                else if (a.length == 2) players(out);
            }
            case "duel" -> {
                if (a.length == 1) {
                    out.addAll(List.of("accept", "deny"));
                    players(out);
                } else if (a.length == 2 && !a[0].equalsIgnoreCase("accept") && !a[0].equalsIgnoreCase("deny")) {
                    for (Kit k : plugin.kits().duelKits(false)) out.add(k.name);
                } else if (a.length == 2) players(out);
            }
            case "spectate", "stats", "susflag", "susclear" -> {
                if (a.length == 1) players(out);
            }
            case "kit" -> {
                if (a.length == 1) out.addAll(List.of("create", "update", "delete", "list", "get", "icon", "display", "description", "category", "rule"));
                else if (a.length == 2) for (Kit k : plugin.kits().all()) out.add(k.name);
                else if (a.length == 3 && a[0].equalsIgnoreCase("rule"))
                    out.addAll(List.of("build", "hunger", "regen", "nodamage", "waterdeath", "ranked", "editable", "duel", "practice"));
                else if (a.length == 3 && a[0].equalsIgnoreCase("create")) out.addAll(KitManager.CATEGORIES);
                else if (a.length == 3 && a[0].equalsIgnoreCase("category")) out.addAll(KitManager.CATEGORIES);
                else if (a.length == 4 && a[0].equalsIgnoreCase("create")) out.addAll(List.of("duel", "practice", "both"));
                else if (a.length == 4 && a[0].equalsIgnoreCase("rule")) out.addAll(List.of("true", "false"));
            }
            case "arena" -> {
                if (a.length == 1) out.addAll(List.of("menu", "create", "delete", "select", "setpos1", "setpos2", "setspawn", "spectator", "modes", "list", "tp", "help"));
                else if (a.length == 2) for (Arena ar : plugin.arenas().all()) out.add(ar.name);
                else if (a.length > 2 && (a[0].equalsIgnoreCase("modes") || a[0].equalsIgnoreCase("kits"))) {
                    out.addAll(KitManager.CATEGORIES);
                    out.add("alle");
                    for (Kit k : plugin.kits().all()) out.add(k.name);
                } else if (a.length == 3 && a[0].equalsIgnoreCase("setspawn")) out.addAll(List.of("1", "2"));
            }
            case "snpc" -> {
                if (a.length == 1) out.addAll(List.of("create", "remove", "list", "actions"));
                else if (a.length == 2 && a[0].equalsIgnoreCase("create"))
                    out.addAll(List.of("VILLAGER", "ZOMBIE", "SKELETON", "PIGLIN", "ARMOR_STAND", "WITCH", "IRON_GOLEM"));
                else if (a.length == 3 && a[0].equalsIgnoreCase("create"))
                    out.addAll(List.of("queue:unranked", "queue:ranked", "practice", "editor", "stats", "party"));
            }
            case "leaderboard" -> {
                if (a.length == 1) out.addAll(List.of("kills", "wins", "elo", "winstreak", "practice"));
                else if (a.length == 2 && a[0].equalsIgnoreCase("elo")) for (Kit k : plugin.kits().all()) out.add(k.name);
            }
            case "kiteditor" -> {
                if (a.length == 1) out.addAll(List.of("save", "reset", "cancel"));
            }
            case "schiggy" -> {
                if (a.length == 1) out.add("reload");
            }
            default -> {
            }
        }
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    private void players(List<String> out) {
        for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
    }
}
