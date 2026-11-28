package net.schiggypvp.practice;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.BoundingBox;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class Arena {
    public final String name;
    public Location pos1, pos2, spawn1, spawn2, spectator;
    /** Leer = alle Kits erlaubt. */
    public final Set<String> kits = new LinkedHashSet<>();

    // Laufzeit
    public boolean inUse;
    public Kit kit;
    private final Map<Location, BlockData> changed = new HashMap<>();
    private final Set<Location> placed = new HashSet<>();

    public Arena(String name) { this.name = name; }

    public boolean complete() {
        return pos1 != null && pos2 != null && spawn1 != null && spawn2 != null
                && pos1.getWorld() != null && pos1.getWorld().equals(pos2.getWorld());
    }

    public boolean allows(Kit k) { return kits.isEmpty() || kits.contains(k.name.toLowerCase()); }

    public BoundingBox box() { return BoundingBox.of(pos1.getBlock(), pos2.getBlock()); }

    public boolean contains(Location l) {
        if (!complete() || l.getWorld() == null || !l.getWorld().equals(pos1.getWorld())) return false;
        return box().contains(l.getX(), l.getY(), l.getZ());
    }

    public int minY() { return (int) Math.floor(box().getMinY()); }

    /** Urspruenglichen Block merken (nur beim ersten Mal). */
    public void record(Location loc, BlockData original) {
        changed.putIfAbsent(loc.getBlock().getLocation(), original);
    }

    public Map<Location, BlockData> changed() { return changed; }

    public void markPlaced(Location loc) { placed.add(loc.getBlock().getLocation()); }

    public boolean isPlaced(Location loc) { return placed.contains(loc.getBlock().getLocation()); }

    public void unmarkPlaced(Location loc) { placed.remove(loc.getBlock().getLocation()); }

    public void clearRuntime() {
        changed.clear();
        placed.clear();
        kit = null;
    }
}
