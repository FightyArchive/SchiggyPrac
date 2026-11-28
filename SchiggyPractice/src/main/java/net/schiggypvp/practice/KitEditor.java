package net.schiggypvp.practice;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Spieler ordnen ihr Kit selbst an (Hotbar/Inventar). */
public final class KitEditor {
    private final SchiggyPractice plugin;
    private final Map<UUID, Kit> editing = new HashMap<>();

    public KitEditor(SchiggyPractice plugin) { this.plugin = plugin; }

    public boolean isEditing(Player p) { return editing.containsKey(p.getUniqueId()); }

    public void start(Player p, Kit kit) {
        if (!plugin.state().is(p, Mode.LOBBY)) {
            Text.send(p, "<red>Den Kit-Editor kannst du nur in der Lobby benutzen.");
            return;
        }
        plugin.queue().leave(p, false);
        plugin.state().enter(p, Mode.EDITOR);
        StateManager.reset(p);
        plugin.kits().apply(p, kit);
        editing.put(p.getUniqueId(), kit);
        Text.send(p, "<green>Kit-Editor: " + kit.display);
        Text.raw(p, "<gray>Ordne deine Items im Inventar um. Danach:");
        Text.raw(p, "<click:run_command:'/kiteditor save'><green>[Speichern]</click> "
                + "<click:run_command:'/kiteditor reset'><yellow>[Zuruecksetzen]</click> "
                + "<click:run_command:'/kiteditor cancel'><red>[Abbrechen]</click>");
    }

    public void save(Player p) {
        Kit kit = editing.get(p.getUniqueId());
        if (kit == null) {
            Text.send(p, "<red>Du bist nicht im Kit-Editor.");
            return;
        }
        ItemStack[] now = p.getInventory().getContents();
        if (!plugin.kits().sameTotals(now, kit.contents)) {
            Text.send(p, "<red>Du hast Items hinzugefuegt oder entfernt - das ist nicht erlaubt. <gray>(Zuruecksetzen mit /kiteditor reset)");
            return;
        }
        plugin.kits().saveLayout(p, kit, now);
        finish(p);
        Text.send(p, "<green>Deine Anordnung fuer " + kit.display + "<green> wurde gespeichert.");
    }

    public void reset(Player p) {
        Kit kit = editing.get(p.getUniqueId());
        if (kit == null) {
            Text.send(p, "<red>Du bist nicht im Kit-Editor.");
            return;
        }
        plugin.kits().resetLayout(p, kit);
        p.getInventory().setContents(KitManager.copy(kit.contents));
        Text.send(p, "<yellow>Standard-Anordnung wiederhergestellt. <gray>(Mit /kiteditor save beenden)");
    }

    public void cancel(Player p) {
        if (!isEditing(p)) {
            Text.send(p, "<red>Du bist nicht im Kit-Editor.");
            return;
        }
        finish(p);
        Text.send(p, "<gray>Kit-Editor abgebrochen.");
    }

    public void finish(Player p) {
        editing.remove(p.getUniqueId());
        if (plugin.state().is(p, Mode.EDITOR)) plugin.state().restore(p);
    }

    public void handleQuit(Player p) { editing.remove(p.getUniqueId()); }
}
