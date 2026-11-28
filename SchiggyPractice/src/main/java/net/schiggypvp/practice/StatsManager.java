package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class StatsManager {
    public static final class PS {
        public String name = "";
        public int kills, deaths, wins, losses, pracKills, pracDeaths, bestStreak;
        public final Map<String, Integer> elo = new HashMap<>();
        /** Aktuelle und beste Winstreak ueber alle Duelle. */
        public int streak, bestWinstreak;
        /** Pro Kit: {Siege, Niederlagen, Winstreak, beste Winstreak}. */
        public final Map<String, int[]> kit = new HashMap<>();
    }

    private final SchiggyPractice plugin;
    private final File file;
    private final Map<UUID, PS> map = new HashMap<>();

    public StatsManager(SchiggyPractice plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "stats.yml");
        load();
    }

    private void load() {
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        for (String key : c.getKeys(false)) {
            ConfigurationSection s = c.getConfigurationSection(key);
            if (s == null) continue;
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            PS ps = new PS();
            ps.name = s.getString("name", "");
            ps.kills = s.getInt("kills");
            ps.deaths = s.getInt("deaths");
            ps.wins = s.getInt("wins");
            ps.losses = s.getInt("losses");
            ps.pracKills = s.getInt("pracKills");
            ps.pracDeaths = s.getInt("pracDeaths");
            ps.bestStreak = s.getInt("bestStreak");
            ps.streak = s.getInt("streak");
            ps.bestWinstreak = s.getInt("bestWinstreak");
            ConfigurationSection ks = s.getConfigurationSection("kits");
            if (ks != null) {
                for (String k : ks.getKeys(false)) {
                    List<Integer> l = ks.getIntegerList(k);
                    if (l.size() >= 4) ps.kit.put(k, new int[]{l.get(0), l.get(1), l.get(2), l.get(3)});
                }
            }
            ConfigurationSection e = s.getConfigurationSection("elo");
            if (e != null) for (String k : e.getKeys(false)) ps.elo.put(k, e.getInt(k));
            map.put(id, ps);
        }
    }

    private String serialize() {
        YamlConfiguration c = new YamlConfiguration();
        for (Map.Entry<UUID, PS> en : map.entrySet()) {
            PS p = en.getValue();
            String b = en.getKey() + ".";
            c.set(b + "name", p.name);
            c.set(b + "kills", p.kills);
            c.set(b + "deaths", p.deaths);
            c.set(b + "wins", p.wins);
            c.set(b + "losses", p.losses);
            c.set(b + "pracKills", p.pracKills);
            c.set(b + "pracDeaths", p.pracDeaths);
            c.set(b + "bestStreak", p.bestStreak);
            c.set(b + "streak", p.streak);
            c.set(b + "bestWinstreak", p.bestWinstreak);
            for (Map.Entry<String, int[]> ke : p.kit.entrySet()) {
                int[] v = ke.getValue();
                c.set(b + "kits." + ke.getKey(), Arrays.asList(v[0], v[1], v[2], v[3]));
            }
            for (Map.Entry<String, Integer> e : p.elo.entrySet()) c.set(b + "elo." + e.getKey(), e.getValue());
        }
        return c.saveToString();
    }

    public void save() {
        try {
            Files.writeString(file.toPath(), serialize(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().warning("stats.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    public void saveAsync() {
        String data = serialize();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                Files.writeString(file.toPath(), data, StandardCharsets.UTF_8);
            } catch (IOException e) {
                plugin.getLogger().warning("stats.yml konnte nicht gespeichert werden: " + e.getMessage());
            }
        });
    }

    // ---------------------------------------------------------------- Zugriff

    public PS get(UUID id) { return map.computeIfAbsent(id, k -> new PS()); }

    public PS get(Player p) {
        PS s = get(p.getUniqueId());
        s.name = p.getName();
        return s;
    }

    public String name(UUID id) {
        PS s = map.get(id);
        if (s != null && !s.name.isEmpty()) return s.name;
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? "?" : n;
    }

    public int startElo() { return plugin.getConfig().getInt("elo.start", 1000); }

    public int elo(UUID id, String kit) { return get(id).elo.getOrDefault(kit.toLowerCase(Locale.ROOT), startElo()); }

    public void setElo(UUID id, String kit, int value) { get(id).elo.put(kit.toLowerCase(Locale.ROOT), value); }

    public int avgElo(UUID id) {
        PS s = get(id);
        if (s.elo.isEmpty()) return startElo();
        int sum = 0;
        for (int v : s.elo.values()) sum += v;
        return sum / s.elo.size();
    }

    /** {Siege, Niederlagen, Winstreak, beste Winstreak} fuer ein Kit. */
    public int[] kitStats(UUID id, String kit) {
        return get(id).kit.computeIfAbsent(kit.toLowerCase(Locale.ROOT), k -> new int[4]);
    }

    public void recordWin(UUID id, String kit) {
        PS s = get(id);
        s.wins++;
        s.streak++;
        if (s.streak > s.bestWinstreak) s.bestWinstreak = s.streak;
        int[] k = kitStats(id, kit);
        k[0]++;
        k[2]++;
        if (k[2] > k[3]) k[3] = k[2];
    }

    public void recordLoss(UUID id, String kit) {
        PS s = get(id);
        s.losses++;
        s.streak = 0;
        int[] k = kitStats(id, kit);
        k[1]++;
        k[2] = 0;
    }

    public void addKill(Player p) { get(p).kills++; }

    public void addDeath(Player p) { get(p).deaths++; }

    public UUID find(String name) {
        for (Map.Entry<UUID, PS> e : map.entrySet()) if (e.getValue().name.equalsIgnoreCase(name)) return e.getKey();
        return null;
    }

    // ---------------------------------------------------------------- Anzeige

    public void show(CommandSender to, String name) {
        UUID id = find(name);
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) id = online.getUniqueId();
        if (id == null) {
            Text.send(to, "<red>Keine Statistiken fuer <white>" + Text.escape(name) + "<red> gefunden.");
            return;
        }
        PS s = get(id);
        double kd = s.deaths == 0 ? s.kills : Math.round(100.0 * s.kills / s.deaths) / 100.0;
        Text.raw(to, "<gradient:#00c6ff:#0072ff><bold>━━ Stats von " + name(id) + " ━━");
        Text.raw(to, "<gray>Duelle: <green>" + s.wins + " Siege <gray>/ <red>" + s.losses + " Niederlagen");
        Text.raw(to, "<gray>Winstreak: <aqua>" + s.streak + " <gray>(Best: <aqua>" + s.bestWinstreak + "<gray>)");
        Text.raw(to, "<gray>Kills: <green>" + s.kills + " <gray>Deaths: <red>" + s.deaths + " <gray>K/D: <yellow>" + kd);
        Text.raw(to, "<gray>Practice: <green>" + s.pracKills + " Kills <gray>/ <red>" + s.pracDeaths
                + " Deaths <gray>(Beste Streak: <yellow>" + s.bestStreak + "<gray>)");
        if (!s.elo.isEmpty()) {
            StringBuilder sb = new StringBuilder("<gray>Elo: ");
            for (Map.Entry<String, Integer> e : s.elo.entrySet()) {
                sb.append("<white>").append(e.getKey()).append(" <yellow>").append(e.getValue()).append("<gray>, ");
            }
            Text.raw(to, sb.substring(0, sb.length() - 2));
        }
    }

    /** Top-10. kind: kills, wins, practice oder elo:&lt;kit&gt; */
    public void leaderboard(CommandSender to, String kind) {
        List<Map.Entry<UUID, Integer>> list = new ArrayList<>();
        String title;
        for (Map.Entry<UUID, PS> e : map.entrySet()) {
            PS s = e.getValue();
            int v;
            if (kind.startsWith("elo:")) {
                Integer x = s.elo.get(kind.substring(4));
                if (x == null) continue;
                v = x;
            } else if (kind.equals("elo")) {
                if (s.elo.isEmpty()) continue;
                v = avgElo(e.getKey());
            } else if (kind.equals("winstreak")) v = s.bestWinstreak;
            else if (kind.equals("wins")) v = s.wins;
            else if (kind.equals("practice")) v = s.pracKills;
            else v = s.kills;
            list.add(Map.entry(e.getKey(), v));
        }
        list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        title = kind.startsWith("elo:") ? "Elo " + kind.substring(4) : kind;
        Text.raw(to, "<gradient:#00c6ff:#0072ff><bold>━━ Top 10 - " + title + " ━━");
        if (list.isEmpty()) Text.raw(to, "<gray>Noch keine Daten.");
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            Map.Entry<UUID, Integer> e = list.get(i);
            Text.raw(to, "<yellow>#" + (i + 1) + " <white>" + name(e.getKey()) + " <dark_gray>- <green>" + e.getValue());
        }
    }
}
