package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/** Locations als String speichern (funktioniert auch, wenn die Welt erst spaeter geladen wird). */
public final class Locs {
    private Locs() {}

    public static String str(Location l) {
        return l.getWorld().getName() + ";" + l.getX() + ";" + l.getY() + ";" + l.getZ()
                + ";" + l.getYaw() + ";" + l.getPitch();
    }

    public static Location parse(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            String[] a = s.split(";");
            World w = Bukkit.getWorld(a[0]);
            if (w == null) return null;
            return new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]),
                    Double.parseDouble(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5]));
        } catch (Exception e) {
            return null;
        }
    }
}
