package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /sus: Liste von Spielern mit Cheat-Flags.
 * Flags kommen entweder von den eingebauten Mini-Checks (SusChecks) oder von deinem Anticheat:
 *   Java:    plugin.sus().flag(uuid, name, "KillAura", 1.0, "info")
 *   Befehl:  /susflag [Spieler] [Check] [VL] [Info]   (z.B. als Punishment-Command im Anticheat)
 */
public final class SusManager {
    public static final class Flag {
        public final UUID id;
        public String name;
        public double vl;
        public int count;
        public long last;
        public final LinkedList<String> log = new LinkedList<>();

        Flag(UUID id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private final SchiggyPractice plugin;
    private final Map<UUID, Flag> flags = new ConcurrentHashMap<>();
    private final Set<UUID> alertsOff = ConcurrentHashMap.newKeySet();

    public SusManager(SchiggyPractice plugin) {
        this.plugin = plugin;
        // alle 60s: Flags abklingen lassen / alte entfernen
        Bukkit.getScheduler().runTaskTimer(plugin, this::decay, 1200L, 1200L);
    }

    public void flag(Player p, String check, double vl, String info) {
        flag(p.getUniqueId(), p.getName(), check, vl, info);
    }

    public void flag(UUID id, String name, String check, double vl, String info) {
        Flag f = flags.computeIfAbsent(id, k -> new Flag(id, name));
        f.name = name;
        f.vl += vl;
        f.count++;
        f.last = System.currentTimeMillis();
        String entry = check + (info == null || info.isEmpty() ? "" : " (" + info + ")");
        f.log.addFirst(entry);
        while (f.log.size() > 15) f.log.removeLast();

        String msg = Text.PREFIX + "<red>[!] <white>" + name + " <gray>flaggt <yellow>" + Text.escape(check)
                + " <gray>(VL <red>" + String.format("%.1f", f.vl) + "<gray>)"
                + (info == null || info.isEmpty() ? "" : " <dark_gray>" + Text.escape(info))
                + " <click:run_command:'/sus tp " + name + "'><aqua>[TP]</click>";
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("schiggy.sus.alerts") && !alertsOff.contains(staff.getUniqueId())) {
                staff.sendMessage(Text.mm(msg));
            }
        }
    }

    public boolean toggleAlerts(Player p) {
        if (alertsOff.remove(p.getUniqueId())) return true;
        alertsOff.add(p.getUniqueId());
        return false;
    }

    public void clear(UUID id) { flags.remove(id); }

    public void clearAll() { flags.clear(); }

    private void decay() {
        long expire = plugin.getConfig().getLong("sus.expire-minutes", 30) * 60_000L;
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<UUID, Flag>> it = flags.entrySet().iterator(); it.hasNext(); ) {
            Flag f = it.next().getValue();
            f.vl = Math.max(0, f.vl * 0.95 - 0.1);
            if (now - f.last > expire) it.remove();
        }
    }

    // ---------------------------------------------------------------- GUI

    public void openGui(Player staff) {
        List<Flag> list = new ArrayList<>(flags.values());
        list.sort(Comparator.comparingDouble((Flag f) -> f.vl).reversed());

        SimpleGui gui = new SimpleGui(6, "<red>Sus-Liste <dark_gray>(" + list.size() + ")");
        int slot = 0;
        for (Flag f : list) {
            if (slot >= 45) break;
            OfflinePlayer op = Bukkit.getOfflinePlayer(f.id);
            long ago = (System.currentTimeMillis() - f.last) / 1000;
            List<String> lore = new ArrayList<>();
            lore.add("<gray>Status: " + (op.isOnline() ? "<green>online" : "<red>offline"));
            lore.add("<gray>VL: <red>" + String.format("%.1f", f.vl) + " <dark_gray>| <gray>Flags: <white>" + f.count);
            lore.add("<gray>Zuletzt: <white>vor " + (ago < 120 ? ago + "s" : (ago / 60) + "min"));
            int shown = 0;
            for (String s : f.log) {
                if (shown++ >= 4) break;
                lore.add("<dark_gray>- <gray>" + Text.escape(s));
            }
            lore.add("");
            lore.add("<yellow>Linksklick: <white>Teleport");
            lore.add("<yellow>Rechtsklick: <white>Log im Chat");
            lore.add("<yellow>Shift+Links: <white>Flags loeschen");
            gui.set(slot++, ItemBuilder.head(op, "<red>" + f.name, lore.toArray(new String[0])),
                    (p, click) -> onClick(p, f, click));
        }
        if (list.isEmpty()) {
            gui.set(22, ItemBuilder.of(Material.LIME_DYE, "<green>Keine verdaechtigen Spieler", "<gray>Alles ruhig."), null);
        }
        gui.set(49, ItemBuilder.of(Material.CLOCK, "<yellow>Aktualisieren"), (p, c) -> openGui(p));
        gui.set(53, ItemBuilder.of(Material.BARRIER, "<red>Alle Flags loeschen", "<gray>Shift-Klick"), (p, c) -> {
            if (c.isShiftClick()) {
                clearAll();
                openGui(p);
            }
        });
        gui.open(staff);
    }

    private void onClick(Player staff, Flag f, ClickType click) {
        switch (click) {
            case SHIFT_LEFT -> {
                flags.remove(f.id);
                Text.send(staff, "<gray>Flags von <white>" + f.name + "<gray> geloescht.");
                openGui(staff);
            }
            case RIGHT, SHIFT_RIGHT -> {
                staff.closeInventory();
                Text.raw(staff, "<red>━━ Flag-Log von " + f.name + " ━━");
                for (String s : f.log) Text.raw(staff, "<dark_gray>- <gray>" + Text.escape(s));
            }
            default -> teleport(staff, f.name);
        }
    }

    public void teleport(Player staff, String name) {
        Player t = Bukkit.getPlayerExact(name);
        if (t == null) {
            Text.send(staff, "<red>" + Text.escape(name) + " ist nicht online.");
            return;
        }
        staff.closeInventory();
        staff.teleport(t.getLocation());
        Text.send(staff, "<green>Teleportiert zu <white>" + t.getName() + "<green>.");
    }
}
