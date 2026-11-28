package net.schiggypvp.practice;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class KitManager {
    private final SchiggyPractice plugin;
    private final File kitFile;
    private final File customFile;
    private final Map<String, Kit> kits = new LinkedHashMap<>();
    private YamlConfiguration custom;

    public KitManager(SchiggyPractice plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.kitFile = new File(plugin.getDataFolder(), "kits.yml");
        this.customFile = new File(plugin.getDataFolder(), "customkits.yml");
        load();
    }

    public void load() {
        kits.clear();
        YamlConfiguration c = YamlConfiguration.loadConfiguration(kitFile);
        ConfigurationSection sec = c.getConfigurationSection("kits");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection s = sec.getConfigurationSection(key);
                if (s == null) continue;
                Kit k = new Kit(key);
                k.display = s.getString("display", "<white>" + key);
                Material m = Material.matchMaterial(s.getString("icon", "IRON_SWORD"));
                k.icon = m == null ? Material.IRON_SWORD : m;
                k.duel = s.getBoolean("duel", true);
                k.practice = s.getBoolean("practice", false);
                k.ranked = s.getBoolean("ranked", true);
                k.editable = s.getBoolean("editable", true);
                k.build = s.getBoolean("build", false);
                k.hunger = s.getBoolean("hunger", false);
                k.regen = s.getBoolean("regen", true);
                k.noDamage = s.getBoolean("nodamage", false);
                k.waterDeath = s.getBoolean("waterdeath", false);
                k.contents = readItems(s.getList("contents"));
                k.category = s.getString("category", "custom").toLowerCase(Locale.ROOT);
                if (!CATEGORIES.contains(k.category)) k.category = "custom";
                k.description = s.getString("description", "");
                kits.put(key.toLowerCase(Locale.ROOT), k);
            }
        }
        if (!kitFile.exists()) {
            createDefaults();
            save();
        }
        custom = YamlConfiguration.loadConfiguration(customFile);
    }

    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        for (Kit k : kits.values()) {
            String b = "kits." + k.name + ".";
            c.set(b + "display", k.display);
            c.set(b + "icon", k.icon.name());
            c.set(b + "duel", k.duel);
            c.set(b + "practice", k.practice);
            c.set(b + "ranked", k.ranked);
            c.set(b + "editable", k.editable);
            c.set(b + "build", k.build);
            c.set(b + "hunger", k.hunger);
            c.set(b + "regen", k.regen);
            c.set(b + "nodamage", k.noDamage);
            c.set(b + "waterdeath", k.waterDeath);
            c.set(b + "category", k.category);
            c.set(b + "description", k.description);
            c.set(b + "contents", Arrays.asList(k.contents));
        }
        try {
            c.save(kitFile);
        } catch (IOException e) {
            plugin.getLogger().warning("kits.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    private void saveCustom() {
        try {
            custom.save(customFile);
        } catch (IOException e) {
            plugin.getLogger().warning("customkits.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- Zugriff

    public Kit get(String name) { return name == null ? null : kits.get(name.toLowerCase(Locale.ROOT)); }

    public Collection<Kit> all() { return kits.values(); }

    public void put(Kit k) {
        kits.put(k.name.toLowerCase(Locale.ROOT), k);
        save();
    }

    public boolean remove(String name) {
        boolean r = kits.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (r) save();
        return r;
    }

    public List<Kit> duelKits(boolean ranked) {
        List<Kit> out = new ArrayList<>();
        for (Kit k : kits.values()) if (k.duel && (!ranked || k.ranked)) out.add(k);
        return out;
    }

    public List<Kit> practiceKits() {
        List<Kit> out = new ArrayList<>();
        for (Kit k : kits.values()) if (k.practice) out.add(k);
        return out;
    }

    // ---------------------------------------------------------------- Kategorien / Standard-Kits

    public static final List<String> CATEGORIES = List.of("mctiers", "subtiers", "custom");

    public List<Kit> kitsOf(String category) {
        List<Kit> out = new ArrayList<>();
        for (Kit k : kits.values()) if (k.duel && k.category.equals(category)) out.add(k);
        return out;
    }

    /** Ein Kit ist erst benutzbar, wenn es mindestens ein Item enthaelt. */
    public static boolean ready(Kit k) {
        for (ItemStack it : k.contents) if (it != null && !it.getType().isAir()) return true;
        return false;
    }

    private void def(String name, String display, Material icon, String desc, boolean build, boolean hunger, boolean regen) {
        Kit k = new Kit(name);
        k.display = display;
        k.icon = icon;
        k.description = desc;
        k.category = "mctiers";
        k.duel = true;
        k.practice = false;
        k.ranked = true;
        k.build = build;
        k.hunger = hunger;
        k.regen = regen;
        kits.put(name, k);
    }

    /**
     * Legt die Kit-STRUKTUREN an (Name, Icon, Beschreibung, Regeln). Die tatsaechlichen Items
     * stellst du selbst ein: Inventar ausruesten, dann /kit update [name]. Bis dahin sind die Kits
     * in den Menues als "Noch nicht eingerichtet" markiert. Die Regeln sind Vorschlaege (/kit rule ...).
     */
    private void createDefaults() {
        def("sword", "<aqua>Sword", Material.DIAMOND_SWORD, "Reines Schwert-Duell.", false, false, true);
        def("axe", "<aqua>Axe", Material.DIAMOND_AXE, "Axt-Duell.", false, false, true);
        def("uhc", "<aqua>UHC", Material.GOLDEN_APPLE, "UHC-Regeln: keine natuerliche Regeneration.", true, true, false);
        def("crystal", "<aqua>Crystal", Material.END_CRYSTAL, "Crystal-PvP mit Obsidian und Crystals.", true, false, true);
        def("netherite_pot", "<aqua>Netherite Pot", Material.SPLASH_POTION, "Netherite-Ausruestung mit Traenken.", false, false, true);
        def("diamond_pot", "<aqua>Diamond Pot", Material.POTION, "Diamant-Ausruestung mit Traenken.", false, false, true);
        def("smp", "<aqua>SMP", Material.NETHERITE_CHESTPLATE, "SMP-Kampf mit Hunger.", true, true, true);
        def("mace", "<aqua>Mace", Material.MACE, "Kampf mit der Mace.", false, false, true);
        def("shield", "<aqua>Shield", Material.SHIELD, "Schild-Duell.", false, false, true);
        def("nethpot", "<aqua>NethPot", Material.NETHERITE_INGOT, "NethPot-Variante.", false, false, true);
    }

    // ---------------------------------------------------------------- Anwenden

    public static ItemStack[] readItems(List<?> list) {
        ItemStack[] arr = new ItemStack[41];
        if (list == null) return arr;
        for (int i = 0; i < list.size() && i < arr.length; i++) {
            Object o = list.get(i);
            if (o instanceof ItemStack is) arr[i] = is;
        }
        return arr;
    }

    public static ItemStack[] copy(ItemStack[] src) {
        ItemStack[] out = new ItemStack[src.length];
        for (int i = 0; i < src.length; i++) out[i] = src[i] == null ? null : src[i].clone();
        return out;
    }

    /** Kit-Anordnung des Spielers (eigene Anordnung, falls vorhanden). */
    public ItemStack[] layout(Player p, Kit k) {
        if (!k.editable) return k.contents;
        List<?> l = custom.getList(p.getUniqueId() + "." + k.name);
        if (l == null) return k.contents;
        ItemStack[] arr = readItems(l);
        return sameTotals(arr, k.contents) ? arr : k.contents;
    }

    public void apply(Player p, Kit k) {
        p.getInventory().setContents(copy(layout(p, k)));
    }

    public void saveLayout(Player p, Kit k, ItemStack[] arr) {
        custom.set(p.getUniqueId() + "." + k.name, Arrays.asList(copy(arr)));
        saveCustom();
    }

    public void resetLayout(Player p, Kit k) {
        custom.set(p.getUniqueId() + "." + k.name, null);
        saveCustom();
    }

    /** Verhindert Betrug: eigene Anordnung muss exakt dieselben Items enthalten. */
    public boolean sameTotals(ItemStack[] a, ItemStack[] b) {
        return totals(a).equals(totals(b));
    }

    private Map<Material, Integer> totals(ItemStack[] arr) {
        Map<Material, Integer> m = new EnumMap<>(Material.class);
        for (ItemStack it : arr) if (it != null && !it.getType().isAir()) m.merge(it.getType(), it.getAmount(), Integer::sum);
        return m;
    }
}
