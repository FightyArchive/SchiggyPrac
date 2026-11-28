package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** /vanish: Staff ist fuer normale Spieler unsichtbar (auch in der Tablist). */
public final class VanishManager {
    public static final String SEE_PERMISSION = "schiggy.staff.vanish.see";

    private final SchiggyPractice plugin;
    private final Set<UUID> vanished = new HashSet<>();

    public VanishManager(SchiggyPractice plugin) { this.plugin = plugin; }

    public boolean isVanished(Player p) { return vanished.contains(p.getUniqueId()); }

    public int count() { return vanished.size(); }

    /** Gibt true zurueck, wenn der Spieler jetzt unsichtbar ist. */
    public boolean toggle(Player p) {
        if (vanished.remove(p.getUniqueId())) {
            for (Player o : Bukkit.getOnlinePlayers()) o.showPlayer(plugin, p);
            return false;
        }
        vanished.add(p.getUniqueId());
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (!o.equals(p) && !o.hasPermission(SEE_PERMISSION)) o.hidePlayer(plugin, p);
        }
        return true;
    }

    /** Neu beigetretene Spieler duerfen vanished Staff nicht sehen. */
    public void applyOnJoin(Player joiner) {
        if (joiner.hasPermission(SEE_PERMISSION)) return;
        for (UUID id : vanished) {
            Player v = Bukkit.getPlayer(id);
            if (v != null) joiner.hidePlayer(plugin, v);
        }
    }

    public void remove(Player p) { vanished.remove(p.getUniqueId()); }
}
