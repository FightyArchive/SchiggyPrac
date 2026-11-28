package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class QueueManager {
    public record Key(String kit, boolean ranked) {}

    private static final class Entry {
        final UUID id;
        final Key key;
        final long since = System.currentTimeMillis();

        Entry(UUID id, Key key) {
            this.id = id;
            this.key = key;
        }
    }

    private final SchiggyPractice plugin;
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public QueueManager(SchiggyPractice plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public boolean inQueue(Player p) { return entries.containsKey(p.getUniqueId()); }

    public Key key(Player p) {
        Entry e = entries.get(p.getUniqueId());
        return e == null ? null : e.key;
    }

    public long waitedSeconds(Player p) {
        Entry e = entries.get(p.getUniqueId());
        return e == null ? 0 : (System.currentTimeMillis() - e.since) / 1000;
    }

    public int total() { return entries.size(); }

    public int waiting(String kit, boolean ranked) {
        int n = 0;
        for (Entry e : entries.values()) if (e.key.kit().equals(kit) && e.key.ranked() == ranked) n++;
        return n;
    }

    public int waitingType(boolean ranked) {
        int n = 0;
        for (Entry e : entries.values()) if (e.key.ranked() == ranked) n++;
        return n;
    }

    public void join(Player p, Kit kit, boolean ranked) {
        if (!plugin.state().is(p, Mode.LOBBY)) {
            Text.send(p, "<red>Du kannst gerade keiner Queue beitreten.");
            return;
        }
        if (!KitManager.ready(kit)) {
            Text.send(p, "<red>Dieses Kit ist noch nicht eingerichtet.");
            return;
        }
        Party party = plugin.parties().of(p);
        if (party != null && party.size() > 1) {
            Text.send(p, "<red>In einer Party kannst du nicht in die Queue. <gray>Nutze <white>/duel [Spieler]<gray> oder verlasse die Party.");
            return;
        }
        if (plugin.arenas().freeCount() == 0 && plugin.arenas().all().isEmpty()) {
            Text.send(p, "<red>Es sind noch keine Arenen eingerichtet.");
            return;
        }
        if (inQueue(p)) leave(p, false);
        entries.put(p.getUniqueId(), new Entry(p.getUniqueId(), new Key(kit.name, ranked)));
        LobbyItems.queueSlot(p, true);
        Text.send(p, "<green>Du bist in der Queue: " + kit.display + (ranked ? " <gold>(Ranked)" : " <gray>(Unranked)"));
    }

    public void leave(Player p, boolean message) {
        if (drop(p.getUniqueId()) && message) Text.send(p, "<gray>Du hast die Queue verlassen.");
        else if (message) Text.send(p, "<red>Du bist in keiner Queue.");
    }

    private boolean drop(UUID id) {
        boolean r = entries.remove(id) != null;
        if (r) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && plugin.state().is(p, Mode.LOBBY)) LobbyItems.queueSlot(p, false);
        }
        return r;
    }

    private int elo(Entry e) { return plugin.stats().elo(e.id, e.key.kit()); }

    private void tick() {
        long now = System.currentTimeMillis();
        Map<Key, List<Entry>> groups = new LinkedHashMap<>();
        for (Entry e : entries.values()) groups.computeIfAbsent(e.key, k -> new ArrayList<>()).add(e);

        int base = plugin.getConfig().getInt("elo.range-base", 100);
        int perSec = plugin.getConfig().getInt("elo.range-per-second", 10);

        for (Map.Entry<Key, List<Entry>> g : groups.entrySet()) {
            Kit kit = plugin.kits().get(g.getKey().kit());
            if (kit == null) {
                for (Entry e : g.getValue()) drop(e.id);
                continue;
            }
            boolean ranked = g.getKey().ranked();
            List<Entry> list = g.getValue();
            Set<UUID> used = new HashSet<>();

            for (int i = 0; i < list.size(); i++) {
                Entry a = list.get(i);
                if (used.contains(a.id)) continue;
                Entry best = null;
                int bestDiff = Integer.MAX_VALUE;
                for (int j = i + 1; j < list.size(); j++) {
                    Entry b = list.get(j);
                    if (used.contains(b.id)) continue;
                    if (ranked) {
                        int diff = Math.abs(elo(a) - elo(b));
                        long wait = Math.max(now - a.since, now - b.since) / 1000;
                        long allowed = base + wait * perSec;
                        if (diff <= allowed && diff < bestDiff) {
                            best = b;
                            bestDiff = diff;
                        }
                    } else {
                        best = b;
                        break;
                    }
                }
                if (best == null) continue;
                Player pa = Bukkit.getPlayer(a.id);
                Player pb = Bukkit.getPlayer(best.id);
                if (pa == null || pb == null) {
                    if (pa == null) drop(a.id);
                    if (pb == null) drop(best.id);
                    continue;
                }
                drop(a.id);
                drop(best.id);
                Duel d = plugin.duels().start(List.of(pa), List.of(pb), kit, ranked);
                if (d == null) {
                    // keine freie Arena: wieder anstellen (Wartezeit startet neu)
                    entries.put(a.id, new Entry(a.id, a.key));
                    entries.put(best.id, new Entry(best.id, best.key));
                    LobbyItems.queueSlot(pa, true);
                    LobbyItems.queueSlot(pb, true);
                } else {
                    used.add(a.id);
                    used.add(best.id);
                }
            }
        }

        // Actionbar
        for (Entry e : new ArrayList<>(entries.values())) {
            Player p = Bukkit.getPlayer(e.id);
            if (p == null) continue;
            Kit k = plugin.kits().get(e.key.kit());
            String name = k == null ? e.key.kit() : k.display;
            p.sendActionBar(Text.mm("<gray>Queue: " + name + (e.key.ranked() ? " <gold>(Ranked)" : "")
                    + " <dark_gray>| <yellow>" + Text.time((now - e.since) / 1000)));
        }
    }
}
