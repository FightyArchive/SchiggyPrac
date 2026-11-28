package net.schiggypvp.practice;

import net.kyori.adventure.text.Component;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Dauerhafter Strafverlauf (punishments.yml). Mutes und Bans ueberleben Neustarts. */
public final class PunishmentManager {
    public record Reason(String key, String display, String type, long duration) {}

    private static final Pattern DUR = Pattern.compile("(\\d+)([smhdw])");
    private static final Pattern CLIP = Pattern.compile("^https?://[^\\s'\"<>]+$", Pattern.CASE_INSENSITIVE);

    private final SchiggyPractice plugin;
    private final File file;
    private final List<Punishment> all = new ArrayList<>();
    private final Map<UUID, String> ips = new HashMap<>();
    private long nextId = 1;

    public PunishmentManager(SchiggyPractice plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "punishments.yml");
        load();
    }

    // ---------------------------------------------------------------- Speichern

    private void load() {
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        nextId = c.getLong("next-id", 1);
        ConfigurationSection sec = c.getConfigurationSection("entries");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection s = sec.getConfigurationSection(key);
                if (s == null) continue;
                try {
                    String clip = s.getString("clip");
                    if (clip != null && !validClip(clip)) clip = null;
                    Punishment p = new Punishment(Long.parseLong(key), UUID.fromString(s.getString("target", "")),
                            s.getString("name", "?"), s.getString("type", "MUTE"), s.getString("reason", "?"),
                            s.getString("staff", "?"), s.getLong("start"), s.getLong("duration"), clip, s.getString("ip"));
                    p.active = s.getBoolean("active", true);
                    p.removedBy = s.getString("removed-by");
                    p.removedAt = s.getLong("removed-at");
                    all.add(p);
                    nextId = Math.max(nextId, p.id + 1);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        ConfigurationSection is = c.getConfigurationSection("ips");
        if (is != null) {
            for (String key : is.getKeys(false)) {
                try {
                    ips.put(UUID.fromString(key), is.getString(key));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private synchronized void save() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("next-id", nextId);
        for (Punishment p : all) {
            String b = "entries." + p.id + ".";
            c.set(b + "target", p.target.toString());
            c.set(b + "name", p.targetName);
            c.set(b + "type", p.type);
            c.set(b + "reason", p.reason);
            c.set(b + "staff", p.staff);
            c.set(b + "start", p.start);
            c.set(b + "duration", p.duration);
            c.set(b + "clip", p.clip);
            c.set(b + "ip", p.ip);
            c.set(b + "active", p.active);
            c.set(b + "removed-by", p.removedBy);
            c.set(b + "removed-at", p.removedAt);
        }
        for (Map.Entry<UUID, String> e : ips.entrySet()) c.set("ips." + e.getKey(), e.getValue());
        try {
            c.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("punishments.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- Abfragen

    public synchronized Punishment active(UUID id, String type) {
        long now = System.currentTimeMillis();
        for (Punishment p : all) if (p.target.equals(id) && p.type.equals(type) && p.running(now)) return p;
        return null;
    }

    public synchronized Punishment activeBanByIp(String ip) {
        if (ip == null) return null;
        long now = System.currentTimeMillis();
        for (Punishment p : all) if (p.type.equals("BAN") && p.running(now) && ip.equals(p.ip)) return p;
        return null;
    }

    public synchronized List<Punishment> history(UUID id) {
        List<Punishment> out = new ArrayList<>();
        for (Punishment p : all) if (p.target.equals(id)) out.add(p);
        out.sort((a, b) -> Long.compare(b.start, a.start));
        return out;
    }

    public synchronized void rememberIp(UUID id, String ip) {
        if (ip == null || ip.equals(ips.get(id))) return;
        ips.put(id, ip);
        save();
    }

    // ---------------------------------------------------------------- Strafen vergeben / aufheben

    public synchronized Punishment apply(UUID target, String name, Reason r, String staff, String clip) {
        Punishment p = new Punishment(nextId++, target, name, r.type(), r.display(), staff,
                System.currentTimeMillis(), r.duration(), clip, ips.get(target));
        all.add(p);
        save();
        return p;
    }

    /** Hebt aktive Strafen auf (type == null: Ban und Mute). Gibt die Anzahl zurueck. */
    public synchronized int remove(UUID target, String type, String by) {
        long now = System.currentTimeMillis();
        int n = 0;
        for (Punishment p : all) {
            if (!p.target.equals(target) || !p.running(now)) continue;
            if (type != null && !p.type.equals(type)) continue;
            p.active = false;
            p.removedBy = by;
            p.removedAt = now;
            n++;
        }
        if (n > 0) save();
        return n;
    }

    // ---------------------------------------------------------------- Gruende (config.yml)

    public Map<String, Reason> reasons() {
        Map<String, Reason> out = new LinkedHashMap<>();
        ConfigurationSection rs = plugin.getConfig().getConfigurationSection("punishments.reasons");
        if (rs == null) return out;
        for (String key : rs.getKeys(false)) {
            ConfigurationSection s = rs.getConfigurationSection(key);
            if (s == null) continue;
            String type = s.getString("type", "MUTE").toUpperCase(Locale.ROOT);
            if (!type.equals("BAN") && !type.equals("MUTE")) type = "MUTE";
            String k = key.toLowerCase(Locale.ROOT);
            out.put(k, new Reason(k, s.getString("display", key), type, parseDuration(s.getString("duration", "1d"))));
        }
        return out;
    }

    public Reason reason(String input) {
        String key = input.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        return reasons().get(key);
    }

    // ---------------------------------------------------------------- Helfer

    public static boolean validClip(String url) { return url != null && CLIP.matcher(url).matches(); }

    /** "30d", "6h", "1d12h", "perm" -> Millisekunden (-1 = permanent). */
    public static long parseDuration(String s) {
        if (s == null) return 86_400_000L;
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.equals("perm") || t.equals("permanent") || t.equals("-1")) return -1;
        Matcher m = DUR.matcher(t);
        long total = 0;
        boolean any = false;
        while (m.find()) {
            any = true;
            long n = Long.parseLong(m.group(1));
            long unit = switch (m.group(2)) {
                case "s" -> 1000L;
                case "m" -> 60_000L;
                case "h" -> 3_600_000L;
                case "d" -> 86_400_000L;
                default -> 604_800_000L;
            };
            total += n * unit;
        }
        return any ? total : 86_400_000L;
    }

    public static String formatDuration(long ms) {
        if (ms < 0) return "Permanent";
        long s = ms / 1000;
        long d = s / 86400;
        s %= 86400;
        long h = s / 3600;
        s %= 3600;
        long m = s / 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) sb.append(d).append(d == 1 ? " Tag " : " Tage ");
        if (h > 0) sb.append(h).append(h == 1 ? " Stunde " : " Stunden ");
        if (m > 0 && d == 0) sb.append(m).append(" Min ");
        if (sb.length() == 0) sb.append("unter 1 Min");
        return sb.toString().trim();
    }

    /** Kick-/Login-Bildschirm fuer Gebannte. */
    public Component banScreen(Punishment b) {
        long rem = b.remaining(System.currentTimeMillis());
        String appeal = plugin.getConfig().getString("punishments.appeal", "");
        return Text.mm("<aqua><bold>SchiggyPVP</bold>\n\n<red>Du wurdest gebannt.\n\n<gray>Grund: <white>"
                + Text.escape(b.reason) + "\n<gray>Dauer: <white>"
                + (rem < 0 ? "Permanent" : "noch " + formatDuration(rem))
                + "\n<gray>Ban-ID: <white>#" + b.id + (appeal.isEmpty() ? "" : "\n\n<gray>" + Text.escape(appeal)));
    }
}
