package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Staff-Befehle: Gamemodes, Vanish, Teleport und das Punishment-System. */
public final class StaffCommands implements TabExecutor {
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());
    private static final int PAGE_SIZE = 8;

    private record Target(UUID id, String name) {}

    private final SchiggyPractice plugin;

    public StaffCommands(SchiggyPractice plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        switch (c.getName().toLowerCase(Locale.ROOT)) {
            case "gmc" -> gamemode(s, a, GameMode.CREATIVE, "Creative");
            case "gms" -> gamemode(s, a, GameMode.SURVIVAL, "Survival");
            case "gmsp" -> gamemode(s, a, GameMode.SPECTATOR, "Spectator");
            case "vanish" -> vanish(s);
            case "tp" -> tp(s, a);
            case "tphere" -> tphere(s, a);
            case "punish" -> punish(s, a);
            case "unpunish" -> unpunish(s, a);
            case "banlogs" -> banlogs(s, a);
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

    private Target resolve(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return new Target(online.getUniqueId(), online.getName());
        UUID id = plugin.stats().find(name);
        if (id != null) return new Target(id, plugin.stats().name(id));
        OfflinePlayer op = Bukkit.getOfflinePlayerIfCached(name);
        if (op != null) return new Target(op.getUniqueId(), op.getName() == null ? name : op.getName());
        return null;
    }

    // ---------------------------------------------------------------- Gamemode

    private void gamemode(CommandSender s, String[] a, GameMode gm, String label) {
        Player target;
        if (a.length > 0) {
            if (!s.hasPermission("schiggy.staff.gamemode.others")
                    && !(s instanceof Player sp && sp.getName().equalsIgnoreCase(a[0]))) {
                Text.send(s, "<red>Du darfst den Gamemode anderer nicht aendern.");
                return;
            }
            target = Bukkit.getPlayerExact(a[0]);
            if (target == null) {
                Text.send(s, "<red>Spieler nicht gefunden.");
                return;
            }
        } else {
            target = me(s);
            if (target == null) return;
        }
        if (!plugin.state().is(target, Mode.LOBBY)) {
            Text.send(s, "<red>Der Gamemode kann nur in der Lobby geaendert werden (nicht in Duell, Practice oder Editor).");
            return;
        }
        target.setGameMode(gm);
        Text.send(target, "<aqua>Gamemode: <white>" + label);
        if (!target.equals(s)) Text.send(s, "<white>" + target.getName() + "<aqua> ist jetzt im <white>" + label + "<aqua>.");
    }

    // ---------------------------------------------------------------- Vanish / Teleport

    private void vanish(CommandSender s) {
        Player p = me(s);
        if (p == null) return;
        boolean on = plugin.vanish().toggle(p);
        Text.send(p, on ? "<aqua>Vanish <green>aktiv<aqua>. Spieler ohne Berechtigung sehen dich nicht."
                : "<aqua>Vanish <red>aus<aqua>. Du bist wieder sichtbar.");
    }

    private void tp(CommandSender s, String[] a) {
        if (a.length == 2) {
            if (!s.hasPermission("schiggy.staff.tp.others")) {
                Text.send(s, "<red>Du darfst keine anderen Spieler teleportieren.");
                return;
            }
            Player x = Bukkit.getPlayerExact(a[0]);
            Player y = Bukkit.getPlayerExact(a[1]);
            if (x == null || y == null) {
                Text.send(s, "<red>Spieler nicht gefunden.");
                return;
            }
            if (!safeTarget(s, x) || !safeTarget(s, y)) return;
            x.teleport(y.getLocation());
            Text.send(s, "<white>" + x.getName() + "<aqua> zu <white>" + y.getName() + "<aqua> teleportiert.");
            return;
        }
        Player p = me(s);
        if (p == null) return;
        if (a.length != 1) {
            Text.send(p, "<red>/tp [Spieler]");
            return;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) {
            Text.send(p, "<red>Spieler nicht gefunden.");
            return;
        }
        if (!plugin.state().is(p, Mode.LOBBY)) {
            Text.send(p, "<red>Du kannst dich gerade nicht teleportieren.");
            return;
        }
        if (!safeTarget(p, t)) return;
        p.teleport(t.getLocation());
        Text.send(p, "<aqua>Teleportiert zu <white>" + t.getName() + "<aqua>.");
    }

    private void tphere(CommandSender s, String[] a) {
        Player p = me(s);
        if (p == null) return;
        if (a.length != 1) {
            Text.send(p, "<red>/tphere [Spieler]");
            return;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) {
            Text.send(p, "<red>Spieler nicht gefunden.");
            return;
        }
        if (!plugin.state().is(t, Mode.LOBBY)) {
            Text.send(p, "<red>" + t.getName() + " ist gerade in einem Duell/Practice/Editor.");
            return;
        }
        t.teleport(p.getLocation());
        Text.send(p, "<white>" + t.getName() + "<aqua> wurde zu dir teleportiert.");
        Text.send(t, "<aqua>Du wurdest zu <white>" + p.getName() + "<aqua> teleportiert.");
    }

    /** Verhindert Teleports in laufende Duell-Arenen (dafuer gibt es /spectate). */
    private boolean safeTarget(CommandSender s, Player t) {
        if (plugin.arenas().at(t.getLocation()) != null) {
            Text.send(s, "<red>" + t.getName() + " ist in einem laufenden Duell. <gray>Nutze /spectate.");
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- Punish

    private void alertStaff(String msg, CommandSender except) {
        var c = Text.mm(Text.PREFIX + msg);
        for (Player st : Bukkit.getOnlinePlayers()) {
            if (st.hasPermission("schiggy.punish.alerts") && !st.equals(except)) st.sendMessage(c);
        }
        Bukkit.getConsoleSender().sendMessage(c);
    }

    private void punish(CommandSender s, String[] a) {
        PunishmentManager pm = plugin.punishments();
        if (a.length < 2) {
            Text.send(s, "<red>/punish [Spieler] [Grund] [Clip-URL]");
            Text.raw(s, "<gray>Gruende: <white>" + String.join(", ", pm.reasons().keySet()));
            return;
        }
        int end = a.length;
        String clip = null;
        if (end > 2 && a[end - 1].regionMatches(true, 0, "http", 0, 4)) {
            clip = a[end - 1];
            end--;
        }
        if (clip != null && !PunishmentManager.validClip(clip)) {
            Text.send(s, "<red>Ungueltiger Clip-Link. <gray>Er muss mit http:// oder https:// beginnen.");
            return;
        }
        String reasonInput = String.join(" ", Arrays.copyOfRange(a, 1, end));
        PunishmentManager.Reason r = pm.reason(reasonInput);
        if (r == null) {
            Text.send(s, "<red>Unbekannter Grund. <gray>Moeglich: <white>" + String.join(", ", pm.reasons().keySet()));
            return;
        }
        boolean ban = r.type().equals("BAN");
        if (!s.hasPermission(ban ? "schiggy.punish.ban" : "schiggy.punish.mute")) {
            Text.send(s, "<red>Du darfst keine " + (ban ? "Bans" : "Mutes") + " vergeben.");
            return;
        }
        Target t = resolve(a[0]);
        if (t == null) {
            Text.send(s, "<red>Spieler unbekannt. <gray>(Er muss schon einmal auf dem Server gewesen sein.)");
            return;
        }
        if (s instanceof Player sp && sp.getUniqueId().equals(t.id())) {
            Text.send(s, "<red>Du kannst dich nicht selbst bestrafen.");
            return;
        }
        Player online = Bukkit.getPlayer(t.id());
        if (online != null && online.hasPermission("schiggy.punish.exempt") && !s.hasPermission("schiggy.admin")) {
            Text.send(s, "<red>Dieser Spieler kann nicht bestraft werden.");
            return;
        }
        if (pm.active(t.id(), r.type()) != null) {
            Text.send(s, "<red>" + t.name() + " hat bereits einen aktiven " + (ban ? "Ban" : "Mute")
                    + ". <gray>(Aufheben mit /unpunish)");
            return;
        }

        Punishment p = pm.apply(t.id(), t.name(), r, s.getName(), clip);
        String dur = PunishmentManager.formatDuration(r.duration());
        String clipTag = clip == null ? "" : " <click:open_url:'" + clip + "'><aqua>[Clip]</click>";
        String line = "<white>" + s.getName() + "<gray> hat <white>" + t.name() + "<gray> bestraft: <aqua>"
                + Text.escape(r.display()) + " <gray>(" + (ban ? "Ban" : "Mute") + ", " + dur + ")" + clipTag;
        Text.send(s, "<aqua>Bestraft: <white>" + t.name() + " <gray>- <aqua>" + Text.escape(r.display())
                + " <gray>(" + (ban ? "Ban" : "Mute") + ", " + dur + ")" + clipTag);
        alertStaff(line, s);

        if (online != null) {
            if (ban) {
                online.kick(pm.banScreen(p));
            } else {
                Text.send(online, "<red>Du wurdest gemutet. <gray>Grund: <white>" + Text.escape(r.display())
                        + " <gray>| Dauer: <white>" + dur);
            }
        }
    }

    private void unpunish(CommandSender s, String[] a) {
        if (a.length < 1) {
            Text.send(s, "<red>/unpunish [Spieler] [ban|mute]");
            return;
        }
        String type = null;
        if (a.length > 1) {
            type = a[1].toUpperCase(Locale.ROOT);
            if (!type.equals("BAN") && !type.equals("MUTE")) {
                Text.send(s, "<red>/unpunish [Spieler] [ban|mute]");
                return;
            }
        }
        Target t = resolve(a[0]);
        if (t == null) {
            Text.send(s, "<red>Spieler unbekannt.");
            return;
        }
        int n = plugin.punishments().remove(t.id(), type, s.getName());
        if (n == 0) {
            Text.send(s, "<red>" + t.name() + " hat keine aktive Strafe" + (type == null ? "" : " (" + type.toLowerCase(Locale.ROOT) + ")") + ".");
            return;
        }
        Text.send(s, "<aqua>" + n + " Strafe(n) von <white>" + t.name() + "<aqua> aufgehoben.");
        alertStaff("<white>" + s.getName() + "<gray> hat " + n + " Strafe(n) von <white>" + t.name() + "<gray> aufgehoben.", s);
        Player online = Bukkit.getPlayer(t.id());
        if (online != null) Text.send(online, "<green>Eine Strafe von dir wurde aufgehoben.");
    }

    // ---------------------------------------------------------------- Banlogs

    private void banlogs(CommandSender s, String[] a) {
        if (a.length < 1) {
            Text.send(s, "<red>/banlogs [Spieler] [Seite]");
            return;
        }
        Target t = resolve(a[0]);
        if (t == null) {
            Text.send(s, "<red>Spieler unbekannt.");
            return;
        }
        List<Punishment> list = plugin.punishments().history(t.id());
        if (list.isEmpty()) {
            Text.send(s, "<white>" + t.name() + "<gray> hat einen sauberen Strafverlauf.");
            return;
        }
        int pages = (list.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int page = 1;
        if (a.length > 1) {
            try {
                page = Math.max(1, Math.min(pages, Integer.parseInt(a[1])));
            } catch (NumberFormatException ignored) {
            }
        }
        Text.raw(s, "<gradient:#00c6ff:#0072ff><bold>Strafverlauf von " + t.name() + "</bold></gradient> <gray>("
                + list.size() + " Eintraege, Seite " + page + "/" + pages + ")");
        long now = System.currentTimeMillis();
        int from = (page - 1) * PAGE_SIZE;
        for (int i = from; i < Math.min(list.size(), from + PAGE_SIZE); i++) {
            Punishment p = list.get(i);
            String status = p.running(now) ? "<red>aktiv"
                    : (p.removedBy != null ? "<gray>aufgehoben von " + Text.escape(p.removedBy) : "<gray>abgelaufen");
            String line = "<dark_gray>#" + p.id + " " + (p.type.equals("BAN") ? "<red>BAN" : "<yellow>MUTE")
                    + " <white>" + Text.escape(p.reason) + " <dark_gray>| <gray>" + PunishmentManager.formatDuration(p.duration)
                    + " <dark_gray>| <gray>von <white>" + Text.escape(p.staff)
                    + " <dark_gray>| <gray>" + FMT.format(Instant.ofEpochMilli(p.start))
                    + " <dark_gray>| " + status;
            if (p.clip != null) line += " <click:open_url:'" + p.clip + "'><aqua>[Clip]</click>";
            Text.raw(s, line);
        }
        if (pages > page) Text.raw(s, "<gray>Naechste Seite: <white>/banlogs " + t.name() + " " + (page + 1));
    }

    // ---------------------------------------------------------------- Tab-Completion

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> out = new ArrayList<>();
        String cmd = c.getName().toLowerCase(Locale.ROOT);
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);

        if (a.length == 1 || (cmd.equals("tp") && a.length == 2)) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (cmd.equals("punish") && a.length == 2) {
            out.addAll(plugin.punishments().reasons().keySet());
        } else if (cmd.equals("unpunish") && a.length == 2) {
            out.addAll(List.of("ban", "mute"));
        }
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
