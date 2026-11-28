package net.schiggypvp.practice;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Sidebar-Scoreboard (pro Modus) + Tablist (Header/Footer, nach Rang sortiert, Rang-Prefix). */
public final class BoardService {
    private static final String[] ENTRIES = new String[15];

    static {
        for (int i = 0; i < ENTRIES.length; i++) ENTRIES[i] = "§" + Integer.toHexString(i) + "§r";
    }

    private final SchiggyPractice plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd.MM.yy");

    public BoardService(SchiggyPractice plugin) { this.plugin = plugin; }

    // ---------------------------------------------------------------- Lebenszyklus

    public void create(Player p) {
        Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = sb.registerNewObjective("sidebar", Criteria.DUMMY, Text.mm(plugin.getConfig().getString("scoreboard.title", "SchiggyPVP")));
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < ENTRIES.length; i++) {
            Team t = sb.registerNewTeam("line" + i);
            t.addEntry(ENTRIES[i]);
        }
        boards.put(p.getUniqueId(), sb);
        p.setScoreboard(sb);
    }

    public void remove(Player p) {
        boards.remove(p.getUniqueId());
    }

    // ---------------------------------------------------------------- Sidebar

    private String templateKey(Player p) {
        Mode m = plugin.state().mode(p);
        if (m == Mode.LOBBY && plugin.queue().inQueue(p)) return "queue";
        return m.name().toLowerCase();
    }

    public void update(Player p) {
        Scoreboard sb = boards.get(p.getUniqueId());
        if (sb == null) return;
        Objective obj = sb.getObjective("sidebar");
        if (obj == null) return;

        List<String> lines = plugin.getConfig().getStringList("scoreboard." + templateKey(p));
        if (lines.isEmpty()) lines = plugin.getConfig().getStringList("scoreboard.lobby");
        obj.displayName(Text.mm(fill(p, plugin.getConfig().getString("scoreboard.title", "SchiggyPVP"))));

        int n = Math.min(lines.size(), ENTRIES.length);
        for (int i = 0; i < ENTRIES.length; i++) {
            Team t = sb.getTeam("line" + i);
            if (t == null) continue;
            if (i < n) {
                t.prefix(Text.mm(fill(p, lines.get(i))));
                obj.getScore(ENTRIES[i]).setScore(n - i);
            } else {
                sb.resetScores(ENTRIES[i]);
            }
        }
    }

    private String fill(Player p, String s) {
        StatsManager.PS st = plugin.stats().get(p);
        Duel d = plugin.duels().of(p);
        String opp = "-", kit = "-", time = "00:00";
        if (d != null) {
            kit = d.kit.display;
            time = Text.time((System.currentTimeMillis() - d.createdAt) / 1000);
            opp = d.opponentNames(p);
        }
        String queue = "-";
        QueueManager.Key key = plugin.queue().key(p);
        if (key != null) {
            Kit k = plugin.kits().get(key.kit());
            queue = (k == null ? key.kit() : k.display) + (key.ranked() ? " <gold>(Ranked)" : "");
        }
        String rank = plugin.ranks().group(p);
        if (!rank.isEmpty()) rank = Character.toUpperCase(rank.charAt(0)) + rank.substring(1);
        Kit pk = plugin.practice().kitOf(p);
        String pkit = pk == null ? "-" : pk.display;
        return s.replace("%date%", LocalDate.now().format(dateFmt))
                .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%inmatch%", String.valueOf(plugin.duels().playersInMatches()))
                .replace("%inpractice%", String.valueOf(plugin.state().count(Mode.PRACTICE)))
                .replace("%queued%", String.valueOf(plugin.queue().total()))
                .replace("%queue%", queue)
                .replace("%waited%", Text.time(plugin.queue().waitedSeconds(p)))
                .replace("%elo%", String.valueOf(plugin.stats().avgElo(p.getUniqueId())))
                .replace("%wins%", String.valueOf(st.wins))
                .replace("%losses%", String.valueOf(st.losses))
                .replace("%kills%", String.valueOf(st.kills))
                .replace("%deaths%", String.valueOf(st.deaths))
                .replace("%pkills%", String.valueOf(st.pracKills))
                .replace("%pdeaths%", String.valueOf(st.pracDeaths))
                .replace("%streak%", String.valueOf(plugin.practice().streak(p)))
                .replace("%kit%", kit)
                .replace("%opponent%", opp)
                .replace("%time%", time)
                .replace("%winstreak%", String.valueOf(st.streak))
                .replace("%rank%", rank)
                .replace("%pkit%", pkit)
                .replace("%ping%", String.valueOf(p.getPing()));
    }

    // ---------------------------------------------------------------- Tab

    /** Tablist neu aufbauen: Header/Footer + nach Rang sortierte Teams mit Prefix. */
    public void refreshTab() {
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        Map<UUID, Integer> weights = new HashMap<>();
        boolean byRank = plugin.getConfig().getBoolean("tab.sort-by-rank", true);
        for (Player p : online) weights.put(p.getUniqueId(), byRank ? plugin.ranks().weight(p) : 0);
        online.sort(Comparator.<Player>comparingInt(p -> -weights.get(p.getUniqueId()))
                .thenComparing(Player::getName, String.CASE_INSENSITIVE_ORDER));

        List<Component> prefixes = new ArrayList<>();
        for (Player p : online) prefixes.add(plugin.ranks().prefix(p));

        for (Player viewer : online) {
            Scoreboard sb = boards.get(viewer.getUniqueId());
            if (sb == null) continue;
            for (int i = 0; i < online.size(); i++) {
                Player target = online.get(i);
                String name = String.format("p%03d", i);
                Team t = sb.getTeam(name);
                if (t == null) t = sb.registerNewTeam(name);
                t.prefix(prefixes.get(i));
                for (String entry : new ArrayList<>(t.getEntries())) {
                    if (!entry.equals(target.getName())) t.removeEntry(entry);
                }
                if (!t.hasEntry(target.getName())) t.addEntry(target.getName());
            }
            for (Team t : new ArrayList<>(sb.getTeams())) {
                String tn = t.getName();
                if (tn.length() == 4 && tn.charAt(0) == 'p') {
                    try {
                        if (Integer.parseInt(tn.substring(1)) >= online.size()) t.unregister();
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            viewer.sendPlayerListHeaderAndFooter(
                    Text.mm(fill(viewer, plugin.getConfig().getString("tab.header", ""))),
                    Text.mm(fill(viewer, plugin.getConfig().getString("tab.footer", ""))));
        }
    }
}
