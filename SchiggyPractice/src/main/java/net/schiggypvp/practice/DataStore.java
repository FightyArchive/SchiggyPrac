package net.schiggypvp.practice;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

/** data.yml: Spawns, NPC-Liste usw. */
public final class DataStore {
    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration cfg;

    public DataStore(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "data.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public YamlConfiguration cfg() { return cfg; }

    public Location get(String path) { return Locs.parse(cfg.getString(path)); }

    public void set(String path, Location loc) {
        cfg.set(path, Locs.str(loc));
        save();
    }

    public void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("data.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }
}
