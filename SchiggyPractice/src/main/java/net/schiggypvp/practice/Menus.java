package net.schiggypvp.practice;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Alle Menues im dunklen Stil mit blauen/cyanfarbenen Akzenten. */
public final class Menus {
    private static final Material FILLER = Material.BLACK_STAINED_GLASS_PANE;

    private final SchiggyPractice plugin;

    public Menus(SchiggyPractice plugin) { this.plugin = plugin; }

    private static String catName(String c) {
        return switch (c) {
            case "mctiers" -> "MCTiers";
            case "subtiers" -> "Subtiers";
            default -> "Custom";
        };
    }

    // ---------------------------------------------------------------- Einstiege

    public void queueMenu(Player p, boolean ranked) {
        if (!plugin.state().is(p, Mode.LOBBY)) {
            Text.send(p, "<red>Das geht gerade nicht.");
            return;
        }
        categoryMenu(p, ranked ? "Ranked Queue" : "Unranked Queue",
                k -> k.duel && (!ranked || k.ranked),
                (pl, k) -> plugin.queue().join(pl, k, ranked));
    }

    public void duelKitMenu(Player p, Player target) {
        categoryMenu(p, "Duell gegen " + target.getName(), k -> k.duel,
                (pl, k) -> arenaMenu(pl, k, arena -> {
                    if (!target.isOnline()) {
                        Text.send(pl, "<red>Der Spieler ist nicht mehr online.");
                        return;
                    }
                    plugin.duels().request(pl, target, k, arena);
                }));
    }

    public void editorMenu(Player p) {
        if (!plugin.state().is(p, Mode.LOBBY)) {
            Text.send(p, "<red>Das geht gerade nicht.");
            return;
        }
        categoryMenu(p, "Kit-Editor", k -> k.duel && k.editable,
                (pl, k) -> plugin.editor().start(pl, k));
    }

    // ---------------------------------------------------------------- Kategorien

    public void categoryMenu(Player p, String title, Predicate<Kit> filter, BiConsumer<Player, Kit> onSelect) {
        SimpleGui gui = new SimpleGui(3, "<dark_gray>" + title);
        int[] slots = {11, 13, 15};
        Material[] icons = {Material.DIAMOND_SWORD, Material.IRON_SWORD, Material.ANVIL};
        String[] colors = {"<aqua>", "<#00c6ff>", "<blue>"};
        for (int i = 0; i < 3; i++) {
            String cat = KitManager.CATEGORIES.get(i);
            long n = plugin.kits().kitsOf(cat).stream().filter(filter).count();
            gui.set(slots[i], ItemBuilder.of(icons[i], colors[i] + "<bold>" + catName(cat),
                            "<gray>Kits: <white>" + n, "", "<aqua>Klicken zum Oeffnen"),
                    (pl, c) -> kitMenu(pl, cat, title, filter, onSelect));
        }
        gui.fill(FILLER);
        gui.open(p);
    }

    private void kitMenu(Player p, String cat, String title, Predicate<Kit> filter, BiConsumer<Player, Kit> onSelect) {
        List<Kit> list = new ArrayList<>();
        for (Kit k : plugin.kits().kitsOf(cat)) if (filter.test(k)) list.add(k);

        int rows = Math.min(6, Math.max(2, (list.size() + 8) / 9 + 1));
        SimpleGui gui = new SimpleGui(rows, "<dark_gray>" + title + " <dark_aqua>» <aqua>" + catName(cat));
        for (int i = 0; i < list.size() && i < (rows - 1) * 9; i++) {
            Kit k = list.get(i);
            boolean ready = KitManager.ready(k);
            int[] st = plugin.stats().kitStats(p.getUniqueId(), k.name);

            List<String> lore = new ArrayList<>();
            if (!k.description.isEmpty()) lore.add("<gray>" + Text.escape(k.description));
            lore.add("");
            lore.add("<gray>Elo: <aqua>" + plugin.stats().elo(p.getUniqueId(), k.name));
            lore.add("<gray>Siege: <white>" + st[0] + " <dark_gray>| <gray>Niederlagen: <white>" + st[1]);
            lore.add("<gray>Winstreak: <white>" + st[2] + " <dark_gray>(Best: " + st[3] + ")");
            lore.add("");
            lore.add(ready ? "<aqua>Klicken zum Auswaehlen" : "<red>Noch nicht eingerichtet");

            BiConsumer<Player, ClickType> action = null;
            if (ready) {
                action = (pl, c) -> {
                    pl.closeInventory();
                    onSelect.accept(pl, k);
                };
            }
            gui.set(i, ItemBuilder.of(k.icon, k.display, lore.toArray(new String[0])), action);
        }
        gui.set(rows * 9 - 5, ItemBuilder.of(Material.ARROW, "<gray>Zurueck"),
                (pl, c) -> categoryMenu(pl, title, filter, onSelect));
        gui.fill(FILLER);
        gui.open(p);
    }

    // ---------------------------------------------------------------- Arena-Auswahl

    /** onPick bekommt den Arena-Namen oder null (zufaellig). */
    public void arenaMenu(Player p, Kit kit, Consumer<String> onPick) {
        List<Arena> list = new ArrayList<>();
        for (Arena a : plugin.arenas().all()) if (a.complete() && a.allows(kit)) list.add(a);
        if (list.isEmpty()) {
            Text.send(p, "<red>Fuer dieses Kit ist keine Arena eingerichtet.");
            return;
        }
        int free = 0;
        for (Arena a : list) if (!a.inUse) free++;

        int rows = Math.min(6, Math.max(1, (list.size() + 9) / 9));
        SimpleGui gui = new SimpleGui(rows, "<dark_gray>Arena waehlen <dark_aqua>» <aqua>" + free + "/" + list.size() + " frei");
        gui.set(0, ItemBuilder.of(Material.ENDER_EYE, "<aqua><bold>Zufaellige Arena",
                "<gray>Eine freie Arena wird gewaehlt"), (pl, c) -> {
            pl.closeInventory();
            onPick.accept(null);
        });
        for (int i = 0; i < list.size() && i + 1 < rows * 9; i++) {
            Arena a = list.get(i);
            BiConsumer<Player, ClickType> action = null;
            if (!a.inUse) {
                action = (pl, c) -> {
                    pl.closeInventory();
                    onPick.accept(a.name);
                };
            }
            gui.set(i + 1, ItemBuilder.of(a.inUse ? Material.RED_CONCRETE : Material.CYAN_CONCRETE,
                    (a.inUse ? "<red>" : "<aqua>") + a.name,
                    a.inUse ? "<red>Belegt" : "<green>Frei",
                    a.kits.isEmpty() ? "<gray>Alle Kits" : "<gray>Kits: <white>" + String.join(", ", a.kits)), action);
        }
        gui.fill(FILLER);
        gui.open(p);
    }

    // ---------------------------------------------------------------- Admin: Arenen & Modi

    /** Uebersicht aller Arenen; Klick oeffnet die Modus-Auswahl. */
    public void arenaAdminMenu(Player p) {
        List<Arena> list = new ArrayList<>(plugin.arenas().all());
        if (list.isEmpty()) {
            Text.send(p, "<red>Es gibt noch keine Arenen. <gray>(/arena create [Name])");
            return;
        }
        int rows = Math.min(6, Math.max(1, (list.size() + 8) / 9));
        SimpleGui gui = new SimpleGui(rows, "<dark_gray>Arenen <dark_aqua>» <aqua>" + plugin.arenas().usage() + " belegt");
        for (int i = 0; i < list.size() && i < rows * 9; i++) {
            Arena a = list.get(i);
            Material icon = !a.complete() ? Material.GRAY_CONCRETE : (a.inUse ? Material.RED_CONCRETE : Material.CYAN_CONCRETE);
            String status = !a.complete() ? "<red>Unvollstaendig" : (a.inUse ? "<red>Belegt" : "<green>Frei");
            gui.set(i, ItemBuilder.of(icon, "<aqua>" + a.name, status,
                            "<gray>Modi: <white>" + (a.kits.isEmpty() ? "alle" : String.join(", ", a.kits)),
                            "", "<aqua>Klicken: Modi waehlen"),
                    (pl, c) -> arenaModesMenu(pl, a));
        }
        gui.fill(FILLER);
        gui.open(p);
    }

    /** Admin waehlt, fuer welche Modi (Kits) eine Arena benutzt werden darf. Leer = alle Modi. */
    public void arenaModesMenu(Player p, Arena a) {
        List<Kit> kits = new ArrayList<>();
        for (String cat : KitManager.CATEGORIES) kits.addAll(plugin.kits().kitsOf(cat));

        SimpleGui gui = new SimpleGui(6, "<dark_gray>Modi <dark_aqua>» <aqua>" + a.name);
        for (int i = 0; i < kits.size() && i < 45; i++) {
            Kit k = kits.get(i);
            boolean on = a.allows(k);
            gui.set(i, ItemBuilder.of(k.icon, k.display, on ? "<green>Erlaubt" : "<red>Nicht erlaubt",
                            "<gray>Kategorie: <white>" + catName(k.category), "", "<aqua>Klicken zum Umschalten"),
                    (pl, c) -> {
                        toggleMode(pl, a, k, kits);
                        arenaModesMenu(pl, a);
                    });
        }
        gui.set(45, ItemBuilder.of(Material.ARROW, "<gray>Zurueck"), (pl, c) -> arenaAdminMenu(pl));
        gui.set(47, ItemBuilder.of(Material.NETHER_STAR, "<aqua><bold>Alle Modi",
                "<gray>Jedes Kit darf diese Arena nutzen"), (pl, c) -> {
            a.kits.clear();
            plugin.arenas().save();
            arenaModesMenu(pl, a);
        });
        Material[] icons = {Material.DIAMOND_SWORD, Material.IRON_SWORD, Material.ANVIL};
        for (int j = 0; j < 3; j++) {
            String cat = KitManager.CATEGORIES.get(j);
            gui.set(49 + j, ItemBuilder.of(icons[j], "<aqua>Nur " + catName(cat),
                    "<gray>Nur Kits dieser Kategorie erlauben"), (pl, c) -> {
                List<Kit> inCat = plugin.kits().kitsOf(cat);
                if (inCat.isEmpty()) {
                    Text.send(pl, "<red>In dieser Kategorie gibt es noch keine Kits.");
                    return;
                }
                a.kits.clear();
                for (Kit k : inCat) a.kits.add(k.name.toLowerCase(Locale.ROOT));
                plugin.arenas().save();
                arenaModesMenu(pl, a);
            });
        }
        gui.fill(FILLER);
        gui.open(p);
    }

    private void toggleMode(Player p, Arena a, Kit k, List<Kit> all) {
        String key = k.name.toLowerCase(Locale.ROOT);
        if (a.kits.isEmpty()) {
            // "alle Modi" -> erst explizite Liste aufbauen
            for (Kit x : all) a.kits.add(x.name.toLowerCase(Locale.ROOT));
        }
        if (a.kits.contains(key)) {
            if (a.kits.size() == 1) {
                Text.send(p, "<red>Mindestens ein Modus muss erlaubt bleiben. <gray>(Oder 'Alle Modi' waehlen)");
                return;
            }
            a.kits.remove(key);
        } else {
            a.kits.add(key);
        }
        boolean everything = true;
        for (Kit x : all) if (!a.kits.contains(x.name.toLowerCase(Locale.ROOT))) everything = false;
        if (everything) a.kits.clear();
        plugin.arenas().save();
    }
}
