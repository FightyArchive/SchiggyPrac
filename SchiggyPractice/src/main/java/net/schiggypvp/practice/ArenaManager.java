package net.schiggypvp.practice;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.block.data.BlockData;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Arenen: Jede Arena wird pro Duell genau einmal benutzt. Alle Block-Aenderungen
 * werden mitgeschrieben und nach dem Duell zurueckgesetzt. Fuer viele gleichzeitige
 * Duelle einfach mehrere Arenen (arena1, arena2, ...) an verschiedenen Stellen bauen.
 */
public final class ArenaManager {
    private final SchiggyPractice plugin;
    private final File file;
    private final Map<String, Arena> arenas = new LinkedHashMap<>();

    public ArenaManager(SchiggyPractice plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "arenas.yml");
        load();
    }

    public void load() {
        arenas.clear();
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = c.getConfigurationSection("arenas");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(key);
            if (s == null) continue;
            Arena a = new Arena(key);
            a.pos1 = Locs.parse(s.getString("pos1"));
            a.pos2 = Locs.parse(s.getString("pos2"));
            a.spawn1 = Locs.parse(s.getString("spawn1"));
            a.spawn2 = Locs.parse(s.getString("spawn2"));
            a.spectator = Locs.parse(s.getString("spectator"));
            for (String k : s.getStringList("kits")) a.kits.add(k.toLowerCase(Locale.ROOT));
            arenas.put(key.toLowerCase(Locale.ROOT), a);
        }
    }

    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        for (Arena a : arenas.values()) {
            String b = "arenas." + a.name + ".";
            if (a.pos1 != null) c.set(b + "pos1", Locs.str(a.pos1));
            if (a.pos2 != null) c.set(b + "pos2", Locs.str(a.pos2));
            if (a.spawn1 != null) c.set(b + "spawn1", Locs.str(a.spawn1));
            if (a.spawn2 != null) c.set(b + "spawn2", Locs.str(a.spawn2));
            if (a.spectator != null) c.set(b + "spectator", Locs.str(a.spectator));
            c.set(b + "kits", new ArrayList<>(a.kits));
        }
        try {
            c.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("arenas.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    public Arena get(String name) { return name == null ? null : arenas.get(name.toLowerCase(Locale.ROOT)); }

    public Collection<Arena> all() { return arenas.values(); }

    public Arena create(String name) {
        Arena a = new Arena(name.toLowerCase(Locale.ROOT));
        arenas.put(a.name, a);
        save();
        return a;
    }

    public boolean delete(String name) {
        boolean r = arenas.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (r) save();
        return r;
    }

    public int freeCount() {
        int n = 0;
        for (Arena a : arenas.values()) if (a.complete() && !a.inUse) n++;
        return n;
    }

    /** Freie Arena fuer das Kit holen (zufaellig) oder null. */
    public Arena acquire(Kit kit) { return acquire(kit, null); }

    /** Bestimmte Arena (name) oder zufaellige freie Arena (name == null). Null, wenn nichts frei ist. */
    public Arena acquire(Kit kit, String name) {
        Arena a;
        if (name != null) {
            a = get(name);
            if (a == null || a.inUse || !a.complete() || !a.allows(kit)) return null;
        } else {
            List<Arena> free = new ArrayList<>();
            for (Arena x : arenas.values()) if (!x.inUse && x.complete() && x.allows(kit)) free.add(x);
            if (free.isEmpty()) return null;
            a = free.get(ThreadLocalRandom.current().nextInt(free.size()));
        }
        a.inUse = true;
        a.clearRuntime();
        a.kit = kit;
        return a;
    }

    /** Auslastung, z.B. "2/5". */
    public String usage() {
        int used = 0, total = 0;
        for (Arena a : arenas.values()) {
            if (!a.complete()) continue;
            total++;
            if (a.inUse) used++;
        }
        return used + "/" + total;
    }

    /** Arena aufraeumen und wieder freigeben. */
    public void release(Arena a) {
        for (Map.Entry<Location, BlockData> e : a.changed().entrySet()) {
            e.getKey().getBlock().setBlockData(e.getValue(), false);
        }
        if (a.complete()) {
            for (Entity ent : a.pos1.getWorld().getNearbyEntities(a.box())) {
                if (ent instanceof Item || ent instanceof EnderCrystal || ent instanceof Projectile
                        || ent instanceof ExperienceOrb || ent instanceof AreaEffectCloud
                        || ent instanceof FallingBlock || ent instanceof TNTPrimed) {
                    ent.remove();
                }
            }
        }
        a.clearRuntime();
        a.inUse = false;
    }

    /** Benutzte Arena an einer Stelle (oder null). */
    public Arena at(Location loc) {
        for (Arena a : arenas.values()) if (a.inUse && a.contains(loc)) return a;
        return null;
    }
}
