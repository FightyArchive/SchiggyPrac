package net.schiggypvp.practice;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Ranginfos ueber LuckPerms (Prefix, Gewicht, Party-Groesse). Funktioniert auch ohne LuckPerms. */
public final class RankService {
    private final SchiggyPractice plugin;
    private LuckPermsHook hook;
    private volatile boolean refreshQueued;

    public RankService(SchiggyPractice plugin) {
        this.plugin = plugin;
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            try {
                hook = new LuckPermsHook();
                hook.subscribe(plugin, this::scheduleTabRefresh);
                plugin.getLogger().info("LuckPerms gefunden - Raenge aktiv.");
            } catch (Throwable t) {
                plugin.getLogger().warning("LuckPerms-Anbindung fehlgeschlagen: " + t.getMessage());
            }
        }
    }

    public boolean hasLuckPerms() { return hook != null; }

    /** Tab nach einer Rang-Aenderung kurz verzoegert neu aufbauen (mehrere Events werden gebuendelt). */
    private void scheduleTabRefresh() {
        if (refreshQueued) return;
        refreshQueued = true;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            refreshQueued = false;
            if (plugin.board() != null) plugin.board().refreshTab();
        }, 10L);
    }

    /** Prefix inkl. Leerzeichen am Ende (leer, wenn keiner gesetzt ist). */
    public Component prefix(Player p) {
        if (hook == null) return Component.empty();
        try {
            String s = hook.prefix(p);
            return s == null ? Component.empty() : Text.legacy(s);
        } catch (Throwable t) {
            return Component.empty();
        }
    }

    public int weight(Player p) {
        if (hook == null) return 0;
        try {
            return hook.weight(p);
        } catch (Throwable t) {
            return 0;
        }
    }

    public String group(Player p) {
        if (hook == null) return "default";
        try {
            return hook.group(p);
        } catch (Throwable t) {
            return "default";
        }
    }

    /** Maximale Party-Groesse: LuckPerms-Meta "party-size", Permission schiggy.party.size.N oder Standard. */
    public int partySize(Player p) {
        int def = plugin.getConfig().getInt("party.default-size", 4);
        int max = plugin.getConfig().getInt("party.max-size", 20);
        int best = def;
        if (hook != null) {
            try {
                best = Math.max(best, hook.metaInt(p, "party-size", def));
            } catch (Throwable ignored) {
            }
        }
        for (int n = max; n > best; n--) {
            if (p.hasPermission("schiggy.party.size." + n)) {
                best = n;
                break;
            }
        }
        return Math.min(best, max);
    }
}
