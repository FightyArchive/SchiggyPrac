package net.schiggypvp.practice;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Merkt sich pro Spieler den Modus und speichert beim Verlassen des Normal-Modus
 * Inventar, Ort, Leben usw., damit nach Duell / Practice alles wieder da ist.
 */
public final class StateManager {
    private record Snapshot(ItemStack[] contents, Location loc, double health, int food, float sat,
                            int level, float exp, GameMode gm, List<PotionEffect> effects, boolean flight) {}

    private final Map<UUID, Mode> modes = new HashMap<>();
    private final Map<UUID, Snapshot> snaps = new HashMap<>();

    public Mode mode(Player p) { return modes.getOrDefault(p.getUniqueId(), Mode.LOBBY); }

    public boolean is(Player p, Mode m) { return mode(p) == m; }

    public boolean hasSnapshot(Player p) { return snaps.containsKey(p.getUniqueId()); }

    public int count(Mode m) {
        int n = 0;
        for (Mode x : modes.values()) if (x == m) n++;
        return n;
    }

    public List<Player> in(Mode m) {
        List<Player> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (mode(p) == m) out.add(p);
        return out;
    }

    /** Modus wechseln; beim ersten Verlassen von LOBBY wird ein Snapshot gemacht. */
    public void enter(Player p, Mode m) {
        snaps.computeIfAbsent(p.getUniqueId(), k -> take(p));
        modes.put(p.getUniqueId(), m);
    }

    public void setMode(Player p, Mode m) { modes.put(p.getUniqueId(), m); }

    /** Zurueck in den normalen Modus mit allem, was vorher da war. */
    public void restore(Player p) {
        Snapshot s = snaps.remove(p.getUniqueId());
        modes.remove(p.getUniqueId());
        reset(p);
        if (s == null) return;
        p.getInventory().setContents(s.contents());
        p.setGameMode(s.gm());
        p.setAllowFlight(s.flight());
        p.setLevel(s.level());
        p.setExp(s.exp());
        p.setFoodLevel(s.food());
        p.setSaturation(s.sat());
        for (PotionEffect e : s.effects()) p.addPotionEffect(e);
        p.teleport(s.loc());
        p.setHealth(Math.max(1.0, Math.min(s.health(), maxHealth(p))));
    }

    public void forget(Player p) {
        snaps.remove(p.getUniqueId());
        modes.remove(p.getUniqueId());
    }

    private Snapshot take(Player p) {
        ItemStack[] raw = p.getInventory().getContents();
        ItemStack[] copy = new ItemStack[raw.length];
        for (int i = 0; i < raw.length; i++) copy[i] = raw[i] == null ? null : raw[i].clone();
        return new Snapshot(copy, p.getLocation(), p.getHealth(), p.getFoodLevel(), p.getSaturation(),
                p.getLevel(), p.getExp(), p.getGameMode(), new ArrayList<>(p.getActivePotionEffects()),
                p.getAllowFlight());
    }

    public static double maxHealth(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20.0 : a.getValue();
    }

    /** Spieler komplett zuruecksetzen (leeres Inventar, voll geheilt, Survival). */
    public static void reset(Player p) {
        p.closeInventory();
        p.getInventory().clear();
        p.setItemOnCursor(null);
        p.setGameMode(GameMode.SURVIVAL);
        p.setAllowFlight(false);
        p.setFlying(false);
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
        p.setHealth(maxHealth(p));
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        p.setLevel(0);
        p.setExp(0f);
        p.setInvulnerable(false);
    }
}
